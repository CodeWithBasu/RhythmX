import { NextResponse } from 'next/server';
import { ObjectId } from 'mongodb';
import { LRUCache } from 'lru-cache';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { verifyFirebaseToken } from '@/lib/firebase-verify';

export const dynamic = 'force-dynamic';

interface SongDoc {
  likedBy?: string[];
}

const GUEST_ID_REGEX = /^[a-zA-Z0-9_-]{8,64}$/;
const likeRateCache = new LRUCache<string, number>({ max: 2000, ttl: 60_000 });

function isRateLimited(key: string, maxRequests = 40): boolean {
  const count = (likeRateCache.get(key) || 0) + 1;
  likeRateCache.set(key, count);
  return count > maxRequests;
}

/** Resolves a verified Firebase UID or validated anonymous guest ID for like tracking. */
async function resolveActorKey(
  request: Request,
  guestId?: string | null
): Promise<{ actorKey: string | null; authError?: string }> {
  const authHeader = request.headers.get('Authorization');
  if (
    authHeader &&
    authHeader.startsWith('Bearer ') &&
    authHeader !== 'Bearer undefined' &&
    authHeader !== 'Bearer null'
  ) {
    const token = authHeader.slice('Bearer '.length).trim();
    if (token) {
      try {
        const decoded = await verifyFirebaseToken(token);
        if (decoded?.uid) {
          return { actorKey: `uid:${String(decoded.uid)}` };
        }
      } catch {
        return { actorKey: null, authError: 'Invalid or expired authentication token' };
      }
    }
  }

  if (guestId && GUEST_ID_REGEX.test(guestId)) {
    return { actorKey: `guest:${guestId}` };
  }

  return { actorKey: null };
}

export async function GET(request: Request) {
  try {
    const { searchParams } = new URL(request.url);
    const guestId = searchParams.get('guestId');
    const { actorKey, authError } = await resolveActorKey(request, guestId);

    if (authError) {
      return NextResponse.json({ error: authError }, { status: 401 });
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    void ensureIndexes(db);

    const docs = await db
      .collection<SongDoc>('songs')
      .find({}, { projection: { _id: 1, likedBy: 1 } })
      .toArray();

    const likedIds: string[] = [];
    const counts: Record<string, number> = {};

    for (const doc of docs) {
      const id = doc._id.toString();
      const likedBy = Array.isArray(doc.likedBy) ? doc.likedBy : [];
      counts[id] = likedBy.length;
      if (actorKey && likedBy.includes(actorKey)) {
        likedIds.push(id);
      }
    }

    return NextResponse.json(
      { likedIds, counts },
      { headers: { 'Cache-Control': 'no-store' } }
    );
  } catch (error) {
    console.error('[API Like] GET Error:', error);
    return NextResponse.json({ error: 'Failed to fetch likes' }, { status: 500 });
  }
}

export async function POST(request: Request) {
  try {
    const clientIp =
      request.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || 'unknown';
    if (isRateLimited(`like:${clientIp}`, 60)) {
      return NextResponse.json(
        { error: 'Too many requests. Please slow down.' },
        { status: 429 }
      );
    }

    const body = await request.json();
    const { songId, liked, guestId } = body as {
      songId?: string;
      liked?: boolean;
      guestId?: string;
    };

    if (!songId || !ObjectId.isValid(songId) || songId.length !== 24) {
      return NextResponse.json({ error: 'Valid songId is required' }, { status: 400 });
    }

    if (typeof liked !== 'boolean') {
      return NextResponse.json({ error: 'liked boolean is required' }, { status: 400 });
    }

    const { actorKey, authError } = await resolveActorKey(request, guestId);
    if (authError) {
      return NextResponse.json({ error: authError }, { status: 401 });
    }

    if (!actorKey) {
      return NextResponse.json(
        { error: 'User session or guestId is required' },
        { status: 400 }
      );
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const songsCollection = db.collection<SongDoc>('songs');

    const updateOperation = liked
      ? { $addToSet: { likedBy: actorKey } }
      : { $pull: { likedBy: actorKey } };

    const updated = await songsCollection.findOneAndUpdate(
      { _id: new ObjectId(songId) },
      updateOperation,
      { returnDocument: 'after', projection: { _id: 1, likedBy: 1 } }
    );

    if (!updated) {
      return NextResponse.json({ error: 'Song not found' }, { status: 404 });
    }

    const likedBy = Array.isArray(updated.likedBy) ? updated.likedBy : [];

    return NextResponse.json({
      success: true,
      songId,
      liked: likedBy.includes(actorKey),
      likesCount: likedBy.length,
    });
  } catch (error) {
    console.error('[API Like] POST Error:', error);
    return NextResponse.json({ error: 'Failed to update like' }, { status: 500 });
  }
}
