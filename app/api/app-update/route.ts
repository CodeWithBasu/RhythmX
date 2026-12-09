import { NextResponse } from 'next/server';
import { handleCorsPreflight, withCors } from '@/lib/api-utils';
import { LATEST_ANDROID_RELEASE } from '@/lib/app-release';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const dynamic = 'force-dynamic';

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.APP_UPDATE);
  if (!rl.allowed) {
    return rateLimitExceededResponse(request, rl);
  }
  const res = withCors(
    request,
    NextResponse.json(LATEST_ANDROID_RELEASE, {
      headers: {
        'Cache-Control': 'no-store, max-age=0',
      },
    })
  );
  return attachRateLimitHeaders(res, rl);
}
