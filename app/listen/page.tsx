'use client';

import { useEffect } from 'react';
import { AndroidAppHandoff } from '@/components/android-app-handoff';

export default function ListenDeepLinkPage() {
  useEffect(() => {
    if (typeof window === 'undefined') return;
    const params = new URLSearchParams(window.location.search);
    if (!/Android/i.test(navigator.userAgent) || params.get('web') === '1') {
      window.location.replace(`/player${window.location.search}`);
    }
  }, []);

  return (
    <main className="min-h-screen bg-[#090206] text-white flex items-center justify-center p-6">
      <AndroidAppHandoff />
      <p className="text-xs text-white/60">Opening RhythmX Listen Together…</p>
    </main>
  );
}
