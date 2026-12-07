import { pusherServer } from '@/lib/pusher-server';
import clientPromise from '@/lib/mongodb';
import { ObjectId } from 'mongodb';
import { NextResponse } from 'next/server';
import { handleCorsPreflight, isValidObjectId, withCors } from '@/lib/api-utils';

const PARTY_CHANNEL_RE = /^private-party-([0-9a-fA-F]{24})$/;
const SOCKET_ID_RE = /^\d+\.\d+$/;

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function POST(req: Request) {
  try {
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
    const exists = await client
      .db('RhythmX')
      .collection('parties')
      .findOne({ _id: new ObjectId(partyId) }, { projection: { _id: 1 } });

    if (!exists) {
      return withCors(req, new NextResponse('Party not found', { status: 404 }));
    }

    const authResponse = pusherServer.authorizeChannel(socketId, channel);
    return withCors(req, NextResponse.json(authResponse));
  } catch (e) {
    console.error('[Pusher Auth] Error:', e);
    return withCors(req, new NextResponse('Error authorizing Pusher channel', { status: 500 }));
  }
}
