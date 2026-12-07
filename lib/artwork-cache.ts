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
      const lum = Math.round(Math.min(110, Math.max(68, l * 1.45)));
      pRgb = [lum, lum + 2, lum + 6];
      secRgb = [Math.round(lum * 0.65), Math.round(lum * 0.66), Math.round(lum * 0.7)];
      triRgb = [Math.round(lum * 0.4), Math.round(lum * 0.42), Math.round(lum * 0.46)];
      break;
    }
    case 'vibrant': {
      pRgb = hslToRgb(h, Math.min(96, Math.max(68, s * 1.38)), Math.min(54, Math.max(38, l)));
      secRgb = hslToRgb(h + 18, Math.min(92, s * 1.25), Math.max(26, l * 0.72));
      triRgb = hslToRgb(h - 22, Math.min(88, s * 1.15), 22);
      break;
    }
    case 'expressive': {
      pRgb = hslToRgb(h, Math.min(90, Math.max(58, s * 1.2)), Math.min(52, Math.max(36, l)));
      secRgb = hslToRgb(h + 52, Math.min(88, Math.max(56, s * 1.15)), 40);
      triRgb = hslToRgb(h - 46, Math.min(80, Math.max(48, s)), 30);
      break;
    }
    case 'aurora': {
      pRgb = hslToRgb(h, Math.min(92, Math.max(62, s * 1.25)), 48);
      secRgb = hslToRgb(h + 75, 78, 44);
      triRgb = hslToRgb(h - 65, 82, 40);
      break;
    }
    case 'tonal':
    default: {
      pRgb = hslToRgb(h, Math.min(72, Math.max(40, s * 0.95)), Math.min(48, Math.max(34, l)));
      secRgb = hslToRgb(h + 10, Math.min(64, s * 0.85), 26);
      triRgb = hslToRgb(h - 10, Math.min(54, s * 0.75), 18);
      break;
    }
  }

  const [r1, g1, b1] = pRgb;
  const [r2, g2, b2] = secRgb;
  const [r3, g3, b3] = triRgb;

  const bgGradient =
    mode === 'aurora' || mode === 'expressive'
      ? `radial-gradient(circle at 24% 22%, rgba(${r1}, ${g1}, ${b1}, 0.76) 0%, transparent 56%), radial-gradient(circle at 78% 28%, rgba(${r2}, ${g2}, ${b2}, 0.62) 0%, transparent 54%), radial-gradient(circle at 50% 62%, rgba(${r3}, ${g3}, ${b3}, 0.56) 0%, #090306 88%)`
      : `radial-gradient(circle at 50% 28%, rgba(${r1}, ${g1}, ${b1}, ${mode === 'monochrome' ? 0.48 : 0.82}) 0%, rgba(${Math.round(r2 * 0.52)}, ${Math.round(g2 * 0.46)}, ${Math.round(b2 * 0.5)}, 0.94) 56%, #070204 100%)`;

  const stageGlow =
    mode === 'aurora' || mode === 'expressive'
      ? `radial-gradient(circle at 38% 42%, rgba(${r1}, ${g1}, ${b1}, 0.42) 0%, transparent 62%), radial-gradient(circle at 65% 48%, rgba(${r2}, ${g2}, ${b2}, 0.34) 0%, transparent 64%)`
      : `radial-gradient(circle at 50% 45%, rgba(${r1}, ${g1}, ${b1}, ${mode === 'monochrome' ? 0.24 : 0.46}) 0%, rgba(${r1}, ${g1}, ${b1}, 0.12) 48%, transparent 74%)`;

  return {
    primaryRgb: pRgb,
    secondaryRgb: secRgb,
    tertiaryRgb: triRgb,
    bgGradient,
    stageGlow,
    shadowRgba: `rgba(${r1}, ${g1}, ${b1}, ${mode === 'monochrome' ? 0.35 : 0.76})`,
    accentCss: `rgb(${r1}, ${g1}, ${b1})`,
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
