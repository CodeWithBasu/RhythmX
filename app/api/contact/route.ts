import { NextResponse } from 'next/server';
import clientPromise from '@/lib/mongodb';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export async function POST(request: Request) {
  try {
    const body = await request.json();
    const name = typeof body?.name === 'string' ? body.name.trim() : '';
    const email = typeof body?.email === 'string' ? body.email.trim().toLowerCase() : '';
    const message = typeof body?.message === 'string' ? body.message.trim() : '';

    if (!name || name.length > 100) {
      return NextResponse.json({ error: 'Please enter a valid name (up to 100 characters).' }, { status: 400 });
    }

    if (!email || email.length > 150 || !EMAIL_PATTERN.test(email)) {
      return NextResponse.json({ error: 'Please enter a valid email address.' }, { status: 400 });
    }

    if (!message || message.length < 3 || message.length > 2000) {
      return NextResponse.json({ error: 'Message must be between 3 and 2000 characters.' }, { status: 400 });
    }

    const client = await clientPromise;
    const db = client.db('RhythmX');

    const result = await db.collection('contacts').insertOne({
      name,
      email,
      message,
      status: 'new',
      createdAt: new Date(),
    });

    return NextResponse.json(
      {
        success: true,
        id: result.insertedId.toString(),
      },
      { status: 201 }
    );
  } catch (error) {
    console.error('[API] Contact POST Error:', error);
    return NextResponse.json({ error: 'Failed to submit your message. Please try again.' }, { status: 500 });
  }
}
