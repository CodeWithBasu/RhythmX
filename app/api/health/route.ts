import { NextResponse } from 'next/server';
import clientPromise from '@/lib/mongodb';

export const dynamic = 'force-dynamic';

export async function GET() {
  try {
    const client = await clientPromise;
    await client.db('RhythmX').command({ ping: 1 });
    return NextResponse.json(
      { ok: true, service: 'rhythmx', ts: Date.now() },
      { headers: { 'Cache-Control': 'no-store' } }
    );
  } catch {
    return NextResponse.json({ ok: false }, { status: 503 });
  }
}
