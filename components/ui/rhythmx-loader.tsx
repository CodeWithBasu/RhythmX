'use client';

import React, { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';

const EQUALIZER_BARS = [
  { delay: 0, base: 14, peak: 34 },
  { delay: 0.14, base: 20, peak: 42 },
  { delay: 0.28, base: 26, peak: 48 },
  { delay: 0.42, base: 18, peak: 40 },
  { delay: 0.56, base: 14, peak: 32 },
];

export function RhythmXLoadingScreen() {
  return (
    <div
      role="status"
      aria-live="polite"
      aria-label="Loading RhythmX"
      className="fixed inset-0 z-[999] flex flex-col items-center justify-center overflow-hidden bg-[#0a0002] bg-[radial-gradient(circle_at_50%_38%,_#74071d_0%,_#29010b_46%,_#070002_100%)] text-white select-none"
    >
      {/* Soft ambient crimson aura */}
      <motion.div
        aria-hidden="true"
        animate={{ scale: [0.95, 1.08, 0.95], opacity: [0.35, 0.6, 0.35] }}
        transition={{ duration: 2.6, repeat: Infinity, ease: 'easeInOut' }}
        className="pointer-events-none absolute w-[320px] h-[320px] sm:w-[420px] sm:h-[420px] rounded-full bg-rose-600/25 blur-[95px]"
      />

      <div className="relative z-10 flex flex-col items-center gap-6 px-6 text-center">
        {/* Frosted glass circular crest with animated equalizer waveform */}
        <motion.div
          initial={{ scale: 0.9, opacity: 0 }}
          animate={{ scale: 1, opacity: 1 }}
          transition={{ duration: 0.42, ease: [0.22, 1, 0.36, 1] }}
          className="relative w-24 h-24 sm:w-28 sm:h-28 rounded-[30px] flex items-center justify-center bg-white/[0.06] backdrop-blur-2xl border border-white/15 shadow-[0_20px_60px_rgba(225,29,72,0.32),inset_0_1px_0_rgba(255,255,255,0.28)]"
        >
          <motion.span
            aria-hidden="true"
            animate={{ rotate: 360 }}
            transition={{ duration: 8, repeat: Infinity, ease: 'linear' }}
            className="pointer-events-none absolute -inset-2 rounded-[36px] border border-dashed border-rose-400/25"
          />

          <div className="flex items-center justify-center gap-1.5 h-12">
            {EQUALIZER_BARS.map((bar, idx) => (
              <motion.span
                key={idx}
                animate={{
                  height: [bar.base, bar.peak, Math.round(bar.base * 1.15), Math.round(bar.peak * 0.85), bar.base],
                  opacity: [0.75, 1, 0.85, 1, 0.75],
                }}
                transition={{
                  duration: 1.15,
                  repeat: Infinity,
                  delay: bar.delay,
                  ease: 'easeInOut',
                }}
                style={{ height: bar.base }}
                className="w-2 rounded-full bg-gradient-to-t from-red-600 via-rose-500 to-rose-200 shadow-[0_0_14px_rgba(244,63,94,0.65)]"
              />
            ))}
          </div>
        </motion.div>

        {/* Wordmark & subtle subtitle */}
        <motion.div
          initial={{ y: 8, opacity: 0 }}
          animate={{ y: 0, opacity: 1 }}
          transition={{ duration: 0.45, delay: 0.08, ease: [0.22, 1, 0.36, 1] }}
          className="space-y-1.5"
        >
          <div className="text-2xl sm:text-3xl font-extrabold tracking-tight flex items-center justify-center gap-0.5">
            <span className="text-white">Rhythm</span>
            <span className="bg-gradient-to-r from-rose-400 via-red-400 to-amber-200 bg-clip-text text-transparent">
              X
            </span>
          </div>
          <p className="text-[11px] sm:text-xs font-medium tracking-[0.2em] uppercase text-white/55">
            Tuning Your Sonic Studio
          </p>
        </motion.div>

        {/* Smooth glowing liquid progress rail */}
        <div className="w-44 sm:w-52 h-1 rounded-full bg-white/[0.08] overflow-hidden border border-white/10">
          <motion.div
            initial={{ x: '-65%' }}
            animate={{ x: '115%' }}
            transition={{ duration: 1.25, repeat: Infinity, ease: [0.45, 0, 0.55, 1] }}
            className="h-full w-2/3 rounded-full bg-gradient-to-r from-transparent via-rose-500 to-red-300 shadow-[0_0_12px_rgba(244,63,94,0.9)]"
          />
        </div>
      </div>
    </div>
  );
}

export function ReloadSplashController({ children }: { children: React.ReactNode }) {
  const [visible, setVisible] = useState(true);

  useEffect(() => {
    const isPlayerRoute = window.location.pathname?.startsWith('/player');
    const startedAt = Date.now();
    const minDuration = isPlayerRoute ? 850 : 650;
    const maxDuration = isPlayerRoute ? 2400 : 800;

    let dismissed = false;
    let delayTimer: number | undefined;
    let fallbackTimer: number | undefined;

    const dismiss = () => {
      if (dismissed) return;
      dismissed = true;
      setVisible(false);
    };

    const scheduleAfterMin = () => {
      const remaining = Math.max(0, minDuration - (Date.now() - startedAt));
      window.clearTimeout(delayTimer);
      delayTimer = window.setTimeout(dismiss, remaining);
    };

    const onPlayerReady = () => {
      scheduleAfterMin();
    };

    if (isPlayerRoute) {
      window.addEventListener('rhythmx:player-ready', onPlayerReady, { once: true });
      if ((window as unknown as { __rhythmxPlayerReady?: boolean }).__rhythmxPlayerReady) {
        scheduleAfterMin();
      }
    }

    fallbackTimer = window.setTimeout(dismiss, maxDuration);

    return () => {
      window.removeEventListener('rhythmx:player-ready', onPlayerReady);
      window.clearTimeout(delayTimer);
      window.clearTimeout(fallbackTimer);
    };
  }, []);

  return (
    <>
      {children}
      <AnimatePresence>
        {visible && (
          <motion.div
            key="rhythmx-reload-splash"
            initial={{ opacity: 1 }}
            exit={{ opacity: 0, scale: 1.03 }}
            transition={{ duration: 0.42, ease: [0.22, 1, 0.36, 1] }}
            className="fixed inset-0 z-[999] pointer-events-auto"
          >
            <RhythmXLoadingScreen />
          </motion.div>
        )}
      </AnimatePresence>
    </>
  );
}
