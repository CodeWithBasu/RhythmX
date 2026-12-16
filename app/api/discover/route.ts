import { NextResponse } from 'next/server';
import clientPromise, { ensureIndexes } from '@/lib/mongodb';
import { buildRotatingShelf, rankAndDeduplicateTracks } from '@/lib/track-ranking';
import { LRUCache } from 'lru-cache';
import { decryptDesEcbBase64 } from '@/lib/des-ecb';
import { handleCorsPreflight, withCors } from '@/lib/api-utils';
import { runSingleFlight } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const dynamic = 'force-dynamic';

import {
  resolveLyricCandidates,
  resolveTracksForLyricQuery,
  shouldEagerlyResolveLyrics,
} from '@/lib/lyric-search';

export interface DiscoverTrack {
  id: string;
  _id?: string;
  title: string;
  artist: string;
  language: string;
  mood: string | null;
  url: string;
  imageUrl: string | null;
  duration: number;
  likesCount: number;
  source: 'saavn' | 'audius' | 'rhythmx';
  isExternal: boolean;
  album?: string;
  year?: string;
  matchedLyric?: string | null;
  lyricScore?: number;
}

const discoverCache = new LRUCache<string, DiscoverTrack[]>({
  max: 300,
  ttl: 1000 * 60 * 10,
});
const inflightDiscover = new Map<string, Promise<DiscoverTrack[]>>();

const CATEGORY_QUERY_LISTS: Record<string, string[]> = {
  trending: [
    'Arijit Singh',
    'Pritam',
    'Anuv Jain',
    'Shreya Ghoshal',
    'Vishal-Shekhar',
    'Sachin-Jigar',
    'Diljit Dosanjh',
    'Karan Aujla',
    'Armaan Malik',
    'Atif Aslam',
    'Jubin Nautiyal',
    'The Weeknd',
  ],
  odia: ['Humane Sagar', 'Rangabati', 'Mantu Chhuria', 'Diptirekha Padhi', 'Aseema Panda', 'Swayam Padhi'],
  hindi90s: ['Kumar Sanu', 'Udit Narayan', 'Alka Yagnik', 'Sonu Nigam', 'Abhijeet', 'Kavita Krishnamurthy'],
  punjabi: ['Diljit Dosanjh', 'AP Dhillon', 'Karan Aujla', 'Shubh', 'Talwiinder', 'Harrdy Sandhu'],
  english: ['The Weeknd', 'Dua Lipa', 'Bruno Mars', 'Billie Eilish', 'Taylor Swift', 'Sabrina Carpenter'],
  instrumental: ['Lofi Piano', 'Acoustic Instrumental', 'Chill Beats', 'Ambient Guitar', 'Classical Piano', 'Flute Meditation'],
};

const SAAVN_KEY = '38346591';
const SAAVN_HEADERS = {
  'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
  Accept: 'application/json',
};

function decodeHtmlEntities(input: unknown): string {
  const s = typeof input === 'string' ? input : '';
  return s
    .replace(/&quot;/g, '"')
    .replace(/&amp;/g, '&')
    .replace(/&#039;|&apos;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .trim();
}

function capitalizeWord(value: unknown, fallback = 'Unknown'): string {
  const s = decodeHtmlEntities(value);
  if (!s) return fallback;
  return s.charAt(0).toUpperCase() + s.slice(1).toLowerCase();
}

function inferDiscoverMood(title: string, artist: string): string | null {
  const hay = `${title} ${artist}`.toLowerCase();
  if (/gym|workout|beast|power|pump/.test(hay)) return 'Workout';
  if (/party|dj|club|dance|remix|swag/.test(hay)) return 'Party';
  if (/love|ishq|dil|mohabbat|pyar|romance|romantic/.test(hay)) return 'Romance';
  if (/sad|dard|bewafa|broken|alone|judaa/.test(hay)) return 'Sad';
  if (/lofi|chill|relax|sleep|acoustic|instrumental|piano/.test(hay)) return 'Relax';
  return null;
}

function resolveSaavnAudioUrl(encryptedMediaUrl: unknown, has320: unknown): string | null {
  if (typeof encryptedMediaUrl !== 'string' || !encryptedMediaUrl.trim()) return null;
  try {
    const rawUrl = decryptDesEcbBase64(SAAVN_KEY, encryptedMediaUrl.trim()).replace(
      /^http:\/\//i,
      'https://'
    );
    if (!rawUrl.startsWith('https://')) return null;
    if (String(has320) === 'true' || has320 === true) {
      return rawUrl.replace('_96.mp4', '_320.mp4');
    }
    return rawUrl.replace('_96.mp4', '_160.mp4');
  } catch {
    return null;
  }
}

async function querySaavnTracks(query: string, limit: number): Promise<DiscoverTrack[]> {
  const searchUrl = `https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&cc=in&includeMetaTags=1&n=${limit}&p=1&q=${encodeURIComponent(
    query
  )}`;
  const searchRes = await fetch(searchUrl, {
    headers: SAAVN_HEADERS,
    signal: AbortSignal.timeout(4500),
  });
  if (!searchRes.ok) return [];
  const searchData = await searchRes.json().catch(() => null);
  const rawResults = Array.isArray(searchData?.results) ? searchData.results : [];
  if (rawResults.length === 0) return [];

  const ids = rawResults
    .slice(0, limit)
    .map((item: any) => String(item?.id || '').trim())
    .filter(Boolean);
  if (ids.length === 0) return [];

  const detailUrl = `https://www.jiosaavn.com/api.php?__call=song.getDetails&cc=in&_marker=0%3F_marker%3D0&_format=json&pids=${encodeURIComponent(
    ids.join(',')
  )}`;
  const detailRes = await fetch(detailUrl, {
    headers: SAAVN_HEADERS,
    signal: AbortSignal.timeout(4500),
  });
  if (!detailRes.ok) return [];
  const detailMap = await detailRes.json().catch(() => null);
  if (!detailMap || typeof detailMap !== 'object') return [];

  const tracks: DiscoverTrack[] = [];
  for (const id of ids) {
    const item = detailMap[id];
    if (!item || typeof item !== 'object') continue;
    const streamUrl = resolveSaavnAudioUrl(item.encrypted_media_url, item['320kbps']);
    if (!streamUrl) continue;

    const title = decodeHtmlEntities(item.song || item.title);
    if (!title) continue;

    const artist =
      decodeHtmlEntities(item.primary_artists || item.singers || item.music) || 'Unknown Artist';
    const rawImg = typeof item.image === 'string' ? item.image.trim() : '';
    const imageUrl = rawImg
      ? rawImg.replace('150x150', '500x500').replace(/^http:\/\//i, 'https://')
      : null;

    tracks.push({
      id: `saavn-${id}`,
      title,
      artist,
      language: capitalizeWord(item.language, 'Unknown'),
      mood: inferDiscoverMood(title, artist),
      url: streamUrl,
      imageUrl,
      duration: Math.max(0, Number(item.duration) || 0),
      likesCount: 0,
      source: 'saavn',
      isExternal: true,
      album: decodeHtmlEntities(item.album) || undefined,
      year: typeof item.year === 'string' ? item.year : undefined,
    });
  }
  return tracks;
}

async function queryAudiusTracks(query: string, limit: number): Promise<DiscoverTrack[]> {
  const url = `https://discoveryprovider.audius.co/v1/tracks/search?query=${encodeURIComponent(
    query
  )}&app_name=RhythmX`;
  const res = await fetch(url, {
    headers: { Accept: 'application/json' },
    signal: AbortSignal.timeout(4000),
  });
  if (!res.ok) return [];
  const payload = await res.json().catch(() => null);
  const items = Array.isArray(payload?.data) ? payload.data : [];

  return items
    .slice(0, limit)
    .map((item: any): DiscoverTrack | null => {
      const id = String(item?.id || '').trim();
      const title = typeof item?.title === 'string' ? item.title.trim() : '';
      if (!id || !title || item?.is_streamable === false) return null;
      const artist = String(item?.user?.name || item?.user?.handle || 'Audius Artist').trim();
      const art =
        item?.artwork?.['480x480'] ||
        item?.artwork?.['1000x1000'] ||
        item?.artwork?.['150x150'] ||
        null;
      return {
        id: `audius-${id}`,
        title,
        artist,
        language: 'English',
        mood: inferDiscoverMood(title, artist) || (item?.mood ? capitalizeWord(item.mood) : null),
        url: `https://discoveryprovider.audius.co/v1/tracks/${encodeURIComponent(
          id
        )}/stream?app_name=RhythmX`,
        imageUrl: typeof art === 'string' ? art.replace(/^http:\/\//i, 'https://') : null,
        duration: Math.max(0, Number(item?.duration) || 0),
        likesCount: 0,
        source: 'audius',
        isExternal: true,
      };
    })
    .filter((t: DiscoverTrack | null): t is DiscoverTrack => t !== null);
}

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.DISCOVER);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const { searchParams } = new URL(request.url);
    const rawQuery = (searchParams.get('q') || '').trim().slice(0, 120);
    const category = (searchParams.get('category') || '').trim().toLowerCase();
    const limitParam = Number(searchParams.get('limit'));
    const limit = Number.isInteger(limitParam) && limitParam > 0 ? Math.min(limitParam, 30) : 20;
    const fresh = searchParams.get('fresh') === '1' || searchParams.get('nocache') === '1';
    const seedParam = Number(searchParams.get('seed'));
    const timeSlot = Math.floor(Date.now() / 180_000);
    const rotationSeed =
      Number.isInteger(seedParam) && seedParam > 0
        ? seedParam % 97
        : fresh
          ? Math.floor(Date.now() / 1000) % 97
          : timeSlot;

    const fullCategoryList = CATEGORY_QUERY_LISTS[category] || CATEGORY_QUERY_LISTS.trending;
    const startIdx = rotationSeed % fullCategoryList.length;
    const categoryQueries =
      fullCategoryList.length <= 2
        ? fullCategoryList
        : [
            fullCategoryList[startIdx],
            fullCategoryList[(startIdx + 2) % fullCategoryList.length],
            fullCategoryList[(startIdx + 4) % fullCategoryList.length],
          ];
    const resolvedQuery = rawQuery || categoryQueries.join(' • ');
    const cacheKey = rawQuery
      ? `${rawQuery.toLowerCase()}::${limit}:v8`
      : `cat:${category || 'trending'}::slot:${rotationSeed % 36}::${limit}:v8`;

    const edgeHeaders = fresh
      ? { 'Cache-Control': 'no-store' }
      : { 'Cache-Control': 'public, s-maxage=180, stale-while-revalidate=900' };

    const cached = fresh ? undefined : discoverCache.get(cacheKey);
    if (cached) {
      const res = NextResponse.json({ tracks: cached, query: resolvedQuery, cached: true }, { headers: edgeHeaders });
      return attachRateLimitHeaders(withCors(request, res), rl);
    }

    const combined = await runSingleFlight(inflightDiscover, cacheKey, async () => {
      const eagerLyricPromise =
        rawQuery && shouldEagerlyResolveLyrics(rawQuery)
          ? resolveLyricCandidates(rawQuery, 4)
          : null;
      const queryList = rawQuery ? [rawQuery] : categoryQueries;
      const perQuerySaavnLimit = rawQuery
        ? Math.min(32, Math.max(limit * 2, 24))
        : Math.min(20, Math.ceil(limit / queryList.length) + 6);
      const includeAudius =
        !rawQuery && category === 'instrumental'
          ? true
          : /english|lofi|chill|edm|remix|pop|rock|rap|hip|indie|instrumental|piano|acoustic|sleep|focus/i.test(
              resolvedQuery
            );

      const saavnSettled = await Promise.allSettled(
        queryList.map((qItem) => querySaavnTracks(qItem, perQuerySaavnLimit))
      );
      let saavnTracks = saavnSettled.flatMap((r) => (r.status === 'fulfilled' ? r.value : []));

      if (rawQuery && !eagerLyricPromise && saavnTracks.length === 0) {
        const words = rawQuery.split(/\s+/).filter((w) => w.length > 2);
        if (words.length > 2) {
          saavnTracks = await querySaavnTracks(words.slice(0, 2).join(' '), perQuerySaavnLimit).catch(
            () => []
          );
        }
      }

      const audiusTracks = includeAudius
        ? await queryAudiusTracks(queryList[0], 8).catch(() => [])
        : [];

      let fallbackAudius = audiusTracks;
      if (saavnTracks.length < 4 && !includeAudius && !eagerLyricPromise) {
        fallbackAudius = await queryAudiusTracks(queryList[0], 8).catch(() => []);
      }

      let catalogMatches: DiscoverTrack[] = [];
      if (rawQuery) {
        try {
          const tokens = rawQuery
            .split(/\s+/)
            .map((t) => t.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
            .filter(Boolean)
            .slice(0, 5);
          if (tokens.length > 0) {
            const client = await clientPromise;
            const db = client.db('RhythmX');
            await ensureIndexes(db);
            const tokenFilters = tokens.flatMap((t) => {
              const rx = new RegExp(t, 'i');
              return [{ title: rx }, { artist: rx }];
            });
            const docs = await db
              .collection('songs')
              .find(
                { moderationStatus: { $ne: 'removed' }, $or: tokenFilters },
                {
                  projection: {
                    title: 1,
                    artist: 1,
                    language: 1,
                    mood: 1,
                    url: 1,
                    imageUrl: 1,
                    duration: 1,
                    likesCount: 1,
                  },
                }
              )
              .limit(40)
              .toArray();
            catalogMatches = docs.map((d) => ({
              id: String(d._id),
              _id: String(d._id),
              title: String(d.title || 'Unknown Title'),
              artist: String(d.artist || 'RhythmX'),
              language: String(d.language || 'Hindi'),
              mood: d.mood ? String(d.mood) : null,
              url: String(d.url || ''),
              imageUrl: d.imageUrl ? String(d.imageUrl) : null,
              duration: Number(d.duration) || 0,
              likesCount: Number(d.likesCount) || 0,
              isExternal: false,
              source: 'rhythmx',
            }));
          }
        } catch (dbErr) {
          console.warn('[API] /api/discover Mongo match skipped:', dbErr);
        }
      }

      const existingPool: DiscoverTrack[] = [...catalogMatches, ...saavnTracks, ...fallbackAudius];
      const lyricMatchedTracks = rawQuery
        ? await resolveTracksForLyricQuery<DiscoverTrack>({
            rawQuery,
            existingPool,
            eagerCandidatesPromise: eagerLyricPromise,
            fetchSaavn: querySaavnTracks,
            fetchAudius: queryAudiusTracks,
            fetchCatalog: async (titleQuery) => {
              try {
                const words = titleQuery
                  .trim()
                  .split(/\s+/)
                  .map((w) => w.replace(/[^a-zA-Z0-9\u0900-\u0D7F]/g, ''))
                  .filter((w) => w.length >= 3)
                  .slice(0, 4);
                if (words.length === 0) return [];
                const client = await clientPromise;
                const docs = await client
                  .db('RhythmX')
                  .collection('songs')
                  .find({
                    moderationStatus: { $ne: 'removed' },
                    $and: words.map((w) => ({
                      title: { $regex: w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), $options: 'i' },
                    })),
                  })
                  .limit(10)
                  .maxTimeMS(2500)
                  .toArray();
                return docs.map((d: any): DiscoverTrack => ({
                  id: String(d._id),
                  _id: String(d._id),
                  title: String(d.title || 'Unknown Title'),
                  artist: String(d.artist || 'RhythmX'),
                  language: String(d.language || 'Unknown'),
                  mood: d.mood ? String(d.mood) : null,
                  url: String(d.url || ''),
                  imageUrl: d.imageUrl ? String(d.imageUrl) : null,
                  duration: Number(d.duration) || 0,
                  likesCount: Array.isArray(d.likedBy) ? d.likedBy.length : Number(d.likesCount) || 0,
                  source: 'rhythmx',
                  isExternal: false,
                }));
              } catch {
                return [];
              }
            },
          })
        : [];

      const mergedPool: DiscoverTrack[] = [...lyricMatchedTracks, ...existingPool];
      const ranked: DiscoverTrack[] = rankAndDeduplicateTracks(
        mergedPool,
        rawQuery,
        rawQuery ? limit : Math.min(36, limit + 10)
      ).map(({ lyricScore: _internalScore, ...cleanTrack }) => cleanTrack);
      const out = rawQuery
        ? ranked.slice(0, limit)
        : buildRotatingShelf(ranked, rotationSeed, `discover:${category}`).slice(0, limit);

      if (out.length > 0 && !fresh) {
        discoverCache.set(cacheKey, out);
      }
      return out;
    });

    return attachRateLimitHeaders(
      withCors(
        request,
        NextResponse.json(
          {
            tracks: combined,
            query: resolvedQuery,
            cached: false,
          },
          { headers: edgeHeaders }
        )
      ),
      rl
    );
  } catch (error) {
    console.error('[API] GET /api/discover Error:', error);
    return withCors(
      request,
      NextResponse.json({ tracks: [], error: 'Failed to search live catalog.' }, { status: 500 })
    );
  }
}
