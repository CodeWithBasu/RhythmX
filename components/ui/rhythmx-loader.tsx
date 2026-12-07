'use client';

import React, { useEffect, useState } from 'react';

const EQUALIZER_BARS = [
  { delay: '0ms', height: 22 },
  { delay: '160ms', height: 32 },
  { delay: '320ms', height: 26 },
  { delay: '480ms', height: 34 },
  { delay: '640ms', height: 20 },
];

export function RhythmXLoadingScreen({
  progress = 68,
}: {
  progress?: number;
}) {
  const clamped = Math.min(100, Math.max(8, progress));

  return (
    <div
      role="status"
      aria-live="polite"
      aria-label="Loading RhythmX"
      className="fixed inset-0 z-[999] flex flex-col items-center justify-center overflow-hidden bg-[#070002] bg-[radial-gradient(circle_at_50%_44%,_#5c0618_0%,_#1e0107_46%,_#060002_100%)] text-white select-none"
    >
      {/* Whisper-soft central ambient crimson glow */}
      <div
        aria-hidden="true"
        style={{ animation: 'rhythmx-glow 3.2s ease-in-out infinite' }}
        className="pointer-events-none absolute w-[260px] h-[260px] sm:w-[340px] sm:h-[340px] rounded-full bg-rose-600/20 blur-[90px]"
      />

      <div className="relative z-10 flex flex-col items-center gap-7 px-6 text-center">
        {/* Minimalist circular frosted glass orb with delicate acoustic wave bars */}
        <div className="relative flex items-center justify-center">
          <span
            aria-hidden="true"
            style={{ animation: 'rhythmx-ripple 2.4s cubic-bezier(0.22, 1, 0.36, 1) infinite' }}
            className="pointer-events-none absolute inset-0 rounded-full border border-rose-300/35"
          />

          <div className="relative w-[76px] h-[76px] sm:w-[84px] sm:h-[84px] rounded-full flex items-center justify-center bg-white/[0.045] backdrop-blur-2xl border border-white/15 shadow-[0_18px_50px_rgba(0,0,0,0.55),0_0_32px_rgba(225,29,72,0.22),inset_0_1px_0_rgba(255,255,255,0.28)]">
            <div className="flex items-center justify-center gap-[5px] h-9">
              {EQUALIZER_BARS.map((bar, idx) => (
                <span
                  key={idx}
                  style={{
                    height: `${bar.height}px`,
                    animation: 'rhythmx-eq 1.15s ease-in-out infinite',
                    animationDelay: bar.delay,
                    willChange: 'transform, opacity',
                  }}
                  className="w-[3.5px] origin-center rounded-full bg-gradient-to-t from-rose-500 via-rose-300 to-white shadow-[0_0_10px_rgba(251,113,133,0.45)]"
                />
              ))}
            </div>
          </div>
        </div>

        {/* Clean minimal wordmark + hairline progress filament */}
        <div className="flex flex-col items-center gap-4">
          <div className="text-[22px] sm:text-[26px] font-semibold tracking-tight flex items-center justify-center">
            <span className="text-white/95">Rhythm</span>
            <span className="bg-gradient-to-br from-rose-300 via-rose-400 to-red-500 bg-clip-text text-transparent font-bold">
              X
            </span>
          </div>

          <div className="relative w-32 sm:w-36 h-[2px] rounded-full bg-white/[0.08] overflow-hidden">
            <div
              style={{
                transform: `scaleX(${clamped / 100})`,
                willChange: 'transform',
              }}
              className="h-full w-full origin-left rounded-full bg-gradient-to-r from-red-600/80 via-rose-400 to-white/95 shadow-[0_0_8px_rgba(244,63,94,0.7)] transition-transform duration-300 ease-out"
            />
            <span
              aria-hidden="true"
              style={{ animation: 'rhythmx-shimmer 1.4s ease-in-out infinite' }}
              className="pointer-events-none absolute inset-y-0 left-0 w-1/3 bg-gradient-to-r from-transparent via-white/45 to-transparent"
            />
          </div>
        </div>
      </div>
    </div>
  );
}

export function ReloadSplashController({ children }: { children: React.ReactNode }) {
  const [phase, setPhase] = useState<'loading' | 'exiting' | 'done'>('loading');
  const [progress, setProgress] = useState(26);

  useEffect(() => {
    const pathname = window.location.pathname || '';
    const isPlayerRoute =
      pathname === '/player' || pathname.startsWith('/player/') || pathname === '/player.html';

    const startedAt = Date.now();
    const minDuration = isPlayerRoute ? 750 : 550;
    const maxDuration = isPlayerRoute ? 3600 : 850;

    let finished = false;
    const timers: number[] = [];

    timers.push(window.setTimeout(() => setProgress((p) => Math.max(p, 64)), 140));
    timers.push(window.setTimeout(() => setProgress((p) => Math.max(p, 84)), 460));
    if (isPlayerRoute) {
      timers.push(window.setTimeout(() => setProgress((p) => Math.max(p, 92)), 1100));
    }

    const completeSplash = () => {
      if (finished) return;
      finished = true;
      setProgress(100);
      timers.push(
        window.setTimeout(() => {
          setPhase('exiting');
          timers.push(window.setTimeout(() => setPhase('done'), 380));
        }, 150)
      );
    };

    const scheduleAfterMin = () => {
      const remaining = Math.max(0, minDuration - (Date.now() - startedAt));
      timers.push(window.setTimeout(completeSplash, remaining));
    };

    if (isPlayerRoute) {
      window.addEventListener('rhythmx:player-ready', scheduleAfterMin, { once: true });
      if ((window as unknown as { __rhythmxPlayerReady?: boolean }).__rhythmxPlayerReady) {
        scheduleAfterMin();
      }
    } else {
      scheduleAfterMin();
    }

    timers.push(window.setTimeout(completeSplash, maxDuration));

    return () => {
      window.removeEventListener('rhythmx:player-ready', scheduleAfterMin);
      timers.forEach((id) => window.clearTimeout(id));
    };
  }, []);

  return (
    <>
      {children}
      {phase !== 'done' && (
        <div
          className={`fixed inset-0 z-[999] transition-[opacity,transform] duration-[380ms] ease-out ${
            phase === 'exiting'
              ? 'opacity-0 scale-[1.025] pointer-events-none'
              : 'opacity-100 scale-100 pointer-events-auto'
          }`}
        >
          <RhythmXLoadingScreen progress={progress} />
        </div>
      )}
    </>
  );
}
