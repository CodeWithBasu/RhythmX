import { NextResponse } from 'next/server';
import { createHmac, timingSafeEqual } from 'crypto';
import { LRUCache } from 'lru-cache';

const ADMIN_COOKIE = 'rhythmx_admin';
const ADMIN_TTL_MS = 8 * 60 * 60 * 1000;
const authAttempts = new LRUCache<string, number>({ max: 500, ttl: 15 * 60 * 1000 });

function safeEqual(a: string, b: string): boolean {
  const bufA = Buffer.from(a);
  const bufB = Buffer.from(b);
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

function signAdminSession(secret: string): string {
  const exp = String(Date.now() + ADMIN_TTL_MS);
  const sig = createHmac('sha256', secret).update(exp).digest('hex');
  return `${exp}.${sig}`;
}

function verifyAdminCookie(request: Request, secret: string): boolean {
  const cookieHeader = request.headers.get('cookie') || '';
  const match = cookieHeader.match(/(?:^|;\s*)rhythmx_admin=([^;]+)/);
  if (!match?.[1]) return false;
  const [expStr, sig] = decodeURIComponent(match[1]).split('.');
  const exp = Number(expStr);
  if (!expStr || !sig || !Number.isFinite(exp) || exp <= Date.now()) return false;
  const expected = createHmac('sha256', secret).update(expStr).digest('hex');
  return safeEqual(sig, expected);
}

export async function GET(request: Request) {
  const adminPassword = process.env.ADMIN_PASSWORD;
  if (!adminPassword) {
    return NextResponse.json({ authenticated: false }, { status: 200 });
  }
  return NextResponse.json({ authenticated: verifyAdminCookie(request, adminPassword) });
}

export async function POST(request: Request) {
  try {
    const ip = request.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || 'unknown';
    const failures = authAttempts.get(ip) || 0;
    if (failures >= 10) {
      return NextResponse.json(
        { error: 'Too many login attempts. Please try again later.' },
        { status: 429 }
      );
    }

    const body = await request.json();
    const password = typeof body?.password === 'string' ? body.password : '';
    if (!password) {
      return NextResponse.json({ error: 'Password is required' }, { status: 400 });
    }

    const adminPassword = process.env.ADMIN_PASSWORD;
    if (!adminPassword) {
      console.error('[API] Admin Auth Error: ADMIN_PASSWORD is not set in .env');
      return NextResponse.json(
        { error: 'Server misconfiguration. Admin password not set in environment.' },
        { status: 500 }
      );
    }

    if (!safeEqual(password, adminPassword)) {
      authAttempts.set(ip, failures + 1);
      return NextResponse.json({ error: 'Invalid password' }, { status: 401 });
    }

    authAttempts.delete(ip);
    const response = NextResponse.json({ success: true });
    response.cookies.set(ADMIN_COOKIE, signAdminSession(adminPassword), {
      httpOnly: true,
      sameSite: 'lax',
      path: '/',
      secure: process.env.NODE_ENV === 'production',
      maxAge: ADMIN_TTL_MS / 1000,
    });
    return response;
  } catch (error) {
    console.error('[API] Admin Auth Error:', error);
    return NextResponse.json({ error: 'Authentication failed' }, { status: 500 });
  }
}

export async function DELETE() {
  const response = NextResponse.json({ success: true });
  response.cookies.set(ADMIN_COOKIE, '', { httpOnly: true, path: '/', maxAge: 0 });
  return response;
}
