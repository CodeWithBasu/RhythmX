import PusherClient from 'pusher-js';
import { API_BASE } from '@/lib/api-base';

let pusherClientInstance: PusherClient | null = null;
const authHeaders: Record<string, string> = {};

export function setPusherJoinToken(joinToken: string | null) {
  if (joinToken && joinToken.trim()) {
    authHeaders['x-party-join'] = joinToken.trim();
  } else {
    delete authHeaders['x-party-join'];
  }
}

export function setPusherBearerToken(token: string | null) {
  if (token && token.trim()) {
    authHeaders['Authorization'] = `Bearer ${token.trim()}`;
  } else {
    delete authHeaders['Authorization'];
  }
}

export const getPusherClient = () => {
  if (!pusherClientInstance) {
    const key = process.env.NEXT_PUBLIC_PUSHER_KEY;
    const cluster = process.env.NEXT_PUBLIC_PUSHER_CLUSTER || 'ap2';
    if (!key) {
      throw new Error('Pusher public key (NEXT_PUBLIC_PUSHER_KEY) is not configured.');
    }
    pusherClientInstance = new PusherClient(key, {
      cluster,
      channelAuthorization: {
        endpoint: `${API_BASE}/api/pusher/auth`,
        transport: 'ajax',
        headersProvider: () => ({ ...authHeaders }),
      },
    });
  }
  return pusherClientInstance;
};
