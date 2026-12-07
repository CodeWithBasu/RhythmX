import { NextResponse } from 'next/server';
import { createHmac, timingSafeEqual } from 'crypto';
import { ObjectId } from 'mongodb';
import { LRUCache } from 'lru-cache';

export const ADMIN_COOKIE = 'rhythmx_admin';
export const ADMIN_TTL_MS = 8 * 60 * 60 * 1000;
export const ALLOWED_MEDIA_URL_PATTERN = /^(\/|https?:\/\/)/i;

export function isValidObjectId(id: unknown): id is string {
  return typeof id === 'string' && id.length === 24 && ObjectId.isValid(id);
}

export function extractBearerToken(request: Request): string | null {
  const authHeader = request.headers.get('Authorization');
  if (
    !authHeader ||
    !authHeader.startsWith('Bearer ') ||
    authHeader === 'Bearer undefined' ||
    authHeader === 'Bearer null'
  ) {
    return null;
  }
  const token = authHeader.slice('Bearer '.length).trim();
  return token || null;
}

const BASE_ALLOWED_ORIGINS = new Set<string>([
  'https://localhost',
  'http://localhost',
  'http://localhost:3000',
  'http://localhost:3001',
  'capacitor://localhost',
  'ionic://localhost',
  'https://rhythm-x.vercel.app',
]);

if (process.env.NEXT_PUBLIC_BASE_URL) {
  BASE_ALLOWED_ORIGINS.add(process.env.NEXT_PUBLIC_BASE_URL.replace(/\/+$/, ''));
}

export function safeSecretEqual(a: string, b: string): boolean {
  const bufA = Buffer.from(a);
  const bufB = Buffer.from(b);
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

export function getClientIp(request: Request): string {
  return request.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || 'unknown';
}

export function createRateLimiter(maxEntries: number, ttlMs: number) {
  const cache = new LRUCache<string, number>({ max: maxEntries, ttl: ttlMs });
  return {
    checkAndIncrement(key: string, limit: number): boolean {
      const next = (cache.get(key) || 0) + 1;
      cache.set(key, next);
      return next > limit;
    },
    get(key: string): number {
      return cache.get(key) || 0;
    },
    increment(key: string): number {
      const next = (cache.get(key) || 0) + 1;
      cache.set(key, next);
      return next;
    },
    reset(key: string): void {
      cache.delete(key);
    },
  };
}

export function signAdminSession(secret: string): string {
  const exp = String(Date.now() + ADMIN_TTL_MS);
  const sig = createHmac('sha256', secret).update(exp).digest('hex');
  return `${exp}.${sig}`;
}

export function verifyAdminCookie(request: Request, secret: string): boolean {
  const cookieHeader = request.headers.get('cookie') || '';
  const match = cookieHeader.match(/(?:^|;\s*)rhythmx_admin=([^;]+)/);
  if (!match?.[1]) return false;
  const [expStr, sig] = decodeURIComponent(match[1]).split('.');
  const exp = Number(expStr);
  if (!expStr || !sig || !Number.isFinite(exp) || exp <= Date.now()) return false;
  const expected = createHmac('sha256', secret).update(expStr).digest('hex');
  return safeSecretEqual(sig, expected);
}

export function isValidAdminRequest(request: Request): boolean {
  const adminPassword = process.env.ADMIN_PASSWORD;
  if (!adminPassword) return false;

  const adminKey = request.headers.get('x-admin-key');
  if (adminKey && safeSecretEqual(adminKey, adminPassword)) {
    return true;
  }

  return verifyAdminCookie(request, adminPassword);
}

function resolveCorsOrigin(request: Request): string {
  const origin = request.headers.get('origin')?.replace(/\/+$/, '');
  if (!origin) return '*';
  if (BASE_ALLOWED_ORIGINS.has(origin) || /^https:\/\/[a-z0-9-]+\.vercel\.app$/i.test(origin)) {
    return origin;
  }
  return 'https://rhythm-x.vercel.app';
}

function getCorsHeaders(request: Request): Record<string, string> {
  const origin = resolveCorsOrigin(request);
  const headers: Record<string, string> = {
    'Access-Control-Allow-Origin': origin,
    'Access-Control-Allow-Methods': 'GET, POST, PUT, PATCH, DELETE, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type, Authorization, x-admin-key, x-party-key',
    Vary: 'Origin',
  };
  if (origin !== '*') {
    headers['Access-Control-Allow-Credentials'] = 'true';
  }
  return headers;
}

export function withCors<T extends NextResponse>(request: Request, response: T): T {
  const cors = getCorsHeaders(request);
  for (const [key, val] of Object.entries(cors)) {
    response.headers.set(key, val);
  }
  return response;
}

export function handleCorsPreflight(request: Request): NextResponse {
  return new NextResponse(null, {
    status: 204,
    headers: {
      ...getCorsHeaders(request),
      'Access-Control-Max-Age': '86400',
    },
  });
}
