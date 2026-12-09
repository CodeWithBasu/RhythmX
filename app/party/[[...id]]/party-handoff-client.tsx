'use client';

import { useEffect } from 'react';
import { AndroidAppHandoff } from '@/components/android-app-handoff';
import type { PartySongPreview } from '@/lib/party-server';

interface PartyHandoffClientProps {
  partyId: string | null;
  initialSong: PartySongPreview | null;
}

export function PartyHandoffClient({ partyId, initialSong }: PartyHandoffClientProps) {
  useEffect(() => {
    if (typeof window === 'undefined') return;
    const search = new URLSearchParams(window.location.search);
    const isAndroid =
      /Android/i.test(navigator.userAgent) ||
      (/Linux/i.test(navigator.userAgent) && navigator.maxTouchPoints > 1);
    if (!isAndroid || search.get('web') === '1') {
      if (partyId && !search.has('party')) {
        search.set('party', partyId);
      }
      const qs = search.toString();
      window.location.replace(qs ? `/player?${qs}` : '/player');
    }
  }, [partyId]);

  return (
    <main className="min-h-screen bg-[#060508] text-white flex flex-col items-center justify-center gap-3 p-6">
      <AndroidAppHandoff partyIdOverride={partyId} initialSong={initialSong} />
      <img src="/icon.svg" alt="RhythmX" className="w-12 h-12 rounded-2xl opacity-90" />
      <p className="text-xs text-white/55 tracking-wide">Connecting to RhythmX Listen Together…</p>
    </main>
  );
}
