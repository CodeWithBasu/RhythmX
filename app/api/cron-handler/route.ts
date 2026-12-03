import { NextResponse } from 'next/server';
import clientPromise from '@/lib/mongodb';
import { safeSecretEqual } from '@/lib/api-utils';

export const dynamic = 'force-dynamic';

export async function GET(request: Request) {
  try {
    const cronSecret = process.env.CRON_SECRET;
    if (!cronSecret) {
      return NextResponse.json({ error: 'Cron secret not configured' }, { status: 500 });
    }

    const authHeader = request.headers.get('authorization') || '';
    if (!safeSecretEqual(authHeader, `Bearer ${cronSecret}`)) {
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
