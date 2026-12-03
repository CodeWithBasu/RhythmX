'use client';

import React, { useCallback, useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import {
  Disc3,
  Flame,
  Headphones,
  Heart,
  Pause,
  Play,
  Radio,
  Sparkles,
  Users,
  Waves,
  Zap,
} from 'lucide-react';
import ListenerShowcase3D from '@/components/ui/listener-showcase-3d';

const API_BASE = process.env.NEXT_PUBLIC_BASE_URL || '';
const resolveMediaUrl = (url: string) =>
  url.startsWith('/') && API_BASE ? `${API_BASE}${url}` : url;

type VisualizerThemeKey = 'neon' | 'synthwave' | 'matrix' | 'ocean';

export interface LivePreviewTrack {
  id: string;
  title: string;
  artist: string;
  meta: string;
  actionLabel: string;
  url: string;
  avatarText: string;
  mood: string;
  cardClass: string;
  badgeClass: string;
  tilt: number;
  zDepth: number;
}

const PREVIEW_TRACKS: LivePreviewTrack[] = [
  {
    id: 'aankh-marey',
    title: '~/ Aankh Marey',
    artist: 'Neha Kakkar • Party EQ',
    meta: '132 BPM',
    actionLabel: 'Preview',
    url: '/songs/Aankh Marey Simmba.mp3',
    avatarText: 'NK',
    mood: 'Party',
    cardClass:
      'bg-gradient-to-r from-[#ff7a45] via-[#fb4d6d] to-[#e11d48] text-white border-white/30 border-b-[5px] border-b-[#881337] shadow-[0_24px_48px_rgba(225,29,72,0.45)]',
    badgeClass: 'bg-black/30 text-white border-white/25',
    tilt: -5.5,
    zDepth: 28,
  },
  {
    id: 'blinding-lights',
    title: '~/ Blinding Lights',
    artist: 'The Weeknd • 8D Spatial',
    meta: '171 BPM',
    actionLabel: 'Listen 8D',
    url: '/songs/The Weeknd - Blinding Lights (Official Audio).mp3',
    avatarText: 'TW',
    mood: 'Flight',
    cardClass:
      'bg-gradient-to-r from-[#fff5f7] via-[#ffe4e9] to-[#ffd0da] text-[#1a0309] border-white border-b-[5px] border-b-[#fda4af] shadow-[0_28px_56px_rgba(0,0,0,0.58)]',
    badgeClass: 'bg-[#e11d48] text-white border-[#ff4d6d]',
    tilt: 3.5,
    zDepth: 56,
  },
  {
    id: 'saiyaara',
    title: '~/ Saiyaara',
    artist: 'Mohit Chauhan • Sync Room',
    meta: '<12ms sync',
    actionLabel: 'Join Live',
    url: '/songs/saiyaara.mp3',
    avatarText: 'MC',
    mood: 'Romantic',
    cardClass:
      'bg-gradient-to-r from-[#3b0c2b] via-[#270618] to-[#130209] text-white border-rose-400/35 border-b-[5px] border-b-black shadow-[0_24px_48px_rgba(0,0,0,0.7)]',
    badgeClass: 'bg-rose-500/25 text-rose-100 border-rose-400/40',
    tilt: -2.5,
    zDepth: 38,
  },
];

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

const FANNED_ART_CARDS = [
  {
    id: 'aankh-marey',
    tag: 'PARTY ROOM',
    title: '~/ Aankh Marey',
    listeners: '18 syncing',
    gradient: 'from-rose-600 via-red-600 to-amber-500',
    rimBottom: 'border-b-[6px] border-b-[#881337]',
    handle: '@basu',
    initials: 'BA',
  },
  {
    id: 'blinding-lights',
    tag: '8D FLIGHT',
    title: '~/ Blinding Lights',
    listeners: '24 syncing',
    gradient: 'from-indigo-600 via-rose-500 to-pink-500',
    rimBottom: 'border-b-[6px] border-b-[#4c1d95]',
    handle: '@ariya',
    initials: 'AR',
  },
  {
    id: 'saiyaara',
    tag: 'ROMANTIC MIX',
    title: '~/ Saiyaara',
    listeners: '14 syncing',
    gradient: 'from-fuchsia-700 via-rose-600 to-orange-500',
    rimBottom: 'border-b-[6px] border-b-[#701a75]',
    handle: '@kabir',
    initials: 'KB',
  },
];

const ACTIVITY_EVENTS = [
  'Live • Party Room #RX-09 synced <11ms',
  'Aarav dropped a beat on ~/ Aankh Marey',
  'Riya toggled 8D Orbit on ~/ Blinding Lights',
  '4096-FFT Visualizer running at 120fps',
];

interface FloatingReaction {
  id: number;
  emoji: string;
  xOffset: number;
}

/**
 * Slide 0: Open-air 3D stacked & tilted track ribbons floating freely without an enclosing card frame.
 */
function FloatingActivityPillsSlide({
  playingId,
  onToggleTrack,
}: {
  playingId: string | null;
  onToggleTrack: (track: LivePreviewTrack) => void;
}) {
  return (
    <div
      className="relative w-full py-4 sm:py-6 flex flex-col items-center select-none"
      style={{ perspective: '1100px' }}
    >
      <div className="absolute inset-x-10 top-6 bottom-12 rounded-full bg-[radial-gradient(circle,rgba(244,63,94,0.28)_0%,rgba(158,11,35,0.12)_50%,transparent_75%)] blur-2xl pointer-events-none" />

      <div
        className="w-full max-w-[500px] flex flex-col gap-3.5"
        style={{
          transformStyle: 'preserve-3d',
          transform: 'rotateY(-7deg) rotateX(6deg)',
        }}
      >
        {PREVIEW_TRACKS.map((track, idx) => {
          const isPlaying = playingId === track.id;
          return (
            <motion.button
              key={track.id}
              type="button"
              onClick={() => onToggleTrack(track)}
              animate={{ y: [0, -5 - idx, 0] }}
              transition={{
                duration: 3.6 + idx * 0.6,
                repeat: Infinity,
                ease: 'easeInOut',
              }}
              whileTap={{ scale: 0.98 }}
              style={{
                rotate: track.tilt,
                transform: `translateZ(${track.zDepth}px)`,
              }}
              className={`w-full rounded-2xl border px-4 py-3.5 flex items-center justify-between gap-3 text-left cursor-pointer ${track.cardClass}`}
            >
              <div className="flex items-center gap-3 min-w-0">
                <div className="w-10 h-10 rounded-full bg-black/25 border border-white/25 flex items-center justify-center font-black text-xs shrink-0">
                  {isPlaying ? (
                    <span className="flex items-end gap-[2px] h-3.5">
                      {[0.55, 1, 0.7].map((h, barIdx) => (
                        <motion.span
                          key={barIdx}
                          animate={{ scaleY: [0.35, h, 0.45] }}
                          transition={{ duration: 0.45 + barIdx * 0.12, repeat: Infinity }}
                          style={{ originY: 1 }}
                          className="w-[3px] h-full rounded-full bg-current"
                        />
                      ))}
                    </span>
                  ) : (
                    track.avatarText
                  )}
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-black truncate">{track.title}</p>
                  <p className="text-[11px] opacity-80 truncate">
                    {track.artist} • {track.meta}
                  </p>
                </div>
              </div>

              <span
                className={`px-3 py-1.5 rounded-full text-[11px] font-bold border flex items-center gap-1.5 shrink-0 ${track.badgeClass}`}
              >
                {isPlaying ? <Pause className="w-3 h-3" /> : <Play className="w-3 h-3 ml-0.5" />}
                <span>{isPlaying ? 'Playing' : track.actionLabel}</span>
              </span>
            </motion.button>
          );
        })}
      </div>

      {/* Floating 3D Medallion & Minimal Live Status */}
      <div className="mt-6 flex items-center gap-3">
        <div className="w-10 h-10 rounded-2xl bg-[#100105] border border-rose-300/40 shadow-[0_12px_28px_rgba(244,63,94,0.4)] flex items-center justify-center">
          <Sparkles className="w-4 h-4 text-[#ff4d6d]" />
        </div>
        <div className="flex items-center gap-2 text-xs text-white/75">
          <span className="w-2 h-2 rounded-full bg-[#ff4d6d] animate-pulse" />
          <span>{playingId ? 'Audio Preview Active' : 'Tap any 3D ribbon to play live'}</span>
        </div>
      </div>
    </div>
  );
}

/**
 * Slide 1: Open-air fanned 3D cover sculptures with listener avatar bubbles
 */
function Fanned3DShowcaseSlide({
  playingId,
  onToggleTrack,
}: {
  playingId: string | null;
  onToggleTrack: (track: LivePreviewTrack) => void;
}) {
  const [frontIndex, setFrontIndex] = useState(1);

  return (
    <div
      className="relative w-full py-4 sm:py-6 flex flex-col items-center select-none"
      style={{ perspective: '1100px' }}
    >
      <div className="absolute inset-x-10 top-6 bottom-12 rounded-full bg-[radial-gradient(circle,rgba(249,115,22,0.22)_0%,rgba(225,29,72,0.1)_55%,transparent_75%)] blur-2xl pointer-events-none" />

      <div
        className="w-full max-w-[520px] flex items-center justify-center gap-2 sm:gap-3"
        style={{
          transformStyle: 'preserve-3d',
          transform: 'rotateX(6deg)',
        }}
      >
        {FANNED_ART_CARDS.map((card, idx) => {
          const isFront = idx === frontIndex;
          const offset = idx - frontIndex;
          const previewTrack = PREVIEW_TRACKS[idx] || PREVIEW_TRACKS[0];
          const isPlaying = playingId === previewTrack.id;

          return (
            <motion.button
              key={card.id}
              type="button"
              onClick={() => {
                if (isFront) {
                  onToggleTrack(previewTrack);
                } else {
                  setFrontIndex(idx);
                }
              }}
              animate={{
                rotate: offset * 10,
                scale: isFront ? 1.06 : 0.88,
                y: isFront ? -6 : 10,
                opacity: isFront ? 1 : 0.78,
              }}
              transition={{ type: 'spring', stiffness: 250, damping: 22 }}
              style={{
                zIndex: isFront ? 20 : 10,
                transform: `translateZ(${isFront ? 48 : 12}px)`,
              }}
              className={`relative flex-1 min-w-0 h-52 sm:h-56 rounded-[26px] p-4 text-left flex flex-col justify-between bg-gradient-to-br ${card.gradient} border border-white/25 ${card.rimBottom} shadow-[0_28px_56px_rgba(0,0,0,0.68)] cursor-pointer overflow-hidden`}
            >
              <div className="flex items-center justify-between gap-1">
                <span className="px-2 py-0.5 rounded-full bg-black/30 text-[9px] font-bold tracking-wider uppercase text-white/95 truncate">
                  {card.tag}
                </span>
                <span className="w-7 h-7 rounded-full bg-black/30 border border-white/25 text-[10px] font-black flex items-center justify-center text-white shrink-0">
                  {card.initials}
                </span>
              </div>

              <div className="my-auto flex items-center justify-center">
                <motion.div
                  animate={{ rotate: isFront ? 360 : 0 }}
                  transition={{ duration: 8, repeat: Infinity, ease: 'linear' }}
                  className="w-16 h-16 rounded-full bg-black/35 border border-white/25 flex items-center justify-center shadow-inner"
                >
                  <Disc3 className="w-9 h-9 text-white/90" />
                </motion.div>
              </div>

              <div>
                <p className="text-xs sm:text-sm font-black text-white truncate">{card.title}</p>
                <div className="flex items-center justify-between gap-1 mt-1.5">
                  <span className="text-[10px] text-white/85 truncate">{card.handle}</span>
                  <span className="text-[10px] font-bold px-2.5 py-0.5 rounded-full bg-white text-black shrink-0">
                    {isPlaying ? 'Playing' : isFront ? 'Tap Play' : 'Focus'}
                  </span>
                </div>
              </div>
            </motion.button>
          );
        })}
      </div>

      <div className="mt-7 flex items-center gap-3">
        <div className="flex items-center -space-x-2">
          {FANNED_ART_CARDS.map((c) => (
            <span
              key={c.id}
              className="w-7 h-7 rounded-full bg-[#24050e] border border-rose-300/45 text-[9px] font-bold flex items-center justify-center text-rose-100 shadow-md"
            >
              {c.initials}
            </span>
          ))}
        </div>
        <span className="text-xs text-white/75 font-medium">
          {FANNED_ART_CARDS[frontIndex].listeners} • Click card to spin &amp; play
        </span>
      </div>
    </div>
  );
}

/**
 * Slide 2: Open-air frameless 3D Studio Listener sculpture (no outer card box, no mouse hover tilt)
 */
function Spatial3DCharacterSlide() {
  const [orbitFast, setOrbitFast] = useState(false);

  return (
    <div className="relative w-full py-2 flex flex-col items-center gap-4 select-none">
      <div className="w-[260px] sm:w-[300px] mx-auto">
        <ListenerShowcase3D variant="frameless" interactiveHover={false} />
      </div>

      <div className="flex items-center gap-3 px-4 py-2 rounded-full bg-white/[0.06] border border-white/15 backdrop-blur-xl">
        <Headphones className="w-4 h-4 text-[#ff4d6d] shrink-0" />
        <div className="w-28 sm:w-36 h-1.5 rounded-full bg-white/10 overflow-hidden flex items-center justify-center">
          <motion.div
            key={`orbit-${orbitFast}`}
            animate={{ x: ['-38%', '38%', '-38%'] }}
            transition={{ duration: orbitFast ? 1.8 : 3.8, repeat: Infinity, ease: 'easeInOut' }}
            className="w-full flex justify-center"
          >
            <span className="w-5 h-1.5 rounded-full bg-gradient-to-r from-rose-400 to-fuchsia-400" />
          </motion.div>
        </div>
        <button
          type="button"
          onClick={() => setOrbitFast((prev) => !prev)}
          className="px-2.5 py-0.5 rounded-full bg-white/10 text-[11px] font-bold text-white cursor-pointer"
        >
          {orbitFast ? 'Orbit 2x' : 'Orbit 1x'}
        </button>
      </div>
    </div>
  );
}

/**
 * Slide 3: Open-air 3D angled Neon Spectrum bars floating directly over the backdrop (no card boxes, no hover warp)
 */
function LiveSpectrumActivitySlide({ isPreviewPlaying }: { isPreviewPlaying: boolean }) {
  const [theme, setTheme] = useState<VisualizerThemeKey>('neon');
  const [reactions, setReactions] = useState<FloatingReaction[]>([]);
  const [feedIdx, setFeedIdx] = useState(0);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const pulseRef = useRef(0);
  const themeRef = useRef(theme);
  const nextIdRef = useRef(0);

  themeRef.current = theme;

  useEffect(() => {
    const timer = setInterval(() => {
      setFeedIdx((prev) => (prev + 1) % ACTIVITY_EVENTS.length);
    }, 2400);
    return () => clearInterval(timer);
  }, []);

  const triggerReaction = (emoji: string) => {
    pulseRef.current = 1;
    const id = ++nextIdRef.current;
    const xOffset = (id % 5) * 16 - 32;
    setReactions((prev) => [...prev.slice(-7), { id, emoji, xOffset }]);
    setTimeout(() => {
      setReactions((prev) => prev.filter((item) => item.id !== id));
    }, 1050);
  };

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const parent = canvas.parentElement;
    if (!parent) return;

    const bars = 42;
    const heights = new Array<number>(bars).fill(0.32);
    let width = 0;
    let height = 0;
    let gradCache: { theme: VisualizerThemeKey; width: number; grad: CanvasGradient } | null = null;
    let rafId = 0;

    const syncSize = () => {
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

    syncSize();
    const observer = new ResizeObserver(syncSize);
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

        const t = now * 0.0034;
        const boost = pulseRef.current;

        for (let i = 0; i < bars; i++) {
          const norm = i / (bars - 1);
          const bassTilt = norm < 0.36 ? 1.24 - norm * 0.34 : 0.96 + Math.sin(norm * Math.PI) * 0.14;
          const wave =
            0.3 +
            0.25 * Math.sin(t * 1.5 + i * 0.34) +
            0.22 * Math.cos(t * 2.4 - i * 0.22) +
            0.16 * Math.pow(0.5 + 0.5 * Math.sin(t * 2 - norm * 2.5), 1.6);

          const hit = boost * Math.max(0.2, 1 - norm * 0.5) * 0.45;
          const target = Math.max(0.14, Math.min(0.95, wave * bassTilt * 0.72 + hit));
          heights[i] += (target - heights[i]) * Math.min(1, 0.22 * dt);
        }

        ctx.clearRect(0, 0, width, height);
        const slotW = width / bars;
        const barW = Math.min(6.4, Math.max(3, slotW * 0.52));
        const startX = (slotW - barW) * 0.5;
        const baseY = height * 0.88;
        const maxH = Math.max(20, baseY - 6);
        const rad = Math.min(barW * 0.45, 3);
        const canRoundRect = typeof ctx.roundRect === 'function';

        const drawBars = (padX: number, padY: number, alpha: number) => {
          ctx.save();
          ctx.fillStyle = gradCache!.grad;
          ctx.globalAlpha = alpha;
          ctx.beginPath();
          for (let i = 0; i < bars; i++) {
            const barH = Math.max(5, heights[i] * maxH) + padY;
            const x = startX + i * slotW - padX;
            const y = Math.max(0, baseY - barH);
            const w = barW + padX * 2;
            if (canRoundRect) ctx.roundRect(x, y, w, barH, [rad, rad, 1, 1]);
            else ctx.rect(x, y, w, barH);
          }
          ctx.fill();
          ctx.restore();
        };

        drawBars(1.2, 2, 0.18);
        drawBars(0, 0, 0.96);

        // Subtle 3D floor shadow reflection strip right under the floating bars
        ctx.save();
        ctx.fillStyle = gradCache.grad;
        ctx.globalAlpha = 0.16;
        ctx.beginPath();
        for (let i = 0; i < bars; i++) {
          const refH = Math.max(2, heights[i] * (height - baseY - 2));
          const x = startX + i * slotW;
          if (canRoundRect) ctx.roundRect(x, baseY + 3, barW, refH, [1, 1, rad, rad]);
          else ctx.rect(x, baseY + 3, barW, refH);
        }
        ctx.fill();
        ctx.restore();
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
    <div
      className="relative w-full py-3 sm:py-5 flex flex-col gap-5 select-none"
      style={{ perspective: '1050px' }}
    >
      {/* Open-Air 3D Angled Equalizer Bars */}
      <div
        onClick={() => triggerReaction('⚡')}
        style={{ transform: 'rotateY(-6deg) rotateX(9deg)' }}
        className="h-52 sm:h-60 w-full cursor-pointer relative"
      >
        <div className="absolute inset-x-10 bottom-4 h-16 rounded-full bg-rose-500/20 blur-2xl pointer-events-none" />
        <canvas ref={canvasRef} className="w-full h-full block pointer-events-none" />
      </div>

      {/* Floating Controls & Live Activity Ticker (No Heavy Outer Box) */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-1.5 flex-wrap">
          {(Object.keys(THEME_PALETTES) as VisualizerThemeKey[]).map((key) => (
            <button
              key={key}
              type="button"
              onClick={() => setTheme(key)}
              className={`px-3 py-1 rounded-full text-[11px] font-bold border flex items-center gap-1.5 cursor-pointer transition-colors ${
                theme === key
                  ? 'bg-white text-black border-white shadow-[0_6px_20px_rgba(255,255,255,0.22)]'
                  : 'bg-white/[0.06] text-white/75 border-white/12'
              }`}
            >
              <span className={`w-2 h-2 rounded-full ${THEME_PALETTES[key].dot}`} />
              {THEME_PALETTES[key].label}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-2 relative">
          <div className="pointer-events-none absolute right-2 bottom-9">
            <AnimatePresence>
              {reactions.map((r) => (
                <motion.span
                  key={r.id}
                  initial={{ opacity: 0.95, y: 0, x: r.xOffset, scale: 0.85 }}
                  animate={{ opacity: 0, y: -78, x: r.xOffset * 1.4, scale: 1.45 }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: 0.95, ease: 'easeOut' }}
                  className="absolute text-lg"
                >
                  {r.emoji}
                </motion.span>
              ))}
            </AnimatePresence>
          </div>
          {[
            { icon: Heart, emoji: '❤️', label: 'Heart', cls: 'text-rose-400' },
            { icon: Flame, emoji: '🔥', label: 'Fire', cls: 'text-amber-400' },
            { icon: Zap, emoji: '⚡', label: 'Pulse', cls: 'text-cyan-300' },
          ].map(({ icon: Icon, emoji, label, cls }) => (
            <button
              key={label}
              type="button"
              onClick={() => triggerReaction(emoji)}
              aria-label={`Send ${label} reaction`}
              className={`w-9 h-9 rounded-full bg-white/[0.08] border border-white/15 flex items-center justify-center active:scale-90 cursor-pointer transition-transform ${cls}`}
            >
              <Icon className="w-4 h-4" />
            </button>
          ))}
        </div>
      </div>

      <div className="flex items-center justify-between gap-2 px-1 text-[11px] text-white/75">
        <div className="flex items-center gap-2 min-w-0">
          <Radio className="w-3.5 h-3.5 text-emerald-400 shrink-0 animate-pulse" />
          <AnimatePresence mode="wait">
            <motion.span
              key={feedIdx}
              initial={{ opacity: 0, y: 4 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -4 }}
              transition={{ duration: 0.2 }}
              className="font-semibold truncate"
            >
              {isPreviewPlaying ? 'Audio Stream Active • Visualizer Synced' : ACTIVITY_EVENTS[feedIdx]}
            </motion.span>
          </AnimatePresence>
        </div>
        <span className="inline-flex items-center gap-1 text-[10px] font-bold text-emerald-300 shrink-0">
          <Users className="w-3 h-3" />
          <Waves className="w-3 h-3" />
          Live
        </span>
      </div>
    </div>
  );
}

export function LandingStage({ activeSlide }: { activeSlide: number }) {
  const [playingTrackId, setPlayingTrackId] = useState<string | null>(null);
  const previewAudioRef = useRef<HTMLAudioElement | null>(null);

  useEffect(() => {
    const audio = previewAudioRef.current;
    return () => {
      if (audio) {
        audio.pause();
        audio.removeAttribute('src');
      }
    };
  }, []);

  const handleToggleTrack = useCallback((track: LivePreviewTrack) => {
    const audio = previewAudioRef.current;
    if (!audio) return;

    if (playingTrackId === track.id && !audio.paused) {
      audio.pause();
      setPlayingTrackId(null);
      return;
    }

    audio.src = encodeURI(resolveMediaUrl(track.url));
    audio.currentTime = 0;
    audio.volume = 0.72;
    audio.play().catch(() => {
      setPlayingTrackId(null);
    });
    setPlayingTrackId(track.id);
  }, [playingTrackId]);

  return (
    <div className="w-full relative">
      <audio
        ref={previewAudioRef}
        onEnded={() => setPlayingTrackId(null)}
        onError={() => setPlayingTrackId(null)}
      />

      <AnimatePresence mode="wait">
        <motion.div
          key={activeSlide}
          initial={{ opacity: 0, y: 14, scale: 0.985 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={{ opacity: 0, y: -12, scale: 0.985 }}
          transition={{ duration: 0.34, ease: [0.22, 1, 0.36, 1] }}
        >
          {activeSlide === 0 && (
            <FloatingActivityPillsSlide
              playingId={playingTrackId}
              onToggleTrack={handleToggleTrack}
            />
          )}
          {activeSlide === 1 && (
            <Fanned3DShowcaseSlide
              playingId={playingTrackId}
              onToggleTrack={handleToggleTrack}
            />
          )}
          {activeSlide === 2 && <Spatial3DCharacterSlide />}
          {activeSlide === 3 && (
            <LiveSpectrumActivitySlide isPreviewPlaying={Boolean(playingTrackId)} />
          )}
        </motion.div>
      </AnimatePresence>
    </div>
  );
}
