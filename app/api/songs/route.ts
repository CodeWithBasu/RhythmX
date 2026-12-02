import { NextResponse } from 'next/server';
import { ObjectId } from 'mongodb';
import { createHmac, timingSafeEqual } from 'crypto';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { verifyFirebaseToken } from '@/lib/firebase-verify';

export const dynamic = 'force-dynamic';

const ALLOWED_URL_PATTERN = /^(\/|https?:\/\/)/i;

function safeSecretEqual(a: string, b: string): boolean {
  const bufA = Buffer.from(a);
  const bufB = Buffer.from(b);
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

function isValidAdminRequest(request: Request): boolean {
  const adminPassword = process.env.ADMIN_PASSWORD;
  if (!adminPassword) return false;

  const adminKey = request.headers.get('x-admin-key');
  if (adminKey && safeSecretEqual(adminKey, adminPassword)) {
    return true;
  }

  const cookieHeader = request.headers.get('cookie') || '';
  const match = cookieHeader.match(/(?:^|;\s*)rhythmx_admin=([^;]+)/);
  if (match?.[1]) {
    const token = decodeURIComponent(match[1]);
    const [expStr, sig] = token.split('.');
    const exp = Number(expStr);
    if (expStr && sig && Number.isFinite(exp) && exp > Date.now()) {
      const expected = createHmac('sha256', adminPassword).update(expStr).digest('hex');
      return safeSecretEqual(sig, expected);
    }
  }
  return false;
}

function sanitizeSongForClient(song: Record<string, any>) {
  const { likedBy, uploadedByEmail: _email, ...safe } = song;
  return {
    ...safe,
    id: song._id ? song._id.toString() : String(song.id || ''),
    likesCount: Array.isArray(likedBy) ? likedBy.length : 0,
  };
}

export async function GET(request: Request) {
  try {
    const { searchParams } = new URL(request.url);
    const limitParam = Number(searchParams.get('limit'));
    const skipParam = Number(searchParams.get('skip'));

    const client = await clientPromise;
    const db = client.db('RhythmX');
    void ensureIndexes(db);

    let cursor = db.collection('songs').find({}).sort({ createdAt: 1 });
    if (Number.isInteger(skipParam) && skipParam > 0) {
      cursor = cursor.skip(skipParam);
    }
    if (Number.isInteger(limitParam) && limitParam > 0) {
      cursor = cursor.limit(Math.min(limitParam, 500));
    }

    const songs = await cursor.toArray();
    const formattedSongs = songs.map(sanitizeSongForClient);

    return NextResponse.json(formattedSongs);
  } catch (error) {
    console.error('[API] GET /api/songs Error:', error);
    return NextResponse.json({ error: 'Failed to load songs.' }, { status: 500 });
  }
}

export async function POST(request: Request) {
  try {
    const authHeader = request.headers.get('Authorization');
    if (
      !authHeader ||
      !authHeader.startsWith('Bearer ') ||
      authHeader === 'Bearer undefined' ||
      authHeader === 'Bearer null'
    ) {
      return NextResponse.json({ error: 'Unauthorized. Please log in.' }, { status: 401 });
    }
    const token = authHeader.slice('Bearer '.length).trim();
    let decodedToken;
    try {
      decodedToken = await verifyFirebaseToken(token);
    } catch {
      return NextResponse.json({ error: 'Authentication failed or expired.' }, { status: 401 });
    }

    const body = await request.json();
    const title = typeof body?.title === 'string' ? body.title.trim().slice(0, 160) : '';
    const artist =
      typeof body?.artist === 'string' && body.artist.trim()
        ? body.artist.trim().slice(0, 120)
        : 'Unknown Artist';
    const rawMood = typeof body?.mood === 'string' ? body.mood.trim().slice(0, 40) : '';
    const mood = rawMood && rawMood.toLowerCase() !== 'auto' ? rawMood : null;
    const url = typeof body?.url === 'string' ? body.url.trim().slice(0, 2048) : '';
    const rawImageUrl =
      typeof body?.imageUrl === 'string' ? body.imageUrl.trim().slice(0, 2048) : '';
    const imageUrl = rawImageUrl && ALLOWED_URL_PATTERN.test(rawImageUrl) ? rawImageUrl : null;
    const language =
      typeof body?.language === 'string' && body.language.trim()
        ? body.language.trim().slice(0, 40)
        : 'Unknown';
    const duration = Math.max(0, Math.min(86400, Number(body?.duration) || 0));

    if (!title || !url || !ALLOWED_URL_PATTERN.test(url)) {
      return NextResponse.json(
        { error: 'Valid track title and media URL are required.' },
        { status: 400 }
      );
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    void ensureIndexes(db);

    const newSong = {
      title,
      artist,
      mood,
      url,
      imageUrl,
      language,
      duration,
      createdAt: new Date(),
      uploadedBy: decodedToken.uid,
      uploadedByEmail: decodedToken.email || null,
      likedBy: [] as string[],
    };

    const result = await db.collection('songs').insertOne(newSong);

    return NextResponse.json({
      success: true,
      id: result.insertedId.toString(),
      song: sanitizeSongForClient({ ...newSong, _id: result.insertedId }),
    });
  } catch (error) {
    console.error('[API] POST /api/songs Error:', error);
    return NextResponse.json({ error: 'Failed to save song.' }, { status: 500 });
  }
}

export async function PATCH(request: Request) {
  try {
    const authHeader = request.headers.get('Authorization');
    let uid: string | null = null;
    if (
      authHeader &&
      authHeader.startsWith('Bearer ') &&
      authHeader !== 'Bearer undefined' &&
      authHeader !== 'Bearer null'
    ) {
      try {
        const decoded = await verifyFirebaseToken(authHeader.slice('Bearer '.length).trim());
        uid = decoded.uid;
      } catch {
        return NextResponse.json({ error: 'Invalid or expired session.' }, { status: 401 });
      }
    }

    const isAdmin = isValidAdminRequest(request);
    if (!uid && !isAdmin) {
      return NextResponse.json({ error: 'Unauthorized.' }, { status: 401 });
    }

    const body = await request.json();
    const id = typeof body?.id === 'string' ? body.id.trim() : '';
    if (!id || id.length !== 24 || !ObjectId.isValid(id)) {
      return NextResponse.json({ error: 'Invalid track ID.' }, { status: 400 });
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const collection = db.collection('songs');
    const existing = await collection.findOne({ _id: new ObjectId(id) });

    if (!existing) {
      return NextResponse.json({ error: 'Track not found.' }, { status: 404 });
    }

    if (!isAdmin && existing.uploadedBy !== uid) {
      return NextResponse.json(
        { error: 'Forbidden. You can only edit tracks you uploaded.' },
        { status: 403 }
      );
    }

    const updates: Record<string, any> = { updatedAt: new Date() };
    if (typeof body.title === 'string') {
      const nextTitle = body.title.trim().slice(0, 160);
      if (!nextTitle) {
        return NextResponse.json({ error: 'Title cannot be empty.' }, { status: 400 });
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
      updates.imageUrl = img && ALLOWED_URL_PATTERN.test(img) ? img : null;
    }

    const updated = await collection.findOneAndUpdate(
      { _id: new ObjectId(id) },
      { $set: updates },
      { returnDocument: 'after' }
    );

    if (!updated) {
      return NextResponse.json({ error: 'Track not found.' }, { status: 404 });
    }

    return NextResponse.json({ success: true, song: sanitizeSongForClient(updated) });
  } catch (error) {
    console.error('[API] PATCH /api/songs Error:', error);
    return NextResponse.json({ error: 'Failed to update song.' }, { status: 500 });
  }
}

export async function DELETE(request: Request) {
  try {
    const { searchParams } = new URL(request.url);
    const id = searchParams.get('id');

    if (!id || id.length !== 24 || !ObjectId.isValid(id)) {
      return NextResponse.json({ error: 'Invalid ID.' }, { status: 400 });
    }

    const isAdmin = isValidAdminRequest(request);
    let uid: string | null = null;

    if (!isAdmin) {
      const authHeader = request.headers.get('Authorization');
      if (
        !authHeader ||
        !authHeader.startsWith('Bearer ') ||
        authHeader === 'Bearer undefined' ||
        authHeader === 'Bearer null'
      ) {
        return NextResponse.json(
          { error: 'Forbidden. Sign in as owner or admin to delete tracks.' },
          { status: 403 }
        );
      }
      try {
        const decoded = await verifyFirebaseToken(authHeader.slice('Bearer '.length).trim());
        uid = decoded.uid;
      } catch {
        return NextResponse.json({ error: 'Invalid or expired session.' }, { status: 401 });
      }
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const filter = isAdmin
      ? { _id: new ObjectId(id) }
      : { _id: new ObjectId(id), uploadedBy: uid };

    const existing = await db.collection('songs').findOne({ _id: new ObjectId(id) }, { projection: { uploadedBy: 1 } });
    if (!existing) {
      return NextResponse.json({ error: 'Track not found.' }, { status: 404 });
    }
    if (!isAdmin && existing.uploadedBy !== uid) {
      return NextResponse.json(
        { error: 'Forbidden. You can only delete tracks you uploaded.' },
        { status: 403 }
      );
    }

    const result = await db.collection('songs').deleteOne(filter);
    if (result.deletedCount === 0) {
      return NextResponse.json({ error: 'Track not found.' }, { status: 404 });
    }

    return NextResponse.json({ success: true });
  } catch (error) {
    console.error('[API] DELETE /api/songs Error:', error);
    return NextResponse.json({ error: 'Failed to delete song.' }, { status: 500 });
  }
}




