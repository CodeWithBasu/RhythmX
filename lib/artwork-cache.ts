export const artworkCache = new Map<string, string | null>();
const artworkInFlight = new Map<string, Promise<string | null>>();
const artworkColorCache = new Map<string, [number, number, number]>();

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

        // Cluster pixels into 12 hue buckets weighted by vibrancy so opposite hues don't muddy into brown
        const buckets = Array.from({ length: 12 }, () => ({ r: 0, g: 0, b: 0, w: 0 }));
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
          if (lum < 0.06 || lum > 0.94) continue;

          if (sat < 0.14) {
            neutralR += r;
            neutralG += g;
            neutralB += b;
            neutralW += 1;
            continue;
          }

          const [h] = rgbToHsl(r, g, b);
          const bucketIdx = Math.floor(((h % 360) + 360) % 360 / 30) % 12;
          const weight = (sat * sat + 0.12) * (0.45 + Math.min(0.65, lum));
          buckets[bucketIdx].r += r * weight;
          buckets[bucketIdx].g += g * weight;
          buckets[bucketIdx].b += b * weight;
          buckets[bucketIdx].w += weight;
        }

        const bestBucket = buckets.reduce((best, cur) => (cur.w > best.w ? cur : best), buckets[0]);
        let r: number;
        let g: number;
        let b: number;

        if (bestBucket.w > 0) {
          r = Math.round(bestBucket.r / bestBucket.w);
          g = Math.round(bestBucket.g / bestBucket.w);
          b = Math.round(bestBucket.b / bestBucket.w);
          // Boost chroma cleanly so extracted backdrop stays bold and punchy
          const [bh, bs, bl] = rgbToHsl(r, g, b);
          [r, g, b] = hslToRgb(bh, Math.min(92, Math.max(66, bs * 1.15)), Math.min(56, Math.max(38, bl)));
        } else if (neutralW > 0) {
          r = Math.round(neutralR / neutralW);
          g = Math.round(neutralG / neutralW);
          b = Math.round(neutralB / neutralW);
        } else {
          const fallback = deriveSeededRgb(fallbackSeed);
          artworkColorCache.set(imageUrl, fallback);
          resolve(fallback);
          return;
        }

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

export type DynamicPaletteMode = 'monochrome' | 'tonal' | 'vibrant' | 'expressive' | 'aurora';

export const DYNAMIC_PALETTE_OPTIONS: { id: DynamicPaletteMode; label: string }[] = [
  { id: 'monochrome', label: 'Mono' },
  { id: 'tonal', label: 'Tonal' },
  { id: 'vibrant', label: 'Vibrant' },
  { id: 'expressive', label: 'Expressive' },
  { id: 'aurora', label: 'Aurora' },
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
  bgGradient: string;
  stageGlow: string;
  shadowRgba: string;
  accentCss: string;
}

/** Builds a cohesive background gradient, stage glow, and shadow color from artwork RGB and palette mode. */
export function computeDynamicThemeColors(
  baseRgb: [number, number, number],
  mode: DynamicPaletteMode
): DynamicThemeColors {
  const [h, s, l] = rgbToHsl(baseRgb[0], baseRgb[1], baseRgb[2]);

  let pRgb: [number, number, number] = baseRgb;
  let secRgb: [number, number, number] = baseRgb;
  let triRgb: [number, number, number] = baseRgb;

  switch (mode) {
    case 'monochrome': {
      const lum = Math.round(Math.min(115, Math.max(76, l * 1.45)));
      pRgb = [lum, lum + 2, lum + 6];
      secRgb = [Math.round(lum * 0.56), Math.round(lum * 0.58), Math.round(lum * 0.62)];
      triRgb = [Math.round(lum * 0.24), Math.round(lum * 0.26), Math.round(lum * 0.3)];
      break;
    }
    case 'vibrant': {
      const boldS = Math.min(96, Math.max(74, s * 1.35));
      pRgb = hslToRgb(h, boldS, 38);
      secRgb = hslToRgb(h, Math.min(92, boldS), 22);
      triRgb = hslToRgb(h, Math.min(84, boldS * 0.9), 10);
      break;
    }
    case 'expressive': {
      const boldS = Math.min(94, Math.max(70, s * 1.28));
      pRgb = hslToRgb(h, boldS, 36);
      secRgb = hslToRgb(h + 18, Math.min(88, boldS * 0.96), 21);
      triRgb = hslToRgb(h - 14, Math.min(82, boldS * 0.88), 9.5);
      break;
    }
    case 'aurora': {
      const boldS = Math.min(94, Math.max(70, s * 1.28));
      pRgb = hslToRgb(h, boldS, 38);
      secRgb = hslToRgb(h + 70, 82, 26);
      triRgb = hslToRgb(h - 60, 80, 12);
      break;
    }
    case 'tonal':
    default: {
      // Bold saturated tonal shadow curve matching reference player (rich cover hue top -> velvet shadow bottom)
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

  const bgGradient =
    mode === 'aurora' || mode === 'expressive'
      ? `radial-gradient(ellipse 85% 60% at 22% 18%, rgba(${r1}, ${g1}, ${b1}, 0.88) 0%, transparent 62%), radial-gradient(ellipse 80% 55% at 82% 24%, rgba(${r2}, ${g2}, ${b2}, 0.72) 0%, transparent 62%), linear-gradient(180deg, rgb(${r1}, ${g1}, ${b1}) 0%, rgb(${r2}, ${g2}, ${b2}) 48%, rgb(${r3}, ${g3}, ${b3}) 100%)`
      : `radial-gradient(ellipse 90% 55% at 50% 24%, rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, ${mode === 'monochrome' ? 0.25 : 0.34}) 0%, transparent 68%), linear-gradient(180deg, rgb(${r1}, ${g1}, ${b1}) 0%, rgb(${r2}, ${g2}, ${b2}) 52%, rgb(${r3}, ${g3}, ${b3}) 100%)`;

  const stageGlow =
    mode === 'aurora' || mode === 'expressive'
      ? `radial-gradient(circle at 38% 42%, rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, 0.42) 0%, transparent 62%), radial-gradient(circle at 65% 48%, rgba(${r2}, ${g2}, ${b2}, 0.32) 0%, transparent 64%)`
      : `radial-gradient(ellipse 80% 58% at 50% 42%, rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, ${mode === 'monochrome' ? 0.22 : 0.38}) 0%, rgba(${r1}, ${g1}, ${b1}, 0.14) 50%, transparent 76%)`;

  return {
    primaryRgb: glowRgb,
    secondaryRgb: secRgb,
    tertiaryRgb: triRgb,
    bgGradient,
    stageGlow,
    shadowRgba: `rgba(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]}, ${mode === 'monochrome' ? 0.4 : 0.86})`,
    accentCss: `rgb(${glowRgb[0]}, ${glowRgb[1]}, ${glowRgb[2]})`,
  };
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
