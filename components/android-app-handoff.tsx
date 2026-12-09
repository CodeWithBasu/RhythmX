'use client';

import { useEffect, useState } from 'react';
import { Check, Copy, Download, ExternalLink, X } from 'lucide-react';
import type { PartySongPreview } from '@/lib/party-server';

const APK_DOWNLOAD_PATH = '/downloads/RhythmX.apk';

interface AndroidAppHandoffProps {
  partyIdOverride?: string | null;
  initialSong?: PartySongPreview | null;
}

interface HandoffTarget {
  autoIntentUri: string;
  directIntentUri: string;
  schemeUri: string;
  isPartyRoom: boolean;
  roomCode: string | null;
  songId: string | null;
  key: string;
}

function isAndroidDevice(): boolean {
  if (typeof navigator === 'undefined') return false;
  if (/Android/i.test(navigator.userAgent)) return true;
  // Detect Android browsers even when Desktop Site is enabled
  return /Linux/i.test(navigator.userAgent) && navigator.maxTouchPoints > 1;
}

export function AndroidAppHandoff({
  partyIdOverride = null,
  initialSong = null,
}: AndroidAppHandoffProps = {}) {
  const [target, setTarget] = useState<HandoffTarget | null>(null);
  const [songPreview, setSongPreview] = useState<PartySongPreview | null>(initialSong);
  const [needsInstallPrompt, setNeedsInstallPrompt] = useState(false);
  const [apkRequested, setApkRequested] = useState(false);
  const [copiedCode, setCopiedCode] = useState(false);
  const [webFallbackMode, setWebFallbackMode] = useState(false);
  const [bannerDismissed, setBannerDismissed] = useState(false);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    if (!isAndroidDevice()) return;

    const url = new URL(window.location.href);
    const params = url.searchParams;

    let party = params.get('party') || partyIdOverride || null;
    if (!party) {
      const pathMatch = url.pathname.match(/\/party\/([0-9a-fA-F]{24})/i);
      if (pathMatch?.[1]) party = pathMatch[1];
    }
    const song = params.get('song');
    const isPartyRoom = Boolean(party && /^[0-9a-fA-F]{24}$/.test(party));
    const hasSong = Boolean(song && song.trim().length > 0);
    if (!isPartyRoom && !hasSong) return;

    const appPath = isPartyRoom
      ? `listen?party=${encodeURIComponent(party!)}`
      : `player?song=${encodeURIComponent(song!.trim())}`;

    const installFallbackUrl = new URL(window.location.href);
    installFallbackUrl.searchParams.delete('web');
    installFallbackUrl.searchParams.set('install', '1');
    if (isPartyRoom && !installFallbackUrl.searchParams.has('party') && party) {
      installFallbackUrl.searchParams.set('party', party);
    }

    const autoIntentUri =
      `intent://${appPath}#Intent;scheme=rhythmx;package=com.rhythmx.app;` +
      `S.browser_fallback_url=${encodeURIComponent(installFallbackUrl.toString())};end`;
    const directIntentUri =
      `intent://${appPath}#Intent;scheme=rhythmx;package=com.rhythmx.app;end`;
    const schemeUri = `rhythmx://${appPath}`;

    const key = isPartyRoom ? `party:${party}` : `song:${song!.trim()}`;
    const isInstallBounce = params.get('install') === '1';
    const isWebForced = params.get('web') === '1';

    setTarget({
      autoIntentUri,
      directIntentUri,
      schemeUri,
      isPartyRoom,
      roomCode: isPartyRoom ? party : null,
      songId: hasSong ? song!.trim() : null,
      key,
    });

    if (isWebForced) {
      setWebFallbackMode(true);
      return;
    }

    if (isInstallBounce) {
      setNeedsInstallPrompt(true);
      return;
    }

    const triedKey = `rx_app_tried_${key}`;
    if (sessionStorage.getItem(triedKey) !== '1') {
      sessionStorage.setItem(triedKey, '1');
      window.location.href = autoIntentUri;

      // Fallback guard for WhatsApp/Instagram in-app WebViews or browsers that do not bounce browser_fallback_url
      const timer = window.setTimeout(() => {
        if (!document.hidden) {
          setNeedsInstallPrompt(true);
        }
      }, 750);
      return () => window.clearTimeout(timer);
    } else {
      // Returning/reopening tab with app still not launched -> present crisp install popup
      setNeedsInstallPrompt(true);
    }
  }, [partyIdOverride]);

  // Fetch room track info cleanly when initialSong wasn't SSR-hydrated
  useEffect(() => {
    const roomCode = target?.roomCode;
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
  }, [target?.roomCode, songPreview]);

  const handleOpenInstalledApp = () => {
    if (!target) return;
    window.location.href = target.directIntentUri;
    window.setTimeout(() => {
      if (!document.hidden) {
        window.location.href = target.schemeUri;
      }
    }, 450);
  };

  const handleCopyCode = async () => {
    if (!target?.roomCode) return;
    try {
      await navigator.clipboard.writeText(target.roomCode);
      setCopiedCode(true);
      window.setTimeout(() => setCopiedCode(false), 2000);
    } catch {}
  };

  const handleContinueOnWeb = () => {
    setWebFallbackMode(true);
    setBannerDismissed(true);
    try {
      const nextUrl = new URL(window.location.href);
      nextUrl.searchParams.delete('install');
      nextUrl.searchParams.set('web', '1');
      if (target?.roomCode && !nextUrl.searchParams.has('party')) {
        nextUrl.searchParams.set('party', target.roomCode);
      }
      if (nextUrl.pathname !== '/player') {
        nextUrl.pathname = '/player';
        window.location.replace(nextUrl.toString());
        return;
      }
      window.history.replaceState({}, '', nextUrl.toString());
    } catch {}
  };

  if (!target) return null;

  if (webFallbackMode) {
    if (bannerDismissed) return null;
    return (
      <div className="fixed top-3 left-1/2 -translate-x-1/2 z-[120] w-[calc(100%-24px)] max-w-md rounded-full bg-[#0C0B0F]/95 backdrop-blur-xl border border-white/[0.10] shadow-[0_14px_36px_rgba(0,0,0,0.65)] pl-2.5 pr-2 py-2 flex items-center justify-between gap-2.5 text-white">
        <div className="flex items-center gap-2.5 min-w-0">
          <img src="/icon.svg" alt="RhythmX" className="w-8 h-8 rounded-full shrink-0" />
          <div className="min-w-0">
            <p className="text-xs font-semibold truncate">RhythmX App</p>
            <p className="text-[11px] text-white/55 truncate">Open session natively</p>
          </div>
        </div>
        <div className="flex items-center gap-1.5 shrink-0">
          <button
            type="button"
            onClick={handleOpenInstalledApp}
            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-full bg-white text-[#0A090D] text-xs font-bold active:scale-95 transition-transform"
          >
            <span>Open</span>
            <ExternalLink className="w-3 h-3" />
          </button>
          <button
            type="button"
            onClick={() => setBannerDismissed(true)}
            aria-label="Dismiss app prompt"
            className="p-1.5 rounded-full bg-white/10 hover:bg-white/20 text-white/75"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="fixed inset-0 z-[130] flex items-center justify-center p-5 bg-[#060508]/92 backdrop-blur-2xl text-white">
      <div className="relative w-full max-w-[360px] rounded-[32px] bg-[#0D0B10]/96 border border-white/[0.10] shadow-[0_28px_80px_rgba(0,0,0,0.88)] p-7 text-center space-y-5">
        <button
          type="button"
          onClick={handleContinueOnWeb}
          aria-label="Close and continue in browser"
          className="absolute top-4 right-4 p-2 rounded-full bg-white/[0.06] hover:bg-white/[0.12] text-white/60 transition-colors"
        >
          <X className="w-4 h-4" />
        </button>

        {/* Minimalist Signature RhythmX Logo */}
        <div className="flex flex-col items-center gap-3 pt-1">
          <img
            src="/icon.svg"
            alt="RhythmX Logo"
            className="w-16 h-16 rounded-[20px] shadow-[0_14px_34px_rgba(255,46,85,0.22)] ring-1 ring-white/15"
          />
          <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-white/[0.05] border border-white/[0.08]">
            <span className="w-1.5 h-1.5 rounded-full bg-rose-500 animate-pulse" />
            <span className="text-[10px] font-semibold uppercase tracking-[0.16em] text-white/70">
              {target.isPartyRoom ? 'Listen Together' : 'RhythmX Studio'}
            </span>
          </div>
        </div>

        {/* Clean Title + Message */}
        <div className="space-y-1.5">
          <h2 className="text-[21px] font-bold tracking-tight text-white">
            {needsInstallPrompt ? 'Install RhythmX App First' : 'Open in RhythmX App'}
          </h2>
          <p className="text-[12.5px] leading-relaxed text-white/60">
            {target.isPartyRoom
              ? 'Get the RhythmX Android app to listen in zero-latency sync with your friends.'
              : 'Install the RhythmX Android app to stream this track seamlessly.'}
          </p>
        </div>

        {/* Sleek Live Room Preview Pill */}
        {(songPreview?.title || target.roomCode) && (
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
                  {songPreview?.artist || (target.roomCode ? `Room • ${target.roomCode.slice(-6)}` : 'RhythmX Session')}
                </p>
              </div>
            </div>
            {target.roomCode && (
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

        {/* Minimal Luxury Action Stack */}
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
            onClick={handleOpenInstalledApp}
            className="w-full h-11 inline-flex items-center justify-center gap-2 px-5 rounded-full bg-white/[0.07] hover:bg-white/[0.12] border border-white/[0.10] text-[13px] font-semibold text-white active:scale-[0.99] transition-all cursor-pointer"
          >
            <ExternalLink className="w-3.5 h-3.5 text-white/80" />
            <span>Already installed? Open in App</span>
          </button>
        </div>

        <button
          type="button"
          onClick={handleContinueOnWeb}
          className="w-full text-center text-[12px] text-white/45 hover:text-white/75 transition-colors cursor-pointer pt-0.5"
        >
          Continue in browser instead
        </button>
      </div>
    </div>
  );
}
