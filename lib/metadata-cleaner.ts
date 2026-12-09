/**
 * Track title & artist sanitizer adapted from Echo Music's MetadataCleaner.
 * Strips YouTube/upload junk tags (Official Video, 4K, 320kbps, - Topic, VEVO)
 * and splits combined "Artist - Title" strings so artwork & lyrics lookups hit cleanly.
 */

export type VersionType =
  | 'REMIX'
  | 'LIVE'
  | 'ACOUSTIC'
  | 'REMASTER'
  | 'INSTRUMENTAL'
  | 'COVER'
  | 'RADIO_EDIT'
  | 'EXTENDED'
  | 'SLOWED'
  | 'SPED_UP';

export interface CleanedMetadata {
  rawTitle: string;
  rawArtist: string;
  cleanTitle: string;
  primaryArtist: string;
  cleanArtist: string;
  featuredArtists: string[];
  version: { type: VersionType; label: string } | null;
  junkTags: string[];
  searchQuery: string;
}

const JUNK_PATTERNS: RegExp[] = [
  /\s*\([^()]{0,120}\b(official\s+music\s+video|official\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics\s+video|official\s+visualizer|visualizer|video|audio|mv|pv|hd|hq|4k|1080p|720p|60fps|uhd|320\s*kbps|flac|mp3|full\s+song|lyrical)\b[^()]{0,120}\)/i,
  /\s*\[[^\[\]]{0,120}\b(official\s+music\s+video|official\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics\s+video|official\s+visualizer|visualizer|video|audio|mv|pv|hd|hq|4k|1080p|720p|60fps|uhd|320\s*kbps|flac|mp3|full\s+song|lyrical)\b[^\[\]]{0,120}\]/i,
  /\s*【[^【】]{0,120}\b(official|mv|pv|video|audio|lyrics)\b[^【】]{0,120}】/i,
  /\s*「[^「」]{0,120}\b(official|mv|pv|video|audio|lyrics)\b[^「」]{0,120}」/i,
  /\s*\|.{0,120}$/,
  /\s*\/\/.{0,120}$/,
  /\s*#\w{1,40}/,
  /\s*-\s*(official|video|audio|lyrics|lyric|visualizer).{0,120}$/i,
];

const VERSION_PATTERNS: [RegExp, VersionType][] = [
  [/\b(remix|flip|bootleg|vip|re-edit|club mix|dub)\b/i, 'REMIX'],
  [/\b(live|session|unplugged|in concert|live at [a-zA-Z0-9\s]+)\b/i, 'LIVE'],
  [/\b(acoustic|orchestral|symphonic)\b/i, 'ACOUSTIC'],
  [/\b(remaster|remastered|deluxe|anniversary)\b/i, 'REMASTER'],
  [/\b(instrumental|karaoke)\b/i, 'INSTRUMENTAL'],
  [/\b(cover)\b/i, 'COVER'],
  [/\b(radio edit|edit)\b/i, 'RADIO_EDIT'],
  [/\b(extended|extended mix)\b/i, 'EXTENDED'],
  [/\b(slowed|slowed \+ reverb|reverb)\b/i, 'SLOWED'],
  [/\b(sped up|nightcore)\b/i, 'SPED_UP'],
];

const ARTIST_SEPARATORS = [
  ' & ',
  ', ',
  ' feat. ',
  ' feat ',
  ' ft. ',
  ' ft ',
  ' featuring ',
  ' and ',
  ' x ',
  ' X ',
];

const GENERIC_ARTIST_REGEX = /^(unknown artist|local audio file|rhythmx|various artists)$/i;

function sanitizeUnicode(input: string): string {
  return input
    .replace(/^~\//, '')
    .replace(/&amp;/g, '&')
    .replace(/&quot;/g, '"')
    .replace(/&apos;|&#39;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/[‘’´`]/g, "'")
    .replace(/[“”]/g, '"')
    .replace(/[\uD83C-\uDBFF\uDC00-\uDFFF]+/g, '')
    .trim();
}

function splitCamelCase(text: string): string {
  if (text.includes(' ') || text === text.toUpperCase() || text === text.toLowerCase()) {
    return text;
  }
  return text.replace(/([a-z])([A-Z])/g, '$1 $2');
}

function scrubChannelJunk(artist: string): string {
  let cleaned = artist.trim();
  cleaned = cleaned.replace(/\s*-\s*Topic$/i, '').trim();
  if (/vevo$/i.test(cleaned)) {
    cleaned = splitCamelCase(cleaned.slice(0, -4).trim());
  }
  cleaned = cleaned.replace(/\s+(Records|Official)$/i, '').trim();
  return cleaned;
}

function splitArtists(artistString: string): [string, string[]] {
  if (!artistString.trim()) return ['', []];
  let tokens = [artistString];
  for (const sep of ARTIST_SEPARATORS) {
    const next: string[] = [];
    for (const tok of tokens) {
      next.push(...tok.split(sep));
    }
    tokens = next;
  }
  const cleaned = tokens.map((t) => t.trim()).filter(Boolean);
  if (cleaned.length === 0) return ['', []];
  return [cleaned[0], cleaned.slice(1)];
}

function extractTagsAndVersions(title: string) {
  let working = title;
  const junkTags: string[] = [];
  const featuredArtists: string[] = [];
  let version: { type: VersionType; label: string } | null = null;

  const pipeMatch = working.match(/\s*(?:\||\/\/)\s*(.*)$/);
  if (pipeMatch) {
    const trailing = pipeMatch[1].trim();
    const isJunk =
      JUNK_PATTERNS.some((p) => p.test(trailing)) ||
      /\b(official|video|visualizer|audio|mv|pv|lyrics?|remaster|hd|4k)\b/i.test(trailing);
    if (isJunk) {
      junkTags.push(trailing);
      working = working.slice(0, pipeMatch.index).trim();
    }
  }

  working = working.replace(/\s*#\w+/g, (m) => {
    junkTags.push(m.trim());
    return '';
  }).trim();

  const bracketRegex = /(\(([^()]*)\)|\[([^\[\]]*)\]|【([^【】]*)】|「([^「」]*)」)/g;
  const matches: RegExpExecArray[] = [];
  let m: RegExpExecArray | null;
  while ((m = bracketRegex.exec(working)) !== null) {
    matches.push(m);
  }

  for (const match of matches) {
    const fullMatch = match[0];
    const content = (match[2] ?? match[3] ?? match[4] ?? match[5] ?? '').trim();

    const featMatch = content.match(/^(?:feat\.?|ft\.?|featuring)\s+(.+)$/i);
    if (featMatch) {
      const [primaryFeat, moreFeat] = splitArtists(featMatch[1].trim());
      if (primaryFeat) featuredArtists.push(primaryFeat);
      featuredArtists.push(...moreFeat);
      working = working.replace(fullMatch, ' ');
      continue;
    }

    let matchedVersion: { type: VersionType; label: string } | null = null;
    for (const [pattern, versionType] of VERSION_PATTERNS) {
      if (pattern.test(content)) {
        matchedVersion = { type: versionType, label: content };
        break;
      }
    }
    if (matchedVersion) {
      if (!version) version = matchedVersion;
      working = working.replace(fullMatch, ' ');
      continue;
    }

    const isJunk = JUNK_PATTERNS.some((p) => p.test(fullMatch) || p.test(content));
    if (isJunk) {
      junkTags.push(content || fullMatch);
      working = working.replace(fullMatch, ' ');
    }
  }

  const inlineFeatMatch = working.match(/(?:\s+|^)(?:feat\.?|ft\.?|featuring)\s+([^()\[\]\-|]+)/i);
  if (inlineFeatMatch && inlineFeatMatch.index !== undefined) {
    const [primaryFeat, moreFeat] = splitArtists(inlineFeatMatch[1].trim());
    if (primaryFeat) featuredArtists.push(primaryFeat);
    featuredArtists.push(...moreFeat);
    working =
      (working.slice(0, inlineFeatMatch.index) + working.slice(inlineFeatMatch.index + inlineFeatMatch[0].length)).trim();
  }

  return { cleanedTitle: working.trim(), junkTags, featuredArtists, version };
}

function splitArtistTitle(title: string, artist: string): { title: string; artist: string } {
  const parts = title.split(/\s+-\s+/);
  if (parts.length >= 2) {
    const potentialArtist = parts[0].trim();
    const potentialTitle = parts.slice(1).join(' - ').trim();
    if (potentialTitle) {
      const isRightSideJunk =
        potentialTitle.startsWith('(') ||
        potentialTitle.startsWith('[') ||
        potentialTitle.startsWith('【') ||
        potentialTitle.startsWith('「') ||
        !extractTagsAndVersions(potentialTitle).cleanedTitle ||
        VERSION_PATTERNS.some(([p]) => p.test(potentialTitle)) ||
        JUNK_PATTERNS.some((p) => p.test(potentialTitle));

      if (!isRightSideJunk) {
        if (!artist) {
          return { title: potentialTitle, artist: potentialArtist };
        }
        const aLower = artist.toLowerCase();
        const pLower = potentialArtist.toLowerCase();
        if (
          pLower.includes(aLower) ||
          aLower.includes(pLower) ||
          /topic|vevo/i.test(artist)
        ) {
          return { title: potentialTitle, artist: potentialArtist };
        }
      }
    }
  }
  return { title, artist };
}

export function cleanTrackMetadata(rawTitle: string, rawArtist = ''): CleanedMetadata {
  const safeInputTitle = String(rawTitle || '').slice(0, 180);
  const safeInputArtist = String(rawArtist || '').slice(0, 140);
  let currentTitle = sanitizeUnicode(safeInputTitle);
  const safeRawArtist = GENERIC_ARTIST_REGEX.test(safeInputArtist.trim()) ? '' : safeInputArtist;
  let currentArtist = sanitizeUnicode(safeRawArtist);

  const split = splitArtistTitle(currentTitle, currentArtist);
  currentTitle = split.title;
  if (split.artist) currentArtist = split.artist;

  const extraction = extractTagsAndVersions(currentTitle);
  currentTitle = extraction.cleanedTitle;

  currentArtist = scrubChannelJunk(currentArtist);
  const [primaryArtist, restArtists] = splitArtists(currentArtist);

  const featuredArtists = Array.from(
    new Set(
      [...extraction.featuredArtists, ...restArtists].filter(
        (a) => a && a.toLowerCase() !== primaryArtist.toLowerCase()
      )
    )
  );

  currentTitle = currentTitle
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/[-–—|/]+$/, '')
    .trim();

  const cleanArtist = currentArtist || primaryArtist;
  const searchQuery = [currentTitle, primaryArtist].filter(Boolean).join(' ').trim();

  return {
    rawTitle,
    rawArtist,
    cleanTitle: currentTitle || rawTitle.replace(/^~\//, '').trim(),
    primaryArtist,
    cleanArtist,
    featuredArtists,
    version: extraction.version,
    junkTags: extraction.junkTags,
    searchQuery,
  };
}
