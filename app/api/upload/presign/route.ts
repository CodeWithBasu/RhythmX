import { NextResponse } from 'next/server';
import { verifyFirebaseToken } from '@/lib/firebase-verify';
import {
  extractBearerToken,
  handleCorsPreflight,
  isValidAdminRequest,
  withCors,
} from '@/lib/api-utils';
import { readJsonBody } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';
import {
  createR2PresignedPutUrl,
  getR2Config,
  sanitizeUploadObjectKey,
} from '@/lib/r2-storage';

export const dynamic = 'force-dynamic';

const ALLOWED_IMAGE_MIME = new Set(['image/jpeg', 'image/jpg', 'image/png', 'image/webp']);
const ALLOWED_AUDIO_MIME = new Set([
  'audio/mpeg',
  'audio/mp3',
  'audio/mp4',
  'audio/m4a',
  'audio/x-m4a',
  'audio/aac',
  'audio/ogg',
  'audio/wav',
  'audio/x-wav',
  'audio/flac',
  'audio/opus',
  'audio/webm',
]);

const MAX_AUDIO_BYTES = 25 * 1024 * 1024; // 25 MB
const MAX_IMAGE_BYTES = 3 * 1024 * 1024; // 3 MB

async function authenticatePresignCaller(request: Request): Promise<{ ok: boolean; ownerPrefix: string; actorKey?: string }> {
  if (isValidAdminRequest(request)) {
    return { ok: true, ownerPrefix: 'admin', actorKey: 'admin' };
  }
  const token = extractBearerToken(request);
  if (!token) return { ok: false, ownerPrefix: '' };
  try {
    const decoded = await verifyFirebaseToken(token);
    return {
      ok: true,
      ownerPrefix: decoded.uid.slice(0, 12),
      actorKey: `uid:${decoded.uid}`,
    };
  } catch {
    return { ok: false, ownerPrefix: '' };
  }
}

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  const auth = await authenticatePresignCaller(request);
  if (!auth.ok) {
    return withCors(request, NextResponse.json({ error: 'Unauthorized.' }, { status: 401 }));
  }
  const r2 = getR2Config();
  return withCors(
    request,
    NextResponse.json(
      { provider: r2 ? 'r2' : 'cloudinary' },
      { headers: { 'Cache-Control': 'no-store' } }
    )
  );
}

export async function POST(request: Request) {
  try {
    const auth = await authenticatePresignCaller(request);
    if (!auth.ok) {
      return withCors(
        request,
        NextResponse.json({ error: 'Unauthorized. Please log in.' }, { status: 401 })
      );
    }

    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.PRESIGN, auth.actorKey);
    if (!rl.allowed) {
      return rateLimitExceededResponse(
        request,
        rl,
        'Upload rate limit reached. Please wait a few minutes.'
      );
    }

    const parsed = await readJsonBody(request, 16 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }
    const body = parsed.data;

    const rawFileName =
      typeof body?.fileName === 'string' && body.fileName.trim()
        ? body.fileName.trim().slice(0, 120)
        : 'track.mp3';
    const rawKind = body?.resourceType === 'image' ? 'image' : 'audio';
    const rawMime = typeof body?.contentType === 'string' ? body.contentType.trim().toLowerCase() : '';

    const normalizedMime = rawMime === 'image/jpg' ? 'image/jpeg' : rawMime;
    const isMimeAllowed =
      rawKind === 'image'
        ? ALLOWED_IMAGE_MIME.has(normalizedMime)
        : ALLOWED_AUDIO_MIME.has(normalizedMime);

    if (!isMimeAllowed) {
      return withCors(
        request,
        NextResponse.json(
          {
            error:
              rawKind === 'image'
                ? 'Unsupported cover image type. Only JPG, PNG, and WebP are permitted.'
                : 'Unsupported audio MIME type.',
          },
          { status: 400 }
        )
      );
    }

    const maxAllowedBytes = rawKind === 'image' ? MAX_IMAGE_BYTES : MAX_AUDIO_BYTES;
    let validatedFileSize: number | undefined;
    if (body?.fileSize !== undefined && body?.fileSize !== null) {
      const sizeNum = Number(body.fileSize);
      if (!Number.isFinite(sizeNum) || sizeNum <= 0) {
        return withCors(
          request,
          NextResponse.json({ error: 'Invalid upload fileSize.' }, { status: 400 })
        );
      }
      if (sizeNum > maxAllowedBytes) {
        return withCors(
          request,
          NextResponse.json(
            { error: `File exceeds maximum allowed limit of ${Math.round(maxAllowedBytes / (1024 * 1024))} MB.` },
            { status: 413 }
          )
        );
      }
      validatedFileSize = Math.round(sizeNum);
    }

    const r2 = getR2Config();
    if (!r2) {
      const cloudRes = withCors(
        request,
        NextResponse.json({
          provider: 'cloudinary',
          cloudName: process.env.NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME || '',
          uploadPreset: process.env.NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET || '',
          maxBytes: maxAllowedBytes,
        })
      );
      return attachRateLimitHeaders(cloudRes, rl);
    }

    const objectKey = sanitizeUploadObjectKey(rawFileName, rawKind, auth.ownerPrefix);
    const { uploadUrl, publicUrl, expiresInSeconds, signedHeaders } = createR2PresignedPutUrl({
      config: r2,
      objectKey,
      contentType: normalizedMime,
      contentLength: validatedFileSize,
    });

    const res = withCors(
      request,
      NextResponse.json({
        provider: 'r2',
        method: 'PUT',
        uploadUrl,
        publicUrl,
        objectKey,
        contentType: normalizedMime,
        maxBytes: maxAllowedBytes,
        signedHeaders,
        expiresInSeconds,
      })
    );
    return attachRateLimitHeaders(res, rl);
  } catch (error) {
    console.error('[API] POST /api/upload/presign Error:', error);
    return withCors(
      request,
      NextResponse.json({ error: 'Failed to prepare upload target.' }, { status: 500 })
    );
  }
}
