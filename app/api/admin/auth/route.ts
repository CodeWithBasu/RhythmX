import { NextResponse } from 'next/server';
import {
  ADMIN_COOKIE,
  ADMIN_TTL_MS,
  createRateLimiter,
  getClientIp,
  handleCorsPreflight,
  safeSecretEqual,
  signAdminSession,
  verifyAdminCookie,
  withCors,
} from '@/lib/api-utils';

const authAttempts = createRateLimiter(500, 15 * 60 * 1000);

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  const adminPassword = process.env.ADMIN_PASSWORD;
  if (!adminPassword) {
    return withCors(request, NextResponse.json({ authenticated: false }, { status: 200 }));
  }
  return withCors(
    request,
    NextResponse.json({ authenticated: verifyAdminCookie(request, adminPassword) })
  );
}

export async function POST(request: Request) {
  try {
    const ip = getClientIp(request);
    if (authAttempts.get(ip) >= 10) {
      return withCors(
        request,
        NextResponse.json(
          { error: 'Too many login attempts. Please try again later.' },
          { status: 429 }
        )
      );
    }

    const body = await request.json();
    const password = typeof body?.password === 'string' ? body.password : '';
    if (!password) {
      return withCors(request, NextResponse.json({ error: 'Password is required' }, { status: 400 }));
    }

    const adminPassword = process.env.ADMIN_PASSWORD;
    if (!adminPassword) {
      console.error('[API] Admin Auth Error: ADMIN_PASSWORD is not set in .env');
      return withCors(
        request,
        NextResponse.json(
          { error: 'Server misconfiguration. Admin password not set in environment.' },
          { status: 500 }
        )
      );
    }

    if (!safeSecretEqual(password, adminPassword)) {
      authAttempts.increment(ip);
      return withCors(request, NextResponse.json({ error: 'Invalid password' }, { status: 401 }));
    }

    authAttempts.reset(ip);
    const response = withCors(request, NextResponse.json({ success: true }));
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
    return withCors(request, NextResponse.json({ error: 'Authentication failed' }, { status: 500 }));
  }
}

export async function DELETE(request: Request) {
  const response = withCors(request, NextResponse.json({ success: true }));
  response.cookies.set(ADMIN_COOKIE, '', { httpOnly: true, path: '/', maxAge: 0 });
  return response;
}
