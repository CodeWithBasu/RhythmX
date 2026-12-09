import { deleteUser, type User } from 'firebase/auth';
import { resolveBaseUrl } from '@/lib/api-base';

const ACCOUNT_CACHE_KEYS = [
  'rhythmx_recent_history',
  'rhythmx_recent_searches',
  'rhythmx_followed_artists',
  'rhythmx_guest_id',
];

/**
 * Deletes the Firebase user record first (preserving server tracks/likes if
 * Firebase requires recent re-authentication), then purges MongoDB account data
 * and clears cached device state.
 */
export async function deleteCurrentAccount(user: User): Promise<{ backendCleaned: boolean }> {
  // Verify recent authentication BEFORE mutating server records so a stale session never orphans data
  const tokenResult = await user.getIdTokenResult(true);
  const authTimeMs = Date.parse(tokenResult.authTime || '');
  if (Number.isFinite(authTimeMs) && Date.now() - authTimeMs > 4.5 * 60 * 1000) {
    const err = new Error('Recent authentication required before deleting account.');
    (err as any).code = 'auth/requires-recent-login';
    throw err;
  }

  let backendCleaned = true;
  try {
    const res = await fetch(resolveBaseUrl('/api/account'), {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${tokenResult.token}` },
    });
    if (!res.ok) backendCleaned = false;
  } catch {
    backendCleaned = false;
  }

  await deleteUser(user);

  if (typeof window !== 'undefined') {
    for (const key of ACCOUNT_CACHE_KEYS) {
      try {
        localStorage.removeItem(key);
      } catch {}
    }
  }

  return { backendCleaned };
}
