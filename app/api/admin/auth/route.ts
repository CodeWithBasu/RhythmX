import { NextResponse } from 'next/server';
import {
  ADMIN_COOKIE,
  ADMIN_TTL_MS,
  handleCorsPreflight,
  revokeAdminSessionCookie,
  safeSecretEqual,
  signAdminSession,
  verifyAdminCookie,
  withCors,
} from '@/lib/api-utils';
import { readJsonBody } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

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
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.AUTH_STRICT);
    if (!rl.allowed) {
      return rateLimitExceededResponse(
        request,
        rl,
        'Too many login attempts. Please try again later.'
      );
    }

    const parsed = await readJsonBody(request, 8 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }

    const password = typeof parsed.data.password === 'string' ? parsed.data.password : '';
    if (!password) {
      return withCors(request, NextResponse.json({ error: 'Password is required' }, { status: 400 }));
    }

    const adminPassword = process.env.ADMIN_PASSWORD;
    if (!adminPassword) {
      console.error('[API] Admin Auth Error: ADMIN_PASSWORD is missing in environment');
      return withCors(
        request,
        NextResponse.json({ error: 'Authentication service unavailable.' }, { status: 503 })
      );
    }

    if (!safeSecretEqual(password, adminPassword)) {
      const failRes = withCors(
        request,
        NextResponse.json({ error: 'Invalid credentials' }, { status: 401 })
      );
      return attachRateLimitHeaders(failRes, rl);
    }

    const response = withCors(request, NextResponse.json({ success: true }));
    response.cookies.set(ADMIN_COOKIE, signAdminSession(adminPassword), {
      httpOnly: true,
      sameSite: 'lax',
      path: '/',
      secure: process.env.NODE_ENV === 'production',
      maxAge: ADMIN_TTL_MS / 1000,
    });
    return attachRateLimitHeaders(response, rl);
  } catch (error) {
    console.error('[API] Admin Auth Error:', error);
    return withCors(request, NextResponse.json({ error: 'Authentication failed' }, { status: 500 }));
  }
}

export async function DELETE(request: Request) {
  revokeAdminSessionCookie(request);
  const response = withCors(request, NextResponse.json({ success: true }));
  response.cookies.set(ADMIN_COOKIE, '', {
    httpOnly: true,
    sameSite: 'lax',
    secure: process.env.NODE_ENV === 'production',
    path: '/',
    maxAge: 0,
  });
  return response;
}
