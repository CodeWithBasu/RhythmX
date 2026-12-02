import PusherClient from 'pusher-js';

let pusherClientInstance: PusherClient | null = null;
const API_BASE = process.env.NEXT_PUBLIC_BASE_URL || '';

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
