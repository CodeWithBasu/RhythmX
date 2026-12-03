import { NextResponse } from 'next/server';
import clientPromise from '@/lib/mongodb';
import { verifyFirebaseToken } from '@/lib/firebase-verify';
import { createRateLimiter, getClientIp, handleCorsPreflight, withCors } from '@/lib/api-utils';

export const dynamic = 'force-dynamic';

const deleteLimiter = createRateLimiter(500, 15 * 60 * 1000);

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function DELETE(request: Request) {
  try {
    if (deleteLimiter.checkAndIncrement(getClientIp(request), 10)) {
      return withCors(
        request,
        NextResponse.json({ error: 'Too many requests. Please wait and try again.' }, { status: 429 })
      );
    }

    const authHeader = request.headers.get('Authorization');
    if (
      !authHeader ||
      !authHeader.startsWith('Bearer ') ||
      authHeader === 'Bearer undefined' ||
      authHeader === 'Bearer null'
    ) {
      return withCors(request, NextResponse.json({ error: 'Unauthorized.' }, { status: 401 }));
    }

    const token = authHeader.slice('Bearer '.length).trim();
    let uid: string;
    try {
      const decoded = await verifyFirebaseToken(token);
      uid = decoded.uid;
    } catch {
      return withCors(request, NextResponse.json({ error: 'Invalid or expired authentication token.' }, { status: 401 }));
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const songs = db.collection('songs');

    const [deletedTracks, cleanedLikes] = await Promise.all([
      songs.deleteMany({ uploadedBy: uid }),
      songs.updateMany({ likedBy: `uid:${uid}` }, { $pull: { likedBy: `uid:${uid}` } as any }),
    ]);

    return withCors(
      request,
      NextResponse.json({
        success: true,
        removedTracks: deletedTracks.deletedCount,
        cleanedLikes: cleanedLikes.modifiedCount,
      })
    );
  } catch (error) {
    console.error('[API] DELETE /api/account Error:', error);
    return withCors(
      request,
      NextResponse.json({ error: 'Failed to remove account data.' }, { status: 500 })
    );
  }
}
