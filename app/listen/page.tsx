import type { Metadata } from 'next';
import { buildPartyMetadata, getPartyPreview, sanitizePartyId } from '@/lib/party-server';
import { PartyHandoffClient } from '@/app/party/[[...id]]/party-handoff-client';

type ListenPageProps = {
  searchParams: Promise<{ party?: string | string[] }>;
};

export async function generateMetadata({ searchParams }: ListenPageProps): Promise<Metadata> {
  const resolved = await searchParams;
  const partyId = sanitizePartyId(resolved?.party);
  const preview = await getPartyPreview(partyId);
  return buildPartyMetadata(preview, 'Listen Together · RhythmX');
}

export default async function ListenDeepLinkPage({ searchParams }: ListenPageProps) {
  const resolved = await searchParams;
  const partyId = sanitizePartyId(resolved?.party);
  const preview = await getPartyPreview(partyId);

  return <PartyHandoffClient partyId={partyId} initialSong={preview} />;
}
