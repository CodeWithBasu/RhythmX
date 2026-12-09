import { NextResponse } from 'next/server';
import { ObjectId } from 'mongodb';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { verifyFirebaseToken } from '@/lib/firebase-verify';
import {
  ALLOWED_MEDIA_URL_PATTERN,
  extractBearerToken,
  handleCorsPreflight,
  isValidAdminRequest,
  isValidObjectId,
  withCors,
} from '@/lib/api-utils';
import { readJsonBody } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';
import { deleteR2ObjectByPublicUrl, getR2Config } from '@/lib/r2-storage';

export const dynamic = 'force-dynamic';

function sanitizeSongForClient(
  song: Record<string, any>,
  callerUid: string | null = null,
  isAdmin = false
) {
  const { likedBy, uploadedByEmail: _email, uploadedBy, ...safe } = song;
  const resolvedId = song._id ? song._id.toString() : String(song.id || '');
  const rawUrl = typeof song.url === 'string' ? song.url : '';
  const storedLikes = typeof song.likesCount === 'number' ? song.likesCount : null;
  const legacyLikes = Array.isArray(likedBy) ? likedBy.length : 0;
  const canManage = isAdmin || Boolean(callerUid && uploadedBy && uploadedBy === callerUid);
  return {
    ...safe,
    id: resolvedId,
    // Keep /api/songs lightweight by streaming inline data-URI audio through /api/songs/[id]/stream.
    url: rawUrl.startsWith('data:') && resolvedId ? `/api/songs/${resolvedId}/stream` : rawUrl,
    likesCount: Math.max(0, storedLikes ?? legacyLikes),
    ...(canManage ? { canManage: true } : {}),
  };
}

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

function escapeRegex(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

async function resolveOptionalUid(request: Request): Promise<string | null> {
  const token = extractBearerToken(request);
  if (!token) return null;
  try {
    const decoded = await verifyFirebaseToken(token);
    return decoded.uid;
  } catch {
    return null;
  }
}

export async function GET(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.SONGS_READ);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const { searchParams } = new URL(request.url);
    const limitParam = Number(searchParams.get('limit'));
    const skipParam = Number(searchParams.get('skip'));
    const q = (searchParams.get('q') || '').trim().slice(0, 120);
    const language = (searchParams.get('language') || '').trim().slice(0, 40);
    const mood = (searchParams.get('mood') || '').trim().slice(0, 40);
    const sortNewest = searchParams.get('sort') === 'newest';
    const includeMeta = searchParams.get('meta') === '1';

    const hasAuthContext = Boolean(request.headers.get('authorization') || request.headers.get('x-admin-key'));
    const isAdmin = hasAuthContext ? isValidAdminRequest(request) : false;
    const callerUid = hasAuthContext && !isAdmin ? await resolveOptionalUid(request) : null;

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await ensureIndexes(db);

    const filter: Record<string, any> = {
      moderationStatus: { $ne: 'removed' },
    };
    if (q) {
      const rx = { $regex: escapeRegex(q), $options: 'i' };
      filter.$or = [{ title: rx }, { artist: rx }, { language: rx }, { mood: rx }];
    }
    if (language && language.toLowerCase() !== 'all') {
      filter.language = { $regex: `^${escapeRegex(language)}$`, $options: 'i' };
    }
    if (mood && mood.toLowerCase() !== 'all' && mood.toLowerCase() !== 'all hits') {
      filter.mood = { $regex: `^${escapeRegex(mood)}$`, $options: 'i' };
    }

    const skip = Number.isInteger(skipParam) && skipParam > 0 ? Math.min(skipParam, 10000) : 0;
    const limit =
      Number.isInteger(limitParam) && limitParam > 0 ? Math.min(limitParam, 200) : 120;

    const songsCol = db.collection('songs');
    const projection: Record<string, number> = {
      likedBy: 0,
      uploadedByEmail: 0,
    };
    if (!callerUid && !isAdmin) {
      projection.uploadedBy = 0;
    }

    const cursor = songsCol
      .find(filter, { projection })
      .sort({ createdAt: sortNewest ? -1 : 1 })
      .skip(skip)
      .limit(limit);

    const [songs, total] = await Promise.all([
      cursor.toArray(),
      songsCol.countDocuments(filter),
    ]);
    const formattedSongs = songs.map((s) => sanitizeSongForClient(s, callerUid, isAdmin));
    const hasMore = skip + formattedSongs.length < total;

    const payload = includeMeta
      ? { songs: formattedSongs, total, skip, limit, hasMore }
      : formattedSongs;

    const res = NextResponse.json(payload);
    res.headers.set('X-Total-Count', String(total));
    res.headers.set('X-Has-More', String(hasMore));
    if (!hasAuthContext) {
      res.headers.set('Cache-Control', 'public, s-maxage=60, stale-while-revalidate=300');
    } else {
      res.headers.set('Cache-Control', 'private, no-store');
    }
    return attachRateLimitHeaders(withCors(request, res), rl);
  } catch (error) {
    console.error('[API] GET /api/songs Error:', error);
    return withCors(request, NextResponse.json({ error: 'Failed to load songs.' }, { status: 500 }));
  }
}

interface NormalizedSongDoc {
  title: string;
  artist: string;
  mood: string | null;
  url: string;
  imageUrl: string | null;
  language: string;
  duration: number;
  createdAt: Date;
  uploadedBy: string;
  uploadedByEmail: string | null;
  likedBy: string[];
  likesCount: number;
  moderationStatus: 'approved' | 'pending' | 'removed';
}

function buildNormalizedSongDoc(
  raw: Record<string, any>,
  uploadedBy: string,
  uploadedByEmail: string | null,
  createdAtOffsetMs = 0
): NormalizedSongDoc | null {
  const title = typeof raw?.title === 'string' ? raw.title.trim().slice(0, 160) : '';
  const artist =
    typeof raw?.artist === 'string' && raw.artist.trim()
      ? raw.artist.trim().slice(0, 120)
      : 'Unknown Artist';
  const rawMood = typeof raw?.mood === 'string' ? raw.mood.trim().slice(0, 40) : '';
  const mood = rawMood && rawMood.toLowerCase() !== 'auto' && rawMood.toLowerCase() !== 'all hits' ? rawMood : null;
  const url = typeof raw?.url === 'string' ? raw.url.trim().slice(0, 2048) : '';
  const rawImageUrl =
    typeof raw?.imageUrl === 'string' ? raw.imageUrl.trim().slice(0, 2048) : '';
  const imageUrl = rawImageUrl && ALLOWED_MEDIA_URL_PATTERN.test(rawImageUrl) ? rawImageUrl : null;
  const language =
    typeof raw?.language === 'string' && raw.language.trim()
      ? raw.language.trim().slice(0, 40)
      : 'Unknown';
  const duration = Math.max(0, Math.min(86400, Number(raw?.duration) || 0));

  if (!title || !url || !ALLOWED_MEDIA_URL_PATTERN.test(url)) {
    return null;
  }

  return {
    title,
    artist,
    mood,
    url,
    imageUrl,
    language,
    duration,
    createdAt: new Date(Date.now() + createdAtOffsetMs),
    uploadedBy,
    uploadedByEmail,
    likedBy: [] as string[],
    likesCount: 0,
    moderationStatus: 'approved',
  };
}

export async function POST(request: Request) {
  try {
    const isAdmin = isValidAdminRequest(request);
    let uploadedBy = 'admin';
    let uploadedByEmail: string | null = 'admin@rhythmx.com';

    if (!isAdmin) {
      const token = extractBearerToken(request);
      if (!token) {
        return withCors(
          request,
          NextResponse.json({ error: 'Unauthorized. Please log in.' }, { status: 401 })
        );
      }
      try {
        const decodedToken = await verifyFirebaseToken(token);
        uploadedBy = decodedToken.uid;
        uploadedByEmail = decodedToken.email || null;
      } catch {
        return withCors(
          request,
          NextResponse.json({ error: 'Authentication failed or expired.' }, { status: 401 })
        );
      }
    }

    const rl = await applyRateLimit(
      request,
      RATE_LIMIT_POLICIES.SONGS_WRITE,
      isAdmin ? 'admin' : `uid:${uploadedBy}`
    );
    if (!rl.allowed) {
      return rateLimitExceededResponse(
        request,
        rl,
        'Upload limit reached. Please wait a few minutes.'
      );
    }

    const parsed = await readJsonBody<Record<string, any>>(request, 512 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }
    const body = parsed.data;

    const rawBatch = Array.isArray(body?.tracks)
      ? body.tracks
      : Array.isArray(body?.songs)
      ? body.songs
      : null;

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const songsCol = db.collection('songs');
    await ensureIndexes(db);

    if (rawBatch) {
      const maxBatch = isAdmin ? 150 : 25;
      if (rawBatch.length === 0 || rawBatch.length > maxBatch) {
        return withCors(
          request,
          NextResponse.json(
            { error: `Batch upload accepts between 1 and ${maxBatch} tracks at a time.` },
            { status: 400 }
          )
        );
      }

      const candidates: NormalizedSongDoc[] = (rawBatch as any[])
        .map((item: any, idx: number) => buildNormalizedSongDoc(item, uploadedBy, uploadedByEmail, idx))
        .filter((doc: NormalizedSongDoc | null): doc is NormalizedSongDoc => doc !== null);

      if (candidates.length === 0) {
        return withCors(
          request,
          NextResponse.json(
            { error: 'No valid tracks with title and HTTPS media URL were found in batch.' },
            { status: 400 }
          )
        );
      }

      const existingDocs = await songsCol
        .find(
          {
            $or: [
              { url: { $in: candidates.map((c) => c.url) } },
              { title: { $in: candidates.map((c) => c.title) } },
            ],
          },
          { projection: { title: 1, url: 1 } }
        )
        .toArray();
      const existingUrls = new Set(existingDocs.map((d) => String(d.url || '').trim().toLowerCase()));
      const existingTitles = new Set(existingDocs.map((d) => String(d.title || '').trim().toLowerCase()));

      const seenInBatch = new Set<string>();
      const uniqueNewDocs = candidates.filter((doc) => {
        const uKey = doc.url.toLowerCase();
        const tKey = doc.title.toLowerCase();
        if (existingUrls.has(uKey) || existingTitles.has(tKey) || seenInBatch.has(tKey)) {
          return false;
        }
        seenInBatch.add(tKey);
        return true;
      });

      if (uniqueNewDocs.length === 0) {
        return attachRateLimitHeaders(
          withCors(
            request,
            NextResponse.json({
              success: true,
              insertedCount: 0,
              skippedCount: candidates.length,
              songs: [],
            })
          ),
          rl
        );
      }

      const insertRes = await songsCol.insertMany(uniqueNewDocs);
      const savedSongs = uniqueNewDocs.map((doc, idx) =>
        sanitizeSongForClient({ ...doc, _id: insertRes.insertedIds[idx] }, uploadedBy, isAdmin)
      );

      return attachRateLimitHeaders(
        withCors(
          request,
          NextResponse.json({
            success: true,
            insertedCount: savedSongs.length,
            skippedCount: candidates.length - savedSongs.length,
            songs: savedSongs,
          })
        ),
        rl
      );
    }

    const singleDoc = buildNormalizedSongDoc(body, uploadedBy, uploadedByEmail);
    if (!singleDoc) {
      return withCors(
        request,
        NextResponse.json(
          { error: 'Valid track title and HTTPS media URL are required.' },
          { status: 400 }
        )
      );
    }

    const existingSingle = await songsCol.findOne({
      $or: [
        { url: singleDoc.url },
        {
          title: { $regex: `^${escapeRegex(singleDoc.title)}$`, $options: 'i' },
          artist: { $regex: `^${escapeRegex(singleDoc.artist)}$`, $options: 'i' },
        },
      ],
    });
    if (existingSingle) {
      return attachRateLimitHeaders(
        withCors(
          request,
          NextResponse.json({
            success: true,
            alreadyExists: true,
            id: existingSingle._id.toString(),
            song: sanitizeSongForClient(existingSingle, uploadedBy, isAdmin),
          })
        ),
        rl
      );
    }

    const result = await songsCol.insertOne(singleDoc);

    return attachRateLimitHeaders(
      withCors(
        request,
        NextResponse.json({
          success: true,
          id: result.insertedId.toString(),
          song: sanitizeSongForClient({ ...singleDoc, _id: result.insertedId }, uploadedBy, isAdmin),
        })
      ),
      rl
    );
  } catch (error) {
    console.error('[API] POST /api/songs Error:', error);
    return withCors(request, NextResponse.json({ error: 'Failed to save song.' }, { status: 500 }));
  }
}

export async function PATCH(request: Request) {
  try {
    const isAdmin = isValidAdminRequest(request);
    let uid: string | null = null;
    if (!isAdmin) {
      const token = extractBearerToken(request);
      if (token) {
        try {
          const decoded = await verifyFirebaseToken(token);
          uid = decoded.uid;
        } catch {
          return withCors(
            request,
            NextResponse.json({ error: 'Invalid or expired session.' }, { status: 401 })
          );
        }
      }
    }

    if (!uid && !isAdmin) {
      return withCors(request, NextResponse.json({ error: 'Unauthorized.' }, { status: 401 }));
    }

    const rl = await applyRateLimit(
      request,
      RATE_LIMIT_POLICIES.SONGS_WRITE,
      isAdmin ? 'admin' : `uid:${uid}`
    );
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const parsed = await readJsonBody<Record<string, any>>(request, 32 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }
    const body = parsed.data;

    const id = typeof body?.id === 'string' ? body.id.trim() : '';
    if (!isValidObjectId(id)) {
      return withCors(request, NextResponse.json({ error: 'Invalid track ID.' }, { status: 400 }));
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const collection = db.collection('songs');
    const existing = await collection.findOne({ _id: new ObjectId(id) });

    if (!existing) {
      return withCors(request, NextResponse.json({ error: 'Track not found.' }, { status: 404 }));
    }

    if (!isAdmin && existing.uploadedBy !== uid) {
      return withCors(
        request,
        NextResponse.json(
          { error: 'Forbidden. You can only edit tracks you uploaded.' },
          { status: 403 }
        )
      );
    }

    const updates: Record<string, any> = { updatedAt: new Date() };
    if (typeof body.title === 'string') {
      const nextTitle = body.title.trim().slice(0, 160);
      if (!nextTitle) {
        return withCors(
          request,
          NextResponse.json({ error: 'Title cannot be empty.' }, { status: 400 })
        );
      }
      updates.title = nextTitle;
    }
    if (typeof body.artist === 'string') {
      updates.artist = body.artist.trim().slice(0, 120) || 'Unknown Artist';
    }
    if (typeof body.language === 'string' && body.language.trim()) {
      updates.language = body.language.trim().slice(0, 40);
    }
    if ('mood' in body) {
      const nextMood = typeof body.mood === 'string' ? body.mood.trim().slice(0, 40) : '';
      updates.mood = nextMood && nextMood.toLowerCase() !== 'auto' ? nextMood : null;
    }
    if ('imageUrl' in body) {
      const img = typeof body.imageUrl === 'string' ? body.imageUrl.trim().slice(0, 2048) : '';
      updates.imageUrl = img && ALLOWED_MEDIA_URL_PATTERN.test(img) ? img : null;
    }
    if (isAdmin && typeof body.moderationStatus === 'string') {
      if (['approved', 'pending', 'removed'].includes(body.moderationStatus)) {
        updates.moderationStatus = body.moderationStatus;
      }
    }

    const updated = await collection.findOneAndUpdate(
      { _id: new ObjectId(id) },
      { $set: updates },
      { returnDocument: 'after' }
    );

    if (!updated) {
      return withCors(request, NextResponse.json({ error: 'Track not found.' }, { status: 404 }));
    }

    return attachRateLimitHeaders(
      withCors(
        request,
        NextResponse.json({ success: true, song: sanitizeSongForClient(updated, uid, isAdmin) })
      ),
      rl
    );
  } catch (error) {
    console.error('[API] PATCH /api/songs Error:', error);
    return withCors(request, NextResponse.json({ error: 'Failed to update song.' }, { status: 500 }));
  }
}

export async function DELETE(request: Request) {
  try {
    const { searchParams } = new URL(request.url);
    const id = searchParams.get('id');

    if (!isValidObjectId(id)) {
      return withCors(request, NextResponse.json({ error: 'Invalid ID.' }, { status: 400 }));
    }

    const isAdmin = isValidAdminRequest(request);
    let uid: string | null = null;

    if (!isAdmin) {
      const token = extractBearerToken(request);
      if (!token) {
        return withCors(
          request,
          NextResponse.json(
            { error: 'Unauthorized. Sign in as owner or admin to delete tracks.' },
            { status: 401 }
          )
        );
      }
      try {
        const decoded = await verifyFirebaseToken(token);
        uid = decoded.uid;
      } catch {
        return withCors(
          request,
          NextResponse.json({ error: 'Invalid or expired session.' }, { status: 401 })
        );
      }
    }

    const rl = await applyRateLimit(
      request,
      RATE_LIMIT_POLICIES.SONGS_WRITE,
      isAdmin ? 'admin' : `uid:${uid}`
    );
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const existing = await db
      .collection('songs')
      .findOne({ _id: new ObjectId(id) }, { projection: { uploadedBy: 1, url: 1, imageUrl: 1 } });

    if (!existing) {
      return withCors(request, NextResponse.json({ error: 'Track not found.' }, { status: 404 }));
    }
    if (!isAdmin && existing.uploadedBy !== uid) {
      return withCors(
        request,
        NextResponse.json(
          { error: 'Forbidden. You can only delete tracks you uploaded.' },
          { status: 403 }
        )
      );
    }

    const r2 = getR2Config();
    if (r2) {
      const urls = [existing.url, existing.imageUrl].filter(
        (u): u is string => typeof u === 'string' && u.startsWith(r2.publicBaseUrl + '/')
      );
      await Promise.allSettled(urls.map((u) => deleteR2ObjectByPublicUrl(r2, u)));
    }

    const filter = isAdmin
      ? { _id: new ObjectId(id) }
      : { _id: new ObjectId(id), uploadedBy: uid };

    const [result] = await Promise.all([
      db.collection('songs').deleteOne(filter),
      db.collection('song_likes').deleteMany({ songId: id }),
    ]);

    if (result.deletedCount === 0) {
      return withCors(request, NextResponse.json({ error: 'Track not found.' }, { status: 404 }));
    }

    return attachRateLimitHeaders(withCors(request, NextResponse.json({ success: true })), rl);
  } catch (error) {
    console.error('[API] DELETE /api/songs Error:', error);
    return withCors(request, NextResponse.json({ error: 'Failed to delete song.' }, { status: 500 }));
  }
}
