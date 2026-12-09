import type { Metadata } from 'next';
import MusicVisualizer from '@/components/music-visualizer';
import { AndroidAppHandoff } from '@/components/android-app-handoff';
import { buildPartyMetadata, getPartyPreview, sanitizePartyId } from '@/lib/party-server';

type PlayerPageProps = {
  searchParams: Promise<{ party?: string | string[] }>;
};

export async function generateMetadata({ searchParams }: PlayerPageProps): Promise<Metadata> {
  const resolved = await searchParams;
  const partyId = sanitizePartyId(resolved?.party);
  if (partyId) {
    const preview = await getPartyPreview(partyId);
    return buildPartyMetadata(preview, 'Listen Together · RhythmX');
  }
  return {
    title: 'RhythmX Player — 8D Audio & Real-Time Visualizer',
    description: 'Stream music with real-time visualizers, synced lyrics, offline audio studio, and Party Sync.',
  };
}

export default async function PlayerPage({ searchParams }: PlayerPageProps) {
  const resolved = await searchParams;
  const partyId = sanitizePartyId(resolved?.party);
  const preview = partyId ? await getPartyPreview(partyId) : null;

  return (
    <main>
      <AndroidAppHandoff partyIdOverride={partyId} initialSong={preview} />
      <MusicVisualizer />
    </main>
  );
}
