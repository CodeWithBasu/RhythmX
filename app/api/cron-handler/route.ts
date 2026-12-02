import { NextResponse } from 'next/server';
import { timingSafeEqual } from 'crypto';
import clientPromise from '@/lib/mongodb';

export const dynamic = 'force-dynamic';

function safeEqual(a: string, b: string): boolean {
  const bufA = Buffer.from(a);
  const bufB = Buffer.from(b);
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

export async function GET(request: Request) {
  try {
    const cronSecret = process.env.CRON_SECRET;
    if (!cronSecret) {
      return NextResponse.json({ error: 'Cron secret not configured' }, { status: 500 });
    }

    const authHeader = request.headers.get('authorization') || '';
    if (!safeEqual(authHeader, `Bearer ${cronSecret}`)) {
      return NextResponse.json({ error: 'Unauthorized' }, { status: 401 });
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await db.command({ ping: 1 });

    return NextResponse.json({ success: true, message: 'Keep-alive ping successful.' });
  } catch (error) {
    console.error('[API] Cron Job Error:', error);
    return NextResponse.json({ error: 'Failed to ping keep-alive endpoint' }, { status: 500 });
  }
}
