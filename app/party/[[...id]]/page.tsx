import type { Metadata } from 'next';
import { buildPartyMetadata, getPartyPreview, sanitizePartyId } from '@/lib/party-server';
import { PartyHandoffClient } from './party-handoff-client';

type PartyPageProps = {
  params: Promise<{ id?: string[] }>;
};

export async function generateMetadata({ params }: PartyPageProps): Promise<Metadata> {
  const resolved = await params;
  const partyId = sanitizePartyId(resolved?.id);
  const preview = await getPartyPreview(partyId);
  return buildPartyMetadata(preview, 'Listen Together · RhythmX');
}

export default async function PartyDeepLinkPage({ params }: PartyPageProps) {
  const resolved = await params;
  const partyId = sanitizePartyId(resolved?.id);
  const preview = await getPartyPreview(partyId);

  return <PartyHandoffClient partyId={partyId} initialSong={preview} />;
}
