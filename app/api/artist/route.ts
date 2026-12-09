import { NextResponse } from 'next/server';
import { decryptDesEcbBase64 } from '@/lib/des-ecb';
import { handleCorsPreflight, withCors } from '@/lib/api-utils';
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
  if (url.includes('artist-default-music.png')) return null;
  return url;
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

export async function GET(request: Request) {
  try {
    const { searchParams } = new URL(request.url);
    const query = (searchParams.get('q') || '').trim();
    const artistId = (searchParams.get('id') || '').trim();
    const artistName = (searchParams.get('name') || '').trim();
    const albumId = (searchParams.get('albumId') || '').trim();
    const page = Math.max(0, Number(searchParams.get('page') || 0) || 0);

    // 1. Album tracks lookup (for clicking Latest Releases / Top Albums / Singles)
    if (albumId) {
      const cacheKey = `album:${albumId}`;
      const cached = artistCache.get(cacheKey);
      if (cached) return withEdgeCache(request, cached);

      const res = await fetch(
        `https://www.jiosaavn.com/api.php?__call=content.getAlbumDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&albumid=${encodeURIComponent(albumId)}`,
        { headers: SAAVN_HEADERS, signal: AbortSignal.timeout(3500) }
      );
      const data = res.ok ? await res.json().catch(() => null) : null;
      const list = Array.isArray(data?.list) ? data.list : Array.isArray(data?.songs) ? data.songs : [];
      const tracks = list.map(parseSaavnSong).filter(Boolean);
      const payload = { tracks };
      if (tracks.length > 0) artistCache.set(cacheKey, payload);
      return withEdgeCache(request, payload);
    }

    // 2. Artist search mode
    if (query && !artistId && !artistName) {
      const cacheKey = `search:${query.toLowerCase()}`;
      const cached = artistCache.get(cacheKey);
      if (cached) return withEdgeCache(request, cached);

      const artists = await searchSaavnArtists(query);
      const payload = { artists };
      if (artists.length > 0) artistCache.set(cacheKey, payload);
      return withEdgeCache(request, payload);
    }

    // 3. Full Artist Profile mode
    let targetId = artistId;
    if (!targetId && artistName) {
      const matched = await searchSaavnArtists(artistName);
      if (matched.length > 0) {
        const exact = matched.find((m) => m.name.toLowerCase() === artistName.toLowerCase());
        targetId = (exact || matched[0]).id;
      }
    }

    if (!targetId) {
      return withCors(request, NextResponse.json({ profile: null }, { status: 404 }));
    }

    const cacheKey = `profile:${targetId}:p${page}`;
    const cached = artistCache.get(cacheKey);
    if (cached) return withEdgeCache(request, cached);

    const nSong = page === 0 ? 28 : 40;
    const wikiPrefetchPromise = page === 0 && artistName ? fetchWikiArtistBio(artistName) : Promise.resolve(null);
    const [detailRes, prefetchedWiki] = await Promise.all([
      fetch(
        `https://www.jiosaavn.com/api.php?__call=artist.getArtistPageDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&artistId=${encodeURIComponent(
          targetId
        )}&n_song=${nSong}&n_album=16&page=${page}`,
        { headers: SAAVN_HEADERS, signal: AbortSignal.timeout(4000) }
      ),
      wikiPrefetchPromise,
    ]);
    const data = detailRes.ok ? await detailRes.json().catch(() => null) : null;
    if (!data || !data.name) {
      return withCors(request, NextResponse.json({ profile: null }, { status: 404 }));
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

    const payload = { profile };
    artistCache.set(cacheKey, payload);
    return withEdgeCache(request, payload);
  } catch (err) {
    console.error('[API] GET /api/artist error:', err);
    return withCors(request, NextResponse.json({ profile: null, error: 'Artist lookup failed.' }, { status: 500 }));
  }
}
