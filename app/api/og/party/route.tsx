import { ImageResponse } from 'next/og';
import { getPartyPreview, sanitizePartyId } from '@/lib/party-server';
import { assertSafeExternalHttpsUrl } from '@/lib/security';
import {
  applyRateLimit,
  RATE_LIMIT_POLICIES,
  rateLimitExceededResponse,
} from '@/lib/rate-limit';

export const runtime = 'nodejs';

async function fetchArtworkDataUri(url?: string): Promise<string | null> {
  if (!url) return null;
  try {
    const safeUrl = await assertSafeExternalHttpsUrl(url);
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 1600);
    const res = await fetch(safeUrl.toString(), {
      signal: controller.signal,
      redirect: 'error',
    });
    clearTimeout(timer);
    if (!res.ok) return null;
    const contentType = (res.headers.get('content-type') || '').toLowerCase();
    if (
      !contentType.startsWith('image/jpeg') &&
      !contentType.startsWith('image/jpg') &&
      !contentType.startsWith('image/png') &&
      !contentType.startsWith('image/webp')
    ) {
      return null;
    }
    const buf = await res.arrayBuffer();
    if (buf.byteLength === 0 || buf.byteLength > 2_000_000) return null;
    const b64 = Buffer.from(buf).toString('base64');
    return `data:${contentType.split(';')[0]};base64,${b64}`;
  } catch {
    return null;
  }
}

export async function GET(req: Request) {
  const rl = await applyRateLimit(req, RATE_LIMIT_POLICIES.OG_IMAGE);
  if (!rl.allowed) {
    return rateLimitExceededResponse(req, rl);
  }

  const { searchParams } = new URL(req.url);
  const id = sanitizePartyId(searchParams.get('id'));
  let title = (searchParams.get('title') || '').trim();
  let artist = (searchParams.get('artist') || '').trim();
  let artUrl = (searchParams.get('art') || '').trim();

  if (id && !title) {
    const preview = await getPartyPreview(id);
    if (preview) {
      title = preview.title;
      artist = preview.artist;
      if (preview.imageUrl) artUrl = preview.imageUrl;
    }
  }

  const artDataUri = await fetchArtworkDataUri(artUrl);
  const displayTitle = title ? (title.length > 44 ? `${title.slice(0, 41)}…` : title) : 'Listen Together';
  const displayArtist = artist
    ? (artist.length > 48 ? `${artist.slice(0, 45)}…` : artist)
    : 'Private Live Sync Room';

  const waveHeights = [18, 34, 24, 48, 36, 56, 30, 44, 22, 38, 20];

  return new ImageResponse(
    (
      <div
        style={{
          width: '1200px',
          height: '630px',
          display: 'flex',
          backgroundColor: '#070709',
          backgroundImage: 'radial-gradient(circle at 18% 18%, rgba(255,46,85,0.18), transparent 46%), radial-gradient(circle at 86% 85%, rgba(255,255,255,0.05), transparent 44%)',
          padding: '44px',
          boxSizing: 'border-box',
          color: '#FFFFFF',
          fontFamily: 'sans-serif',
        }}
      >
        <div
          style={{
            width: '100%',
            height: '100%',
            display: 'flex',
            flexDirection: 'column',
            justifyContent: 'space-between',
            borderRadius: '36px',
            border: '1px solid rgba(255,255,255,0.10)',
            backgroundColor: 'rgba(14, 12, 16, 0.90)',
            padding: '50px 56px',
            boxSizing: 'border-box',
          }}
        >
          {/* Top Brand Row */}
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', width: '100%' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
              <div
                style={{
                  width: '54px',
                  height: '54px',
                  borderRadius: '15px',
                  backgroundColor: '#12080E',
                  border: '1px solid rgba(255,255,255,0.16)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                <svg width="34" height="34" viewBox="0 0 512 512" fill="none">
                  <path
                    d="M 137 154 C 188 115, 243 166, 269 239 C 294 311, 324 380, 380 358"
                    stroke="#FF4769"
                    strokeWidth="44"
                    strokeLinecap="round"
                  />
                  <path
                    d="M 141 367 C 209 363, 243 286, 286 218 C 316 171, 346 145, 380 145"
                    stroke="#FFFFFF"
                    strokeWidth="44"
                    strokeLinecap="round"
                  />
                  <circle cx="382" cy="252" r="24" fill="#FF3B5C" />
                </svg>
              </div>
              <span style={{ fontSize: '28px', fontWeight: 700, letterSpacing: '-0.6px', color: '#FFFFFF' }}>
                RhythmX
              </span>
            </div>

            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '10px',
                padding: '10px 20px',
                borderRadius: '999px',
                backgroundColor: 'rgba(255,255,255,0.06)',
                border: '1px solid rgba(255,255,255,0.12)',
              }}
            >
              <div style={{ width: '9px', height: '9px', borderRadius: '999px', backgroundColor: '#FF3B5C' }} />
              <span style={{ fontSize: '15px', fontWeight: 700, letterSpacing: '1.8px', color: 'rgba(255,255,255,0.88)' }}>
                LISTEN TOGETHER
              </span>
            </div>
          </div>

          {/* Center Minimal Hero */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '40px', width: '100%' }}>
            {artDataUri ? (
              <img
                src={artDataUri}
                width={200}
                height={200}
                alt={displayTitle}
                style={{
                  borderRadius: '26px',
                  border: '1px solid rgba(255,255,255,0.16)',
                  objectFit: 'cover',
                }}
              />
            ) : (
              <div
                style={{
                  width: '188px',
                  height: '188px',
                  borderRadius: '44px',
                  backgroundColor: '#130910',
                  border: '1px solid rgba(255,255,255,0.14)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                <svg width="118" height="118" viewBox="0 0 512 512" fill="none">
                  <path
                    d="M 137 154 C 188 115, 243 166, 269 239 C 294 311, 324 380, 380 358"
                    stroke="#FF4769"
                    strokeWidth="44"
                    strokeLinecap="round"
                  />
                  <path
                    d="M 141 367 C 209 363, 243 286, 286 218 C 316 171, 346 145, 380 145"
                    stroke="#FFFFFF"
                    strokeWidth="44"
                    strokeLinecap="round"
                  />
                  <circle cx="382" cy="252" r="24" fill="#FF3B5C" />
                </svg>
              </div>
            )}

            <div style={{ display: 'flex', flexDirection: 'column', gap: '12px', flex: 1 }}>
              <span style={{ fontSize: '52px', fontWeight: 700, letterSpacing: '-1.5px', lineHeight: 1.12, color: '#FFFFFF' }}>
                {displayTitle}
              </span>
              <span style={{ fontSize: '27px', fontWeight: 500, color: 'rgba(255,255,255,0.66)' }}>
                {displayArtist}
              </span>
              <span style={{ fontSize: '19px', fontWeight: 600, color: '#FF5A78', marginTop: '4px' }}>
                Tap to join real-time synced playback
              </span>
            </div>
          </div>

          {/* Bottom Minimal Waveform & Domain */}
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', width: '100%' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '7px' }}>
              {waveHeights.map((h, i) => (
                <div
                  key={i}
                  style={{
                    width: '6px',
                    height: `${h * 0.55}px`,
                    borderRadius: '999px',
                    backgroundColor: i % 3 === 1 ? '#FF3B5C' : 'rgba(255,255,255,0.34)',
                  }}
                />
              ))}
            </div>

            <span style={{ fontSize: '18px', fontWeight: 500, letterSpacing: '0.3px', color: 'rgba(255,255,255,0.44)' }}>
              rhythm-x.vercel.app
            </span>
          </div>
        </div>
      </div>
    ),
    {
      width: 1200,
      height: 630,
      headers: {
        'Cache-Control': 'public, max-age=300, s-maxage=300',
      },
    },
  );
}
