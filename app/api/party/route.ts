import { NextResponse } from 'next/server';
import { ObjectId } from 'mongodb';
import { randomBytes } from 'crypto';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { pusherServer } from '@/lib/pusher-server';
import {
  ALLOWED_MEDIA_URL_PATTERN,
  handleCorsPreflight,
  isValidObjectId,
  safeSecretEqual,
  withCors,
} from '@/lib/api-utils';
import { readJsonBody, signPartyJoinToken } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const dynamic = 'force-dynamic';

function sanitizePartySong(raw: any) {
  if (!raw || typeof raw !== 'object') return null;
  const rawUrl = typeof raw.url === 'string' ? raw.url.trim().slice(0, 2048) : '';
  if (!rawUrl || !ALLOWED_MEDIA_URL_PATTERN.test(rawUrl)) return null;
  const rawImageUrl = typeof raw.imageUrl === 'string' ? raw.imageUrl.trim().slice(0, 2048) : '';
  return {
    id: String(raw.id || raw._id || '').slice(0, 64),
    title: typeof raw.title === 'string' ? raw.title.trim().slice(0, 160) : 'Untitled Track',
    artist: typeof raw.artist === 'string' ? raw.artist.trim().slice(0, 120) : 'Unknown Artist',
    language: typeof raw.language === 'string' ? raw.language.trim().slice(0, 40) : '',
    mood: typeof raw.mood === 'string' ? raw.mood.trim().slice(0, 40) : null,
    url: rawUrl,
    imageUrl: rawImageUrl && ALLOWED_MEDIA_URL_PATTERN.test(rawImageUrl) ? rawImageUrl : null,
    duration: Math.max(0, Math.min(86400, Number(raw.duration) || 0)),
  };
}

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.PARTY_READ);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const { searchParams } = new URL(request.url);
    if (searchParams.get('ping') === '1') {
      return attachRateLimitHeaders(
        withCors(
          request,
          NextResponse.json(
            { serverTime: Date.now() },
            { headers: { 'Cache-Control': 'no-store' } }
          )
        ),
        rl
      );
    }

    const id = searchParams.get('id');
    if (!isValidObjectId(id)) {
      return withCors(request, NextResponse.json({ error: 'Invalid party ID' }, { status: 400 }));
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const party = await db
      .collection('parties')
      .findOne({ _id: new ObjectId(id) }, { projection: { hostKey: 0 } });

    if (!party) {
      return withCors(request, NextResponse.json({ error: 'Party not found' }, { status: 404 }));
    }

    const { joinSecret, ...publicParty } = party as Record<string, any>;
    const joinToken =
      typeof joinSecret === 'string' && joinSecret
        ? signPartyJoinToken(party._id.toString(), joinSecret)
        : undefined;

    const updatedAtMs =
      party.updatedAt instanceof Date
        ? party.updatedAt.getTime()
        : typeof party.updatedAt === 'number'
        ? party.updatedAt
        : Date.now();

    return attachRateLimitHeaders(
      withCors(
        request,
        NextResponse.json(
          {
            ...publicParty,
            id: party._id.toString(),
            ...(joinToken ? { joinToken } : {}),
            updatedAt: updatedAtMs,
            serverTime: Date.now(),
          },
          { headers: { 'Cache-Control': 'no-store' } }
        )
      ),
      rl
    );
  } catch (e) {
    console.error('GET Party Error:', e);
    return withCors(request, NextResponse.json({ error: 'Failed to load party' }, { status: 500 }));
  }
}

export async function POST(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.PARTY_CREATE);
    if (!rl.allowed) {
      return rateLimitExceededResponse(
        request,
        rl,
        'Too many party rooms created. Please slow down.'
      );
    }

    const parsed = await readJsonBody(request, 64 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }
    const body = parsed.data as Record<string, any>;

    const rawUrl = typeof body?.song?.url === 'string' ? body.song.url.trim() : '';
    if (rawUrl.startsWith('blob:')) {
      return withCors(
        request,
        NextResponse.json(
          { error: 'Offline local tracks cannot be shared in Party Sync. Publish or choose a cloud track.' },
          { status: 400 }
        )
      );
    }
    const song = sanitizePartySong(body?.song);
    if (!song || !song.id) {
      return withCors(
        request,
        NextResponse.json({ error: 'A valid track is required to start a party' }, { status: 400 })
      );
    }

    const currentTime = Math.max(0, Math.min(86400, Number(body?.currentTime) || 0));
    const isPlaying = Boolean(body?.isPlaying);
    const hostKey = randomBytes(16).toString('hex');
    const joinSecret = randomBytes(16).toString('hex');

    const client = await clientPromise;
    const db = client.db('RhythmX');
    await ensureIndexes(db);

    const result = await db.collection('parties').insertOne({
      song,
      currentTime,
      isPlaying,
      hostKey,
      joinSecret,
      updatedAt: new Date(),
    });

    const id = result.insertedId.toString();
    const joinToken = signPartyJoinToken(id, joinSecret);

    return attachRateLimitHeaders(
      withCors(
        request,
        NextResponse.json({
          id,
          hostKey,
          joinToken,
          serverTime: Date.now(),
        })
      ),
      rl
    );
  } catch (e) {
    console.error('POST Party Error:', e);
    return withCors(request, NextResponse.json({ error: 'Failed to create party' }, { status: 500 }));
  }
}

export async function PUT(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.PARTY_SYNC);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const parsed = await readJsonBody(request, 64 * 1024);
    if (!parsed.ok) {
      return withCors(request, NextResponse.json({ error: parsed.error }, { status: parsed.status }));
    }
    const body = parsed.data as Record<string, any>;

    const id = body?.id;
    if (!isValidObjectId(id)) {
      return withCors(request, NextResponse.json({ error: 'Invalid party ID' }, { status: 400 }));
    }

    const song = sanitizePartySong(body?.song);
    if (body?.song !== undefined && body?.song !== null && !song) {
      return withCors(
        request,
        NextResponse.json({ error: 'Invalid track payload in party update' }, { status: 400 })
      );
    }
    const currentTime = Math.max(0, Math.min(86400, Number(body?.currentTime) || 0));
    const isPlaying = Boolean(body?.isPlaying);
    const playbackRate = Math.min(2, Math.max(0.5, Number(body?.playbackRate) || 1));
    const syncSeq = Number.isFinite(Number(body?.syncSeq)) ? Math.max(0, Number(body?.syncSeq)) : 0;
    const serverNow = Date.now();
    const rawAnchorMs = Number(body?.updatedAt);
    const anchorTimeMs =
      Number.isFinite(rawAnchorMs) && rawAnchorMs >= serverNow - 12_000 && rawAnchorMs <= serverNow + 2_000
        ? Math.round(rawAnchorMs)
        : serverNow;
    const providedHostKey =
      request.headers.get('x-party-key') || (typeof body?.hostKey === 'string' ? body.hostKey : '');

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const existing = await db
      .collection('parties')
      .findOne({ _id: new ObjectId(id) }, { projection: { hostKey: 1 } });

    if (!existing) {
      return withCors(request, NextResponse.json({ error: 'Party not found' }, { status: 404 }));
    }

    if (
      typeof existing.hostKey !== 'string' ||
      !existing.hostKey ||
      !providedHostKey ||
      !safeSecretEqual(providedHostKey, existing.hostKey)
    ) {
      return withCors(
        request,
        NextResponse.json({ error: 'Only the party host can update playback state' }, { status: 403 })
      );
    }

    const updates: Record<string, any> = {
      currentTime,
      isPlaying,
      playbackRate,
      syncSeq,
      updatedAt: new Date(anchorTimeMs),
    };
    if (song) updates.song = song;

    await db.collection('parties').updateOne({ _id: new ObjectId(id) }, { $set: updates });

    try {
      await pusherServer.trigger(`private-party-${id}`, 'sync', {
        song,
        currentTime,
        isPlaying,
        playbackRate,
        syncSeq,
        updatedAt: anchorTimeMs,
        serverTime: Date.now(),
      });
    } catch (err) {
      console.error('Pusher trigger error:', err);
    }

    return attachRateLimitHeaders(
      withCors(
        request,
        NextResponse.json({
          success: true,
          updatedAt: anchorTimeMs,
          serverTime: Date.now(),
        })
      ),
      rl
    );
  } catch (e) {
    console.error('PUT Party Error:', e);
    return withCors(request, NextResponse.json({ error: 'Failed to sync party' }, { status: 500 }));
  }
}

export async function DELETE(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.PARTY_SYNC);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const { searchParams } = new URL(request.url);
    const id = searchParams.get('id');
    if (!isValidObjectId(id)) {
      return withCors(request, NextResponse.json({ error: 'Invalid party ID' }, { status: 400 }));
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');
    const existing = await db
      .collection('parties')
      .findOne({ _id: new ObjectId(id) }, { projection: { hostKey: 1 } });

    if (!existing) {
      return withCors(request, NextResponse.json({ error: 'Party not found' }, { status: 404 }));
    }

    const providedHostKey = request.headers.get('x-party-key') || '';
    if (
      typeof existing.hostKey !== 'string' ||
      !existing.hostKey ||
      !providedHostKey ||
      !safeSecretEqual(providedHostKey, existing.hostKey)
    ) {
      return withCors(
        request,
        NextResponse.json({ error: 'Only the party host can end this party' }, { status: 403 })
      );
    }

    await db.collection('parties').deleteOne({ _id: new ObjectId(id) });

    try {
      await pusherServer.trigger(`private-party-${id}`, 'party-ended', { id });
    } catch {}

    return attachRateLimitHeaders(withCors(request, NextResponse.json({ success: true })), rl);
  } catch (e) {
    console.error('DELETE Party Error:', e);
    return withCors(request, NextResponse.json({ error: 'Failed to end party' }, { status: 500 }));
  }
}
