import { NextResponse } from 'next/server';
import { handleCorsPreflight, withCors } from '@/lib/api-utils';
import { cleanTrackMetadata } from '@/lib/metadata-cleaner';

export const dynamic = 'force-dynamic';

interface LyricsProviderResult {
  provider: 'lrclib' | 'betterlyrics' | 'youlyplus' | 'unison';
  syncedLyrics: string | null;
  plainLyrics: string | null;
  duration?: number | null;
}

const PROVIDER_TIMEOUT_MS = 4500;

function formatLrcTimestamp(seconds: number): string {
  const safe = Math.max(0, Number.isFinite(seconds) ? seconds : 0);
  const mins = Math.floor(safe / 60);
  const secs = Math.floor(safe % 60);
  const centis = Math.floor((safe - Math.floor(safe)) * 100);
  return `[${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}.${String(centis).padStart(2, '0')}]`;
}

function parseTtmlTimestamp(raw: string): number {
  const value = raw.trim();
  if (/^\d+(\.\d+)?s$/i.test(value)) {
    return parseFloat(value.slice(0, -1)) || 0;
  }
  const parts = value.split(':').map((p) => parseFloat(p));
  if (parts.some((n) => Number.isNaN(n))) return 0;
  if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  if (parts.length === 2) return parts[0] * 60 + parts[1];
  return parts[0] || 0;
}

function ttmlToLrc(ttml: string): string | null {
  const pRegex = /<p\b[^>]*\bbegin=["']([^"']+)["'][^>]*>([\s\S]*?)<\/p>/gi;
  const lines: string[] = [];
  let match: RegExpExecArray | null;
  while ((match = pRegex.exec(ttml)) !== null) {
    const startSec = parseTtmlTimestamp(match[1]);
    const text = match[2]
      .replace(/<[^>]+>/g, ' ')
      .replace(/&amp;/g, '&')
      .replace(/&quot;/g, '"')
      .replace(/&apos;|&#39;/g, "'")
      .replace(/&lt;/g, '<')
      .replace(/&gt;/g, '>')
      .replace(/\s+/g, ' ')
      .trim();
    if (text) {
      lines.push(`${formatLrcTimestamp(startSec)}${text}`);
    }
  }
  return lines.length > 0 ? lines.join('\n') : null;
}

async function fetchJsonWithTimeout(url: string): Promise<any | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), PROVIDER_TIMEOUT_MS);
  try {
    const res = await fetch(url, {
      signal: controller.signal,
      headers: { Accept: 'application/json' },
      cache: 'no-store',
    });
    if (!res.ok) return null;
    return await res.json();
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

async function queryLrcLib(
  title: string,
  artist: string,
  durationSec: number
): Promise<LyricsProviderResult | null> {
  const query = [title, artist].filter(Boolean).join(' ').trim();
  if (!query) return null;

  const url = `https://lrclib.net/api/search?q=${encodeURIComponent(query)}`;
  const data = await fetchJsonWithTimeout(url);
  if (!Array.isArray(data) || data.length === 0) return null;

  const pool =
    durationSec > 5
      ? data.filter((item) => {
          const d = Number(item?.duration);
          return !Number.isFinite(d) || d <= 0 || Math.abs(d - durationSec) <= 22;
        })
      : data;
  const candidates = pool.length > 0 ? pool : data;

  const sorted = [...candidates].sort((a, b) => {
    const aSync = a?.syncedLyrics ? 1 : 0;
    const bSync = b?.syncedLyrics ? 1 : 0;
    if (aSync !== bSync) return bSync - aSync;
    if (durationSec > 0) {
      const aDiff = Math.abs((Number(a?.duration) || durationSec) - durationSec);
      const bDiff = Math.abs((Number(b?.duration) || durationSec) - durationSec);
      return aDiff - bDiff;
    }
    return 0;
  });

  const best = sorted[0];
  if (!best?.syncedLyrics && !best?.plainLyrics) return null;
  const matchedDur = typeof best.duration === 'number' ? best.duration : null;
  // Do not treat wildly duration-mismatched synced lyrics as synced when better providers exist
  const allowSynced =
    Boolean(best.syncedLyrics) &&
    (durationSec <= 5 || !matchedDur || Math.abs(matchedDur - durationSec) <= 22);
  return {
    provider: 'lrclib',
    syncedLyrics: allowSynced ? best.syncedLyrics : null,
    plainLyrics: best.plainLyrics || (!allowSynced ? best.syncedLyrics : null),
    duration: matchedDur,
  };
}

async function queryBetterLyrics(
  title: string,
  artist: string,
  durationSec: number
): Promise<LyricsProviderResult | null> {
  if (!title || !artist) return null;
  const params = new URLSearchParams({ s: title, a: artist });
  if (durationSec > 0) params.set('d', String(Math.round(durationSec)));
  const data = await fetchJsonWithTimeout(`https://lyrics-api.boidu.dev/getLyrics?${params.toString()}`);
  const ttml = typeof data?.ttml === 'string' ? data.ttml : '';
  if (!ttml) return null;
  const lrc = ttmlToLrc(ttml);
  if (!lrc) return null;
  return { provider: 'betterlyrics', syncedLyrics: lrc, plainLyrics: null };
}

async function queryYouLyPlus(
  title: string,
  artist: string,
  durationSec: number
): Promise<LyricsProviderResult | null> {
  if (!title || !artist) return null;
  const params = new URLSearchParams({
    title,
    artist,
    duration: String(durationSec > 0 ? Math.round(durationSec) : 0),
  });
  const servers = [
    'https://lyricsplus.prjktla.my.id',
    'https://lyricsplus.atomix.one',
    'https://lyricsplus.binimum.org',
  ];

  for (const base of servers) {
    const data = await fetchJsonWithTimeout(`${base}/v2/lyrics/get?${params.toString()}`);
    if (!data) continue;
    if (typeof data.syncedLyrics === 'string' && data.syncedLyrics.trim()) {
      return {
        provider: 'youlyplus',
        syncedLyrics: data.syncedLyrics,
        plainLyrics: typeof data.plainLyrics === 'string' ? data.plainLyrics : null,
      };
    }
    if (Array.isArray(data.lyrics) && data.lyrics.length > 0) {
      const lrcLines = data.lyrics
        .map((item: any) => {
          const text = typeof item?.text === 'string' ? item.text.trim() : '';
          const timeMs = Number(item?.time);
          if (!text || !Number.isFinite(timeMs)) return null;
          return `${formatLrcTimestamp(timeMs / 1000)}${text}`;
        })
        .filter(Boolean);
      if (lrcLines.length > 0) {
        return {
          provider: 'youlyplus',
          syncedLyrics: lrcLines.join('\n'),
          plainLyrics: typeof data.plainLyrics === 'string' ? data.plainLyrics : null,
        };
      }
    }
    if (typeof data.plainLyrics === 'string' && data.plainLyrics.trim()) {
      return { provider: 'youlyplus', syncedLyrics: null, plainLyrics: data.plainLyrics };
    }
  }
  return null;
}

async function queryUnison(
  title: string,
  artist: string,
  durationSec: number
): Promise<LyricsProviderResult | null> {
  if (!title || !artist) return null;
  const params = new URLSearchParams({ song: title, artist });
  if (durationSec > 0) params.set('duration', String(Math.round(durationSec)));
  const data = await fetchJsonWithTimeout(`https://unison.boidu.dev/lyrics?${params.toString()}`);
  const lyrics = data?.success && typeof data?.data?.lyrics === 'string' ? data.data.lyrics.trim() : '';
  if (!lyrics) return null;
  const hasTimestamps = /\[\d{1,2}:\d{2}/.test(lyrics);
  return {
    provider: 'unison',
    syncedLyrics: hasTimestamps ? lyrics : null,
    plainLyrics: hasTimestamps ? null : lyrics,
  };
}

export async function OPTIONS(request: Request) {
  return handleCorsPreflight(request);
}

export async function GET(request: Request) {
  const { searchParams } = new URL(request.url);
  const rawTitle = searchParams.get('title')?.trim() || '';
  const rawArtist = searchParams.get('artist')?.trim() || '';
  const durationSec = Number(searchParams.get('duration')) || 0;

  if (!rawTitle) {
    return withCors(
      request,
      NextResponse.json({ error: 'Track title is required.' }, { status: 400 })
    );
  }

  const cleaned = cleanTrackMetadata(rawTitle, rawArtist);
  const title = cleaned.cleanTitle || rawTitle;
  const artist = cleaned.primaryArtist || cleaned.cleanArtist || '';

  const settled = await Promise.allSettled([
    queryLrcLib(title, artist, durationSec),
    queryBetterLyrics(title, artist, durationSec),
    queryYouLyPlus(title, artist, durationSec),
    queryUnison(title, artist, durationSec),
  ]);

  const candidates = settled
    .map((r) => (r.status === 'fulfilled' ? r.value : null))
    .filter((v): v is LyricsProviderResult => Boolean(v));

  const syncedCandidates = candidates.filter((c) => Boolean(c.syncedLyrics));
  const bestSynced =
    syncedCandidates.sort((a, b) => {
      if (durationSec <= 5) return 0;
      const aDiff = a.duration ? Math.abs(a.duration - durationSec) : 3;
      const bDiff = b.duration ? Math.abs(b.duration - durationSec) : 3;
      return aDiff - bDiff;
    })[0] || null;
  if (bestSynced) {
    return withCors(request, NextResponse.json(bestSynced));
  }

  const bestPlain = candidates.find((c) => Boolean(c.plainLyrics));
  if (bestPlain) {
    return withCors(request, NextResponse.json(bestPlain));
  }

  return withCors(
    request,
    NextResponse.json({ error: 'No lyrics found across providers.' }, { status: 404 })
  );
}
