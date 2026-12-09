import { NextResponse } from 'next/server';
import { ObjectId } from 'mongodb';
import { randomUUID } from 'crypto';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { verifyFirebaseToken } from '@/lib/firebase-verify';
import {
  extractBearerToken,
  handleCorsPreflight,
  isValidObjectId,
  withCors,
} from '@/lib/api-utils';
import {
  attachGuestCookie,
  extractGuestCookieToken,
  readJsonBody,
  signGuestToken,
  verifyGuestToken,
} from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const dynamic = 'force-dynamic';

interface SongDoc {
  likedBy?: string[];
  likesCount?: number;
}

interface SongLikeDoc {
  songId: string;
  actorKey: string;
  createdAt: Date;
}

/**
 * Resolves a verified Firebase UID OR a cryptographically signed anonymous guest token.
 * Raw unsigned guestId parameters are no longer trusted for reading or mutating likes.
 */
async function resolveVerifiedActor(request: Request): Promise<{
  actorKey: string | null;
  issuedGuestToken: string | null;
  authError?: string;
}> {
  const token = extractBearerToken(request);
  if (token) {
    try {
      const decoded = await verifyFirebaseToken(token);
      if (decoded?.uid) {
        return { actorKey: `uid:${String(decoded.uid)}`, issuedGuestToken: null };
      }
    } catch {
      return {
        actorKey: null,
        issuedGuestToken: null,
        authError: 'Invalid or expired authentication token',
      };
    }
  }

  const headerGuestToken = request.headers.get('x-guest-token');
  const verifiedHeader = verifyGuestToken(headerGuestToken);
  if (verifiedHeader) {
    return { actorKey: `guest:${verifiedHeader}`, issuedGuestToken: null };
  }

  const cookieGuestToken = extractGuestCookieToken(request);
  const verifiedCookie = verifyGuestToken(cookieGuestToken);
  if (verifiedCookie) {
    return { actorKey: `guest:${verifiedCookie}`, issuedGuestToken: null };
  }

  return { actorKey: null, issuedGuestToken: null };
}

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  try {
    const { searchParams } = new URL(request.url);
    const resolved = await resolveVerifiedActor(request);
    if (resolved.authError) {
      return withCors(request, NextResponse.json({ error: resolved.authError }, { status: 401 }));
    }

    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.LIKES_READ, resolved.actorKey);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    let actorKey = resolved.actorKey;
    let newlySignedToken: string | null = null;
    if (!actorKey) {
      const newGuestId = `g_${randomUUID().replace(/-/g, '')}`;
      newlySignedToken = signGuestToken(newGuestId);
      actorKey = `guest:${newGuestId}`;
    }

    const idsParam = (searchParams.get('ids') || '').trim();
    const requestedObjectIds = idsParam
      ? idsParam
          .split(',')
          .map((s) => s.trim())
          .filter((id) => isValidObjectId(id))
          .slice(0, 200)
          .map((id) => new ObjectId(id))
      : [];

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await ensureIndexes(db);

    const songsFilter = requestedObjectIds.length > 0 ? { _id: { $in: requestedObjectIds } } : {};
    const [songDocs, normalizedLikes, legacyLikes] = await Promise.all([
      db
        .collection<SongDoc>('songs')
        .find(songsFilter, { projection: { _id: 1, likesCount: 1, likedBy: 1 } })
        .limit(400)
        .toArray(),
      db
        .collection<SongLikeDoc>('song_likes')
        .find({ actorKey }, { projection: { songId: 1 } })
        .limit(500)
        .toArray(),
      db
        .collection<SongDoc>('songs')
        .find({ likedBy: actorKey }, { projection: { _id: 1 } })
        .limit(500)
        .toArray(),
    ]);

    const likedSet = new Set<string>();
    for (const l of normalizedLikes) likedSet.add(l.songId);
    for (const l of legacyLikes) likedSet.add(l._id.toString());

    const counts: Record<string, number> = {};
    for (const doc of songDocs) {
      const id = doc._id.toString();
      const legacyLen = Array.isArray(doc.likedBy) ? doc.likedBy.length : 0;
      const numericCount = typeof doc.likesCount === 'number' ? doc.likesCount : legacyLen;
      counts[id] = Math.max(0, numericCount);
    }

    const res = withCors(
      request,
      NextResponse.json(
        {
          likedIds: Array.from(likedSet),
          counts,
          ...(newlySignedToken ? { guestToken: newlySignedToken } : {}),
        },
        { headers: { 'Cache-Control': 'no-store' } }
      )
    );
    if (newlySignedToken) {
      attachGuestCookie(res, newlySignedToken);
    }
    return attachRateLimitHeaders(res, rl);
  } catch (error) {
    console.error('[API Like] GET Error:', error);
    return withCors(request, NextResponse.json({ error: 'Failed to fetch likes' }, { status: 500 }));
  }
}

export async function POST(request: Request) {
  try {
    const resolved = await resolveVerifiedActor(request);
    if (resolved.authError) {
      return withCors(request, NextResponse.json({ error: resolved.authError }, { status: 401 }));
    }

    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.LIKES_WRITE, resolved.actorKey);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl, 'Too many requests. Please slow down.');
    }

    const parsed = await readJsonBody(request, 8 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }

    const { songId, liked } = parsed.data as { songId?: string; liked?: boolean };
    if (!isValidObjectId(songId)) {
      return withCors(request, NextResponse.json({ error: 'Valid songId is required' }, { status: 400 }));
    }
    if (typeof liked !== 'boolean') {
      return withCors(request, NextResponse.json({ error: 'liked boolean is required' }, { status: 400 }));
    }

    let actorKey = resolved.actorKey;
    let newlySignedToken: string | null = null;
    if (!actorKey) {
      const newGuestId = `g_${randomUUID().replace(/-/g, '')}`;
      newlySignedToken = signGuestToken(newGuestId);
      actorKey = `guest:${newGuestId}`;
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await ensureIndexes(db);

    const songsCol = db.collection<SongDoc>('songs');
    const likesCol = db.collection<SongLikeDoc>('song_likes');
    const songObjectId = new ObjectId(songId);

    const existingSong = await songsCol.findOne(
      { _id: songObjectId },
      { projection: { _id: 1, likesCount: 1, likedBy: 1 } }
    );
    if (!existingSong) {
      return withCors(request, NextResponse.json({ error: 'Song not found' }, { status: 404 }));
    }

    // Lazily initialize likesCount if song predates normalized counter
    const baseLegacyCount = Array.isArray(existingSong.likedBy) ? existingSong.likedBy.length : 0;
    const hasNormalizedCounter = typeof existingSong.likesCount === 'number';
    if (!hasNormalizedCounter && baseLegacyCount > 0) {
      await songsCol.updateOne(
        { _id: songObjectId, likesCount: { $exists: false } },
        { $set: { likesCount: baseLegacyCount } }
      );
    }

    let delta = 0;
    if (liked) {
      const insertRes = await likesCol.updateOne(
        { songId, actorKey },
        { $setOnInsert: { songId, actorKey, createdAt: new Date() } },
        { upsert: true }
      );
      const alreadyInLegacy =
        Array.isArray(existingSong.likedBy) && existingSong.likedBy.includes(actorKey);
      if (insertRes.upsertedCount > 0 && !alreadyInLegacy) {
        delta = 1;
      }
    } else {
      const delRes = await likesCol.deleteOne({ songId, actorKey });
      const pullRes = await songsCol.updateOne(
        { _id: songObjectId, likedBy: actorKey },
        { $pull: { likedBy: actorKey } as any }
      );
      if (delRes.deletedCount > 0 || pullRes.modifiedCount > 0) {
        delta = -1;
      }
    }

    const updated =
      delta !== 0
        ? await songsCol.findOneAndUpdate(
            { _id: songObjectId },
            delta > 0 ? { $inc: { likesCount: 1 } } : { $inc: { likesCount: -1 } },
            { returnDocument: 'after', projection: { _id: 1, likesCount: 1, likedBy: 1 } }
          )
        : existingSong;

    const finalCount = Math.max(
      0,
      typeof updated?.likesCount === 'number'
        ? updated.likesCount
        : Array.isArray(updated?.likedBy)
        ? updated.likedBy.length
        : 0
    );

    const res = withCors(
      request,
      NextResponse.json({
        success: true,
        songId,
        liked,
        likesCount: finalCount,
        ...(newlySignedToken ? { guestToken: newlySignedToken } : {}),
      })
    );
    if (newlySignedToken) {
      attachGuestCookie(res, newlySignedToken);
    }
    return attachRateLimitHeaders(res, rl);
  } catch (error) {
    console.error('[API Like] POST Error:', error);
    return withCors(request, NextResponse.json({ error: 'Failed to update like' }, { status: 500 }));
  }
}
