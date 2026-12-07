'use client';

import React, { useEffect, useState } from 'react';

const EQUALIZER_BARS = [
  { delay: '0ms', height: 34 },
  { delay: '140ms', height: 42 },
  { delay: '280ms', height: 48 },
  { delay: '420ms', height: 40 },
  { delay: '560ms', height: 32 },
];

export function RhythmXLoadingScreen({
  progress = 68,
  label = 'Tuning Your Sonic Studio',
}: {
  progress?: number;
  label?: string;
}) {
  const clamped = Math.min(100, Math.max(8, progress));

  return (
    <div
      role="status"
      aria-live="polite"
      aria-label="Loading RhythmX"
      className="fixed inset-0 z-[999] flex flex-col items-center justify-center overflow-hidden bg-[#0a0002] bg-[radial-gradient(circle_at_50%_38%,_#74071d_0%,_#29010b_46%,_#070002_100%)] text-white select-none"
    >
      {/* Pure-CSS GPU aura: animates immediately at 0ms from SSR HTML before JS hydrates */}
      <div
        aria-hidden="true"
        style={{ animation: 'rhythmx-glow 2.6s ease-in-out infinite' }}
        className="pointer-events-none absolute w-[320px] h-[320px] sm:w-[420px] sm:h-[420px] rounded-full bg-rose-600/25 blur-[95px]"
      />

      <div className="relative z-10 flex flex-col items-center gap-6 px-6 text-center">
        {/* Frosted glass crest with GPU equalizer bars */}
        <div className="relative w-24 h-24 sm:w-28 sm:h-28 rounded-[30px] flex items-center justify-center bg-white/[0.06] backdrop-blur-2xl border border-white/15 shadow-[0_20px_60px_rgba(225,29,72,0.32),inset_0_1px_0_rgba(255,255,255,0.28)]">
          <span
            aria-hidden="true"
            style={{ animation: 'rhythmx-orbit 8s linear infinite' }}
            className="pointer-events-none absolute -inset-2 rounded-[36px] border border-dashed border-rose-400/25"
          />

          <div className="flex items-center justify-center gap-1.5 h-12">
            {EQUALIZER_BARS.map((bar, idx) => (
              <span
                key={idx}
                style={{
                  height: `${bar.height}px`,
                  animation: 'rhythmx-eq 1.05s ease-in-out infinite',
                  animationDelay: bar.delay,
                  willChange: 'transform, opacity',
                }}
                className="w-2 origin-center rounded-full bg-gradient-to-t from-red-600 via-rose-500 to-rose-200 shadow-[0_0_14px_rgba(244,63,94,0.65)]"
              />
            ))}
          </div>
        </div>

        {/* Wordmark & studio label */}
        <div className="space-y-1.5">
          <div className="text-2xl sm:text-3xl font-extrabold tracking-tight flex items-center justify-center gap-0.5">
            <span className="text-white">Rhythm</span>
            <span className="bg-gradient-to-r from-rose-400 via-red-400 to-amber-200 bg-clip-text text-transparent">
              X
            </span>
          </div>
          <p className="text-[11px] sm:text-xs font-medium tracking-[0.2em] uppercase text-white/60">
            {label}
          </p>
        </div>

        {/* Smooth deterministically filling GPU liquid progress bar */}
        <div className="relative w-44 sm:w-52 h-1.5 rounded-full bg-white/[0.08] overflow-hidden border border-white/10">
          <div
            style={{
              transform: `scaleX(${clamped / 100})`,
              willChange: 'transform',
            }}
            className="h-full w-full origin-left rounded-full bg-gradient-to-r from-red-600 via-rose-500 to-rose-300 shadow-[0_0_12px_rgba(244,63,94,0.85)] transition-transform duration-300 ease-out"
          />
          <span
            aria-hidden="true"
            style={{ animation: 'rhythmx-shimmer 1.3s ease-in-out infinite' }}
            className="pointer-events-none absolute inset-y-0 left-0 w-1/3 bg-gradient-to-r from-transparent via-white/35 to-transparent"
          />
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

    // Smooth visual climb while initial bundle / songs settle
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
