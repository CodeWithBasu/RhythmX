import dns from 'dns';
dns.setDefaultResultOrder('ipv4first');
import { Db, MongoClient, ServerApiVersion } from 'mongodb';

const uri = process.env.DATABASE_URL;
const options = {
  serverApi: {
    version: ServerApiVersion.v1,
    strict: true,
    deprecationErrors: true,
  },
  connectTimeoutMS: 10000,
  socketTimeoutMS: 45000,
  maxPoolSize: 20,
  minPoolSize: 2,
  maxIdleTimeMS: 30000,
  family: 4,
};

declare global {
  var _mongoClientPromise: Promise<MongoClient> | undefined;
  var _mongoIndexesPromise: Promise<void> | undefined;
}

function getClientPromise(): Promise<MongoClient> {
  if (!uri) {
    return Promise.reject(
      new Error('DATABASE_URL is missing in environment variables. Please add it to Vercel/Local .env')
    );
  }
  if (!globalThis._mongoClientPromise) {
    const client = new MongoClient(uri, options);
    globalThis._mongoClientPromise = client.connect().catch((err) => {
      globalThis._mongoClientPromise = undefined;
      throw err;
    });
  }
  return globalThis._mongoClientPromise;
}

export function ensureIndexes(db: Db): Promise<void> {
  if (!globalThis._mongoIndexesPromise) {
    globalThis._mongoIndexesPromise = Promise.all([
      db.collection('songs').createIndex({ createdAt: 1 }),
      db.collection('songs').createIndex({ createdAt: -1 }),
      db.collection('songs').createIndex({ title: 1 }),
      db.collection('songs').createIndex({ artist: 1 }),
      db.collection('songs').createIndex({ uploadedBy: 1 }),
      db.collection('songs').createIndex({ language: 1, mood: 1 }),
      db.collection('songs').createIndex({ likedBy: 1 }),
      db.collection('songs').createIndex({ url: 1 }, { sparse: true }),
      db.collection('songs').createIndex(
        { title: 'text', artist: 'text', language: 'text', mood: 'text' },
        { name: 'songs_search_text_idx' }
      ),
      db.collection('song_likes').createIndex({ songId: 1, actorKey: 1 }, { unique: true }),
      db.collection('song_likes').createIndex({ actorKey: 1 }),
      db.collection('parties').createIndex({ updatedAt: 1 }, { expireAfterSeconds: 86400 }),
      db.collection('contacts').createIndex({ createdAt: -1 }),
      db.collection('reports').createIndex({ createdAt: -1 }),
      db.collection('rate_limits').createIndex({ expiresAt: 1 }, { expireAfterSeconds: 0 }),
    ])
      .then(() => undefined)
      .catch((err) => {
        globalThis._mongoIndexesPromise = undefined;
        console.warn('[MongoDB] Index creation deferred:', err);
      });
  }
  return globalThis._mongoIndexesPromise;
}

const clientPromise = getClientPromise();
export default clientPromise;
