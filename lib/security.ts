import dns from 'dns/promises';
import net from 'net';
import { createHmac, randomBytes } from 'crypto';
import { NextResponse } from 'next/server';
import { safeSecretEqual } from './api-utils';

const DEFAULT_FALLBACK_SALT = 'rhythmx-ephemeral-signing-salt-v1';

function getAppSigningSecret(): string {
  const configured =
    process.env.APP_SIGNING_SECRET?.trim() ||
    process.env.ADMIN_SESSION_SECRET?.trim() ||
    process.env.ADMIN_PASSWORD?.trim() ||
    process.env.CRON_SECRET?.trim() ||
    process.env.PUSHER_SECRET?.trim();
  if (configured) return configured;
  return `${process.env.NEXT_PUBLIC_FIREBASE_PROJECT_ID || 'rhythmx'}:${DEFAULT_FALLBACK_SALT}`;
}

export function generateOpaqueToken(bytes = 24): string {
  return randomBytes(bytes).toString('hex');
}

export function isPrivateOrReservedIp(ipRaw: string): boolean {
  const ip = ipRaw.trim().toLowerCase();
  if (!ip) return true;

  // Handle IPv4-mapped IPv6 like ::ffff:127.0.0.1
  if (ip.startsWith('::ffff:')) {
    return isPrivateOrReservedIp(ip.slice(7));
  }

  const version = net.isIP(ip);
  if (version === 4) {
    const parts = ip.split('.').map((n) => Number(n));
    if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) {
      return true;
    }
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true; // CGNAT 100.64.0.0/10
    if (a >= 224) return true; // Multicast & reserved
    return false;
  }

  if (version === 6) {
    if (ip === '::' || ip === '::1') return true;
    if (ip.startsWith('fc') || ip.startsWith('fd')) return true; // Unique local fc00::/7
    if (ip.startsWith('fe8') || ip.startsWith('fe9') || ip.startsWith('fea') || ip.startsWith('feb')) {
      return true; // Link-local fe80::/10
    }
    if (ip.startsWith('ff')) return true; // Multicast
    return false;
  }

  return true;
}

/**
 * Validates that a user-supplied URL points strictly to a public HTTPS host and not
 * localhost, RFC1918 private networks, or cloud instance metadata IPs (SSRF protection).
 */
export async function assertSafeExternalHttpsUrl(rawUrl: string): Promise<URL> {
  const parsed = new URL(rawUrl.trim());
  if (parsed.protocol !== 'https:') {
    throw new Error('Only HTTPS external URLs are permitted.');
  }
  if (parsed.username || parsed.password) {
    throw new Error('Embedded credentials in URLs are forbidden.');
  }

  const hostname = parsed.hostname.toLowerCase();
  if (
    !hostname ||
    hostname === 'localhost' ||
    hostname.endsWith('.localhost') ||
    hostname.endsWith('.local') ||
    hostname.endsWith('.internal')
  ) {
    throw new Error('Internal hostnames are forbidden.');
  }

  if (net.isIP(hostname) !== 0) {
    if (isPrivateOrReservedIp(hostname)) {
      throw new Error('Private or reserved IP targets are forbidden.');
    }
    return parsed;
  }

  const records = await dns.lookup(hostname, { all: true, verbatim: false });
  if (!records.length) {
    throw new Error('Target host could not be resolved.');
  }
  for (const rec of records) {
    if (isPrivateOrReservedIp(rec.address)) {
      throw new Error('Resolved private/reserved network target is forbidden.');
    }
  }
  return parsed;
}

export function isTrustedMediaRedirectUrl(rawUrl: string, selfOrigin?: string): boolean {
  const trimmed = rawUrl.trim();
  if (trimmed.startsWith('/') && !trimmed.startsWith('//')) return true;
  try {
    const parsed = new URL(trimmed);
    if (selfOrigin && parsed.origin === selfOrigin) return true;
    if (parsed.protocol !== 'https:') return false;
    if (parsed.username || parsed.password) return false;
    const host = parsed.hostname.toLowerCase();
    if (net.isIP(host) !== 0 && isPrivateOrReservedIp(host)) return false;
    if (host === 'localhost' || host.endsWith('.local') || host.endsWith('.internal')) return false;

    const configuredR2 = (process.env.R2_PUBLIC_URL || '').trim();
    if (configuredR2) {
      try {
        if (parsed.hostname.toLowerCase() === new URL(configuredR2).hostname.toLowerCase()) return true;
      } catch {}
    }
    const baseUrl = (process.env.NEXT_PUBLIC_BASE_URL || '').trim();
    if (baseUrl) {
      try {
        if (parsed.hostname.toLowerCase() === new URL(baseUrl).hostname.toLowerCase()) return true;
      } catch {}
    }

    return (
      host.endsWith('.r2.dev') ||
      host.endsWith('.r2.cloudflarestorage.com') ||
      host === 'res.cloudinary.com' ||
      host.endsWith('.cloudinary.com') ||
      host.endsWith('.saavncdn.com') ||
      host.endsWith('.audius.co') ||
      host.endsWith('.mzstatic.com') ||
      host === 'rhythm-x.vercel.app'
    );
  } catch {
    return false;
  }
}

export async function readJsonBody<T = Record<string, unknown>>(
  request: Request,
  maxBytes = 256 * 1024
): Promise<{ ok: true; data: T } | { ok: false; error: string; status: number }> {
  const lenHeader = request.headers.get('content-length');
  if (lenHeader) {
    const len = Number(lenHeader);
    if (Number.isFinite(len) && len > maxBytes) {
      return { ok: false, error: 'Request payload exceeds maximum allowed size.', status: 413 };
    }
  }

  let raw = '';
  try {
    raw = await request.text();
  } catch {
    return { ok: false, error: 'Unable to read request body.', status: 400 };
  }

  if (Buffer.byteLength(raw, 'utf8') > maxBytes) {
    return { ok: false, error: 'Request payload exceeds maximum allowed size.', status: 413 };
  }
  if (!raw.trim()) {
    return { ok: false, error: 'JSON request body is required.', status: 400 };
  }

  try {
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object') {
      return { ok: false, error: 'Request body must be a JSON object.', status: 400 };
    }
    return { ok: true, data: parsed as T };
  } catch {
    return { ok: false, error: 'Malformed JSON payload.', status: 400 };
  }
}

export const GUEST_COOKIE_NAME = 'rx_guest_token';

export function signGuestToken(guestId: string): string {
  const cleanId = guestId.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 48);
  const sig = createHmac('sha256', getAppSigningSecret()).update(`guest:${cleanId}`).digest('hex');
  return `${cleanId}.${sig}`;
}

export function verifyGuestToken(token: string | null | undefined): string | null {
  if (!token || typeof token !== 'string') return null;
  const parts = token.trim().split('.');
  if (parts.length !== 2) return null;
  const [guestId, sig] = parts;
  if (!/^[a-zA-Z0-9_-]{8,48}$/.test(guestId) || !/^[a-f0-9]{64}$/i.test(sig)) return null;
  const expected = createHmac('sha256', getAppSigningSecret()).update(`guest:${guestId}`).digest('hex');
  return safeSecretEqual(sig.toLowerCase(), expected) ? guestId : null;
}

export function extractGuestCookieToken(request: Request): string | null {
  const raw = request.headers.get('cookie') || '';
  const match = raw.match(/(?:^|;\s*)rx_guest_token=([^;]+)/);
  if (!match?.[1]) return null;
  try {
    return decodeURIComponent(match[1]);
  } catch {
    return null;
  }
}

export function attachGuestCookie<T extends NextResponse>(res: T, signedToken: string): T {
  res.cookies.set(GUEST_COOKIE_NAME, signedToken, {
    httpOnly: true,
    sameSite: 'lax',
    secure: process.env.NODE_ENV === 'production',
    path: '/',
    maxAge: 60 * 60 * 24 * 365,
  });
  return res;
}

export function signPartyJoinToken(partyId: string, joinSecret: string): string {
  const sig = createHmac('sha256', getAppSigningSecret())
    .update(`party:${partyId}:${joinSecret}`)
    .digest('hex');
  return `${partyId}.${sig}`;
}

export function verifyPartyJoinToken(
  token: string | null | undefined,
  partyId: string,
  joinSecret: string
): boolean {
  if (!token || !partyId || !joinSecret) return false;
  const expected = signPartyJoinToken(partyId, joinSecret);
  return safeSecretEqual(token.trim(), expected);
}

/**
 * Single-flight async coalescer preventing cache stampede under concurrent traffic spikes.
 */
export function runSingleFlight<T>(
  inflight: Map<string, Promise<T>>,
  key: string,
  producer: () => Promise<T>
): Promise<T> {
  const existing = inflight.get(key);
  if (existing) return existing;
  const created = producer().finally(() => {
    inflight.delete(key);
  });
  inflight.set(key, created);
  return created;
}
