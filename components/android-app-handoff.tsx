'use client';

import { useEffect, useState } from 'react';
import { Check, Copy, Download, ExternalLink, Headphones, Smartphone, X } from 'lucide-react';

const APK_DOWNLOAD_PATH = '/downloads/RhythmX.apk';

interface HandoffTarget {
  autoIntentUri: string;
  directIntentUri: string;
  schemeUri: string;
  isPartyRoom: boolean;
  roomCode: string | null;
  songId: string | null;
  key: string;
  title: string;
  subtitle: string;
}

export function AndroidAppHandoff() {
  const [target, setTarget] = useState<HandoffTarget | null>(null);
  const [needsInstallPrompt, setNeedsInstallPrompt] = useState(false);
  const [apkRequested, setApkRequested] = useState(false);
  const [copiedCode, setCopiedCode] = useState(false);
  const [webFallbackMode, setWebFallbackMode] = useState(false);
  const [bannerDismissed, setBannerDismissed] = useState(false);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    if (!/Android/i.test(navigator.userAgent)) return;

    const url = new URL(window.location.href);
    const params = url.searchParams;

    let party = params.get('party');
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
      title: isPartyRoom ? 'Join Listen Together in RhythmX App' : 'Play Track in RhythmX App',
      subtitle: isPartyRoom
        ? 'Install the RhythmX Android APK first so audio sync, reactions & chat run natively in the app.'
        : 'Install the RhythmX Android APK to play this track directly inside the native app.',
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
      // Try launching installed APK first; if missing, browser_fallback_url sets ?install=1
      window.location.href = autoIntentUri;
    }
  }, []);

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
      <div className="fixed top-3 left-1/2 -translate-x-1/2 z-[120] w-[calc(100%-24px)] max-w-md rounded-2xl bg-[#180309]/95 backdrop-blur-xl border border-rose-400/35 shadow-[0_14px_36px_rgba(0,0,0,0.65)] px-3.5 py-2.5 flex items-center justify-between gap-2.5 text-white">
        <div className="min-w-0">
          <p className="text-xs font-bold truncate">{target.title}</p>
          <p className="text-[11px] text-white/65 truncate">Native Android APK ready</p>
        </div>
        <div className="flex items-center gap-1.5 shrink-0">
          <button
            type="button"
            onClick={handleOpenInstalledApp}
            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-xs font-bold text-white shadow-sm active:scale-95 transition-transform"
          >
            <span>Open App</span>
            <ExternalLink className="w-3.5 h-3.5" />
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
    <div className="fixed inset-0 z-[130] flex items-center justify-center p-5 bg-[#090206]/92 backdrop-blur-2xl text-white">
      <div className="w-full max-w-md rounded-[28px] bg-gradient-to-b from-[#230713]/95 via-[#13040b]/95 to-[#0b0308]/98 border border-rose-400/30 shadow-[0_24px_80px_rgba(225,29,72,0.32)] p-6 space-y-5">
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="w-12 h-12 rounded-2xl bg-gradient-to-br from-red-600 to-rose-500 flex items-center justify-center shadow-lg shadow-rose-950/50 shrink-0">
              <Headphones className="w-6 h-6 text-white" />
            </div>
            <div>
              <span className="inline-flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-widest text-rose-300">
                <Smartphone className="w-3 h-3" />
                {needsInstallPrompt ? 'RhythmX App Not Detected' : 'RhythmX Android Invite'}
              </span>
              <h2 className="text-lg font-extrabold leading-tight text-white mt-0.5">
                {needsInstallPrompt ? 'Install RhythmX APK First' : target.title}
              </h2>
            </div>
          </div>
          <button
            type="button"
            onClick={handleContinueOnWeb}
            aria-label="Close and continue in browser"
            className="p-2 rounded-full bg-white/10 hover:bg-white/15 text-white/70 shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-xs leading-relaxed text-white/75">
          {target.subtitle}
        </p>

        {target.roomCode && (
          <div className="flex items-center justify-between gap-2 rounded-2xl bg-white/[0.06] border border-white/10 px-3.5 py-2.5">
            <div className="min-w-0">
              <p className="text-[10px] uppercase tracking-wider text-white/50 font-semibold">Room Code</p>
              <p className="text-xs font-mono font-bold text-rose-200 truncate">{target.roomCode}</p>
            </div>
            <button
              type="button"
              onClick={handleCopyCode}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-white/10 hover:bg-white/20 text-[11px] font-bold text-white shrink-0"
            >
              {copiedCode ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
              <span>{copiedCode ? 'Copied' : 'Copy'}</span>
            </button>
          </div>
        )}

        <div className="space-y-2.5">
          <a
            href={APK_DOWNLOAD_PATH}
            download="RhythmX.apk"
            onClick={() => setApkRequested(true)}
            className="w-full inline-flex items-center justify-center gap-2 px-5 py-3.5 rounded-2xl bg-gradient-to-r from-red-600 via-rose-500 to-pink-500 text-sm font-extrabold text-white shadow-[0_12px_28px_rgba(225,29,72,0.4)] active:scale-[0.99] transition-transform"
          >
            <Download className="w-4 h-4" />
            <span>{apkRequested ? 'Downloading RhythmX.apk…' : '1. Download & Install RhythmX APK'}</span>
          </a>

          {apkRequested && (
            <p className="text-[11px] text-center text-emerald-300/90 font-medium px-2">
              Open the downloaded RhythmX.apk to install it, then tap Step 2 below to jump into the room.
            </p>
          )}

          <button
            type="button"
            onClick={handleOpenInstalledApp}
            className="w-full inline-flex items-center justify-center gap-2 px-5 py-3.5 rounded-2xl bg-white text-[#120408] hover:bg-rose-50 text-sm font-extrabold shadow-md active:scale-[0.99] transition-transform cursor-pointer"
          >
            <ExternalLink className="w-4 h-4" />
            <span>2. Already Installed? Open in RhythmX App</span>
          </button>
        </div>

        <button
          type="button"
          onClick={handleContinueOnWeb}
          className="w-full text-center text-[11px] text-white/45 hover:text-white/75 underline underline-offset-4 transition-colors cursor-pointer"
        >
          Continue on vercel.app web player instead
        </button>
      </div>
    </div>
  );
}
