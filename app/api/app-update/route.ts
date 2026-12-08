import { NextResponse } from 'next/server';
import { handleCorsPreflight, withCors } from '@/lib/api-utils';
import { LATEST_ANDROID_RELEASE } from '@/lib/app-release';

export const dynamic = 'force-dynamic';

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  return withCors(
    request,
    NextResponse.json(LATEST_ANDROID_RELEASE, {
      headers: {
        'Cache-Control': 'no-store, max-age=0',
      },
    })
  );
}
