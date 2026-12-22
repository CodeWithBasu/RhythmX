import { cleanTrackMetadata } from './metadata-cleaner';

export interface RankableTrack {
  id?: string;
  _id?: string;
  title: string;
  artist?: string;
  url?: string;
  imageUrl?: string | null;
  language?: string;
  mood?: string | null;
  duration?: number;
  likesCount?: number;
  isExternal?: boolean;
  source?: string;
  matchedLyric?: string | null;
  lyricScore?: number;
}

const EXPLICIT_VARIANT_QUERY_REGEX =
  /\b(remix|rmx|relight|rework|flip|bootleg|club mix|lofi|lo-fi|slow|slowed|reverb|sped up|nightcore|8d|bass boosted|cover|karaoke|instrumental|acoustic|unplugged|live|reprise|mashup|jhankar|trap|drill|phonk|dj|female version|male version|female|male|sad version|dialogue|vocals|a cappella|version|edit|status|ringtone)\b/i;

const SPAM_DERIVATIVE_REGEX =
  /\b(cover|cover of|relight|slowed|slow(?:ed)?\s*(?:\+|and|&)\s*reverb|reverb|reverbs?|reverb[ed]*|lofi|lo-fi|sped up|nightcore|8d|bass boosted|karaoke|instrumental|mashup|jhankar|trap mix|drill mix|phonk|dj\s+mix|dj\s+remix|dj\s+version|female version|male version|female reply|reply version|sad version|dialogue|edit audio|whatsapp status|status video|ringtone|bgm|tribute|parody|chipmunk|sped|8d audio|full album|nonstop|jukebox)\b/i;

const OFFICIAL_ALT_VERSION_REGEX =
  /\b(remix|rmx|club mix|rework|flip|bootleg|acoustic|unplugged|live|reprise|radio edit|extended mix|extended version|vocals|a cappella|different version|version|kannada version|tamil version|telugu version|malayalam version|hindi version|english version|punjabi version|odia version|oriya version|bengali version|bhojpuri version|duet version|solo version|film version|movie version|album version|club version)\b/i;

const SOUNDTRACK_SUFFIX_REGEX =
  /\s*[\[(](?:from\s+["'“”]?[^)\]]+["'“”]?|original motion picture soundtrack|ost|motion picture|title track|featured in[^)\]]*)[\])]/gi;

const SUSPICIOUS_REUPLOADER_REGEX =
  /\b(slow hindi|tuneit|lofi|lo-fi|reverb|slowvii|luckymuzzic|sirchox|alone lofi|echo vibe|also holic|dj remix|dj\s+[a-z]+|ringtone|karaoke|covers?|mashup|status|8d\s+audio|nightcore|sped\s+up)\b/i;

export function decodeHtmlText(input: string): string {
  return String(input || '')
    .replace(/&amp;/g, '&')
    .replace(/&quot;/g, '"')
    .replace(/&#039;|&apos;|&#39;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .trim();
}

export function normalizeSearchTokens(input: string): string[] {
  const clean = decodeHtmlText(input)
    .normalize('NFKD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, ' ')
    .trim();
  if (!clean) return [];
  return clean.split(/\s+/).filter(Boolean);
}

export function extractCanonicalBaseTitle(rawTitle: string, rawArtist = ''): string {
  const withoutSoundtrack = decodeHtmlText(rawTitle).replace(SOUNDTRACK_SUFFIX_REGEX, ' ');
  const cleaned = cleanTrackMetadata(withoutSoundtrack, decodeHtmlText(rawArtist));
  return normalizeSearchTokens(cleaned.cleanTitle).join(' ');
}

export function extractPrimaryArtistKey(rawTitle: string, rawArtist = ''): string {
  const cleaned = cleanTrackMetadata(decodeHtmlText(rawTitle), decodeHtmlText(rawArtist));
  const firstArtist = (cleaned.primaryArtist || cleaned.cleanArtist || '')
    .split(/[&,]/)[0]
    .trim();
  const tokens = normalizeSearchTokens(firstArtist);
  return tokens.slice(0, 2).join(' ');
}

export function classifyDerivativeLevel(title: string, artist = ''): 'original' | 'official_alt' | 'derivative' {
  const safeTitle = decodeHtmlText(title);
  const safeArtist = decodeHtmlText(artist);
  if (SPAM_DERIVATIVE_REGEX.test(safeTitle) || SUSPICIOUS_REUPLOADER_REGEX.test(safeArtist)) {
    return 'derivative';
  }
  const cleaned = cleanTrackMetadata(safeTitle, safeArtist);
  if (cleaned.version) {
    if (
      cleaned.version.type === 'COVER' ||
      cleaned.version.type === 'SLOWED' ||
      cleaned.version.type === 'SPED_UP' ||
      cleaned.version.type === 'INSTRUMENTAL'
    ) {
      return 'derivative';
    }
    return 'official_alt';
  }
  if (OFFICIAL_ALT_VERSION_REGEX.test(safeTitle)) {
    return 'official_alt';
  }
  return 'original';
}

export function queryExplicitlyWantsVariant(query: string): boolean {
  return EXPLICIT_VARIANT_QUERY_REGEX.test(decodeHtmlText(query));
}

export function scoreTrackRelevance<T extends RankableTrack>(track: T, rawQuery: string): number {
  const cleanTitle = decodeHtmlText(track.title || '');
  const cleanArtist = decodeHtmlText(track.artist || '');
  const baseTitle = extractCanonicalBaseTitle(cleanTitle, cleanArtist);
  const titleTokens = normalizeSearchTokens(cleanTitle);
  const baseTitleTokens = normalizeSearchTokens(baseTitle);
  const artistTokens = normalizeSearchTokens(cleanArtist);
  const queryTokens = normalizeSearchTokens(rawQuery);
  const wantsVariant = queryExplicitlyWantsVariant(rawQuery);
  const derivLevel = classifyDerivativeLevel(cleanTitle, cleanArtist);

  let score = 0;

  if (!track.isExternal) {
    score += 25;
  }

  if (derivLevel === 'original') {
    score += 240;
  } else if (derivLevel === 'official_alt') {
    score += wantsVariant ? 120 : -180;
  } else {
    score += wantsVariant ? 80 : -460;
  }

  if (track.imageUrl) score += 15;

  if (queryTokens.length === 0) {
    return score;
  }

  const queryJoined = queryTokens.join(' ');
  const fullTitleNorm = titleTokens.join(' ');
  const titleSet = new Set(titleTokens);
  const artistSet = new Set(artistTokens);

  if (baseTitle === queryJoined || fullTitleNorm === queryJoined) {
    score += 360;
  } else if (baseTitleTokens.length > 0 && baseTitleTokens.every((t) => queryTokens.includes(t))) {
    // Query starts with or contains full song title plus artist tokens (e.g. "Alfaaz Hamza Malik")
    score += 270;
  } else if (baseTitle.startsWith(queryJoined) || fullTitleNorm.startsWith(queryJoined)) {
    score += 190;
  }

  let matchedTitleTokens = 0;
  let matchedArtistTokens = 0;
  for (const qt of queryTokens) {
    if (titleSet.has(qt) || titleTokens.some((tt) => tt.startsWith(qt))) {
      matchedTitleTokens += 1;
    } else if (artistSet.has(qt) || artistTokens.some((at) => at.startsWith(qt))) {
      matchedArtistTokens += 1;
    }
  }

  const hasLyricBoost = typeof track.lyricScore === 'number' && track.lyricScore > 0;
  if (hasLyricBoost) {
    score += track.lyricScore!;
  } else if (track.matchedLyric) {
    score += 1400;
  }

  score += matchedTitleTokens * 65;
  score += matchedArtistTokens * 85;

  if (matchedTitleTokens === 0 && matchedArtistTokens === 0 && !hasLyricBoost && !track.matchedLyric) {
    score -= 220;
  } else if (matchedTitleTokens > 0 && matchedArtistTokens > 0) {
    score += 130;
  }

  if (wantsVariant) {
    for (const qt of queryTokens) {
      if (EXPLICIT_VARIANT_QUERY_REGEX.test(qt) && titleSet.has(qt)) {
        score += 180;
      }
    }
  }

  // Prefer cleaner shorter canonical titles on exact ties (e.g. "Raanjhan" over "Raanjhan (From ...)")
  score -= Math.min(40, Math.floor(cleanTitle.length / 4));

  return score;
}

function extractArtistTokenSet(rawTitle: string, rawArtist = ''): Set<string> {
  const cleaned = cleanTrackMetadata(decodeHtmlText(rawTitle), decodeHtmlText(rawArtist));
  const combined = [cleaned.primaryArtist, cleaned.cleanArtist, ...cleaned.featuredArtists].join(' ');
  return new Set(normalizeSearchTokens(combined).filter((tok) => tok.length >= 2));
}

function tracksShareSameArtist(a: Set<string>, b: Set<string>): boolean {
  if (a.size === 0 || b.size === 0) return a.size === b.size;
  for (const tok of a) {
    if (b.has(tok)) return true;
  }
  return false;
}

/**
 * Ranks tracks original-first, collapses duplicate/soundtrack copies sharing the same
 * canonical base title + overlapping artist tokens, and filters unsolicited covers/slowed/mashup
 * clutter when genuine originals match the query.
 */
export function rankAndDeduplicateTracks<T extends RankableTrack>(
  tracks: T[],
  rawQuery = '',
  limit = tracks.length || 24
): T[] {
  const wantsVariant = queryExplicitlyWantsVariant(rawQuery);
  const scored = tracks.map((track, idx) => ({
    track,
    idx,
    level: classifyDerivativeLevel(track.title || '', track.artist || ''),
    score: scoreTrackRelevance(track, rawQuery),
  }));

  scored.sort((a, b) => {
    if (b.score !== a.score) return b.score - a.score;
    return a.idx - b.idx;
  });

  const hasOriginal = scored.some((item) => item.level === 'original' && item.score > 150);
  const hasQuery = rawQuery.trim().length > 0;
  const queryTokens = normalizeSearchTokens(rawQuery);

  const deduped: T[] = [];
  const seenUrls = new Set<string>();
  const acceptedOriginalsByBase = new Map<string, Set<string>[]>();
  const seenVariantKeys = new Set<string>();

  for (const item of scored) {
    // Keep strictly original studio tracks across Hindi, English, Punjabi, Odia unless user explicitly asks for a variant
    if (!wantsVariant && hasOriginal && item.level !== 'original') {
      continue;
    }
    // Also drop derivatives during default browse feeds
    if (!hasQuery && item.level === 'derivative') {
      continue;
    }
    // Drop irrelevant filler tracks that match neither title, artist, nor lyric when user typed a real query
    if (hasQuery && queryTokens.length > 0 && hasOriginal && item.score < 120) {
      continue;
    }

    const urlKey = (item.track.url || '').trim().toLowerCase();
    if (urlKey && seenUrls.has(urlKey)) continue;

    const baseTitle = extractCanonicalBaseTitle(item.track.title || '', item.track.artist || '');
    const artistTokens = extractArtistTokenSet(item.track.title || '', item.track.artist || '');

    if (item.level === 'original' && baseTitle) {
      const priorArtists = acceptedOriginalsByBase.get(baseTitle) || [];
      if (priorArtists.some((prevSet) => tracksShareSameArtist(prevSet, artistTokens))) {
        continue;
      }
      priorArtists.push(artistTokens);
      acceptedOriginalsByBase.set(baseTitle, priorArtists);
    } else if (baseTitle) {
      const variantTitleNorm = normalizeSearchTokens(item.track.title || '').join(' ');
      const variantKey = `${variantTitleNorm}::${extractPrimaryArtistKey(item.track.title || '', item.track.artist || '')}`;
      if (seenVariantKeys.has(variantKey)) continue;
      seenVariantKeys.add(variantKey);
    }

    if (urlKey) seenUrls.add(urlKey);
    deduped.push(item.track);

    if (deduped.length >= limit) break;
  }

  return deduped;
}

function hashSeedString(input: string): number {
  let hash = 2166136261;
  for (let i = 0; i < input.length; i += 1) {
    hash ^= input.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  return hash >>> 0;
}

function mulberry32(seed: number): () => number {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function seededShuffle<T>(items: T[], seed: number): T[] {
  const copy = [...items];
  const rand = mulberry32(seed);
  for (let i = copy.length - 1; i > 0; i -= 1) {
    const j = Math.floor(rand() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
}

/**
 * Lightly spaces out consecutive tracks by the same primary artist while preserving randomized mix feel.
 */
function spreadConsecutiveArtists<T extends RankableTrack>(items: T[]): T[] {
  if (items.length <= 2) return items;
  const remaining = [...items];
  const out: T[] = [];
  let lastArtist = '';
  while (remaining.length > 0) {
    const idx = remaining.findIndex((item) => {
      const key = extractPrimaryArtistKey(item.title || '', item.artist || '');
      return !lastArtist || !key || key !== lastArtist;
    });
    const pickedIdx = idx >= 0 ? idx : 0;
    const picked = remaining.splice(pickedIdx, 1)[0];
    out.push(picked);
    lastArtist = extractPrimaryArtistKey(picked.title || '', picked.artist || '');
  }
  return out;
}

export function buildRotatingShelf<T extends RankableTrack>(
  tracks: T[],
  seed: number,
  salt = ''
): T[] {
  if (tracks.length <= 1) return [...tracks];
  const seen = new Set<string>();
  const unique: T[] = [];
  for (const t of tracks) {
    const key = String(t.id || t._id || t.url || t.title || '').trim().toLowerCase();
    if (!key || seen.has(key)) continue;
    seen.add(key);
    unique.push(t);
  }
  const combinedSeed = (Math.floor(seed) ^ hashSeedString(salt)) >>> 0;
  return spreadConsecutiveArtists(seededShuffle(unique, combinedSeed));
}

/**
 * Selects a curated, rotating 15-20 track showcase (`targetCount = 18`) from the newest/trending
 * catalog tier blended with a few fresh catalog surprises so the hero carousel rotates every cycle.
 */
export function buildTrendingCarouselTracks<T extends RankableTrack & { createdAt?: string | number | Date }>(
  tracks: T[],
  seed: number,
  targetCount = 18
): T[] {
  if (tracks.length === 0) return [];
  const safeTarget = Math.min(tracks.length, Math.max(15, Math.min(20, targetCount)));
  const seen = new Set<string>();
  const unique: T[] = [];
  for (const t of tracks) {
    const key = String(t.id || t._id || t.url || t.title || '').trim().toLowerCase();
    if (!key || seen.has(key)) continue;
    seen.add(key);
    unique.push(t);
  }
  // Favor recently added / high-likes tracks + artwork-backed originals in the trending pool
  const prioritized = [...unique].sort((a, b) => {
    const bLikes = Number(b.likesCount || 0);
    const aLikes = Number(a.likesCount || 0);
    const bTime = b.createdAt ? new Date(b.createdAt).getTime() || 0 : 0;
    const aTime = a.createdAt ? new Date(a.createdAt).getTime() || 0 : 0;
    const bArt = b.imageUrl ? 1 : 0;
    const aArt = a.imageUrl ? 1 : 0;
    if (bArt !== aArt) return bArt - aArt;
    if (bTime !== aTime) return bTime - aTime;
    return bLikes - aLikes;
  });

  const trendingTierSize = Math.min(prioritized.length, Math.max(safeTarget + 18, Math.ceil(prioritized.length * 0.55)));
  const trendingTier = prioritized.slice(0, trendingTierSize);
  const discoveryTail = prioritized.slice(trendingTierSize);

  const mixedMain = seededShuffle(trendingTier, (seed ^ 0x9e3779b9) >>> 0);
  const surpriseTail = seededShuffle(discoveryTail, (seed ^ 0x517cc1b7) >>> 0).slice(
    0,
    Math.min(5, Math.max(0, Math.floor(safeTarget / 4)))
  );

  const candidatePool = [
    ...mixedMain.slice(0, Math.max(0, safeTarget - surpriseTail.length)),
    ...surpriseTail,
    ...mixedMain.slice(Math.max(0, safeTarget - surpriseTail.length)),
  ];

  return spreadConsecutiveArtists(candidatePool).slice(0, safeTarget);
}
