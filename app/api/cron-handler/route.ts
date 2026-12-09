import { NextResponse } from 'next/server';
import clientPromise from '@/lib/mongodb';
import { safeSecretEqual } from '@/lib/api-utils';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const dynamic = 'force-dynamic';

export async function GET(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.CRON);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const cronSecret = process.env.CRON_SECRET;
    if (!cronSecret) {
      return NextResponse.json({ error: 'Service unavailable' }, { status: 503 });
    }

    const authHeader = request.headers.get('authorization') || '';
    if (!safeSecretEqual(authHeader, `Bearer ${cronSecret}`)) {
      return NextResponse.json({ error: 'Unauthorized' }, { status: 401 });
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await db.command({ ping: 1 });

    const res = NextResponse.json(
      { success: true, message: 'Keep-alive ping successful.' },
      { headers: { 'Cache-Control': 'no-store' } }
    );
    return attachRateLimitHeaders(res, rl);
  } catch (error) {
    console.error('[API] Cron Job Error:', error);
    return NextResponse.json({ error: 'Failed to ping keep-alive endpoint' }, { status: 500 });
  }
}
