import { createHash, createHmac, randomUUID } from 'crypto';

export interface R2Config {
  accountId: string;
  accessKeyId: string;
  secretAccessKey: string;
  bucket: string;
  publicBaseUrl: string;
}

export function getR2Config(): R2Config | null {
  const accountId = (process.env.R2_ACCOUNT_ID || '').trim();
  const accessKeyId = (process.env.R2_ACCESS_KEY_ID || '').trim();
  const secretAccessKey = (process.env.R2_SECRET_ACCESS_KEY || '').trim();
  const bucket = (process.env.R2_BUCKET || '').trim();
  const publicBaseUrl = (process.env.R2_PUBLIC_URL || '').trim().replace(/\/+$/, '');

  if (!accountId || !accessKeyId || !secretAccessKey || !bucket || !publicBaseUrl) {
    return null;
  }
  if (!/^https?:\/\//i.test(publicBaseUrl)) {
    return null;
  }

  return { accountId, accessKeyId, secretAccessKey, bucket, publicBaseUrl };
}

function encodeRfc3986(value: string): string {
  return encodeURIComponent(value).replace(
    /[!'()*]/g,
    (ch) => `%${ch.charCodeAt(0).toString(16).toUpperCase()}`
  );
}

function encodeObjectKeySegments(objectKey: string): string {
  return objectKey
    .split('/')
    .filter(Boolean)
    .map((seg) => encodeRfc3986(seg))
    .join('/');
}

function hmacSha256(key: Buffer | string, data: string): Buffer {
  return createHmac('sha256', key).update(data, 'utf8').digest();
}

function sha256Hex(data: string): string {
  return createHash('sha256').update(data, 'utf8').digest('hex');
}

export function sanitizeUploadObjectKey(
  rawFileName: string,
  kind: 'audio' | 'image',
  ownerPrefix = 'tracks'
): string {
  const safePrefix = ownerPrefix.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 24) || 'tracks';
  const leafName = rawFileName.split(/[\\/]/).pop() || rawFileName;
  const dotIdx = leafName.lastIndexOf('.');
  const rawBase = (dotIdx > 0 ? leafName.slice(0, dotIdx) : leafName) || 'media';
  const rawExt = dotIdx > 0 ? leafName.slice(dotIdx + 1).toLowerCase() : '';

  const safeBase =
    rawBase
      .normalize('NFKD')
      .replace(/\.\.+/g, '.')
      .replace(/[^a-zA-Z0-9._-]+/g, '-')
      .replace(/^[.-]+|[.-]+$/g, '')
      .slice(0, 60) || 'track';

  const allowedExt =
    kind === 'image'
      ? ['jpg', 'jpeg', 'png', 'webp'].includes(rawExt)
        ? rawExt
        : 'jpg'
      : ['mp3', 'm4a', 'aac', 'flac', 'wav', 'ogg', 'opus', 'webm'].includes(rawExt)
      ? rawExt
      : 'mp3';

  const now = new Date();
  const ym = `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`;
  const folder = kind === 'image' ? 'covers' : 'audio';
  const shortId = randomUUID().slice(0, 8);

  return `${folder}/${ym}/${safePrefix}-${shortId}-${safeBase}.${allowedExt}`;
}

/**
 * Generates an S3 AWS4-HMAC-SHA256 Presigned PUT URL for Cloudflare R2
 * with zero external SDK dependencies.
 */
export function createR2PresignedPutUrl(params: {
  config: R2Config;
  objectKey: string;
  expiresInSeconds?: number;
}): { uploadUrl: string; publicUrl: string; expiresInSeconds: number } {
  const { config, objectKey } = params;
  const expiresInSeconds = Math.max(60, Math.min(3600, params.expiresInSeconds ?? 900));

  const now = new Date();
  const dateStamp = now.toISOString().slice(0, 10).replace(/-/g, '');
  const timePart = now.toISOString().slice(11, 19).replace(/:/g, '');
  const amzDate = `${dateStamp}T${timePart}Z`;

  const region = 'auto';
  const service = 's3';
  const host = `${config.accountId}.r2.cloudflarestorage.com`;
  const encodedBucket = encodeRfc3986(config.bucket);
  const encodedKey = encodeObjectKeySegments(objectKey);
  const canonicalUri = `/${encodedBucket}/${encodedKey}`;
  const credentialScope = `${dateStamp}/${region}/${service}/aws4_request`;

  const queryPairs: Array<[string, string]> = [
    ['X-Amz-Algorithm', 'AWS4-HMAC-SHA256'],
    ['X-Amz-Credential', `${config.accessKeyId}/${credentialScope}`],
    ['X-Amz-Date', amzDate],
    ['X-Amz-Expires', String(expiresInSeconds)],
    ['X-Amz-SignedHeaders', 'host'],
  ];
  queryPairs.sort((a, b) => (a[0] < b[0] ? -1 : a[0] > b[0] ? 1 : 0));

  const canonicalQuery = queryPairs
    .map(([k, v]) => `${encodeRfc3986(k)}=${encodeRfc3986(v)}`)
    .join('&');

  const canonicalHeaders = `host:${host}\n`;
  const signedHeaders = 'host';
  const canonicalRequest = [
    'PUT',
    canonicalUri,
    canonicalQuery,
    canonicalHeaders,
    signedHeaders,
    'UNSIGNED-PAYLOAD',
  ].join('\n');

  const stringToSign = [
    'AWS4-HMAC-SHA256',
    amzDate,
    credentialScope,
    sha256Hex(canonicalRequest),
  ].join('\n');

  const kDate = hmacSha256(`AWS4${config.secretAccessKey}`, dateStamp);
  const kRegion = hmacSha256(kDate, region);
  const kService = hmacSha256(kRegion, service);
  const kSigning = hmacSha256(kService, 'aws4_request');
  const signature = hmacSha256(kSigning, stringToSign).toString('hex');

  const uploadUrl = `https://${host}${canonicalUri}?${canonicalQuery}&X-Amz-Signature=${signature}`;
  const publicUrl = `${config.publicBaseUrl}/${encodedKey}`;

  return { uploadUrl, publicUrl, expiresInSeconds };
}
