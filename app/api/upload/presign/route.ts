import { NextResponse } from 'next/server';
import { verifyFirebaseToken } from '@/lib/firebase-verify';
import {
  extractBearerToken,
  handleCorsPreflight,
  isValidAdminRequest,
  withCors,
} from '@/lib/api-utils';
import {
  createR2PresignedPutUrl,
  getR2Config,
  sanitizeUploadObjectKey,
} from '@/lib/r2-storage';

export const dynamic = 'force-dynamic';

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  const r2 = getR2Config();
  return withCors(
    request,
    NextResponse.json({
      provider: r2 ? 'r2' : 'cloudinary',
    })
  );
}

export async function POST(request: Request) {
  try {
    const isAdmin = isValidAdminRequest(request);
    let ownerPrefix = 'admin';

    if (!isAdmin) {
      const token = extractBearerToken(request);
      if (!token) {
        return withCors(
          request,
          NextResponse.json({ error: 'Unauthorized. Please log in.' }, { status: 401 })
        );
      }
      try {
        const decoded = await verifyFirebaseToken(token);
        ownerPrefix = decoded.uid.slice(0, 12);
      } catch {
        return withCors(
          request,
          NextResponse.json({ error: 'Authentication failed or expired.' }, { status: 401 })
        );
      }
    }

    const body = await request.json().catch(() => ({}));
    const rawFileName =
      typeof body?.fileName === 'string' && body.fileName.trim()
        ? body.fileName.trim()
        : 'track.mp3';
    const rawKind = body?.resourceType === 'image' ? 'image' : 'audio';
    const defaultMime = rawKind === 'image' ? 'image/jpeg' : 'audio/mpeg';
    const contentType =
      typeof body?.contentType === 'string' &&
      /^(?:audio\/|image\/|video\/|application\/octet-stream$)/i.test(body.contentType.trim())
        ? body.contentType.trim()
        : defaultMime;

    const r2 = getR2Config();
    if (!r2) {
      return withCors(
        request,
        NextResponse.json({
          provider: 'cloudinary',
          cloudName: process.env.NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME || 'dlmpk5juu',
          uploadPreset: process.env.NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET || 'rhythmx_unsigned',
        })
      );
    }

    const objectKey = sanitizeUploadObjectKey(rawFileName, rawKind, ownerPrefix);
    const { uploadUrl, publicUrl, expiresInSeconds } = createR2PresignedPutUrl({
      config: r2,
      objectKey,
    });

    return withCors(
      request,
      NextResponse.json({
        provider: 'r2',
        method: 'PUT',
        uploadUrl,
        publicUrl,
        objectKey,
        contentType,
        expiresInSeconds,
      })
    );
  } catch (error) {
    console.error('[API] POST /api/upload/presign Error:', error);
    return withCors(
      request,
      NextResponse.json({ error: 'Failed to prepare upload target.' }, { status: 500 })
    );
  }
}
