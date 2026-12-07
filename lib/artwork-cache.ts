import { cleanTrackMetadata } from '@/lib/metadata-cleaner';

export const artworkCache = new Map<string, string | null>();
const artworkInFlight = new Map<string, Promise<string | null>>();
const artworkColorCache = new Map<string, [number, number, number]>();
const artworkPaletteCache = new Map<string, [number, number, number][]>();

const DEFAULT_AMBIENT_RGB: [number, number, number] = [184, 52, 92];

/** Returns cached dominant RGB synchronously if available, otherwise a stable seeded fallback. */
export function peekArtworkColor(
  imageUrl?: string | null,
  fallbackSeed?: string
): [number, number, number] {
  if (imageUrl) {
    const cached = artworkColorCache.get(imageUrl);
    if (cached) return cached;
  }
  return deriveSeededRgb(fallbackSeed);
}

/** Returns cached 6-swatch palette synchronously if available, otherwise a seeded 6-color palette. */
export function peekArtworkPalette(
  imageUrl?: string | null,
  fallbackSeed?: string
): [number, number, number][] {
  if (imageUrl) {
    const cached = artworkPaletteCache.get(imageUrl);
    if (cached && cached.length > 0) return cached;
  }
  return deriveSeededPalette(deriveSeededRgb(fallbackSeed));
}

function rgbDistSq(a: [number, number, number], b: [number, number, number]): number {
  const dr = a[0] - b[0];
  const dg = a[1] - b[1];
  const db = a[2] - b[2];
  return dr * dr + dg * dg + db * db;
}

function enhanceRgbVibrancy(
  rgb: [number, number, number],
  satBoost = 1.28,
  minLum = 28,
  maxLum = 60
): [number, number, number] {
  const [h, s, l] = rgbToHsl(rgb[0], rgb[1], rgb[2]);
  const boostedS = Math.min(96, Math.max(48, s * satBoost));
  const clampedL = Math.min(maxLum, Math.max(minLum, l));
  return hslToRgb(h, boostedS, clampedL);
}

function deriveSeededPalette(base: [number, number, number]): [number, number, number][] {
  const [h, s, l] = rgbToHsl(base[0], base[1], base[2]);
  const boldS = Math.min(94, Math.max(66, s * 1.2));
  return [
    hslToRgb(h, boldS, Math.min(54, Math.max(36, l))),
    hslToRgb(h + 26, Math.min(92, boldS * 0.95), 46),
    hslToRgb(h - 24, Math.min(90, boldS * 0.9), 28),
    hslToRgb(h + 52, Math.min(86, boldS * 0.85), 38),
    hslToRgb(h - 52, Math.min(82, boldS * 0.8), 22),
    hslToRgb(h + 12, Math.min(78, boldS * 0.75), 14),
  ];
}

/**
 * Extracts up to 6 distinct color swatches from cover artwork (inspired by Echo Music's
 * PlayerColorExtractor / Android Palette API) with population * vibrancy weighting.
 */
export function extractArtworkPalette(
  imageUrl?: string | null,
  fallbackSeed?: string
): Promise<[number, number, number][]> {
  if (!imageUrl || typeof window === 'undefined') {
    return Promise.resolve(deriveSeededPalette(deriveSeededRgb(fallbackSeed)));
  }
  const cached = artworkPaletteCache.get(imageUrl);
  if (cached && cached.length > 0) return Promise.resolve(cached);

  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => {
      try {
        const size = 32;
        const canvas = document.createElement('canvas');
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext('2d');
        if (!ctx) throw new Error('no ctx');
        ctx.drawImage(img, 0, 0, size, size);
        const data = ctx.getImageData(0, 0, size, size).data;

        const buckets = Array.from({ length: 12 }, (_, idx) => ({ idx, r: 0, g: 0, b: 0, w: 0 }));
        let vibrantBest = { r: 0, g: 0, b: 0, score: 0 };
        let lightVibrantBest = { r: 0, g: 0, b: 0, score: 0 };
        let darkVibrantBest = { r: 0, g: 0, b: 0, score: 0 };
        let mutedBest = { r: 0, g: 0, b: 0, score: 0 };
        let neutralR = 0;
        let neutralG = 0;
        let neutralB = 0;
        let neutralW = 0;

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
          if (lum < 0.05 || lum > 0.95) continue;

          if (sat < 0.14) {
            neutralR += r;
            neutralG += g;
            neutralB += b;
            neutralW += 1;
            continue;
          }

          const [h] = rgbToHsl(r, g, b);
          const bucketIdx = Math.floor(((h % 360) + 360) % 360 / 30) % 12;
          const vibrancyBonus = sat > 0.3 && lum > 0.25 ? 1.5 : 1.0;
          const weight = (sat * sat + 0.12) * vibrancyBonus * (0.45 + Math.min(0.65, lum));
          buckets[bucketIdx].r += r * weight;
          buckets[bucketIdx].g += g * weight;
          buckets[bucketIdx].b += b * weight;
          buckets[bucketIdx].w += weight;

          if (sat > 0.35 && lum >= 0.32 && lum <= 0.72) {
            const score = sat * 1.5 + lum * 0.4;
            if (score > vibrantBest.score) vibrantBest = { r, g, b, score };
          }
          if (sat > 0.28 && lum > 0.58) {
            const score = sat + lum * 0.8;
            if (score > lightVibrantBest.score) lightVibrantBest = { r, g, b, score };
          }
          if (sat > 0.28 && lum <= 0.42) {
            const score = sat * 1.2 + (1 - lum) * 0.5;
            if (score > darkVibrantBest.score) darkVibrantBest = { r, g, b, score };
          }
          if (sat >= 0.14 && sat <= 0.45 && lum >= 0.2 && lum <= 0.65) {
            const score = (1 - sat) * 0.6 + lum * 0.4;
            if (score > mutedBest.score) mutedBest = { r, g, b, score };
          }
        }

        const sortedBuckets = buckets
          .filter((b) => b.w > 0)
          .sort((a, b) => b.w - a.w);

        const candidates: [number, number, number][] = [];

        for (const bucket of sortedBuckets.slice(0, 4)) {
          const raw: [number, number, number] = [
            Math.round(bucket.r / bucket.w),
            Math.round(bucket.g / bucket.w),
            Math.round(bucket.b / bucket.w),
          ];
          candidates.push(enhanceRgbVibrancy(raw, 1.22, 34, 58));
        }

        if (vibrantBest.score > 0) {
          candidates.push(enhanceRgbVibrancy([vibrantBest.r, vibrantBest.g, vibrantBest.b], 1.32, 40, 62));
        }
        if (lightVibrantBest.score > 0) {
          candidates.push(enhanceRgbVibrancy([lightVibrantBest.r, lightVibrantBest.g, lightVibrantBest.b], 1.2, 48, 68));
        }
        if (darkVibrantBest.score > 0) {
          candidates.push(enhanceRgbVibrancy([darkVibrantBest.r, darkVibrantBest.g, darkVibrantBest.b], 1.25, 18, 34));
        }
        if (mutedBest.score > 0) {
          candidates.push(enhanceRgbVibrancy([mutedBest.r, mutedBest.g, mutedBest.b], 1.05, 24, 46));
        }

        if (candidates.length === 0) {
          if (neutralW > 0) {
            candidates.push([
              Math.round(neutralR / neutralW),
              Math.round(neutralG / neutralW),
              Math.round(neutralB / neutralW),
            ]);
          } else {
            candidates.push(deriveSeededRgb(fallbackSeed));
          }
        }

        const distinct: [number, number, number][] = [];
        for (const c of candidates) {
          if (distinct.every((d) => rgbDistSq(d, c) > 1600)) {
            distinct.push(c);
          }
          if (distinct.length >= 6) break;
        }

        const primary = distinct[0] || deriveSeededRgb(fallbackSeed);
        const padPalette = deriveSeededPalette(primary);
        let padIdx = 0;
        while (distinct.length < 6 && padIdx < padPalette.length) {
          distinct.push(padPalette[padIdx++]);
        }

        artworkColorCache.set(imageUrl, primary);
        artworkPaletteCache.set(imageUrl, distinct);
        resolve(distinct);
      } catch {
        const seeded = deriveSeededPalette(deriveSeededRgb(fallbackSeed));
        artworkColorCache.set(imageUrl, seeded[0]);
        artworkPaletteCache.set(imageUrl, seeded);
        resolve(seeded);
      }
    };
    img.onerror = () => {
      resolve(deriveSeededPalette(deriveSeededRgb(fallbackSeed)));
    };
    img.src = imageUrl;
  });
}

/** Extracts a rich dominant RGB color from artwork URL (falls back gracefully on CORS/load failure). */
export function extractArtworkColor(
  imageUrl?: string | null,
  fallbackSeed?: string
): Promise<[number, number, number]> {
  if (!imageUrl || typeof window === 'undefined') {
    return Promise.resolve(deriveSeededRgb(fallbackSeed));
  }
  const cached = artworkColorCache.get(imageUrl);
  if (cached) return Promise.resolve(cached);

  return extractArtworkPalette(imageUrl, fallbackSeed).then(
    (palette) => palette[0] || deriveSeededRgb(fallbackSeed)
  );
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

export type DynamicPaletteMode =
  | 'monochrome'
  | 'tonal'
  | 'vibrant'
  | 'expressive'
  | 'aurora'
  | 'glow';

export const DYNAMIC_PALETTE_OPTIONS: { id: DynamicPaletteMode; label: string }[] = [
  { id: 'monochrome', label: 'Mono' },
  { id: 'tonal', label: 'Tonal' },
  { id: 'vibrant', label: 'Vibrant' },
  { id: 'expressive', label: 'Expressive' },
  { id: 'aurora', label: 'Aurora' },
  { id: 'glow', label: 'Glow Mesh' },
];

function rgbToHsl(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  let h = 0;
  let s = 0;
  const l = (max + min) / 2;
  if (max !== min) {
    const d = max - min;
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    if (max === rn) h = (gn - bn) / d + (gn < bn ? 6 : 0);
    else if (max === gn) h = (bn - rn) / d + 2;
    else h = (rn - gn) / d + 4;
    h /= 6;
  }
  return [h * 360, s * 100, l * 100];
}

function hslToRgb(h: number, s: number, l: number): [number, number, number] {
  const hn = ((h % 360) + 360) % 360 / 360;
  const sn = Math.max(0, Math.min(100, s)) / 100;
  const ln = Math.max(0, Math.min(100, l)) / 100;
  if (sn === 0) {
    const v = Math.round(ln * 255);
    return [v, v, v];
  }
  const q = ln < 0.5 ? ln * (1 + sn) : ln + sn - ln * sn;
  const p = 2 * ln - q;
  const hue2rgb = (t: number) => {
    let tt = t;
    if (tt < 0) tt += 1;
    if (tt > 1) tt -= 1;
    if (tt < 1 / 6) return p + (q - p) * 6 * tt;
    if (tt < 1 / 2) return q;
    if (tt < 2 / 3) return p + (q - p) * (2 / 3 - tt) * 6;
    return p;
  };
  return [
    Math.round(hue2rgb(hn + 1 / 3) * 255),
    Math.round(hue2rgb(hn) * 255),
    Math.round(hue2rgb(hn - 1 / 3) * 255),
  ];
}

export interface DynamicThemeColors {
  primaryRgb: [number, number, number];
  secondaryRgb: [number, number, number];
  tertiaryRgb: [number, number, number];
  orbColors: [number, number, number][];
  bgGradient: string;
  stageGlow: string;
  shadowRgba: string;
  accentCss: string;
}

/** Builds a cohesive background gradient, 6-orb mesh colors, stage glow, and shadow color from artwork swatches. */
export function computeDynamicThemeColors(
  baseRgb: [number, number, number],
  mode: DynamicPaletteMode,
  swatches?: [number, number, number][]
): DynamicThemeColors {
  const palette = swatches && swatches.length >= 3 ? swatches : deriveSeededPalette(baseRgb);
  const [h, s, l] = rgbToHsl(baseRgb[0], baseRgb[1], baseRgb[2]);

  let pRgb: [number, number, number] = baseRgb;
  let secRgb: [number, number, number] = baseRgb;
  let triRgb: [number, number, number] = baseRgb;
  let orbColors: [number, number, number][] = palette.slice(0, 6);

  switch (mode) {
    case 'monochrome': {
      const lum = Math.round(Math.min(115, Math.max(76, l * 1.45)));
      pRgb = [lum, lum + 2, lum + 6];
      secRgb = [Math.round(lum * 0.56), Math.round(lum * 0.58), Math.round(lum * 0.62)];
      triRgb = [Math.round(lum * 0.24), Math.round(lum * 0.26), Math.round(lum * 0.3)];
      orbColors = [
        pRgb,
        secRgb,
        [Math.round(lum * 0.78), Math.round(lum * 0.8), Math.round(lum * 0.84)],
        triRgb,
        [Math.round(lum * 0.42), Math.round(lum * 0.44), Math.round(lum * 0.48)],
        [24, 24, 28],
      ];
      break;
    }
    case 'vibrant': {
      const boldS = Math.min(96, Math.max(74, s * 1.35));
      pRgb = hslToRgb(h, boldS, 38);
      secRgb = palette[1] ? enhanceRgbVibrancy(palette[1], 1.25, 22, 34) : hslToRgb(h, Math.min(92, boldS), 22);
      triRgb = hslToRgb(h, Math.min(84, boldS * 0.9), 10);
      break;
    }
    case 'glow': {
      const boldS = Math.min(96, Math.max(72, s * 1.32));
      pRgb = palette[0] ? enhanceRgbVibrancy(palette[0], 1.28, 30, 44) : hslToRgb(h, boldS, 36);
      secRgb = palette[1] ? enhanceRgbVibrancy(palette[1], 1.22, 20, 32) : hslToRgb(h + 24, boldS, 24);
      triRgb = palette[2] ? enhanceRgbVibrancy(palette[2], 1.1, 8, 16) : hslToRgb(h - 24, boldS * 0.85, 10);
      break;
    }
    case 'expressive': {
      const boldS = Math.min(94, Math.max(70, s * 1.28));
      pRgb = hslToRgb(h, boldS, 36);
      secRgb = palette[1]
        ? enhanceRgbVibrancy(palette[1], 1.18, 19, 28)
        : hslToRgb(h + 18, Math.min(88, boldS * 0.96), 21);
      triRgb = hslToRgb(h - 14, Math.min(82, boldS * 0.88), 9.5);
      break;
    }
    case 'aurora': {
      const boldS = Math.min(94, Math.max(70, s * 1.28));
      pRgb = hslToRgb(h, boldS, 38);
      secRgb = palette[1]
        ? enhanceRgbVibrancy(palette[1], 1.22, 22, 34)
        : hslToRgb(h + 70, 82, 26);
      triRgb = palette[2]
        ? enhanceRgbVibrancy(palette[2], 1.12, 11, 20)
        : hslToRgb(h - 60, 80, 12);
      break;
    }
    case 'tonal':
    default: {
      const boldS = Math.min(82, Math.max(60, s * 1.15));
      pRgb = hslToRgb(h, boldS, 32);
      secRgb = hslToRgb(h, Math.min(76, boldS * 0.95), 19);
      triRgb = hslToRgb(h, Math.min(68, boldS * 0.85), 9);
      break;
    }
  }

  const [r1, g1, b1] = pRgb;
  const [r2, g2, b2] = secRgb;
  const [r3, g3, b3] = triRgb;
  const glowRgb = hslToRgb(h, Math.min(94, Math.max(68, s * 1.25)), mode === 'monochrome' ? 68 : 48);

  const isMultiLayer = mode === 'aurora' || mode === 'expressive' || mode === 'glow';
  const bgGradient = isMultiLayer
    ? `radial-gradient(ellipse 85% 60% at 22% 18%, rgba(${r1}, ${g1}, ${b1}, 0.82) 0%, transparent 62%), radial-gradient(ellipse 80% 55% at 82% 24%, rgba(${r2}, ${g2}, ${b2}, 0.68) 0%, transparent 62%), linear-gradient(180deg, rgb(${r1}, ${g1}, ${b1}) 0%, rgb(${r2}, ${g2}, ${b2}) 48%, rgb(${r3}, ${g3}, ${b3}) 100%)`
    : `radial-gradient(ellipse 90% 55% at 50% 24%, rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, ${mode === 'monochrome' ? 0.25 : 0.34}) 0%, transparent 68%), linear-gradient(180deg, rgb(${r1}, ${g1}, ${b1}) 0%, rgb(${r2}, ${g2}, ${b2}) 52%, rgb(${r3}, ${g3}, ${b3}) 100%)`;

  const stageGlow = isMultiLayer
    ? `radial-gradient(circle at 38% 42%, rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, 0.42) 0%, transparent 62%), radial-gradient(circle at 65% 48%, rgba(${r2}, ${g2}, ${b2}, 0.32) 0%, transparent 64%)`
    : `radial-gradient(ellipse 80% 58% at 50% 42%, rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, ${mode === 'monochrome' ? 0.22 : 0.38}) 0%, rgba(${r1}, ${g1}, ${b1}, 0.14) 50%, transparent 76%)`;

  return {
    primaryRgb: glowRgb,
    secondaryRgb: secRgb,
    tertiaryRgb: triRgb,
    orbColors,
    bgGradient,
    stageGlow,
    shadowRgba: `rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, ${mode === 'monochrome' ? 0.4 : 0.86})`,
    accentCss: `rgb(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]})`,
  };
}

export function fetchCachedArtwork(rawTitle: string, rawArtist?: string): Promise<string | null> {
  const rawCleanKey = rawTitle.replace('~/', '').trim();
  if (!rawCleanKey) return Promise.resolve(null);
  if (artworkCache.has(rawCleanKey)) return Promise.resolve(artworkCache.get(rawCleanKey) ?? null);

  const meta = cleanTrackMetadata(rawTitle, rawArtist || '');
  const cleanKey = meta.cleanTitle || rawCleanKey;
  if (artworkCache.has(cleanKey)) {
    const hit = artworkCache.get(cleanKey) ?? null;
    artworkCache.set(rawCleanKey, hit);
    return Promise.resolve(hit);
  }

  const existing = artworkInFlight.get(rawCleanKey) || artworkInFlight.get(cleanKey);
  if (existing) return existing;

  const term = meta.searchQuery || cleanKey;
  const promise = fetch(
    `https://itunes.apple.com/search?term=${encodeURIComponent(term)}&entity=song&limit=1`
  )
    .then((res) => (res.ok ? res.json() : null))
    .then((data) => {
      const url = data?.results?.[0]?.artworkUrl100
        ? String(data.results[0].artworkUrl100).replace('100x100', '600x600')
        : null;
      artworkCache.set(rawCleanKey, url);
      artworkCache.set(cleanKey, url);
      return url;
    })
    .catch(() => null)
    .finally(() => {
      artworkInFlight.delete(rawCleanKey);
      artworkInFlight.delete(cleanKey);
    });

  artworkInFlight.set(rawCleanKey, promise);
  return promise;
}

export function resolveSongArtistName(song: any, fetchedArtistName?: string): string {
  const raw = typeof song?.artist === 'string' ? song.artist.trim() : '';
  if (raw && !/^unknown artist|local audio file$/i.test(raw)) {
    const cleaned = cleanTrackMetadata(song?.title || '', raw).cleanArtist;
    return cleaned || raw;
  }
  if (fetchedArtistName && fetchedArtistName.trim()) {
    return fetchedArtistName.trim();
  }
  const meta = cleanTrackMetadata(song?.title || '', '');
  if (meta.primaryArtist) return meta.primaryArtist;

  const parenMatch = typeof song?.title === 'string' ? song.title.match(/\(([^)]+)\)\s*$/) : null;
  if (parenMatch?.[1]?.trim() && !/official|video|audio|320kbps|remix|live/i.test(parenMatch[1])) {
    return parenMatch[1].trim();
  }
  return 'RhythmX';
}
