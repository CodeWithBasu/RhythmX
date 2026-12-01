import { NextResponse } from 'next/server';
import { S3Client, PutObjectCommand } from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';
import { verifyFirebaseToken } from '@/lib/firebase-verify';

const ALLOWED_MIME_PREFIXES = ['audio/', 'image/'];

function getS3Client(): S3Client | null {
  const accountId = process.env.R2_ACCOUNT_ID;
  const accessKeyId = process.env.R2_ACCESS_KEY_ID;
  const secretAccessKey = process.env.R2_SECRET_ACCESS_KEY;
  if (!accountId || !accessKeyId || !secretAccessKey) {
    return null;
  }

  return new S3Client({
    region: 'auto',
    endpoint: `https://${accountId}.r2.cloudflarestorage.com`,
    credentials: {
      accessKeyId,
      secretAccessKey,
    },
  });
}

export async function POST(request: Request) {
  try {
    // 1. Verify authenticated user via Firebase Bearer token
    const authHeader = request.headers.get('Authorization');
    if (
      !authHeader ||
      !authHeader.startsWith('Bearer ') ||
      authHeader === 'Bearer undefined' ||
      authHeader === 'Bearer null'
    ) {
      return NextResponse.json({ error: 'Unauthorized. Please sign in.' }, { status: 401 });
    }

    const token = authHeader.slice('Bearer '.length).trim();
    try {
      await verifyFirebaseToken(token);
    } catch {
      return NextResponse.json({ error: 'Invalid or expired authentication token.' }, { status: 401 });
    }

    // 2. Validate request body and file MIME type
    const body = await request.json();
    const filename = typeof body?.filename === 'string' ? body.filename.trim() : '';
    const contentType = typeof body?.contentType === 'string' ? body.contentType.trim().toLowerCase() : '';

    if (!filename || !contentType) {
      return NextResponse.json({ error: 'Filename and contentType are required.' }, { status: 400 });
    }

    if (!ALLOWED_MIME_PREFIXES.some((prefix) => contentType.startsWith(prefix))) {
      return NextResponse.json(
        { error: 'Unsupported media type. Only audio and image uploads are permitted.' },
        { status: 400 }
      );
    }

    // 3. Ensure storage credentials are configured
    const s3Client = getS3Client();
    const bucketName = process.env.R2_BUCKET_NAME;
    const publicBaseUrl = process.env.NEXT_PUBLIC_R2_PUBLIC_URL;
    if (!s3Client || !bucketName || !publicBaseUrl) {
      return NextResponse.json({ error: 'Upload storage is not configured on the server.' }, { status: 503 });
    }

    // Generate a safe unique filename to prevent collisions/traversal
    const safeBasename = filename.replace(/[^a-zA-Z0-9.-]/g, '_').slice(0, 120);
    const uniqueFilename = `${Date.now()}-${safeBasename}`;

    const command = new PutObjectCommand({
      Bucket: bucketName,
      Key: uniqueFilename,
      ContentType: contentType,
    });

    const presignedUrl = await getSignedUrl(s3Client, command, { expiresIn: 900 });
    const publicUrl = `${publicBaseUrl.replace(/\/$/, '')}/${uniqueFilename}`;

    return NextResponse.json({
      presignedUrl,
      publicUrl,
    });
  } catch (error) {
    console.error('Presigned URL Error:', error);
    return NextResponse.json({ error: 'Failed to generate upload URL.' }, { status: 500 });
  }
}
