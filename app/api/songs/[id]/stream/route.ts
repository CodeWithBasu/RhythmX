import { NextResponse } from 'next/server';
import clientPromise from '@/lib/mongodb';
import { ObjectId } from 'mongodb';
import { LRUCache } from 'lru-cache';
import { handleCorsPreflight, isValidObjectId, withCors } from '@/lib/api-utils';
import { isTrustedMediaRedirectUrl, runSingleFlight } from '@/lib/security';
import {
  applyRateLimit,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

const ALLOWED_AUDIO_DATA_MIME = /^audio\/(mpeg|mp3|mp4|aac|ogg|wav|x-wav|flac|opus|webm)$/i;

type ResolvedStreamTarget =
  | { kind: 'redirect'; location: string }
  | { kind: 'buffer'; buffer: Buffer; mimeType: string };

const audioCache = new LRUCache<string, { buffer: Buffer; mimeType: string }>({
  max: 30,
  maxSize: 100 * 1024 * 1024,
  sizeCalculation: (value) => value.buffer.byteLength,
  ttl: 1000 * 60 * 60 * 24,
});

const redirectCache = new LRUCache<string, string>({
  max: 100,
  ttl: 1000 * 60 * 60 * 24,
});

const inflightStreams = new Map<string, Promise<ResolvedStreamTarget | null>>();

function buildStreamResponse(buffer: Buffer, mimeType: string, rangeHeader: string | null) {
  const total = buffer.byteLength;
  const baseHeaders: Record<string, string> = {
    'Content-Type': mimeType,
    'Accept-Ranges': 'bytes',
    'Cache-Control': 'public, max-age=86400, immutable',
    'Access-Control-Allow-Origin': '*',
    'X-Content-Type-Options': 'nosniff',
  };

  if (rangeHeader && rangeHeader.startsWith('bytes=')) {
    const [rawStart, rawEnd] = rangeHeader.replace('bytes=', '').split('-');
    let start = rawStart ? parseInt(rawStart, 10) : 0;
    let end = rawEnd ? parseInt(rawEnd, 10) : total - 1;

    if (!rawStart && rawEnd) {
      const suffix = parseInt(rawEnd, 10);
      start = Math.max(0, total - suffix);
      end = total - 1;
    }

    if (Number.isNaN(start) || Number.isNaN(end) || start < 0 || start >= total || start > end) {
      return new NextResponse(null, {
        status: 416,
        headers: { ...baseHeaders, 'Content-Range': `bytes */${total}` },
      });
    }

    end = Math.min(end, total - 1);
    const slice = buffer.subarray(start, end + 1);
    return new NextResponse(new Uint8Array(slice), {
      status: 206,
      headers: {
        ...baseHeaders,
        'Content-Length': slice.byteLength.toString(),
        'Content-Range': `bytes ${start}-${end}/${total}`,
      },
    });
  }

  return new NextResponse(new Uint8Array(buffer), {
    status: 200,
    headers: {
      ...baseHeaders,
      'Content-Length': total.toString(),
    },
  });
}

export async function GET(
  request: Request,
  { params }: { params: Promise<{ id: string }> }
) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.SONG_STREAM);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const { id } = await params;

    if (!isValidObjectId(id)) {
      return withCors(request, new NextResponse('Invalid Song ID', { status: 400 }));
    }

    const rangeHeader = request.headers.get('range');
    const selfOrigin = new URL(request.url).origin;

    const cachedData = audioCache.get(id);
    if (cachedData) {
      return withCors(request, buildStreamResponse(cachedData.buffer, cachedData.mimeType, rangeHeader));
    }

    const cachedRedirect = redirectCache.get(id);
    if (cachedRedirect && isTrustedMediaRedirectUrl(cachedRedirect, selfOrigin)) {
      return withCors(request, NextResponse.redirect(new URL(cachedRedirect, request.url)));
    }

    const resolved = await runSingleFlight<ResolvedStreamTarget | null>(inflightStreams, id, async () => {
      const client = await clientPromise;
      const db = client.db('RhythmX');
      const song = await db
        .collection('songs')
        .findOne({ _id: new ObjectId(id) }, { projection: { url: 1 } });

      if (!song || !song.url) return null;

      const dataUrl = String(song.url);
      if (!dataUrl.startsWith('data:')) {
        if (!isTrustedMediaRedirectUrl(dataUrl, selfOrigin)) {
          return null;
        }
        redirectCache.set(id, dataUrl);
        return { kind: 'redirect', location: dataUrl };
      }

      const match = dataUrl.match(/^data:([^;]+);base64,(.*)$/);
      if (!match) return null;
      const mimeType = match[1].trim().toLowerCase();
      if (!ALLOWED_AUDIO_DATA_MIME.test(mimeType)) {
        return null;
      }

      const buffer = Buffer.from(match[2], 'base64');
      audioCache.set(id, { buffer, mimeType });
      return { kind: 'buffer', buffer, mimeType };
    });

    if (!resolved) {
      return withCors(request, new NextResponse('Song stream unavailable', { status: 404 }));
    }

    if (resolved.kind === 'redirect') {
      return withCors(request, NextResponse.redirect(new URL(resolved.location, request.url)));
    }

    return withCors(request, buildStreamResponse(resolved.buffer, resolved.mimeType, rangeHeader));
  } catch (error) {
    console.error('[API Stream] Error:', error);
    return withCors(request, new NextResponse('Internal Server Error', { status: 500 }));
  }
}
