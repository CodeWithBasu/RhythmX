import type { Metadata } from 'next';
import { ObjectId } from 'mongodb';
import clientPromise from '@/lib/mongodb';

export interface PartySongPreview {
  id: string;
  title: string;
  artist: string;
  imageUrl?: string;
}

const OBJECT_ID_REGEX = /^[0-9a-fA-F]{24}$/;

export function sanitizePartyId(raw?: string | string[] | null): string | null {
  const first = Array.isArray(raw) ? raw[0] : raw;
  const trimmed = String(first || '').trim();
  return OBJECT_ID_REGEX.test(trimmed) ? trimmed : null;
}

export async function getPartyPreview(rawId?: string | string[] | null): Promise<PartySongPreview | null> {
  const id = sanitizePartyId(rawId);
  if (!id) return null;

  try {
    const queryPromise = (async (): Promise<PartySongPreview | null> => {
      const client = await clientPromise;
      const db = client.db('RhythmX');
      const doc = await db
        .collection('parties')
        .findOne({ _id: new ObjectId(id) }, { projection: { song: 1 } });

      if (!doc || !doc.song || typeof doc.song !== 'object') {
        return { id, title: '', artist: '' };
      }

      const rawSong = doc.song as Record<string, unknown>;
      const title = String(rawSong.title || '').trim();
      const artist = String(rawSong.artist || rawSong.channel || '').trim();
      const rawImg = String(rawSong.imageUrl || '').trim();
      const imageUrl = rawImg.startsWith('https://') || rawImg.startsWith('http://') ? rawImg : undefined;

      return { id, title, artist, imageUrl };
    })();

    const timeoutPromise = new Promise<null>((resolve) => setTimeout(() => resolve(null), 1800));
    return await Promise.race([queryPromise, timeoutPromise]);
  } catch {
    return null;
  }
}

export function buildPartyMetadata(
  preview: PartySongPreview | null,
  fallbackTitle = 'Listen Together · RhythmX',
): Metadata {
  const baseUrl = (process.env.NEXT_PUBLIC_BASE_URL || 'https://rhythm-x.vercel.app').replace(/\/+$/, '');
  const hasSong = Boolean(preview?.title);

  const title = hasSong
    ? `${preview!.title}${preview!.artist ? ` — ${preview!.artist}` : ''} · RhythmX`
    : fallbackTitle;

  const description = hasSong
    ? 'Join the live synced session on RhythmX.'
    : 'Listen together in real-time sync on RhythmX.';

  const ogParams = new URLSearchParams();
  if (preview?.id) ogParams.set('id', preview.id);
  if (preview?.title) ogParams.set('title', preview.title);
  if (preview?.artist) ogParams.set('artist', preview.artist);
  if (preview?.imageUrl) ogParams.set('art', preview.imageUrl);

  const ogPath = `/api/og/party${ogParams.toString() ? `?${ogParams.toString()}` : ''}`;
  const ogAbsoluteUrl = `${baseUrl}${ogPath}`;

  return {
    title,
    description,
    openGraph: {
      type: 'website',
      siteName: 'RhythmX',
      title,
      description,
      images: [
        {
          url: ogAbsoluteUrl,
          width: 1200,
          height: 630,
          alt: title,
        },
      ],
    },
    twitter: {
      card: 'summary_large_image',
      title,
      description,
      images: [ogAbsoluteUrl],
    },
  };
}
