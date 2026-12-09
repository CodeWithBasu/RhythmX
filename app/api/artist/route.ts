import { NextResponse } from 'next/server';
import { decryptDesEcbBase64 } from '@/lib/des-ecb';
import { handleCorsPreflight, withCors } from '@/lib/api-utils';
import { runSingleFlight } from '@/lib/security';
import {
  applyRateLimit,
  attachRateLimitHeaders,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';
import { LRUCache } from 'lru-cache';

export const dynamic = 'force-dynamic';

const SAAVN_KEY = '38346591';
const SAAVN_HEADERS = {
  'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
  Accept: 'application/json',
};

const artistCache = new LRUCache<string, any>({
  max: 250,
  ttl: 1000 * 60 * 15,
});
const inflightArtist = new Map<string, Promise<any>>();

function decodeEntities(raw: unknown): string {
  const s = typeof raw === 'string' ? raw : '';
  return s
    .replace(/&quot;/g, '"')
    .replace(/&amp;/g, '&')
    .replace(/&#039;|&apos;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .trim();
}

function toHdImage(raw: unknown): string | null {
  if (typeof raw !== 'string' || !raw.trim()) return null;
  let url = raw.trim().replace(/^http:\/\//i, 'https://');
  url = url.replace(/_\d+x\d+\./i, '_500x500.').replace(/-\d+x\d+\./i, '-500x500.');
  const lower = url.toLowerCase();
  if (
    lower.includes('artist-default') ||
    lower.includes('default-film') ||
    lower.includes('share-image') ||
    lower.includes('placeholder')
  ) {
    return null;
  }
  return url;
}

function splitArtistCandidates(raw: string): string[] {
  const parts = raw
    .split(/\s*(?:,|&|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\band\b|\bx\b|\/|\+)\s*/i)
    .map((p) => p.trim())
    .filter((p) => p.length >= 2 && !/^(unknown|various|rhythmx)$/i.test(p));
  return Array.from(new Set(parts));
}

function decryptStreamUrl(enc: unknown, is320: unknown): string | null {
  if (typeof enc !== 'string' || !enc.trim()) return null;
  try {
    const raw = decryptDesEcbBase64(SAAVN_KEY, enc.trim()).replace(/^http:\/\//i, 'https://');
    if (!raw.startsWith('https://')) return null;
    if (String(is320) === 'true' || is320 === true) {
      return raw.replace('_96.mp4', '_320.mp4');
    }
    return raw.replace('_96.mp4', '_160.mp4');
  } catch {
    return null;
  }
}

function parseSaavnSong(item: any): any | null {
  if (!item || typeof item !== 'object') return null;
  const id = String(item.id || '').trim();
  const title = decodeEntities(item.title || item.song);
  const more = item.more_info || item;
  const streamUrl = decryptStreamUrl(more?.encrypted_media_url || item.encrypted_media_url, more?.['320kbps'] ?? item['320kbps']);
  if (!id || !title || !streamUrl) return null;

  const primaryArtists = Array.isArray(more?.artistMap?.primary_artists)
    ? more.artistMap.primary_artists.map((a: any) => decodeEntities(a?.name)).filter(Boolean).join(', ')
    : '';
  const artist =
    primaryArtists ||
    decodeEntities(more?.music || item.subtitle?.split(' - ')?.[0] || item.primary_artists || item.singers) ||
    'Unknown Artist';
  const langRaw = decodeEntities(item.language || more?.language || 'Unknown');
  const lang = langRaw ? langRaw.charAt(0).toUpperCase() + langRaw.slice(1).toLowerCase() : 'Unknown';
  const year = decodeEntities(item.year || more?.release_date?.slice(0, 4) || '');

  return {
    id: `saavn-${id}`,
    title,
    artist,
    language: lang,
    mood: year ? `${year}` : null,
    url: streamUrl,
    imageUrl: toHdImage(item.image),
    duration: Math.max(0, Number(more?.duration || item.duration) || 0),
    likesCount: 0,
    isExternal: true,
  };
}

function parseAlbumItem(item: any, isSingle = false) {
  if (!item || typeof item !== 'object') return null;
  const id = String(item.id || '').trim();
  const title = decodeEntities(item.title || item.name);
  if (!id || !title) return null;
  return {
    id,
    title,
    subtitle: decodeEntities(item.subtitle || item.header_desc || ''),
    imageUrl: toHdImage(item.image),
    year: decodeEntities(item.year || item?.more_info?.release_date?.slice(0, 4) || ''),
    language: decodeEntities(item.language || ''),
    isSingle,
  };
}

async function searchSaavnArtists(query: string) {
  const collected: any[] = [];
  const seenIds = new Set<string>();

  try {
    const autoRes = await fetch(
      `https://www.jiosaavn.com/api.php?__call=autocomplete.get&_format=json&_marker=0&cc=in&query=${encodeURIComponent(query)}`,
      { headers: SAAVN_HEADERS, signal: AbortSignal.timeout(2200) }
    );
    const autoVal = autoRes.ok ? await autoRes.json().catch(() => null) : null;
    if (autoVal) {
      const topQ = Array.isArray(autoVal?.topquery?.data) ? autoVal.topquery.data : [];
      const autoArtists = Array.isArray(autoVal?.artists?.data) ? autoVal.artists.data : [];
      for (const a of [...topQ, ...autoArtists]) {
        if (a?.type !== 'artist') continue;
        const id = String(a?.id || '').trim();
        const name = decodeEntities(a?.title || a?.name);
        if (!id || !name || seenIds.has(id)) continue;
        seenIds.add(id);
        collected.push({
          id,
          name,
          imageUrl: toHdImage(a?.image),
          subtitle: decodeEntities(a?.description || 'Artist'),
          isVerified: a?.entity === 1,
          shareUrl: typeof a?.url === 'string' ? a.url : undefined,
        });
      }
    }
  } catch {
    // Fallback below
  }

  // Only hit search.getArtistResults if autocomplete yielded nothing (avoids slow tail latency on common queries)
  if (collected.length === 0) {
    try {
      const artistRes = await fetch(
        `https://www.jiosaavn.com/api.php?__call=search.getArtistResults&_format=json&_marker=0&cc=in&q=${encodeURIComponent(query)}&n=8`,
        { headers: SAAVN_HEADERS, signal: AbortSignal.timeout(2400) }
      );
      const val = artistRes.ok ? await artistRes.json().catch(() => null) : null;
      const list = Array.isArray(val?.results) ? val.results : [];
      for (const a of list) {
        const id = String(a?.id || '').trim();
        const name = decodeEntities(a?.name || a?.title);
        if (!id || !name || seenIds.has(id)) continue;
        seenIds.add(id);
        collected.push({
          id,
          name,
          imageUrl: toHdImage(a?.image),
          subtitle: decodeEntities(a?.role || 'Artist'),
          isVerified: a?.entity === 1,
          shareUrl: typeof a?.perma_url === 'string' ? a.perma_url : undefined,
        });
      }
    } catch {
      // Ignore fallback timeout
    }
  }

  return collected.slice(0, 8);
}

async function fetchWikiArtistBio(name: string): Promise<string | null> {
  try {
    const clean = encodeURIComponent(name.trim().replace(/\s+/g, '_'));
    const res = await fetch(`https://en.wikipedia.org/api/rest_v1/page/summary/${clean}`, {
      headers: { Accept: 'application/json' },
      signal: AbortSignal.timeout(1300),
    });
    if (!res.ok) return null;
    const data = await res.json().catch(() => null);
    if (data?.type === 'disambiguation') return null;
    const extract = typeof data?.extract === 'string' ? data.extract.trim() : '';
    return extract && extract.length > 24 ? extract.slice(0, 500) : null;
  } catch {
    return null;
  }
}

function withEdgeCache(request: Request, body: unknown) {
  const res = NextResponse.json(body);
  res.headers.set('Cache-Control', 'public, s-maxage=900, stale-while-revalidate=3600');
  return withCors(request, res);
}

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

async function fetchSaavnArtistRawById(targetId: string, page: number) {
  const nSong = page === 0 ? 28 : 40;
  const res = await fetch(
    `https://www.jiosaavn.com/api.php?__call=artist.getArtistPageDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&artistId=${encodeURIComponent(
      targetId
    )}&n_song=${nSong}&n_album=16&page=${page}`,
    { headers: SAAVN_HEADERS, signal: AbortSignal.timeout(4000) }
  );
  return res.ok ? await res.json().catch(() => null) : null;
}

export async function GET(request: Request) {
  try {
    const rl = await applyRateLimit(request, RATE_LIMIT_POLICIES.ARTIST);
    if (!rl.allowed) {
      return rateLimitExceededResponse(request, rl);
    }

    const { searchParams } = new URL(request.url);
    const query = (searchParams.get('q') || '').trim().slice(0, 80);
    const artistId = (searchParams.get('id') || '').trim().slice(0, 40);
    const artistName = (searchParams.get('name') || '').trim().slice(0, 80);
    const albumId = (searchParams.get('albumId') || '').trim().slice(0, 40);
    const page = Math.min(5, Math.max(0, Number(searchParams.get('page') || 0) || 0));

    // 1. Album tracks lookup
    if (albumId) {
      const cacheKey = `album:${albumId}`;
      const cached = artistCache.get(cacheKey);
      if (cached) return attachRateLimitHeaders(withEdgeCache(request, cached), rl);

      const payload = await runSingleFlight(inflightArtist, cacheKey, async () => {
        const res = await fetch(
          `https://www.jiosaavn.com/api.php?__call=content.getAlbumDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&albumid=${encodeURIComponent(albumId)}`,
          { headers: SAAVN_HEADERS, signal: AbortSignal.timeout(3500) }
        );
        const data = res.ok ? await res.json().catch(() => null) : null;
        const list = Array.isArray(data?.list) ? data.list : Array.isArray(data?.songs) ? data.songs : [];
        const tracks = list.map(parseSaavnSong).filter(Boolean);
        const out = { tracks };
        if (tracks.length > 0) artistCache.set(cacheKey, out);
        return out;
      });
      return attachRateLimitHeaders(withEdgeCache(request, payload), rl);
    }

    // 2. Artist search mode
    if (query && !artistId && !artistName) {
      const cacheKey = `search:${query.toLowerCase()}`;
      const cached = artistCache.get(cacheKey);
      if (cached) return attachRateLimitHeaders(withEdgeCache(request, cached), rl);

      const payload = await runSingleFlight(inflightArtist, cacheKey, async () => {
        const artists = await searchSaavnArtists(query);
        const out = { artists };
        if (artists.length > 0) artistCache.set(cacheKey, out);
        else artistCache.set(cacheKey, out, { ttl: 1000 * 60 * 2 });
        return out;
      });
      return attachRateLimitHeaders(withEdgeCache(request, payload), rl);
    }

    const reqKey = `profileReq:${artistId}:${artistName.toLowerCase()}:p${page}`;
    const cachedReq = artistCache.get(reqKey);
    if (cachedReq) {
      if (cachedReq.__notFound) {
        return attachRateLimitHeaders(
          withCors(request, NextResponse.json({ profile: null }, { status: 404 })),
          rl
        );
      }
      return attachRateLimitHeaders(withEdgeCache(request, cachedReq), rl);
    }

    const resultPayload = await runSingleFlight(inflightArtist, reqKey, async () => {
      // 3. Full Artist Profile mode
      let targetId = artistId;
      let resolvedSearchName = artistName;
      const splitTokens = artistName ? splitArtistCandidates(artistName) : [];
      const lookupQueries = splitTokens.length > 1
        ? [artistName, ...splitTokens.slice(0, 3)]
        : artistName
          ? [artistName]
          : [];

      if (!targetId && lookupQueries.length > 0) {
        const searchBatches = await Promise.all(lookupQueries.map((q) => searchSaavnArtists(q)));
        const allCandidates = searchBatches.flat().filter((c) => c?.id);
        const preferred =
          allCandidates.find((c) => Boolean(c.imageUrl) && c.isVerified) ||
          allCandidates.find((c) => Boolean(c.imageUrl) && !c.name.includes(',') && !c.name.includes('&')) ||
          allCandidates.find((c) => Boolean(c.imageUrl)) ||
          allCandidates[0];
        if (preferred) {
          targetId = preferred.id;
          resolvedSearchName = preferred.name;
        }
      }

      if (!targetId) {
        artistCache.set(reqKey, { __notFound: true }, { ttl: 1000 * 60 * 2 });
        return null;
      }

      const cacheKey = `profile:${targetId}:p${page}`;
      const cached = artistCache.get(cacheKey);
      if (cached) {
        artistCache.set(reqKey, cached);
        return cached;
      }

      const wikiNameHint = resolvedSearchName || artistName;
      const wikiPrefetchPromise = page === 0 && wikiNameHint ? fetchWikiArtistBio(wikiNameHint) : Promise.resolve(null);
      let [data, prefetchedWiki] = await Promise.all([
        fetchSaavnArtistRawById(targetId, page),
        wikiPrefetchPromise,
      ]);

      if (
        page === 0 &&
        splitTokens.length > 1 &&
        (!data || !Array.isArray(data.topSongs) || data.topSongs.length === 0)
      ) {
        const soloBatches = await Promise.all(splitTokens.slice(0, 3).map((q) => searchSaavnArtists(q)));
        const soloCand =
          soloBatches.flat().find((c) => Boolean(c.imageUrl) && c.id !== targetId && c.isVerified) ||
          soloBatches.flat().find((c) => Boolean(c.imageUrl) && c.id !== targetId);
        if (soloCand) {
          const soloData = await fetchSaavnArtistRawById(soloCand.id, 0);
          if (soloData?.name) {
            targetId = soloCand.id;
            data = soloData;
            prefetchedWiki = await fetchWikiArtistBio(decodeEntities(soloData.name));
          }
        }
      }

      if (!data || !data.name) {
        artistCache.set(reqKey, { __notFound: true }, { ttl: 1000 * 60 * 2 });
        return null;
      }

      const topSongs = Array.isArray(data.topSongs) ? data.topSongs.map(parseSaavnSong).filter(Boolean) : [];
      const latestReleases = Array.isArray(data.latest_release)
        ? data.latest_release.map((a: any) => parseAlbumItem(a, false)).filter(Boolean)
        : [];
      const topAlbums = Array.isArray(data.topAlbums)
        ? data.topAlbums.map((a: any) => parseAlbumItem(a, false)).filter(Boolean)
        : [];
      const singles = Array.isArray(data.singles)
        ? data.singles.map((a: any) => parseAlbumItem(a, true)).filter(Boolean)
        : [];

      let bioText: string | null = null;
      if (typeof data.bio === 'string' && data.bio.trim() && data.bio.trim() !== '[]') {
        try {
          const parsedBio = JSON.parse(data.bio);
          if (Array.isArray(parsedBio) && parsedBio[0]?.text) {
            bioText = decodeEntities(parsedBio.map((p: any) => p?.text).filter(Boolean).join('\n\n'));
          }
        } catch {
          bioText = decodeEntities(data.bio);
        }
      }
      if (!bioText && page === 0) {
        bioText = prefetchedWiki || (await fetchWikiArtistBio(decodeEntities(data.name)));
      }

      const profile = {
        id: String(data.artistId || targetId),
        name: decodeEntities(data.name),
        imageUrl: toHdImage(data.image),
        subtitle: decodeEntities(data.subtitle || 'Artist'),
        followerCount: String(data.follower_count || ''),
        monthlyListeners: String(data.fan_count || ''),
        isVerified: Boolean(data.isVerified),
        dominantLanguage: decodeEntities(data.dominantLanguage || ''),
        bio: bioText,
        dob: typeof data.dob === 'string' && data.dob.trim() ? data.dob.trim() : null,
        shareUrl: data?.urls?.overview || data?.urls?.songs || null,
        availableLanguages: Array.isArray(data.availableLanguages)
          ? data.availableLanguages.filter((l: any) => typeof l === 'string' && l !== 'unknown').slice(0, 8)
          : [],
        topSongs,
        latestReleases,
        topAlbums,
        singles,
        hasMoreSongs: topSongs.length >= (page === 0 ? 20 : 25),
      };

      const out = { profile };
      artistCache.set(cacheKey, out);
      artistCache.set(reqKey, out);
      return out;
    });

    if (!resultPayload) {
      return attachRateLimitHeaders(
        withCors(request, NextResponse.json({ profile: null }, { status: 404 })),
        rl
      );
    }

    return attachRateLimitHeaders(withEdgeCache(request, resultPayload), rl);
  } catch (err) {
    console.error('[API] GET /api/artist error:', err);
    return withCors(request, NextResponse.json({ profile: null, error: 'Artist lookup failed.' }, { status: 500 }));
  }
}
