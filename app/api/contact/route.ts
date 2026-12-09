import { NextResponse } from 'next/server';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { handleCorsPreflight, withCors } from '@/lib/api-utils';
import { readJsonBody } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function POST(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.CONTACT);
    if (!rl.allowed) {
      return rateLimitExceededResponse(
        request,
        rl,
        'Too many messages sent. Please wait a few minutes.'
      );
    }

    const parsed = await readJsonBody(request, 32 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }

    const name = typeof parsed.data.name === 'string' ? parsed.data.name.trim() : '';
    const email = typeof parsed.data.email === 'string' ? parsed.data.email.trim().toLowerCase() : '';
    const message = typeof parsed.data.message === 'string' ? parsed.data.message.trim() : '';

    if (!name || name.length > 100) {
      return withCors(
        request,
        NextResponse.json({ error: 'Please enter a valid name (up to 100 characters).' }, { status: 400 })
      );
    }

    if (!email || email.length > 150 || !EMAIL_PATTERN.test(email)) {
      return withCors(
        request,
        NextResponse.json({ error: 'Please enter a valid email address.' }, { status: 400 })
      );
    }

    if (!message || message.length < 3 || message.length > 2000) {
      return withCors(
        request,
        NextResponse.json({ error: 'Message must be between 3 and 2000 characters.' }, { status: 400 })
      );
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await ensureIndexes(db);

    const result = await db.collection('contacts').insertOne({
      name,
      email,
      message,
      status: 'new',
      createdAt: new Date(),
    });

    const res = withCors(
      request,
      NextResponse.json({ success: true, id: result.insertedId.toString() }, { status: 201 })
    );
    return attachRateLimitHeaders(res, rl);
  } catch (error) {
    console.error('[API] Contact POST Error:', error);
    return withCors(
      request,
      NextResponse.json({ error: 'Failed to submit your message. Please try again.' }, { status: 500 })
    );
  }
}
