import { NextResponse } from 'next/server'
import { MongoClient, ObjectId } from 'mongodb'
import clientPromise from '@/lib/mongodb'
import { verifyFirebaseToken } from '@/lib/firebase-verify'

export const dynamic = 'force-dynamic'

export async function GET() {
  try {
    const client = await clientPromise
    const db = client.db('RhythmX')
    
    console.log('Fetching songs from MongoDB...')
    const songs = await db
      .collection('songs')
      .find({})
      .sort({ createdAt: 1 })
      .toArray()
    
    const formattedSongs = songs.map(({ likedBy, ...song }) => ({
      ...song,
      id: song._id?.toString() || Math.random().toString(),
      likesCount: Array.isArray(likedBy) ? likedBy.length : 0,
    }))

    return NextResponse.json(formattedSongs)
  } catch (error: any) {
    console.error('[API] Critical Error:', error)
    return new NextResponse(JSON.stringify({ error: error.message || String(error) }), { status: 500, headers: { 'Content-Type': 'application/json' } })
  }
}

export async function POST(request: Request) {
  try {
    // 1. Verify User Authentication via Firebase Token
    const authHeader = request.headers.get('Authorization')
    if (!authHeader || !authHeader.startsWith('Bearer ') || authHeader === 'Bearer undefined' || authHeader === 'Bearer null') {
      return new NextResponse(JSON.stringify({ error: 'Unauthorized. Please log in.' }), { status: 401 })
    }
    const token = authHeader.split('Bearer ')[1].trim()
    let decodedToken;
    try {
      decodedToken = await verifyFirebaseToken(token)
    } catch (verifyErr: any) {
      return new NextResponse(JSON.stringify({ error: 'Token verification failed: ' + verifyErr.message }), { status: 401 })
    }

    // 2. Process the valid request
    const body = await request.json()
    const { title, artist, mood, url, language, duration, imageUrl } = body

    if (!title || !url) {
      return new NextResponse(JSON.stringify({ error: 'Title and URL are required' }), { status: 400 })
    }

    const client = await clientPromise
    const db = client.db('RhythmX')
    
    const newSong = {
      title: String(title).trim(),
      artist: typeof artist === 'string' && artist.trim() ? artist.trim() : 'Unknown Artist',
      mood: typeof mood === 'string' && mood.trim() && mood.trim().toLowerCase() !== 'auto' ? mood.trim() : null,
      url,
      imageUrl: imageUrl || null,
      language: typeof language === 'string' && language.trim() ? language.trim() : 'Unknown',
      duration: Math.max(0, Number(duration) || 0),
      createdAt: new Date(),
      uploadedBy: decodedToken.uid, // Track who uploaded the song
      uploadedByEmail: decodedToken.email,
      likedBy: [] as string[],
    }

    const result = await db.collection('songs').insertOne(newSong)
    const { likedBy: _likedBy, ...publicSong } = newSong
    
    return NextResponse.json({ 
      success: true, 
      id: result.insertedId,
      song: {
        ...publicSong,
        id: result.insertedId.toString(),
        likesCount: 0,
      }
    })
  } catch (error: any) {
    console.error('[API] POST Error:', error)
    return new NextResponse(JSON.stringify({ error: error.message || 'Failed to add song' }), { status: 500 })
  }
}

export async function DELETE(request: Request) {
  try {
    // 1. Verify Admin Password
    const adminPassword = process.env.ADMIN_PASSWORD
    if (!adminPassword) {
      return new NextResponse(JSON.stringify({ error: 'Admin password not configured on server.' }), { status: 500 })
    }
    const adminKey = request.headers.get('x-admin-key')
    if (adminKey !== adminPassword) {
      return new NextResponse(JSON.stringify({ error: 'Forbidden. Only admins can delete songs.' }), { status: 403 })
    }

    const { searchParams } = new URL(request.url)
    const id = searchParams.get('id')

    if (!id || id.length !== 24) {
      return new NextResponse(JSON.stringify({ error: 'Invalid ID' }), { status: 400 })
    }

    const client = await clientPromise
    const db = client.db('RhythmX')
    
    await db.collection('songs').deleteOne({ _id: new ObjectId(id) })
    
    return NextResponse.json({ success: true })
  } catch (error: any) {
    console.error('[API] DELETE Error:', error)
    return new NextResponse(JSON.stringify({ error: error.message || 'Failed to delete song' }), { status: 500 })
  }
}




