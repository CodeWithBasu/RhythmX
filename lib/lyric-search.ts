import { LRUCache } from 'lru-cache';
import clientPromise from './mongodb';
import { cleanTrackMetadata } from './metadata-cleaner';
import { runSingleFlight } from './security';
import {
  decodeHtmlText,
  extractCanonicalBaseTitle,
  normalizeSearchTokens,
  queryExplicitlyWantsVariant,
  type RankableTrack,
} from './track-ranking';

export interface LyricSongCandidate {
  title: string;
  artist: string;
  searchQuery: string;
  matchedLine: string | null;
  source: 'lyrics_index' | 'ytmusic' | 'youtube' | 'itunes';
  votes: number;
  rankScore: number;
}

interface IndexedLyricDoc {
  key: string;
  title: string;
  artist: string;
  plainText: string;
  lines: string[];
  updatedAt: Date;
}

const lyricCandidateCache = new LRUCache<string, LyricSongCandidate[]>({
  max: 600,
  ttl: 1000 * 60 * 25,
});

const inflightLyricLookups = new Map<string, Promise<LyricSongCandidate[]>>();
let lyricIndexReadyPromise: Promise<void> | null = null;

const LYRIC_HINT_REGEX = /\b(lyrics?|line|lines|song\s+that\s+goes|which\s+song|konsa\s+gana|kaunsa\s+gana)\b/i;

const KNOWN_GENERIC_CHANNELS = new Set([
  'vevo',
  't-series',
  'tseries',
  't-series apna punjab',
  'sony music india',
  'sony music',
  'zee music company',
  'tips official',
  'yrf',
  'saregama music',
  'speed records',
  'sidharth music',
  '7clouds',
  '7clouds indie',
  'lyrical bam hindi',
  'musicroo',
  'music god',
  'unknown artist',
]);

const VIDEO_NOISE_REGEX =
  /\b(full\s+(?:video\s+|audio\s+)?song|official\s+(?:music\s+)?(?:video|audio|lyric(?:al)?)|lyric(?:al)?(?:\s+video|\s+song)?|video\s+song|audio\s+song|romantic\s+film\s+song|film\s+song|(?:new\s+)?heart\s+touching(?:\s+(?:video|song|love\s+song))?|(?:latest|new|sad|romantic|superhit|hit|evergreen|best|old)\s+(?:punjabi|hindi|odia|english|love|sad)\s+songs?(?:\s+\d{4})?|bonus\s+track|title\s+track|status\s+video|whatsapp\s+status|with\s+lyrics?|hd\s+video|4k\s+video|8k|320kbps|ft\.?|feat\.?)\b/gi;

const SPAM_UPLOAD_REGEX =
  /\b(slowed|reverb|lofi|lo-fi|sped\s+up|nightcore|8d|karaoke|instrumental|chipmunk|ringtone|mashup|parody|cover\s+by|female\s+reply|whatsapp\s+status)\b/i;

function escapeRegExp(input: string): string {
  return input.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function getAllScriptWords(input: string): string[] {
  return decodeHtmlText(input)
    .normalize('NFKC')
    .replace(/[.,/#!$%^&*;:{}=\-_`~()[\]"'“”‘’|।•?\\+<>]/g, ' ')
    .trim()
    .split(/\s+/)
    .filter(Boolean);
}

/**
 * Queries with >= 4 words, long phrases, or explicit "lyrics" hints benefit from
 * running middle-lyric resolution immediately in parallel with Saavn/MongoDB.
 */
export function shouldEagerlyResolveLyrics(rawQuery: string): boolean {
  const clean = decodeHtmlText(rawQuery).trim();
  if (clean.length < 6) return false;
  if (LYRIC_HINT_REGEX.test(clean)) return true;
  const words = getAllScriptWords(clean);
  return words.length >= 4 || clean.length >= 24;
}

/**
 * Returns true if the already-fetched title/artist matches cover the vast majority
 * of the user's query tokens directly (so we don't fire unnecessary external calls).
 */
export function hasStrongTitleOrArtistMatch<T extends RankableTrack>(
  tracks: T[],
  rawQuery: string
): boolean {
  const queryTokens = normalizeSearchTokens(rawQuery).filter((t) => t.length >= 2);
  if (queryTokens.length === 0) return true;
  if (queryTokens.length === 1) return tracks.length > 0;

  // Treat 4+ word queries carefully: check if an original track matches almost every query word.
  const threshold = queryTokens.length <= 3 ? 0.99 : 0.78;
  for (const track of tracks.slice(0, 12)) {
    const titleTokens = normalizeSearchTokens(track.title || '');
    const artistTokens = normalizeSearchTokens(track.artist || '');
    const combinedSet = new Set([...titleTokens, ...artistTokens]);
    const combinedArr = [...titleTokens, ...artistTokens];
    let matched = 0;
    for (const qt of queryTokens) {
      if (combinedSet.has(qt) || combinedArr.some((ct) => ct.startsWith(qt))) {
        matched += 1;
      }
    }
    if (matched / queryTokens.length >= threshold) {
      return true;
    }
  }
  return false;
}

/**
 * Strips LRC timestamps and finds the closest matching lyric line for snippet UI display.
 */
export function extractMatchingLyricLine(lyricText: string, rawQuery: string): string | null {
  const queryTokens = normalizeSearchTokens(rawQuery).filter((t) => t.length >= 2);
  if (queryTokens.length === 0 || !lyricText) return null;

  const lines = lyricText
    .split(/\r?\n/)
    .map((line) => line.replace(/\[[^\]]{1,24}\]/g, '').trim())
    .filter((line) => line.length >= 4 && !/^(ar|ti|al|by|length|offset):/i.test(line));

  let bestLine: string | null = null;
  let bestScore = 0;

  for (let i = 0; i < lines.length; i += 1) {
    const cur = lines[i];
    const twoLine = i + 1 < lines.length ? `${cur} ${lines[i + 1]}` : cur;

    for (const sample of [cur, twoLine]) {
      const sampleTokens = normalizeSearchTokens(sample);
      if (sampleTokens.length === 0) continue;
      const sampleSet = new Set(sampleTokens);
      let hits = 0;
      for (const qt of queryTokens) {
        if (sampleSet.has(qt) || sampleTokens.some((st) => st.startsWith(qt) || qt.startsWith(st))) {
          hits += 1;
        }
      }
      const ratio = hits / queryTokens.length;
      // Prefer exact single-line hit over combined two-line hit on ties
      const effective = ratio + (sample === cur ? 0.05 : 0);
      if (hits >= Math.min(2, queryTokens.length) && ratio >= 0.5 && effective > bestScore) {
        bestScore = effective;
        bestLine = cur.length > 88 ? `${cur.slice(0, 85).trim()}...` : cur;
      }
    }
  }

  return bestLine;
}

function isEchoingRawQuery(candidateText: string, rawQuery: string): boolean {
  const candTokens = normalizeSearchTokens(candidateText).filter((t) => t.length >= 2);
  const queryTokens = normalizeSearchTokens(rawQuery).filter((t) => t.length >= 2);
  if (queryTokens.length < 4 || candTokens.length < 5) return false;
  const querySet = new Set(queryTokens);
  let shared = 0;
  for (const tok of candTokens) {
    if (querySet.has(tok)) shared += 1;
  }
  return shared >= 4 && shared / queryTokens.length >= 0.7;
}

function cleanChannelHint(channel: string, rawQuery: string): string {
  const decoded = decodeHtmlText(channel)
    .replace(/\s*-\s*Topic$/i, '')
    .replace(/\bVEVO$/i, '')
    .trim();
  if (!decoded) return '';
  const lower = decoded.toLowerCase();
  if (
    KNOWN_GENERIC_CHANNELS.has(lower) ||
    /lyrics?|music|records|entertainment|production|kahani|कहानि|status|lofi|reverb/i.test(lower) ||
    isEchoingRawQuery(decoded, rawQuery)
  ) {
    return '';
  }
  return decoded.slice(0, 48);
}

/**
 * Converts noisy YouTube / YTMusic search results such as:
 * - "Full Song: KHAIRIYAT (BONUS TRACK) | CHHICHHORE | Sushant, Shraddha | Pritam, Arijit Singh"
 * - "Aasan Nahin Yahan  Lyrics  Arijit Singh Full Song   Jismo Ke Peeche Bhaage Ho Phirte Song Lyrics"
 * - "Narazgi (Lyrics)harsh benipal"
 * - "ନା ତମେ ମୋର । NA TAME MORA । Odia Full Lyrics Song Suresh Wadekar, Nivedita"
 * into clean `(title, artist, searchQuery)` candidates suitable for JioSaavn / MongoDB / Audius lookup.
 */
export function sanitizeYouTubeCandidate(
  rawTitle: string,
  channelOrSubtitle: string,
  rawQuery: string,
  source: LyricSongCandidate['source'],
  rankScore: number
): LyricSongCandidate | null {
  const decoded = decodeHtmlText(rawTitle).replace(/\s+/g, ' ').trim();
  if (!decoded) return null;

  const wantsVariant = queryExplicitlyWantsVariant(rawQuery);
  if (!wantsVariant && SPAM_UPLOAD_REGEX.test(decoded)) {
    return null;
  }

  // Filter out verbatim user-reupload titles that are literally the lyric sentence itself
  if (isEchoingRawQuery(decoded.split(/[|।]/)[0] || decoded, rawQuery) && !/\s-\s/.test(decoded)) {
    return null;
  }

  // Split by pipe / danda and strip generic movie/video labels
  const pipeParts = decoded
    .replace(/^(?:full\s+(?:video\s+|audio\s+)?song|official\s+(?:music\s+)?(?:video|audio|lyric(?:al)?(?:\s+video)?)|lyric(?:al)?(?:\s+video|\s+song)?|video\s+song|audio\s+song)\s*[:\-–]+\s*/i, '')
    .split(/\s*[|।]\s*/)
    .map((p) => p.trim())
    .filter(Boolean);

  // If part 0 is non-Latin (e.g. Odia/Hindi/Punjabi script) and part 1 is Romanized title (not a channel), prefer part 1 for JioSaavn compatibility
  let primarySegment = pipeParts[0] || decoded;
  const secondSegment = pipeParts[1] || '';
  if (
    /[^\u0000-\u007F]/.test(primarySegment) &&
    secondSegment &&
    /^[A-Za-z0-9\s'"&()-]+$/.test(secondSegment) &&
    !KNOWN_GENERIC_CHANNELS.has(secondSegment.toLowerCase()) &&
    !VIDEO_NOISE_REGEX.test(secondSegment) &&
    secondSegment.split(/\s+/).length <= 7
  ) {
    primarySegment = secondSegment;
  }

  // Strip prefix before colon like "Aashiqui 2: Aasan Nahin Yahan" vs keep "Narazgi: Aarsh Benipal"
  let colonArtistHint = '';
  const colonIdx = primarySegment.indexOf(':');
  if (colonIdx > 0 && colonIdx < 28) {
    const left = primarySegment.slice(0, colonIdx).trim();
    const right = primarySegment.slice(colonIdx + 1).trim();
    if (/^(full|song|lyrical|official|track|audio|video)/i.test(left)) {
      primarySegment = right;
    } else if (/^\D+\s+\d$/.test(left) || /album|movie|film|ost/i.test(left)) {
      primarySegment = right;
    } else if (right.split(/\s+/).length <= 3 && left.split(/\s+/).length <= 3) {
      // Ambiguous like "Narazgi: Aarsh Benipal" or "Chhichhore: Khairiyat Pucho"
      primarySegment = left;
      colonArtistHint = right;
    }
  }

  // Split at "(Lyrics)" / "Lyrics" marker so we separate clean title from trailing singer/lyric-echo junk
  let titleSection = primarySegment;
  let postLyricsHint = '';
  const lyricsSplit = primarySegment.match(/^(.*?)\s*(?:\(\s*lyrics?\s*\)|\[\s*lyrics?\s*\]|\blyrics?\b(?:\s+video|\s+song)?)\s*(.*)$/i);
  if (lyricsSplit && lyricsSplit[1].trim().length >= 2) {
    titleSection = lyricsSplit[1].trim();
    postLyricsHint = lyricsSplit[2]
      .replace(/\s*(?:\bfull\s+(?:video\s+|audio\s+)?song\b|\bofficial\s+(?:video|audio)\b|\bvideo\s+song\b|\bsong\s+lyrics?\b).*$/i, '')
      .replace(VIDEO_NOISE_REGEX, ' ')
      .replace(/\s+/g, ' ')
      .trim();
    if (isEchoingRawQuery(postLyricsHint, rawQuery)) {
      postLyricsHint = '';
    }
  }

  // Clean noise & metadata via shared MetadataCleaner
  titleSection = titleSection
    .replace(/\s{2,}(?:new|latest|sad|romantic|heart\s+touching|full|official|\d{4})\b.*$/i, '')
    .replace(VIDEO_NOISE_REGEX, ' ')
    .replace(/\b(19|20)\d{2}\b/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  const safeChannelHint = cleanChannelHint(channelOrSubtitle, rawQuery);
  const metaCleaned = cleanTrackMetadata(titleSection, safeChannelHint);

  let cleanTitle = metaCleaned.cleanTitle
    .replace(/\(\s*(?:bonus\s+track|from\s+[^)]+|title\s+track|full\s+song|sad\s+version|original)\s*\)/gi, '')
    .replace(/\s+/g, ' ')
    .trim();

  if (cleanTitle.length < 2 || isEchoingRawQuery(cleanTitle, rawQuery)) {
    return null;
  }

  // Extract artist hint cleanly: title-parsed artist > post-"Lyrics" singer > pipe segment > safe channel
  let artistHint = metaCleaned.primaryArtist || '';
  if (!artistHint && postLyricsHint && postLyricsHint.split(/\s+/).length <= 4) {
    artistHint = postLyricsHint;
  }
  if (!artistHint && pipeParts.length > 1) {
    const singerPart = pipeParts.find((p, idx) =>
      idx > 0 &&
      p.length >= 3 &&
      p.length <= 42 &&
      !KNOWN_GENERIC_CHANNELS.has(p.toLowerCase()) &&
      !VIDEO_NOISE_REGEX.test(p) &&
      !/\b(19|20)\d{2}\b/.test(p)
    );
    if (singerPart) {
      artistHint = singerPart.split(',')[0].trim();
    }
  }
  if (!artistHint) {
    artistHint = colonArtistHint || metaCleaned.cleanArtist || safeChannelHint;
  }
  artistHint = artistHint
    .replace(VIDEO_NOISE_REGEX, ' ')
    .replace(/\b(20\d{2}|19\d{2})\b/g, '')
    .replace(/\s+/g, ' ')
    .trim();

  if (cleanTitle.toLowerCase() === artistHint.toLowerCase()) {
    artistHint = '';
  }

  const titleWords = getAllScriptWords(cleanTitle).slice(0, 6);
  const artistWords = artistHint ? getAllScriptWords(artistHint).slice(0, 3) : [];
  const searchQuery = [...titleWords, ...artistWords].join(' ').trim();
  if (!searchQuery) return null;

  return {
    title: cleanTitle,
    artist: artistHint,
    searchQuery,
    matchedLine: null,
    source,
    votes: 1,
    rankScore,
  };
}

function collectInnertubeNodes(
  node: unknown,
  results: { title: string; subtitle: string; weight: number }[],
  depth = 0
) {
  if (!node || typeof node !== 'object' || depth > 20 || results.length >= 28) return;

  if (Array.isArray(node)) {
    for (const item of node) {
      collectInnertubeNodes(item, results, depth + 1);
      if (results.length >= 28) break;
    }
    return;
  }

  const obj = node as Record<string, any>;

  // YouTube Music top result card
  if (obj.musicCardShelfRenderer) {
    const card = obj.musicCardShelfRenderer;
    const title = card.title?.runs?.map((r: any) => r?.text || '').join('').trim() || '';
    const subtitle = card.subtitle?.runs?.map((r: any) => r?.text || '').join('').trim() || '';
    if (title) {
      results.push({ title, subtitle, weight: 120 });
    }
  }

  // YouTube Music shelf item
  if (obj.musicResponsiveListItemRenderer?.flexColumns) {
    const cols = obj.musicResponsiveListItemRenderer.flexColumns as any[];
    const title = cols[0]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs
      ?.map((r: any) => r?.text || '')
      .join('')
      .trim() || '';
    const subtitle = cols[1]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs
      ?.map((r: any) => r?.text || '')
      .join('')
      .trim() || '';
    if (title) {
      results.push({ title, subtitle, weight: 95 - results.length * 4 });
    }
  }

  // Standard YouTube WEB video result
  if (obj.videoRenderer) {
    const vr = obj.videoRenderer;
    const title = vr.title?.runs?.map((r: any) => r?.text || '').join('').trim() || '';
    const channel =
      vr.ownerText?.runs?.map((r: any) => r?.text || '').join('').trim() ||
      vr.longBylineText?.runs?.map((r: any) => r?.text || '').join('').trim() ||
      '';
    if (title) {
      results.push({ title, subtitle: channel, weight: 90 - results.length * 4 });
    }
  }

  for (const val of Object.values(obj)) {
    if (val && typeof val === 'object') {
      collectInnertubeNodes(val, results, depth + 1);
      if (results.length >= 28) break;
    }
  }
}

async function queryYouTubeMusicCandidates(rawQuery: string): Promise<LyricSongCandidate[]> {
  try {
    const res = await fetch('https://music.youtube.com/youtubei/v1/search?prettyPrint=false', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
        Origin: 'https://music.youtube.com',
        Referer: 'https://music.youtube.com/',
      },
      body: JSON.stringify({
        context: {
          client: {
            clientName: 'WEB_REMIX',
            clientVersion: '1.20241120.01.00',
            hl: 'en',
            gl: 'IN',
          },
        },
        query: rawQuery,
      }),
      signal: AbortSignal.timeout(5500),
    });
    if (!res.ok) return [];
    const data = await res.json();
    const collected: { title: string; subtitle: string; weight: number }[] = [];
    collectInnertubeNodes(data, collected);

    const out: LyricSongCandidate[] = [];
    for (const item of collected) {
      if (/^(Artist|Podcast|Profile)\s*•/i.test(item.subtitle)) continue;
      let artistHint = '';
      if (item.subtitle.includes('•')) {
        const parts = item.subtitle.split('•').map((s) => s.trim()).filter(Boolean);
        const typeToken = parts[0] || '';
        const typeBonus = /^song$/i.test(typeToken) ? 25 : 0;
        artistHint =
          parts.find(
            (p) =>
              !/^(song|video|single|album|ep|episode|podcast|playlist|artist)$/i.test(p) &&
              !/^\d+:\d+$/.test(p) &&
              !/\bviews?\b/i.test(p) &&
              !/\bmonthly\s+audience\b/i.test(p) &&
              !/\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\b/i.test(p)
          ) || '';
        const cleaned = sanitizeYouTubeCandidate(
          item.title,
          artistHint,
          rawQuery,
          'ytmusic',
          item.weight + typeBonus
        );
        if (cleaned) out.push(cleaned);
        if (out.length >= 6) break;
        continue;
      } else {
        artistHint = item.subtitle;
      }
      const cleaned = sanitizeYouTubeCandidate(item.title, artistHint, rawQuery, 'ytmusic', item.weight);
      if (cleaned) out.push(cleaned);
      if (out.length >= 6) break;
    }
    return out;
  } catch {
    return [];
  }
}

async function queryYouTubeWebCandidates(rawQuery: string): Promise<LyricSongCandidate[]> {
  try {
    const queryWithLyrics = LYRIC_HINT_REGEX.test(rawQuery) ? rawQuery : `${rawQuery} song lyrics`;
    const res = await fetch('https://www.youtube.com/youtubei/v1/search?prettyPrint=false', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
        Origin: 'https://www.youtube.com',
        Referer: 'https://www.youtube.com/',
      },
      body: JSON.stringify({
        context: {
          client: {
            clientName: 'WEB',
            clientVersion: '2.20241120.01.00',
            hl: 'en',
            gl: 'IN',
          },
        },
        query: queryWithLyrics,
      }),
      signal: AbortSignal.timeout(5500),
    });
    if (!res.ok) return [];
    const data = await res.json();
    const collected: { title: string; subtitle: string; weight: number }[] = [];
    collectInnertubeNodes(data, collected);

    const out: LyricSongCandidate[] = [];
    for (const item of collected) {
      const cleaned = sanitizeYouTubeCandidate(item.title, item.subtitle, rawQuery, 'youtube', item.weight);
      if (cleaned) out.push(cleaned);
      if (out.length >= 6) break;
    }
    return out;
  } catch {
    return [];
  }
}

async function queryItunesLyricCandidates(rawQuery: string): Promise<LyricSongCandidate[]> {
  try {
    const url = `https://itunes.apple.com/search?term=${encodeURIComponent(rawQuery)}&country=IN&media=music&entity=song&limit=5`;
    const res = await fetch(url, {
      headers: { 'User-Agent': 'RhythmX-Server/2.3' },
      signal: AbortSignal.timeout(3000),
    });
    if (!res.ok) return [];
    const data = await res.json();
    if (!Array.isArray(data?.results)) return [];

    return data.results
      .map((item: any, idx: number): LyricSongCandidate | null => {
        const cleaned = cleanTrackMetadata(
          decodeHtmlText(item?.trackName || ''),
          decodeHtmlText(item?.artistName || '')
        );
        if (!cleaned.cleanTitle || cleaned.cleanTitle.length < 2) return null;
        const primary = cleaned.primaryArtist || cleaned.cleanArtist;
        return {
          title: cleaned.cleanTitle,
          artist: primary,
          searchQuery: `${cleaned.cleanTitle} ${primary}`.trim(),
          matchedLine: null,
          source: 'itunes',
          votes: 1,
          rankScore: 80 - idx * 6,
        };
      })
      .filter((c: LyricSongCandidate | null): c is LyricSongCandidate => Boolean(c));
  } catch {
    return [];
  }
}

async function ensureLyricIndex() {
  if (!lyricIndexReadyPromise) {
    lyricIndexReadyPromise = clientPromise
      .then((client) =>
        client
          .db('RhythmX')
          .collection<IndexedLyricDoc>('lyrics_index')
          .createIndexes([
            { key: { key: 1 }, unique: true },
            { key: { plainText: 'text', title: 'text', artist: 'text' }, name: 'lyrics_text_idx' },
          ])
      )
      .then(() => undefined)
      .catch(() => {
        lyricIndexReadyPromise = null;
      });
  }
  return lyricIndexReadyPromise;
}

/**
 * Indexes verified fetched lyrics in MongoDB asynchronously so repeated searches
 * on any line in those songs resolve instantaneously with exact snippet lines.
 */
export async function indexTrackLyrics(params: {
  title: string;
  artist: string;
  syncedLyrics?: string | null;
  plainLyrics?: string | null;
}): Promise<void> {
  const cleaned = cleanTrackMetadata(params.title, params.artist);
  const title = cleaned.cleanTitle || params.title.trim();
  const artist = cleaned.primaryArtist || cleaned.cleanArtist || params.artist.trim();
  if (!title) return;

  const rawText = (params.syncedLyrics || params.plainLyrics || '').trim();
  if (rawText.length < 20) return;

  const lines = rawText
    .split(/\r?\n/)
    .map((l) => l.replace(/\[[^\]]{1,24}\]/g, '').trim())
    .filter((l) => l.length >= 3 && !/^(ar|ti|al|by|length|offset):/i.test(l))
    .slice(0, 140);

  if (lines.length === 0) return;
  const plainText = lines.join('\n').slice(0, 16000);
  const key = `${normalizeSearchTokens(title).join(' ')}::${normalizeSearchTokens(artist).slice(0, 2).join(' ')}`;
  if (!key || key === '::') return;

  try {
    const client = await clientPromise;
    await ensureLyricIndex();
    await client
      .db('RhythmX')
      .collection<IndexedLyricDoc>('lyrics_index')
      .updateOne(
        { key },
        {
          $set: {
            key,
            title,
            artist,
            plainText,
            lines,
            updatedAt: new Date(),
          },
        },
        { upsert: true }
      );
  } catch {
    // Non-critical background indexing failure should never block playback/lyrics delivery
  }
}

async function queryMongoLyricIndex(rawQuery: string): Promise<LyricSongCandidate[]> {
  const cleanWords = getAllScriptWords(rawQuery)
    .filter((w) => w.length >= 2)
    .slice(0, 6);
  if (cleanWords.length < 2) return [];

  try {
    const client = await clientPromise;
    const col = client.db('RhythmX').collection<IndexedLyricDoc>('lyrics_index');
    const docs = await col
      .find(
        { $text: { $search: cleanWords.join(' ') } },
        {
          projection: { title: 1, artist: 1, plainText: 1, score: { $meta: 'textScore' } },
          sort: { score: { $meta: 'textScore' } },
          maxTimeMS: 2000,
        }
      )
      .limit(8)
      .toArray();

    return docs
      .map((doc, idx): LyricSongCandidate | null => {
        const matchedLine = extractMatchingLyricLine(doc.plainText, rawQuery);
        if (!matchedLine) return null;
        return {
          title: doc.title,
          artist: doc.artist,
          searchQuery: `${doc.title} ${doc.artist}`.trim(),
          matchedLine,
          source: 'lyrics_index',
          votes: 3,
          rankScore: 165 - idx * 10,
        };
      })
      .filter((c: LyricSongCandidate | null): c is LyricSongCandidate => Boolean(c));
  } catch {
    return [];
  }
}

/**
 * Resolves middle lyrics, hummed lines, and regional phrases (Hindi, Odia, English, Punjabi)
 * into clean deduplicated `(title, artist)` search candidates ranked by consensus.
 */
export async function resolveLyricCandidates(
  rawQuery: string,
  limit = 4
): Promise<LyricSongCandidate[]> {
  const clean = decodeHtmlText(rawQuery).replace(/\s+/g, ' ').trim();
  if (clean.length < 5) return [];

  const cacheKey = normalizeSearchTokens(clean).join(' ') || clean.toLowerCase();
  const cached = lyricCandidateCache.get(cacheKey);
  if (cached) return cached.slice(0, limit);

  return runSingleFlight(inflightLyricLookups, cacheKey, async () => {
    const [mongoRes, ytMusicRes, itunesRes] = await Promise.allSettled([
      queryMongoLyricIndex(clean),
      queryYouTubeMusicCandidates(clean),
      queryItunesLyricCandidates(clean),
    ]);

    let ytWebList: LyricSongCandidate[] = [];
    const fastList: LyricSongCandidate[] = [
      ...(mongoRes.status === 'fulfilled' ? mongoRes.value : []),
      ...(ytMusicRes.status === 'fulfilled' ? ytMusicRes.value : []),
      ...(itunesRes.status === 'fulfilled' ? itunesRes.value : []),
    ];

    // Only pay the slower YouTube WEB HTML/Innertube scrape cost when fast providers found zero clean candidates
    if (fastList.length === 0) {
      ytWebList = await queryYouTubeWebCandidates(clean).catch(() => []);
    }

    const all: LyricSongCandidate[] = [...fastList, ...ytWebList];

    const byBaseTitle = new Map<string, LyricSongCandidate>();
    for (const cand of all) {
      const base =
        extractCanonicalBaseTitle(cand.title, cand.artist) ||
        normalizeSearchTokens(cand.title).join(' ') ||
        getAllScriptWords(cand.title).join(' ').toLowerCase();
      const dedupeKey = base || cand.title.toLowerCase();
      if (!dedupeKey) continue;

      const existing = byBaseTitle.get(dedupeKey);
      if (!existing) {
        byBaseTitle.set(dedupeKey, { ...cand });
      } else {
        existing.votes += cand.votes;
        existing.rankScore += Math.round(cand.rankScore * 0.45);
        if (!existing.matchedLine && cand.matchedLine) {
          existing.matchedLine = cand.matchedLine;
        }
        if (!existing.artist && cand.artist) {
          existing.artist = cand.artist;
          existing.searchQuery = `${existing.title} ${existing.artist}`.trim();
        }
      }
    }

    const merged = Array.from(byBaseTitle.values())
      .sort((a, b) => {
        if (b.votes !== a.votes) return b.votes - a.votes;
        return b.rankScore - a.rankScore;
      })
      .slice(0, limit);

    lyricCandidateCache.set(cacheKey, merged, {
      ttl: merged.length > 0 ? 1000 * 60 * 25 : 1000 * 60 * 2,
    });
    return merged;
  });
}

/**
 * Verifies a playable track (from JioSaavn / MongoDB / Audius) genuinely matches a resolved lyric candidate.
 */
export function doesTrackMatchCandidate(
  track: { title?: string; artist?: string },
  cand: LyricSongCandidate
): boolean {
  let candTokens = normalizeSearchTokens(cand.title).filter((t) => t.length >= 2);
  let trackTokens = normalizeSearchTokens(
    extractCanonicalBaseTitle(track.title || '', track.artist || '') || track.title || ''
  );

  // Fallback for non-Latin scripts (Odia / Hindi / Punjabi Unicode)
  if (candTokens.length === 0) {
    candTokens = getAllScriptWords(cand.title).map((w) => w.toLowerCase());
    trackTokens = getAllScriptWords(track.title || '').map((w) => w.toLowerCase());
  }

  if (candTokens.length === 0 || trackTokens.length === 0) return false;
  const trackSet = new Set(trackTokens);

  let overlap = 0;
  for (const ct of candTokens) {
    if (trackSet.has(ct) || trackTokens.some((tt) => tt.startsWith(ct) || ct.startsWith(tt))) {
      overlap += 1;
    }
  }
  return overlap / candTokens.length >= (candTokens.length <= 2 ? 0.5 : 0.6);
}

function formatQuerySnippet(rawQuery: string): string {
  const clean = decodeHtmlText(rawQuery).replace(/\s+/g, ' ').trim();
  return clean.length > 76 ? `${clean.slice(0, 73).trim()}...` : clean;
}

/**
 * Resolves middle-lyric queries into verified playable tracks from Saavn / Audius / MongoDB
 * and attaches `lyricScore` + user-facing `matchedLyric` hints while leaving genuine title searches untouched.
 */
export async function resolveTracksForLyricQuery<T extends RankableTrack>(params: {
  rawQuery: string;
  existingPool: T[];
  eagerCandidatesPromise?: Promise<LyricSongCandidate[]> | null;
  fetchSaavn: (query: string, limit: number) => Promise<T[]>;
  fetchAudius: (query: string, limit: number) => Promise<T[]>;
  fetchCatalog?: (titleQuery: string) => Promise<T[]>;
}): Promise<T[]> {
  const clean = decodeHtmlText(params.rawQuery).replace(/\s+/g, ' ').trim();
  if (!clean) return [];

  const wordCount = getAllScriptWords(clean).length;
  const shouldFallbackForShortEmpty = wordCount === 1 && params.existingPool.length === 0 && clean.length >= 5;

  let candidates: LyricSongCandidate[] = [];
  if (params.eagerCandidatesPromise) {
    candidates = await params.eagerCandidatesPromise.catch(() => []);
  } else if (
    (wordCount >= 2 && !hasStrongTitleOrArtistMatch(params.existingPool, clean)) ||
    shouldFallbackForShortEmpty
  ) {
    candidates = await resolveLyricCandidates(clean, 4).catch(() => []);
  }

  if (candidates.length === 0) return [];

  const topCandidates = candidates.slice(0, 3);

  // Fast pass: check existing pool + query JioSaavn & RhythmX MongoDB catalog in parallel (~400-800ms total)
  const fastMatchesPerCand = await Promise.all(
    topCandidates.map(async (cand, idx): Promise<T[]> => {
      const existingMatches = params.existingPool.filter((t) => doesTrackMatchCandidate(t, cand));
      if (existingMatches.length > 0 && idx > 0) return existingMatches;

      const queries = cand.artist && cand.searchQuery !== cand.title ? [cand.searchQuery, cand.title] : [cand.searchQuery];
      const [saavnSettled, catTracks] = await Promise.all([
        Promise.allSettled(queries.map((q) => params.fetchSaavn(q, 5))),
        idx < 2 && params.fetchCatalog ? params.fetchCatalog(cand.title).catch(() => [] as T[]) : Promise.resolve([] as T[]),
      ]);
      const saavnFlat = saavnSettled.flatMap((r) => (r.status === 'fulfilled' ? r.value : []));
      const combined = [...existingMatches, ...catTracks, ...saavnFlat];
      return combined.filter((t) => doesTrackMatchCandidate(t, cand));
    })
  );

  // Only pay Audius fallback latency if fast pass yielded zero playable matches for top candidates
  const totalFastHits = fastMatchesPerCand.reduce((acc, list) => acc + list.length, 0);
  if (totalFastHits === 0 && topCandidates.length > 0) {
    const leadCand = topCandidates[0];
    const audiusExtra = await params.fetchAudius(leadCand.searchQuery, 4).catch(() => []);
    const matchingAudius = audiusExtra.filter((t) => doesTrackMatchCandidate(t, leadCand));
    if (matchingAudius.length > 0) {
      fastMatchesPerCand[0] = matchingAudius;
    }
  }

  const fallbackSnippet = formatQuerySnippet(clean);
  const perCandidateTracks = topCandidates.map((cand, idx): T[] => {
    const poolForCand = fastMatchesPerCand[idx] || [];
    if (poolForCand.length === 0) return [];
    const candArtistTokens = normalizeSearchTokens(cand.artist).filter((t) => t.length >= 2);
    const baseLyricScore = Math.max(920, 1650 - idx * 160 + Math.min(420, (cand.votes - 1) * 140));
    return poolForCand.map((track) => {
      const directTitleMatch = hasStrongTitleOrArtistMatch([track], clean);
      const showMatchedLyricBadge = !directTitleMatch || cand.source === 'lyrics_index';
      // Prefer authentic tracks matching the resolved singer over unrelated JioSaavn cover uploaders
      let artistBonus = 0;
      if (candArtistTokens.length > 0) {
        const trackMetaTokens = new Set(
          normalizeSearchTokens(`${track.artist || ''} ${track.title || ''}`)
        );
        if (candArtistTokens.some((at) => trackMetaTokens.has(at))) {
          artistBonus = 620;
        }
      }
      return {
        ...track,
        lyricScore: Math.max(track.lyricScore ?? 0, baseLyricScore + artistBonus),
        matchedLyric: showMatchedLyricBadge
          ? track.matchedLyric || cand.matchedLine || fallbackSnippet
          : track.matchedLyric ?? null,
      };
    });
  });

  return perCandidateTracks.flat();
}
