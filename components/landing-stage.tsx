'use client';

import React, { useEffect, useRef, useState } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import {
  AudioLines,
  Disc3,
  Flame,
  Headphones,
  Heart,
  Play,
  Radio,
  Sparkles,
  Upload,
  Users,
  Volume2,
  Waves,
  Zap,
} from 'lucide-react';

type VisualizerThemeKey = 'neon' | 'synthwave' | 'matrix' | 'ocean';

const THEME_PALETTES: Record<
  VisualizerThemeKey,
  { label: string; stops: Array<[number, string]>; dot: string }
> = {
  neon: {
    label: 'Neon',
    stops: [
      [0, 'hsl(280, 92%, 62%)'],
      [0.28, 'hsl(218, 92%, 62%)'],
      [0.52, 'hsl(168, 92%, 60%)'],
      [0.78, 'hsl(88, 92%, 60%)'],
      [1, 'hsl(30, 92%, 62%)'],
    ],
    dot: 'bg-gradient-to-r from-violet-500 via-cyan-400 to-orange-400',
  },
  synthwave: {
    label: 'Synthwave',
    stops: [
      [0, 'hsl(320, 92%, 62%)'],
      [0.5, 'hsl(10, 92%, 62%)'],
      [1, 'hsl(55, 92%, 64%)'],
    ],
    dot: 'bg-gradient-to-r from-pink-500 via-rose-500 to-amber-300',
  },
  matrix: {
    label: 'Matrix',
    stops: [
      [0, 'hsl(142, 85%, 48%)'],
      [1, 'hsl(118, 98%, 68%)'],
    ],
    dot: 'bg-gradient-to-r from-emerald-500 to-lime-400',
  },
  ocean: {
    label: 'Ocean',
    stops: [
      [0, 'hsl(225, 92%, 60%)'],
      [0.5, 'hsl(195, 94%, 60%)'],
      [1, 'hsl(165, 92%, 64%)'],
    ],
    dot: 'bg-gradient-to-r from-blue-500 via-sky-400 to-teal-300',
  },
};

const MOOD_DECKS = [
  {
    id: 'party',
    name: 'Party',
    track: '~/ Aankh Marey (Simmba)',
    artist: 'Neha Kakkar • 132 BPM',
    accent: 'from-rose-500 via-red-500 to-amber-400',
    ring: 'border-rose-400/40 shadow-[0_0_45px_rgba(244,63,94,0.38)]',
    badge: 'bg-rose-500/20 text-rose-200 border-rose-400/30',
    bars: [0.68, 0.94, 0.82, 0.98, 0.74, 0.88, 0.62, 0.79],
  },
  {
    id: 'flight',
    name: 'Flight',
    track: '~/ Blinding Lights',
    artist: 'The Weeknd • 171 BPM',
    accent: 'from-indigo-500 via-sky-400 to-cyan-300',
    ring: 'border-sky-400/40 shadow-[0_0_45px_rgba(56,189,248,0.34)]',
    badge: 'bg-sky-500/20 text-sky-200 border-sky-400/30',
    bars: [0.54, 0.76, 0.92, 0.68, 0.85, 0.94, 0.71, 0.6],
  },
  {
    id: 'sad',
    name: 'Sad',
    track: '~/ Saiyaara',
    artist: 'Mohit Chauhan • 88 BPM',
    accent: 'from-violet-500 via-purple-400 to-indigo-400',
    ring: 'border-violet-400/40 shadow-[0_0_45px_rgba(167,139,250,0.34)]',
    badge: 'bg-violet-500/20 text-violet-200 border-violet-400/30',
    bars: [0.42, 0.6, 0.52, 0.72, 0.48, 0.63, 0.39, 0.45],
  },
  {
    id: 'romantic',
    name: 'Romantic',
    track: '~/ Pal Pal Dil Ke Paas',
    artist: 'Arijit Singh • 96 BPM',
    accent: 'from-pink-500 via-rose-400 to-red-400',
    ring: 'border-pink-400/40 shadow-[0_0_45px_rgba(244,114,182,0.35)]',
    badge: 'bg-pink-500/20 text-pink-200 border-pink-400/30',
    bars: [0.48, 0.68, 0.84, 0.76, 0.64, 0.78, 0.56, 0.52],
  },
];

const LYRICS_PREVIEW = [
  'Feel the sub-bass drop in 4096-FFT clarity',
  'Spatial 8D stereo sweeping seamlessly left to right',
  'Zero-latency cloud sync locked to every single beat',
];

interface FloatingReaction {
  id: number;
  emoji: string;
  xOffset: number;
}

/**
 * Interactive Slide 0: Live animated medium-bar spectrum canvas that responds
 * to pointer frequency sweep, beat-drop clicks, and color theme toggles.
 */
function VisualizerShowcase() {
  const [theme, setTheme] = useState<VisualizerThemeKey>('neon');
  const [pulseBoost, setPulseBoost] = useState(0);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const hoverNormRef = useRef<number | null>(null);
  const pulseRef = useRef(0);
  const themeRef = useRef<VisualizerThemeKey>(theme);

  themeRef.current = theme;

  const triggerDrop = () => {
    pulseRef.current = 1;
    setPulseBoost((prev) => prev + 1);
  };

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const parent = canvas.parentElement;
    if (!parent) return;

    const bars = 40;
    const heights = new Array<number>(bars).fill(0.32);
    let width = 0;
    let height = 0;
    let gradCache: { theme: VisualizerThemeKey; width: number; grad: CanvasGradient } | null = null;
    let rafId = 0;

    const syncCanvasSize = () => {
      const w = parent.clientWidth;
      const h = parent.clientHeight;
      if (w <= 0 || h <= 0) return;
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.round(w * dpr);
      canvas.height = Math.round(h * dpr);
      const ctx = canvas.getContext('2d');
      if (ctx) ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      width = w;
      height = h;
      gradCache = null;
    };

    syncCanvasSize();
    const observer = new ResizeObserver(syncCanvasSize);
    observer.observe(parent);

    let last = performance.now();
    const render = (now: number) => {
      const dt = Math.min(2.2, Math.max(0.4, (now - last) / 16.667));
      last = now;
      pulseRef.current = Math.max(0, pulseRef.current - 0.032 * dt);

      const ctx = canvas.getContext('2d');
      if (ctx && width > 0 && height > 0) {
        if (!gradCache || gradCache.theme !== themeRef.current || gradCache.width !== width) {
          const g = ctx.createLinearGradient(0, 0, width, 0);
          for (const [stop, color] of THEME_PALETTES[themeRef.current].stops) {
            g.addColorStop(stop, color);
          }
          gradCache = { theme: themeRef.current, width, grad: g };
        }

        const t = now * 0.0032;
        const hoverNorm = hoverNormRef.current;
        const dropWave = pulseRef.current;

        for (let i = 0; i < bars; i++) {
          const norm = i / (bars - 1);
          const bassTilt = norm < 0.35 ? 1.24 - norm * 0.35 : 0.94 + Math.sin(norm * Math.PI) * 0.14;
          const beat = Math.pow(0.5 + 0.5 * Math.sin(t * 2.1 - norm * 2.4), 1.6);
          const wave =
            0.28 +
            0.26 * Math.sin(t * 1.45 + i * 0.34) +
            0.22 * Math.cos(t * 2.35 - i * 0.21) +
            0.18 * beat;

          let hoverInfluence = 0;
          if (hoverNorm !== null) {
            const dist = Math.abs(norm - hoverNorm);
            hoverInfluence = Math.max(0, 1 - dist * 4.5) * 0.42;
          }

          const dropImpact = dropWave * Math.max(0.18, 1 - norm * 0.55) * 0.45;
          const target = Math.max(0.1, Math.min(0.95, wave * bassTilt * 0.74 + hoverInfluence + dropImpact));
          heights[i] += (target - heights[i]) * Math.min(1, 0.22 * dt);
        }

        ctx.clearRect(0, 0, width, height);
        const slotW = width / bars;
        const barW = Math.min(6.4, Math.max(3, slotW * 0.52));
        const startX = (slotW - barW) * 0.5;
        const maxH = Math.max(24, height - 8);
        const rad = Math.min(barW * 0.45, 3);
        const canRoundRect = typeof ctx.roundRect === 'function';

        const drawBars = (padX: number, padY: number, alpha: number) => {
          ctx.save();
          ctx.fillStyle = gradCache!.grad;
          ctx.globalAlpha = alpha;
          ctx.beginPath();
          for (let i = 0; i < bars; i++) {
            const barH = Math.max(6, heights[i] * maxH) + padY;
            const x = startX + i * slotW - padX;
            const y = Math.max(0, height - barH);
            const w = barW + padX * 2;
            if (canRoundRect) ctx.roundRect(x, y, w, barH, [rad, rad, 1, 1]);
            else ctx.rect(x, y, w, barH);
          }
          ctx.fill();
          ctx.restore();
        };

        drawBars(1, 1.5, 0.16);
        drawBars(0, 0, 0.95);
      }

      rafId = requestAnimationFrame(render);
    };

    rafId = requestAnimationFrame(render);
    return () => {
      observer.disconnect();
      if (rafId) cancelAnimationFrame(rafId);
    };
  }, []);

  return (
    <div className="flex flex-col gap-5 h-full justify-between">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <span className="w-8 h-8 rounded-xl bg-rose-500/20 border border-rose-400/30 flex items-center justify-center text-rose-300">
            <AudioLines className="w-4 h-4" />
          </span>
          <div>
            <p className="text-xs font-bold tracking-wide text-white">Live Spectrum Engine</p>
            <p className="text-[11px] text-white/55">Move cursor over bars or drop a beat</p>
          </div>
        </div>
        <button
          type="button"
          onClick={triggerDrop}
          className="px-3 py-1.5 rounded-full bg-white/10 hover:bg-rose-500/30 border border-white/15 hover:border-rose-400/50 text-[11px] font-bold text-white flex items-center gap-1.5 transition-all active:scale-95 cursor-pointer"
        >
          <Zap className="w-3.5 h-3.5 text-amber-300" />
          <span>{pulseBoost > 0 ? 'Beat Dropped!' : 'Drop Beat'}</span>
        </button>
      </div>

      <div
        className="relative h-48 sm:h-56 w-full rounded-2xl bg-black/35 border border-white/10 p-3 sm:p-4 cursor-crosshair overflow-hidden"
        onMouseMove={(e) => {
          const rect = e.currentTarget.getBoundingClientRect();
          if (rect.width > 0) {
            hoverNormRef.current = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
          }
        }}
        onMouseLeave={() => {
          hoverNormRef.current = null;
        }}
        onClick={triggerDrop}
      >
        <canvas ref={canvasRef} className="w-full h-full block pointer-events-none" />
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-1.5 flex-wrap">
          {(Object.keys(THEME_PALETTES) as VisualizerThemeKey[]).map((key) => {
            const active = theme === key;
            return (
              <button
                key={key}
                type="button"
                onClick={() => setTheme(key)}
                className={`px-3 py-1.5 rounded-full text-[11px] font-bold flex items-center gap-1.5 border transition-all cursor-pointer ${
                  active
                    ? 'bg-white text-black border-white shadow-[0_0_20px_rgba(255,255,255,0.28)]'
                    : 'bg-white/[0.06] text-white/75 border-white/10 hover:bg-white/[0.12] hover:text-white'
                }`}
              >
                <span className={`w-2 h-2 rounded-full ${THEME_PALETTES[key].dot}`} />
                {THEME_PALETTES[key].label}
              </button>
            );
          })}
        </div>
        <span className="text-[11px] text-white/50 tabular-nums font-medium">4096-FFT • 120fps</span>
      </div>
    </div>
  );
}

/**
 * Interactive Slide 1: Selectable mood decks with rotating vinyl sleeve & live level preview.
 */
function MoodsShowcase() {
  const [selectedIdx, setSelectedIdx] = useState(0);
  const mood = MOOD_DECKS[selectedIdx];

  return (
    <div className="flex flex-col gap-5 h-full justify-between">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2.5">
          <span className="w-8 h-8 rounded-xl bg-amber-500/20 border border-amber-400/30 flex items-center justify-center text-amber-300">
            <Sparkles className="w-4 h-4" />
          </span>
          <div>
            <p className="text-xs font-bold tracking-wide text-white">Interactive Mood Decks</p>
            <p className="text-[11px] text-white/55">Tap a mood pill to preview its energy</p>
          </div>
        </div>
        <span className={`px-2.5 py-1 rounded-full text-[10px] font-bold uppercase tracking-wider border ${mood.badge}`}>
          {mood.name} Mix
        </span>
      </div>

      <div className="relative rounded-2xl bg-black/35 border border-white/10 p-4 sm:p-5 flex items-center gap-4 sm:gap-5 overflow-hidden">
        <div className={`absolute -right-8 -top-10 w-36 h-36 rounded-full bg-gradient-to-br ${mood.accent} opacity-20 blur-2xl pointer-events-none`} />

        <motion.button
          type="button"
          onClick={() => setSelectedIdx((prev) => (prev + 1) % MOOD_DECKS.length)}
          aria-label="Cycle mood vinyl"
          animate={{ rotate: 360 }}
          transition={{ duration: 10, repeat: Infinity, ease: 'linear' }}
          className={`w-20 h-20 sm:w-24 sm:h-24 shrink-0 rounded-full bg-[#120105] border-2 ${mood.ring} flex items-center justify-center relative cursor-pointer`}
        >
          <div className={`w-9 h-9 rounded-full bg-gradient-to-br ${mood.accent} flex items-center justify-center shadow-inner`}>
            <div className="w-2.5 h-2.5 rounded-full bg-[#0a0002]" />
          </div>
          <Disc3 className="w-16 h-16 text-white/10 absolute pointer-events-none" />
        </motion.button>

        <div className="flex-1 min-w-0 z-10">
          <p className="text-base sm:text-lg font-extrabold text-white truncate">{mood.track}</p>
          <p className="text-xs text-white/60 truncate mb-3">{mood.artist}</p>
          <div className="flex items-end gap-1.5 h-10">
            {mood.bars.map((barVal, idx) => (
              <motion.span
                key={`${mood.id}-${idx}`}
                animate={{
                  scaleY: [barVal * 0.55, barVal, barVal * 0.7, barVal * 0.95],
                }}
                transition={{
                  duration: 1.1 + idx * 0.12,
                  repeat: Infinity,
                  repeatType: 'reverse',
                  ease: 'easeInOut',
                }}
                style={{ originY: 1 }}
                className={`flex-1 h-full rounded-t-full bg-gradient-to-t ${mood.accent} opacity-90`}
              />
            ))}
          </div>
        </div>
      </div>

      <div className="grid grid-cols-4 gap-2">
        {MOOD_DECKS.map((item, idx) => {
          const active = idx === selectedIdx;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setSelectedIdx(idx)}
              className={`py-2 px-2 rounded-xl text-xs font-bold border transition-all cursor-pointer ${
                active
                  ? 'bg-white text-black border-white shadow-[0_0_20px_rgba(255,255,255,0.22)]'
                  : 'bg-white/[0.05] text-white/75 border-white/10 hover:bg-white/[0.12] hover:text-white'
              }`}
            >
              {item.name}
            </button>
          );
        })}
      </div>
    </div>
  );
}

/**
 * Interactive Slide 2: 8D Orbital spatial audio soundstage with speed toggle and live lyrics.
 */
function Spatial8DShowcase() {
  const [orbitFast, setOrbitFast] = useState(false);
  const [lyricIdx, setLyricIdx] = useState(0);

  useEffect(() => {
    const timer = setInterval(() => {
      setLyricIdx((prev) => (prev + 1) % LYRICS_PREVIEW.length);
    }, 2200);
    return () => clearInterval(timer);
  }, []);

  const cycleSec = orbitFast ? 2.2 : 4.5;

  return (
    <div className="flex flex-col gap-5 h-full justify-between">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2.5">
          <span className="w-8 h-8 rounded-xl bg-fuchsia-500/20 border border-fuchsia-400/30 flex items-center justify-center text-fuchsia-300">
            <Headphones className="w-4 h-4" />
          </span>
          <div>
            <p className="text-xs font-bold tracking-wide text-white">8D Spatial Soundstage</p>
            <p className="text-[11px] text-white/55">Real-time L/R stereo panning &amp; lyrics</p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setOrbitFast((prev) => !prev)}
          className={`px-3 py-1 rounded-full text-[11px] font-bold border transition-all cursor-pointer ${
            orbitFast
              ? 'bg-fuchsia-500/25 border-fuchsia-400/50 text-fuchsia-100'
              : 'bg-white/[0.08] border-white/15 text-white/80 hover:bg-white/[0.15]'
          }`}
        >
          {orbitFast ? 'Orbit 2x' : 'Orbit 1x'}
        </button>
      </div>

      <div className="relative h-44 rounded-2xl bg-black/35 border border-white/10 flex items-center justify-center overflow-hidden">
        <span className="absolute left-4 text-[10px] font-black tracking-widest text-white/40">LEFT</span>
        <span className="absolute right-4 text-[10px] font-black tracking-widest text-white/40">RIGHT</span>

        <div className="w-36 h-36 rounded-full border border-fuchsia-400/20 flex items-center justify-center relative">
          <div className="w-24 h-24 rounded-full border border-rose-400/25 flex items-center justify-center">
            <div className="w-12 h-12 rounded-full bg-gradient-to-br from-rose-500 to-fuchsia-600 flex items-center justify-center shadow-[0_0_24px_rgba(236,72,153,0.5)]">
              <Volume2 className="w-5 h-5 text-white" />
            </div>
          </div>

          <motion.div
            key={`orbit-${orbitFast}`}
            animate={{ rotate: 360 }}
            transition={{ duration: cycleSec, repeat: Infinity, ease: 'linear' }}
            className="absolute inset-0"
          >
            <div className="w-4 h-4 rounded-full bg-white shadow-[0_0_16px_rgba(255,255,255,0.9)] border-2 border-rose-400 -mt-2 mx-auto" />
          </motion.div>
        </div>

        <div className="absolute bottom-2.5 inset-x-4 flex items-center gap-2">
          <span className="text-[10px] font-bold text-white/45 w-6">L</span>
          <div className="flex-1 h-1.5 rounded-full bg-white/10 overflow-hidden flex items-center justify-center">
            <motion.div
              key={`pan-${orbitFast}`}
              animate={{ x: ['-40%', '40%', '-40%'] }}
              transition={{ duration: cycleSec, repeat: Infinity, ease: 'easeInOut' }}
              className="w-full flex items-center justify-center"
            >
              <div className="w-5 h-1.5 rounded-full bg-gradient-to-r from-rose-400 to-fuchsia-400" />
            </motion.div>
          </div>
          <span className="text-[10px] font-bold text-white/45 w-6 text-right">R</span>
        </div>
      </div>

      <div className="rounded-xl bg-white/[0.04] border border-white/10 px-4 py-3 min-h-[54px] flex items-center justify-between gap-3">
        <AnimatePresence mode="wait">
          <motion.p
            key={lyricIdx}
            initial={{ opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -6 }}
            transition={{ duration: 0.25 }}
            className="text-xs sm:text-[13px] font-semibold text-rose-100 truncate"
          >
            &ldquo;{LYRICS_PREVIEW[lyricIdx]}&rdquo;
          </motion.p>
        </AnimatePresence>
        <span className="text-[10px] font-bold uppercase tracking-wider text-rose-300 shrink-0">Synced</span>
      </div>
    </div>
  );
}

/**
 * Interactive Slide 3: Multi-device Party Sync & Cloud Studio with tap-to-send reactions.
 */
function PartySyncShowcase() {
  const [reactions, setReactions] = useState<FloatingReaction[]>([]);
  const [reactionCount, setReactionCount] = useState(24);
  const idRef = useRef(0);

  const sendReaction = (emoji: string) => {
    const id = ++idRef.current;
    const xOffset = (id % 5) * 18 - 36;
    setReactionCount((c) => c + 1);
    setReactions((prev) => [...prev.slice(-8), { id, emoji, xOffset }]);
    setTimeout(() => {
      setReactions((prev) => prev.filter((item) => item.id !== id));
    }, 1100);
  };

  return (
    <div className="flex flex-col gap-5 h-full justify-between relative">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2.5">
          <span className="w-8 h-8 rounded-xl bg-emerald-500/20 border border-emerald-400/30 flex items-center justify-center text-emerald-300">
            <Users className="w-4 h-4" />
          </span>
          <div>
            <p className="text-xs font-bold tracking-wide text-white">Party Sync &amp; Cloud Studio</p>
            <p className="text-[11px] text-white/55">Listen together &amp; send live reactions</p>
          </div>
        </div>
        <span className="px-2.5 py-1 rounded-full bg-emerald-500/15 border border-emerald-400/30 text-emerald-300 text-[10px] font-bold flex items-center gap-1.5">
          <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse" />
          IN SYNC
        </span>
      </div>

      <div className="relative rounded-2xl bg-black/35 border border-white/10 p-4 flex flex-col gap-4 overflow-hidden">
        <div className="flex items-center justify-between gap-3">
          <div className="flex-1 rounded-xl bg-white/[0.06] border border-white/10 p-3">
            <div className="flex items-center gap-2 mb-1">
              <Radio className="w-3.5 h-3.5 text-rose-400" />
              <span className="text-[11px] font-bold text-white">Host Studio</span>
            </div>
            <p className="text-[11px] text-white/55 tabular-nums">~/ 2 Million • 0:48</p>
          </div>

          <div className="flex flex-col items-center gap-1 shrink-0">
            <Waves className="w-4 h-4 text-emerald-300 animate-pulse" />
            <span className="text-[10px] font-bold text-emerald-300 tabular-nums">&lt;12ms</span>
          </div>

          <div className="flex-1 rounded-xl bg-white/[0.06] border border-white/10 p-3">
            <div className="flex items-center gap-2 mb-1">
              <Upload className="w-3.5 h-3.5 text-sky-400" />
              <span className="text-[11px] font-bold text-white">Cloud Library</span>
            </div>
            <p className="text-[11px] text-white/55 tabular-nums">77+ Tracks Ready</p>
          </div>
        </div>

        {/* Floating Reaction Stage */}
        <div className="relative h-14 rounded-xl bg-white/[0.04] border border-white/10 flex items-center justify-between px-4">
          <div className="flex items-center gap-2">
            <Play className="w-3.5 h-3.5 text-rose-400 fill-rose-400" />
            <span className="text-xs font-semibold text-white/80">Live Room Feed</span>
          </div>
          <span className="text-xs font-bold text-rose-300 tabular-nums">{reactionCount} reactions</span>

          <div className="pointer-events-none absolute right-8 bottom-4">
            <AnimatePresence>
              {reactions.map((item) => (
                <motion.span
                  key={item.id}
                  initial={{ opacity: 0.95, y: 0, x: item.xOffset, scale: 0.8 }}
                  animate={{ opacity: 0, y: -64, x: item.xOffset * 1.3, scale: 1.35 }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: 1, ease: 'easeOut' }}
                  className="absolute text-lg"
                >
                  {item.emoji}
                </motion.span>
              ))}
            </AnimatePresence>
          </div>
        </div>
      </div>

      <div className="flex items-center justify-between gap-2">
        <span className="text-[11px] text-white/55 font-medium">Tap to send live pulse:</span>
        <div className="flex items-center gap-2">
          {[
            { icon: Heart, emoji: '❤️', label: 'Heart', cls: 'text-rose-400 hover:bg-rose-500/20' },
            { icon: Flame, emoji: '🔥', label: 'Fire', cls: 'text-amber-400 hover:bg-amber-500/20' },
            { icon: Zap, emoji: '⚡', label: 'Energy', cls: 'text-cyan-300 hover:bg-cyan-500/20' },
          ].map(({ icon: Icon, emoji, label, cls }) => (
            <button
              key={label}
              type="button"
              onClick={() => sendReaction(emoji)}
              aria-label={`Send ${label} reaction`}
              className={`w-9 h-9 rounded-full bg-white/[0.07] border border-white/15 flex items-center justify-center transition-all active:scale-90 cursor-pointer ${cls}`}
            >
              <Icon className="w-4 h-4" />
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}

export function LandingStage({ activeSlide }: { activeSlide: number }) {
  return (
    <div className="w-full rounded-[28px] sm:rounded-[32px] bg-white/[0.06] backdrop-blur-2xl border border-white/15 shadow-[0_32px_90px_rgba(0,0,0,0.68),inset_0_1px_1px_rgba(255,255,255,0.16)] p-5 sm:p-7 min-h-[340px] sm:min-h-[372px] flex flex-col">
      <AnimatePresence mode="wait">
        <motion.div
          key={activeSlide}
          initial={{ opacity: 0, y: 12, scale: 0.985 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={{ opacity: 0, y: -10, scale: 0.985 }}
          transition={{ duration: 0.32, ease: [0.22, 1, 0.36, 1] }}
          className="flex-1 flex flex-col"
        >
          {activeSlide === 0 && <VisualizerShowcase />}
          {activeSlide === 1 && <MoodsShowcase />}
          {activeSlide === 2 && <Spatial8DShowcase />}
          {activeSlide === 3 && <PartySyncShowcase />}
        </motion.div>
      </AnimatePresence>
    </div>
  );
}
