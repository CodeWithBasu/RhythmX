'use client';

import { useEffect } from 'react';
import { useParams } from 'next/navigation';
import { AndroidAppHandoff } from '@/components/android-app-handoff';

export default function PartyDeepLinkPage() {
  const params = useParams<{ id?: string[] }>();

  useEffect(() => {
    if (typeof window === 'undefined') return;
    const search = new URLSearchParams(window.location.search);
    if (!/Android/i.test(navigator.userAgent) || search.get('web') === '1') {
      const pathId = Array.isArray(params?.id) ? params.id[0] : undefined;
      if (pathId && !search.has('party')) {
        search.set('party', pathId);
      }
      const qs = search.toString();
      window.location.replace(qs ? `/player?${qs}` : '/player');
    }
  }, [params]);

  return (
    <main className="min-h-screen bg-[#090206] text-white flex items-center justify-center p-6">
      <AndroidAppHandoff />
      <p className="text-xs text-white/60">Opening RhythmX Listen Together…</p>
    </main>
  );
}
