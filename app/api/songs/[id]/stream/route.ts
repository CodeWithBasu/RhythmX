import { NextResponse } from 'next/server';
import clientPromise from '@/lib/mongodb';
import { ObjectId } from 'mongodb';
import { LRUCache } from 'lru-cache';
import { handleCorsPreflight, isValidObjectId, withCors } from '@/lib/api-utils';

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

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

function buildStreamResponse(buffer: Buffer, mimeType: string, rangeHeader: string | null) {
  const total = buffer.byteLength;
  const baseHeaders: Record<string, string> = {
    'Content-Type': mimeType,
    'Accept-Ranges': 'bytes',
    'Cache-Control': 'public, max-age=86400, immutable',
    'Access-Control-Allow-Origin': '*',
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
    const { id } = await params;

    if (!isValidObjectId(id)) {
      return withCors(request, new NextResponse('Invalid Song ID', { status: 400 }));
    }

    const rangeHeader = request.headers.get('range');

    const cachedData = audioCache.get(id);
    if (cachedData) {
      return withCors(request, buildStreamResponse(cachedData.buffer, cachedData.mimeType, rangeHeader));
    }

    const cachedRedirect = redirectCache.get(id);
    if (cachedRedirect) {
      return withCors(request, NextResponse.redirect(new URL(cachedRedirect, request.url)));
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const song = await db
      .collection('songs')
      .findOne({ _id: new ObjectId(id) }, { projection: { url: 1 } });

    if (!song || !song.url) {
      return withCors(request, new NextResponse('Song not found', { status: 404 }));
    }

    const dataUrl = song.url as string;

    if (!dataUrl.startsWith('data:')) {
      redirectCache.set(id, dataUrl);
      return withCors(request, NextResponse.redirect(new URL(dataUrl, request.url)));
    }

    const match = dataUrl.match(/^data:(.*?);base64,(.*)$/);
    if (!match) {
      return withCors(request, new NextResponse('Invalid audio format in database', { status: 500 }));
    }

    const mimeType = match[1];
    const buffer = Buffer.from(match[2], 'base64');
    audioCache.set(id, { buffer, mimeType });

    return withCors(request, buildStreamResponse(buffer, mimeType, rangeHeader));
  } catch (error) {
    console.error('[API Stream] Error:', error);
    return withCors(request, new NextResponse('Internal Server Error', { status: 500 }));
  }
}
