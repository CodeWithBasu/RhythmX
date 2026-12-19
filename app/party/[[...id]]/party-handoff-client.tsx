'use client';

import { useEffect, useState } from 'react';
import { Check, Copy, Download, ExternalLink } from 'lucide-react';
import type { PartySongPreview } from '@/lib/party-server';

const APK_DOWNLOAD_PATH = '/downloads/RhythmX.apk';

interface PartyHandoffClientProps {
  partyId: string | null;
  initialSong: PartySongPreview | null;
}

function isAndroidDevice(): boolean {
  if (typeof navigator === 'undefined') return false;
  if (/Android/i.test(navigator.userAgent)) return true;
  return /Linux/i.test(navigator.userAgent) && navigator.maxTouchPoints > 1;
}

export function PartyHandoffClient({ partyId, initialSong }: PartyHandoffClientProps) {
  const [songPreview, setSongPreview] = useState<PartySongPreview | null>(initialSong);
  const [roomCode, setRoomCode] = useState<string | null>(
    partyId && /^[0-9a-fA-F]{24}$/.test(partyId) ? partyId : null
  );
  const [apkRequested, setApkRequested] = useState(false);
  const [copiedCode, setCopiedCode] = useState(false);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    const url = new URL(window.location.href);
    const params = url.searchParams;
    let resolved = params.get('party') || partyId || null;
    if (!resolved) {
      const match = url.pathname.match(/\/party\/([0-9a-fA-F]{24})/i);
      if (match?.[1]) resolved = match[1];
    }
    const validRoom = resolved && /^[0-9a-fA-F]{24}$/.test(resolved) ? resolved : null;
    setRoomCode(validRoom);

    if (!validRoom || !isAndroidDevice() || params.get('install') === '1') return;

    const appPath = `listen?party=${encodeURIComponent(validRoom)}`;
    const fallbackUrl = new URL(window.location.href);
    fallbackUrl.searchParams.set('install', '1');
    if (!fallbackUrl.searchParams.has('party')) {
      fallbackUrl.searchParams.set('party', validRoom);
    }
    const autoIntentUri =
      `intent://${appPath}#Intent;scheme=rhythmx;package=com.rhythmx.app;` +
      `S.browser_fallback_url=${encodeURIComponent(fallbackUrl.toString())};end`;

    const triedKey = `rx_app_tried_party:${validRoom}`;
    if (sessionStorage.getItem(triedKey) !== '1') {
      sessionStorage.setItem(triedKey, '1');
      window.location.href = autoIntentUri;
    }
  }, [partyId]);

  useEffect(() => {
    if (!roomCode || (songPreview?.title && songPreview.id === roomCode)) return;
    let cancelled = false;
    fetch(`/api/party?id=${encodeURIComponent(roomCode)}`)
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (cancelled || !data?.song) return;
        setSongPreview({
          id: roomCode,
          title: String(data.song.title || '').trim(),
          artist: String(data.song.artist || data.song.channel || '').trim(),
          imageUrl: data.song.imageUrl ? String(data.song.imageUrl) : undefined,
        });
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [roomCode, songPreview]);

  const handleOpenApp = () => {
    if (!roomCode) {
      window.location.href = 'rhythmx://listen';
      return;
    }
    const appPath = `listen?party=${encodeURIComponent(roomCode)}`;
    window.location.href = `intent://${appPath}#Intent;scheme=rhythmx;package=com.rhythmx.app;end`;
    window.setTimeout(() => {
      if (!document.hidden) {
        window.location.href = `rhythmx://${appPath}`;
      }
    }, 450);
  };

  const handleCopyCode = async () => {
    if (!roomCode) return;
    try {
      await navigator.clipboard.writeText(roomCode);
      setCopiedCode(true);
      window.setTimeout(() => setCopiedCode(false), 2000);
    } catch {}
  };

  return (
    <main className="min-h-screen bg-[#060508] text-white flex items-center justify-center p-5">
      <div className="w-full max-w-[360px] rounded-[32px] bg-[#0D0B10]/96 border border-white/[0.10] shadow-[0_28px_80px_rgba(0,0,0,0.88)] p-7 text-center space-y-5">
        <div className="flex flex-col items-center gap-3 pt-1">
          <img
            src="/icon.svg"
            alt="RhythmX Logo"
            className="w-16 h-16 rounded-[20px] shadow-[0_14px_34px_rgba(255,46,85,0.22)] ring-1 ring-white/15"
          />
          <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-white/[0.05] border border-white/[0.08]">
            <span className="w-1.5 h-1.5 rounded-full bg-rose-500 animate-pulse" />
            <span className="text-[10px] font-semibold uppercase tracking-[0.16em] text-white/70">
              Listen Together
            </span>
          </div>
        </div>

        <div className="space-y-1.5">
          <h1 className="text-[21px] font-bold tracking-tight text-white">
            Open in RhythmX App
          </h1>
          <p className="text-[12.5px] leading-relaxed text-white/60">
            Get the RhythmX Android app to listen in zero-latency sync with your friends.
          </p>
        </div>

        {(songPreview?.title || roomCode) && (
          <div className="flex items-center justify-between gap-2.5 rounded-2xl bg-white/[0.04] border border-white/[0.08] p-2.5 text-left">
            <div className="flex items-center gap-2.5 min-w-0">
              {songPreview?.imageUrl ? (
                <img
                  src={songPreview.imageUrl}
                  alt={songPreview.title}
                  className="w-10 h-10 rounded-xl object-cover shrink-0 border border-white/10"
                />
              ) : (
                <div className="w-10 h-10 rounded-xl bg-white/[0.06] border border-white/10 flex items-center justify-center shrink-0">
                  <img src="/icon.svg" alt="" className="w-6 h-6 opacity-80" />
                </div>
              )}
              <div className="min-w-0">
                <p className="text-xs font-semibold text-white truncate">
                  {songPreview?.title || 'Live Sync Room'}
                </p>
                <p className="text-[11px] text-white/50 truncate">
                  {songPreview?.artist || (roomCode ? `Room • ${roomCode.slice(-6)}` : 'RhythmX Session')}
                </p>
              </div>
            </div>
            {roomCode && (
              <button
                type="button"
                onClick={handleCopyCode}
                title="Copy Room Code"
                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-full bg-white/[0.07] hover:bg-white/[0.14] text-[10px] font-semibold text-white/80 shrink-0 transition-colors"
              >
                {copiedCode ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
                <span>{copiedCode ? 'Copied' : 'Code'}</span>
              </button>
            )}
          </div>
        )}

        <div className="space-y-2.5 pt-1">
          <a
            href={APK_DOWNLOAD_PATH}
            download="RhythmX.apk"
            onClick={() => setApkRequested(true)}
            className="w-full h-12 inline-flex items-center justify-center gap-2 px-5 rounded-full bg-white text-[#0A090D] hover:bg-neutral-100 text-[13.5px] font-bold shadow-[0_10px_28px_rgba(255,255,255,0.14)] active:scale-[0.99] transition-all"
          >
            <Download className="w-4 h-4" />
            <span>{apkRequested ? 'Downloading RhythmX.apk…' : 'Install RhythmX App'}</span>
          </a>

          {apkRequested && (
            <p className="text-[11px] text-emerald-300/90 font-medium px-2">
              Open the downloaded RhythmX.apk to install, then tap Open in App below.
            </p>
          )}

          <button
            type="button"
            onClick={handleOpenApp}
            className="w-full h-11 inline-flex items-center justify-center gap-2 px-5 rounded-full bg-white/[0.07] hover:bg-white/[0.12] border border-white/[0.10] text-[13px] font-semibold text-white active:scale-[0.99] transition-all cursor-pointer"
          >
            <ExternalLink className="w-3.5 h-3.5 text-white/80" />
            <span>Already installed? Open in App</span>
          </button>
        </div>
      </div>
    </main>
  );
}
