import { NextResponse } from 'next/server';
import { createHash, createHmac, randomBytes, timingSafeEqual } from 'crypto';
import { ObjectId } from 'mongodb';
import { LRUCache } from 'lru-cache';

export const ADMIN_COOKIE = 'rhythmx_admin';
export const ADMIN_TTL_MS = 8 * 60 * 60 * 1000;
export const ALLOWED_MEDIA_URL_PATTERN = /^(\/(?!\/)|https:\/\/)/i;

const revokedAdminTokens = new LRUCache<string, true>({
  max: 2000,
  ttl: ADMIN_TTL_MS,
});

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
  'capacitor://localhost',
  'ionic://localhost',
  'https://rhythm-x.vercel.app',
]);

if (process.env.NODE_ENV !== 'production') {
  BASE_ALLOWED_ORIGINS.add('http://localhost');
  BASE_ALLOWED_ORIGINS.add('http://localhost:3000');
  BASE_ALLOWED_ORIGINS.add('http://localhost:3001');
}

if (process.env.NEXT_PUBLIC_BASE_URL) {
  BASE_ALLOWED_ORIGINS.add(process.env.NEXT_PUBLIC_BASE_URL.replace(/\/+$/, ''));
}

if (process.env.ALLOWED_CORS_ORIGINS) {
  for (const item of process.env.ALLOWED_CORS_ORIGINS.split(',')) {
    const clean = item.trim().replace(/\/+$/, '');
    if (clean) BASE_ALLOWED_ORIGINS.add(clean);
  }
}

/**
 * Constant-time equality comparison using SHA-256 digests so secret lengths
 * cannot be inferred from response timing.
 */
export function safeSecretEqual(a: string, b: string): boolean {
  const hashA = createHash('sha256').update(a, 'utf8').digest();
  const hashB = createHash('sha256').update(b, 'utf8').digest();
  return timingSafeEqual(hashA, hashB);
}

export function getClientIp(request: Request): string {
  const vercelIp = request.headers.get('x-vercel-forwarded-for')?.split(',')[0]?.trim();
  if (vercelIp) return vercelIp;

  const realIp = request.headers.get('x-real-ip')?.trim();
  if (realIp) return realIp;

  const cfIp = request.headers.get('cf-connecting-ip')?.trim();
  if (cfIp) return cfIp;

  const forwarded = request.headers.get('x-forwarded-for');
  if (forwarded) {
    const parts = forwarded.split(',').map((s) => s.trim()).filter(Boolean);
    if (parts.length > 0) return parts[0];
  }

  const ua = (request.headers.get('user-agent') || '').slice(0, 64);
  if (!ua) return 'anon:direct';
  const fingerprint = createHash('sha256').update(ua).digest('hex').slice(0, 12);
  return `anon:${fingerprint}`;
}

export function createRateLimiter(maxEntries: number, ttlMs: number) {
  const cache = new LRUCache<string, number>({ max: maxEntries, ttl: ttlMs });
  return {
    checkAndIncrement(key: string, limit: number): boolean {
      const next = (cache.get(key) || 0) + 1;
      cache.set(key, next, { noUpdateTTL: true });
      return next > limit;
    },
    get(key: string): number {
      return cache.get(key) || 0;
    },
    increment(key: string): number {
      const next = (cache.get(key) || 0) + 1;
      cache.set(key, next, { noUpdateTTL: true });
      return next;
    },
    reset(key: string): void {
      cache.delete(key);
    },
  };
}

function getAdminSigningKey(): string | null {
  const sessionSecret = process.env.ADMIN_SESSION_SECRET?.trim();
  if (sessionSecret) return sessionSecret;
  const adminPassword = process.env.ADMIN_PASSWORD?.trim();
  if (!adminPassword) return null;
  return createHmac('sha256', adminPassword).update('rhythmx-admin-session-v2').digest('hex');
}

export function signAdminSession(_secret?: string): string {
  const signingKey = getAdminSigningKey() || _secret || '';
  const exp = String(Date.now() + ADMIN_TTL_MS);
  const jti = randomBytes(12).toString('hex');
  const payload = `${exp}.${jti}`;
  const sig = createHmac('sha256', signingKey).update(payload).digest('hex');
  return `${payload}.${sig}`;
}

function extractAdminCookieRaw(request: Request): string | null {
  const cookieHeader = request.headers.get('cookie') || '';
  const match = cookieHeader.match(/(?:^|;\s*)rhythmx_admin=([^;]+)/);
  if (!match?.[1]) return null;
  try {
    return decodeURIComponent(match[1]);
  } catch {
    return null;
  }
}

export function revokeAdminSessionCookie(request: Request): void {
  const decoded = extractAdminCookieRaw(request);
  if (!decoded) return;
  const parts = decoded.split('.');
  if (parts.length === 3 && parts[1]) {
    revokedAdminTokens.set(parts[1], true);
  }
}

export function verifyAdminCookie(request: Request, fallbackSecret?: string): boolean {
  const decoded = extractAdminCookieRaw(request);
  if (!decoded) return false;
  const parts = decoded.split('.');

  // Support hardened v2 (exp.jti.sig) strictly when signing key is set
  const signingKey = getAdminSigningKey() || fallbackSecret;
  if (!signingKey) return false;

  if (parts.length === 3) {
    const [expStr, jti, sig] = parts;
    const exp = Number(expStr);
    if (!expStr || !jti || !sig || !Number.isFinite(exp) || exp <= Date.now()) return false;
    if (revokedAdminTokens.has(jti)) return false;
    const expected = createHmac('sha256', signingKey).update(`${expStr}.${jti}`).digest('hex');
    return safeSecretEqual(sig, expected);
  }

  return false;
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
  if (BASE_ALLOWED_ORIGINS.has(origin)) {
    return origin;
  }
  return 'https://rhythm-x.vercel.app';
}

function getCorsHeaders(request: Request): Record<string, string> {
  const origin = resolveCorsOrigin(request);
  const headers: Record<string, string> = {
    'Access-Control-Allow-Origin': origin,
    'Access-Control-Allow-Methods': 'GET, POST, PUT, PATCH, DELETE, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type, Authorization, x-admin-key, x-party-key, x-party-join, x-guest-token',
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
