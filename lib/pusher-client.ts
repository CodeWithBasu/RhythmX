import PusherClient from 'pusher-js';
import { API_BASE } from '@/lib/api-base';

let pusherClientInstance: PusherClient | null = null;

export const getPusherClient = () => {
  if (!pusherClientInstance) {
    const key = process.env.NEXT_PUBLIC_PUSHER_KEY;
    const cluster = process.env.NEXT_PUBLIC_PUSHER_CLUSTER || 'ap2';
    if (!key) {
      throw new Error('Pusher public key (NEXT_PUBLIC_PUSHER_KEY) is not configured.');
    }
    pusherClientInstance = new PusherClient(key, {
      cluster,
      authEndpoint: `${API_BASE}/api/pusher/auth`,
    });
  }
  return pusherClientInstance;
};
