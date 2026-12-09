import { NextResponse } from 'next/server';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { handleCorsPreflight, isValidObjectId, withCors } from '@/lib/api-utils';
import { readJsonBody } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const dynamic = 'force-dynamic';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function POST(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.REPORT);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl, 'Too many reports submitted. Please try again later.');
    }

    const parsed = await readJsonBody(request, 32 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }

    const songId = typeof parsed.data.songId === 'string' ? parsed.data.songId.trim() : '';
    const reason = typeof parsed.data.reason === 'string' ? parsed.data.reason.trim().slice(0, 80) : '';
    const details = typeof parsed.data.details === 'string' ? parsed.data.details.trim().slice(0, 1500) : '';
    const reporterEmail =
      typeof parsed.data.email === 'string' ? parsed.data.email.trim().toLowerCase().slice(0, 150) : '';

    if (!reason) {
      return withCors(
        request,
        NextResponse.json({ error: 'Report reason is required.' }, { status: 400 })
      );
    }
    if (songId && !isValidObjectId(songId)) {
      return withCors(request, NextResponse.json({ error: 'Invalid songId.' }, { status: 400 }));
    }
    if (reporterEmail && !EMAIL_PATTERN.test(reporterEmail)) {
      return withCors(
        request,
        NextResponse.json({ error: 'Invalid contact email format.' }, { status: 400 })
      );
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await ensureIndexes(db);

    const res = await db.collection('reports').insertOne({
      songId: songId || null,
      reason,
      details,
      reporterEmail: reporterEmail || null,
      status: 'open',
      createdAt: new Date(),
    });

    const out = withCors(
      request,
      NextResponse.json({ success: true, id: res.insertedId.toString() }, { status: 201 })
    );
    return attachRateLimitHeaders(out, rl);
  } catch (error) {
    console.error('[API] POST /api/report Error:', error);
    return withCors(request, NextResponse.json({ error: 'Failed to submit report.' }, { status: 500 }));
  }
}
