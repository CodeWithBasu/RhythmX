import { NextResponse } from 'next/server';
import { ObjectId } from 'mongodb';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { verifyFirebaseToken } from '@/lib/firebase-verify';
import {
  extractBearerToken,
  handleCorsPreflight,
  withCors,
} from '@/lib/api-utils';
import { deleteR2ObjectByPublicUrl, getR2Config } from '@/lib/r2-storage';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const dynamic = 'force-dynamic';

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function DELETE(request: Request) {
  try {
    const token = extractBearerToken(request);
    if (!token) {
      return withCors(request, NextResponse.json({ error: 'Unauthorized.' }, { status: 401 }));
    }
    let uid: string;
    try {
      const decoded = await verifyFirebaseToken(token);
      uid = decoded.uid;
    } catch {
      return withCors(
        request,
        NextResponse.json({ error: 'Invalid or expired authentication token.' }, { status: 401 })
      );
    }

    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.ACCOUNT_DELETE, `uid:${uid}`);
    if (!rl.allowed) {
      return rateLimitExceededResponse(
        request,
        rl,
        'Too many requests. Please wait and try again.'
      );
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await ensureIndexes(db);
    const songs = db.collection('songs');
    const songLikes = db.collection('song_likes');
    const actor = `uid:${uid}`;

    // Purge owned R2 media objects first before dropping track documents
    const ownedSongs = await songs
      .find({ uploadedBy: uid }, { projection: { url: 1, imageUrl: 1 } })
      .toArray();
    const r2 = getR2Config();
    if (r2 && ownedSongs.length > 0) {
      const urlsToDelete = ownedSongs
        .flatMap((doc) => [doc.url, doc.imageUrl])
        .filter((u): u is string => typeof u === 'string' && u.startsWith(r2.publicBaseUrl + '/'));
      await Promise.allSettled(urlsToDelete.slice(0, 100).map((u) => deleteR2ObjectByPublicUrl(r2, u)));
    }

    // Decrement atomic likesCount cleanly for any normalized likes in `song_likes`
    const existingLikeDocs = await songLikes.find({ actorKey: actor }, { projection: { songId: 1 } }).toArray();
    const likedObjIds = existingLikeDocs
      .map((d) => (typeof d.songId === 'string' && ObjectId.isValid(d.songId) ? new ObjectId(d.songId) : null))
      .filter((id): id is ObjectId => id !== null);

    const [deletedTracks, cleanedLegacyLikes, deletedNormalizedLikes] = await Promise.all([
      songs.deleteMany({ uploadedBy: uid }),
      songs.updateMany({ likedBy: actor }, { $pull: { likedBy: actor } as any }),
      songLikes.deleteMany({ actorKey: actor }),
      likedObjIds.length > 0
        ? songs.updateMany(
            { _id: { $in: likedObjIds }, likesCount: { $gt: 0 } },
            { $inc: { likesCount: -1 } }
          )
        : Promise.resolve(),
    ]);

    const res = withCors(
      request,
      NextResponse.json({
        success: true,
        removedTracks: deletedTracks.deletedCount,
        cleanedLikes: (cleanedLegacyLikes.modifiedCount || 0) + (deletedNormalizedLikes.deletedCount || 0),
      })
    );
    return attachRateLimitHeaders(res, rl);
  } catch (error) {
    console.error('[API] DELETE /api/account Error:', error);
    return withCors(
      request,
      NextResponse.json({ error: 'Failed to remove account data.' }, { status: 500 })
    );
  }
}
