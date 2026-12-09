import { pusherServer } from '@/lib/pusher-server';
import clientPromise from '@/lib/mongodb';
import { verifyFirebaseToken } from '@/lib/firebase-verify';
import { ObjectId } from 'mongodb';
import { NextResponse } from 'next/server';
import {
  extractBearerToken,
  handleCorsPreflight,
  isValidObjectId,
  withCors,
} from '@/lib/api-utils';
import { verifyPartyJoinToken } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

const PARTY_CHANNEL_RE = /^private-party-([0-9a-fA-F]{24})$/;
const SOCKET_ID_RE = /^\d+\.\d+$/;

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function POST(req: Request) {
  try {
    const rl = await applyRateLimit(req, RATE_LIMIT_POLICIES.PUSHER_AUTH);
    if (!rl.allowed) {
      return rateLimitExceededResponse(req, rl);
    }

    const data = await req.text();
    const params = new URLSearchParams(data);
    const socketId = params.get('socket_id')?.trim();
    const channel = params.get('channel_name')?.trim();

    if (!socketId || !channel || !SOCKET_ID_RE.test(socketId)) {
      return withCors(req, new NextResponse('Forbidden', { status: 403 }));
    }

    const match = channel.match(PARTY_CHANNEL_RE);
    if (!match) {
      return withCors(req, new NextResponse('Forbidden channel', { status: 403 }));
    }

    const partyId = match[1];
    if (!isValidObjectId(partyId)) {
      return withCors(req, new NextResponse('Forbidden channel', { status: 403 }));
    }

    const client = await clientPromise;
    const party = await client
      .db('RhythmX')
      .collection('parties')
      .findOne({ _id: new ObjectId(partyId) }, { projection: { _id: 1, joinSecret: 1 } });

    if (!party) {
      return withCors(req, new NextResponse('Party not found', { status: 404 }));
    }

    const joinToken = req.headers.get('x-party-join') || params.get('party_join');
    const validJoinToken =
      typeof party.joinSecret === 'string' &&
      party.joinSecret.length > 0 &&
      verifyPartyJoinToken(joinToken, partyId, party.joinSecret);

    let hasValidFirebase = false;
    if (!validJoinToken) {
      const bearer = extractBearerToken(req);
      if (bearer) {
        try {
          const decoded = await verifyFirebaseToken(bearer);
          hasValidFirebase = Boolean(decoded?.uid);
        } catch {
          hasValidFirebase = false;
        }
      }
    }

    if (!validJoinToken && !hasValidFirebase) {
      return withCors(req, new NextResponse('Unauthorized party channel subscription', { status: 403 }));
    }

    const authResponse = pusherServer.authorizeChannel(socketId, channel);
    return attachRateLimitHeaders(withCors(req, NextResponse.json(authResponse)), rl);
  } catch (e) {
    console.error('[Pusher Auth] Error:', e);
    return withCors(req, new NextResponse('Error authorizing Pusher channel', { status: 500 }));
  }
}
