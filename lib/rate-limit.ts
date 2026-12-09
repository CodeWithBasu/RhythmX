import { LRUCache } from 'lru-cache';
import { NextResponse } from 'next/server';
import clientPromise, { ensureIndexes } from './mongodb';
import { getClientIp, withCors } from './api-utils';

export interface RateLimitPolicy {
  scope: string;
  max: number;
  windowMs: number;
}

export const RATE_LIMIT_POLICIES = {
  AUTH_STRICT: { scope: 'admin_auth', max: 8, windowMs: 15 * 60 * 1000 },
  ACCOUNT_DELETE: { scope: 'account_delete', max: 6, windowMs: 15 * 60 * 1000 },
  CONTACT: { scope: 'contact', max: 6, windowMs: 15 * 60 * 1000 },
  PRESIGN: { scope: 'presign', max: 30, windowMs: 10 * 60 * 1000 },
  SONGS_WRITE: { scope: 'songs_write', max: 15, windowMs: 10 * 60 * 1000 },
  SONGS_READ: { scope: 'songs_read', max: 90, windowMs: 60 * 1000 },
  SONG_STREAM: { scope: 'song_stream', max: 120, windowMs: 60 * 1000 },
  LIKES_READ: { scope: 'likes_read', max: 90, windowMs: 60 * 1000 },
  LIKES_WRITE: { scope: 'likes_write', max: 45, windowMs: 60 * 1000 },
  PARTY_CREATE: { scope: 'party_create', max: 20, windowMs: 10 * 60 * 1000 },
  PARTY_SYNC: { scope: 'party_sync', max: 90, windowMs: 60 * 1000 },
  PARTY_READ: { scope: 'party_read', max: 120, windowMs: 60 * 1000 },
  PUSHER_AUTH: { scope: 'pusher_auth', max: 30, windowMs: 60 * 1000 },
  DISCOVER: { scope: 'discover', max: 90, windowMs: 60 * 1000 },
  ARTIST: { scope: 'artist', max: 90, windowMs: 60 * 1000 },
  LYRICS: { scope: 'lyrics', max: 90, windowMs: 60 * 1000 },
  OG_IMAGE: { scope: 'og_party', max: 60, windowMs: 60 * 1000 },
  APP_UPDATE: { scope: 'app_update', max: 60, windowMs: 60 * 1000 },
  CRON: { scope: 'cron', max: 20, windowMs: 60 * 1000 },
  REPORT: { scope: 'report', max: 10, windowMs: 15 * 60 * 1000 },
} as const satisfies Record<string, RateLimitPolicy>;

interface L1Bucket {
  count: number;
  resetAtMs: number;
}

const l1Buckets = new LRUCache<string, L1Bucket>({
  max: 8000,
  ttl: 15 * 60 * 1000,
});

export interface RateLimitResult {
  allowed: boolean;
  limit: number;
  remaining: number;
  resetAtMs: number;
  retryAfterSec: number;
}

/**
 * Two-tier distributed rate limiter:
 * 1) Pod-local L1 LRU fast-path (`noUpdateTTL: true` fixed window) drops floods with zero DB hops.
 * 2) Atomic MongoDB TTL `rate_limits` fixed-window counter shares quotas across Vercel instances.
 */
export async function applyRateLimit(
  request: Request,
  policy: RateLimitPolicy,
  actorKey?: string | null
): Promise<RateLimitResult> {
  const now = Date.now();
  const windowBucket = Math.floor(now / policy.windowMs);
  const resetAtMs = (windowBucket + 1) * policy.windowMs;
  const ip = getClientIp(request);
  const cleanActor = actorKey ? actorKey.replace(/[^a-zA-Z0-9:_-]/g, '').slice(0, 64) : '';
  const identity = cleanActor ? `${ip}:${cleanActor}` : ip;
  const key = `${policy.scope}:${identity}:${windowBucket}`;

  // L1 pod-local fixed-window guard
  const local = l1Buckets.get(key);
  if (local && local.resetAtMs > now) {
    local.count += 1;
    l1Buckets.set(key, local, { noUpdateTTL: true });
    if (local.count > policy.max) {
      return {
        allowed: false,
        limit: policy.max,
        remaining: 0,
        resetAtMs: local.resetAtMs,
        retryAfterSec: Math.max(1, Math.ceil((local.resetAtMs - now) / 1000)),
      };
    }
  } else {
    l1Buckets.set(
      key,
      { count: 1, resetAtMs },
      { ttl: Math.max(1000, resetAtMs - now), noUpdateTTL: true }
    );
  }

  // L2 distributed MongoDB atomic counter with short safety timeout so outages never break traffic
  try {
    const l2Check = (async (): Promise<number | null> => {
      const client = await clientPromise;
      const db = client.db('RhythmX');
      await ensureIndexes(db);
      const res = await db.collection<{ _id: string; count: number; expiresAt: Date }>('rate_limits').findOneAndUpdate(
        { _id: key },
        {
          $inc: { count: 1 },
          $setOnInsert: { expiresAt: new Date(resetAtMs + 5000) },
        },
        { upsert: true, returnDocument: 'after' }
      );
      return typeof res?.count === 'number' ? res.count : null;
    })();

    const count = await Promise.race([
      l2Check,
      new Promise<null>((resolve) => setTimeout(() => resolve(null), 900)),
    ]);

    if (typeof count === 'number') {
      const remaining = Math.max(0, policy.max - count);
      const allowed = count <= policy.max;
      if (!allowed) {
        l1Buckets.set(
          key,
          { count, resetAtMs },
          { ttl: Math.max(1000, resetAtMs - now), noUpdateTTL: true }
        );
      }
      return {
        allowed,
        limit: policy.max,
        remaining,
        resetAtMs,
        retryAfterSec: Math.max(1, Math.ceil((resetAtMs - now) / 1000)),
      };
    }
  } catch {
    // Graceful fallback to L1 LRU counts
  }

  const l1Count = l1Buckets.get(key)?.count ?? 1;
  return {
    allowed: l1Count <= policy.max,
    limit: policy.max,
    remaining: Math.max(0, policy.max - l1Count),
    resetAtMs,
    retryAfterSec: Math.max(1, Math.ceil((resetAtMs - now) / 1000)),
  };
}

export function attachRateLimitHeaders<T extends NextResponse>(
  response: T,
  rl: RateLimitResult
): T {
  response.headers.set('X-RateLimit-Limit', String(rl.limit));
  response.headers.set('X-RateLimit-Remaining', String(rl.remaining));
  response.headers.set('X-RateLimit-Reset', String(Math.ceil(rl.resetAtMs / 1000)));
  if (!rl.allowed) {
    response.headers.set('Retry-After', String(rl.retryAfterSec));
  }
  return response;
}

export function rateLimitExceededResponse(
  request: Request,
  rl: RateLimitResult,
  message = 'Too many requests. Please slow down and try again shortly.'
): NextResponse {
  const res = NextResponse.json(
    { error: message, retryAfterSec: rl.retryAfterSec },
    { status: 429 }
  );
  attachRateLimitHeaders(res, rl);
  return withCors(request, res);
}
