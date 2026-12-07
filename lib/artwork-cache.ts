export const artworkCache = new Map<string, string | null>();
const artworkInFlight = new Map<string, Promise<string | null>>();
export const artworkColorCache = new Map<string, [number, number, number]>();

const DEFAULT_AMBIENT_RGB: [number, number, number] = [184, 52, 92];

/** Extracts a rich dominant RGB color from artwork URL (falls back gracefully to rose-crimson on CORS/load failure). */
export function extractArtworkColor(
  imageUrl?: string | null,
  fallbackSeed?: string
): Promise<[number, number, number]> {
  if (!imageUrl || typeof window === 'undefined') {
    return Promise.resolve(deriveSeededRgb(fallbackSeed));
  }
  const cached = artworkColorCache.get(imageUrl);
  if (cached) return Promise.resolve(cached);

  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => {
      try {
        const size = 24;
        const canvas = document.createElement('canvas');
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext('2d');
        if (!ctx) throw new Error('no ctx');
        ctx.drawImage(img, 0, 0, size, size);
        const data = ctx.getImageData(0, 0, size, size).data;

        let rSum = 0;
        let gSum = 0;
        let bSum = 0;
        let weightSum = 0;

        for (let i = 0; i < data.length; i += 4) {
          const a = data[i + 3];
          if (a < 128) continue;
          const r = data[i];
          const g = data[i + 1];
          const b = data[i + 2];
          const max = Math.max(r, g, b);
          const min = Math.min(r, g, b);
          const sat = max === 0 ? 0 : (max - min) / max;
          const lum = (r + g + b) / (3 * 255);
          // Skip near-black / blown-out white pixels; boost richer chroma pixels
          if (lum < 0.08 || lum > 0.92) continue;
          const w = 0.4 + sat * 2.2;
          rSum += r * w;
          gSum += g * w;
          bSum += b * w;
          weightSum += w;
        }

        if (weightSum <= 0) {
          const fallback = deriveSeededRgb(fallbackSeed);
          artworkColorCache.set(imageUrl, fallback);
          resolve(fallback);
          return;
        }

        let r = Math.round(rSum / weightSum);
        let g = Math.round(gSum / weightSum);
        let b = Math.round(bSum / weightSum);
        // Keep ambient tones warm/luminous rather than muddy brown/gray
        const avg = (r + g + b) / 3;
        r = Math.min(230, Math.max(48, Math.round(avg + (r - avg) * 1.25)));
        g = Math.min(210, Math.max(24, Math.round(avg + (g - avg) * 1.25)));
        b = Math.min(230, Math.max(40, Math.round(avg + (b - avg) * 1.25)));

        const rgb: [number, number, number] = [r, g, b];
        artworkColorCache.set(imageUrl, rgb);
        resolve(rgb);
      } catch {
        const fallback = deriveSeededRgb(fallbackSeed);
        artworkColorCache.set(imageUrl, fallback);
        resolve(fallback);
      }
    };
    img.onerror = () => {
      resolve(deriveSeededRgb(fallbackSeed));
    };
    img.src = imageUrl;
  });
}

function deriveSeededRgb(seed?: string): [number, number, number] {
  if (!seed) return DEFAULT_AMBIENT_RGB;
  let hash = 0;
  for (let i = 0; i < seed.length; i++) {
    hash = seed.charCodeAt(i) + ((hash << 5) - hash);
  }
  const palette: [number, number, number][] = [
    [186, 54, 92],  // dusky rose-pink
    [172, 46, 82],  // deep berry pink
    [194, 62, 104], // warm flamingo crimson
    [156, 44, 96],  // magenta shadow
  ];
  return palette[Math.abs(hash) % palette.length];
}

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
