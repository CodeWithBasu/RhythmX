/**
 * Normalized backend origin for API and static-export media calls
 * (populated during Capacitor native builds).
 */
export const API_BASE = (process.env.NEXT_PUBLIC_BASE_URL || '').replace(/\/+$/, '');

/** Resolves root-relative paths against `API_BASE` when configured. */
export function resolveBaseUrl(path: string): string {
  if (!path) return path;
  return path.startsWith('/') && API_BASE ? `${API_BASE}${path}` : path;
}
