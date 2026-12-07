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
  const idToken = await user.getIdToken(true);
  await deleteUser(user);

  let backendCleaned = true;
  try {
    const res = await fetch(resolveBaseUrl('/api/account'), {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${idToken}` },
    });
    if (!res.ok) backendCleaned = false;
  } catch {
    backendCleaned = false;
  }

  if (typeof window !== 'undefined') {
    for (const key of ACCOUNT_CACHE_KEYS) {
      try {
        localStorage.removeItem(key);
      } catch {}
    }
  }

  return { backendCleaned };
}
