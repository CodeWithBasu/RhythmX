export const artworkCache = new Map<string, string | null>();
const artworkInFlight = new Map<string, Promise<string | null>>();

export function fetchCachedArtwork(rawTitle: string): Promise<string | null> {
  const cleanTitle = rawTitle.replace('~/', '').trim();
  if (!cleanTitle) return Promise.resolve(null);
  if (artworkCache.has(cleanTitle)) return Promise.resolve(artworkCache.get(cleanTitle) ?? null);
  const existing = artworkInFlight.get(cleanTitle);
  if (existing) return existing;

  const promise = fetch(
    `https://itunes.apple.com/search?term=${encodeURIComponent(cleanTitle)}&entity=song&limit=1`
  )
    .then((res) => (res.ok ? res.json() : null))
    .then((data) => {
      const url = data?.results?.[0]?.artworkUrl100
        ? String(data.results[0].artworkUrl100).replace('100x100', '600x600')
        : null;
      artworkCache.set(cleanTitle, url);
      return url;
    })
    .catch(() => null)
    .finally(() => {
      artworkInFlight.delete(cleanTitle);
    });

  artworkInFlight.set(cleanTitle, promise);
  return promise;
}

export function resolveSongArtistName(song: any, fetchedArtistName?: string): string {
  const raw = typeof song?.artist === 'string' ? song.artist.trim() : '';
  if (raw && !/^unknown artist|local audio file$/i.test(raw)) {
    return raw;
  }
  if (fetchedArtistName && fetchedArtistName.trim()) {
    return fetchedArtistName.trim();
  }
  const parenMatch = typeof song?.title === 'string' ? song.title.match(/\(([^)]+)\)\s*$/) : null;
  if (parenMatch?.[1]?.trim()) {
    return parenMatch[1].trim();
  }
  return 'RhythmX';
}
