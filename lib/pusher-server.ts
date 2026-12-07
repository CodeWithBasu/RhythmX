import PusherServer from 'pusher';

let pusherInstance: PusherServer | null = null;

function getPusherInstance(): PusherServer {
  if (!pusherInstance) {
    const appId = process.env.PUSHER_APP_ID;
    const key = process.env.NEXT_PUBLIC_PUSHER_KEY;
    const secret = process.env.PUSHER_SECRET;
    const cluster = process.env.NEXT_PUBLIC_PUSHER_CLUSTER;
    if (!appId || !key || !secret || !cluster) {
      throw new Error('Pusher server environment variables are not configured.');
    }
    pusherInstance = new PusherServer({
      appId,
      key,
      secret,
      cluster,
      useTLS: true,
    });
  }
  return pusherInstance;
}

export const pusherServer = {
  trigger: (channel: string | string[], event: string, data: unknown) =>
    getPusherInstance().trigger(channel, event, data),
  authorizeChannel: (socketId: string, channel: string) =>
    getPusherInstance().authorizeChannel(socketId, channel),
};
