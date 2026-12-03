'use client';

import { useState, useRef, useEffect, useCallback } from 'react';
import Link from 'next/link';
import { AnimatePresence, motion, type PanInfo } from 'framer-motion';
import { ArrowRight, ChevronLeft, ChevronRight, Pause, Play, Sparkles } from 'lucide-react';
import { useAuth } from '@/contexts/AuthContext';
import { LandingStage } from '@/components/landing-stage';

const SLIDE_DURATION_MS = 5200;

const ONBOARDING_SLIDES = [
  {
    id: 'activity',
    badge: 'Live 3D Activity Deck',
    headline: (
      <>
        Start your{' '}
        <span className="text-transparent bg-clip-text bg-gradient-to-r from-rose-400 via-red-400 to-amber-300">
          sonic journey
        </span>
      </>
    ),
    description:
      'Tap floating 3D track cards for instant live audio previews, zero-latency streams, and frosted glass studio playback.',
    highlights: ['Tap-to-Preview Tracks', '3D Tilted Depth Layers', 'Curved Matte Stage'],
    aura: 'from-rose-600/25 via-red-700/15 to-violet-700/15',
  },
  {
    id: 'moods',
    badge: '3D Curated Mixes',
    headline: (
      <>
        A soundtrack for{' '}
        <span className="text-transparent bg-clip-text bg-gradient-to-r from-amber-300 via-orange-400 to-rose-400">
          every mood
        </span>
      </>
    ),
    description:
      'Explore fanned 3D mood cards with live room listener counts across Party, Flight, Sad, and Romantic playlists.',
    highlights: ['Fanned 3D Cover Deck', 'Live Room Listeners', 'Instant Mix Switching'],
    aura: 'from-amber-500/20 via-rose-600/20 to-red-800/15',
  },
  {
    id: 'spatial',
    badge: '3D Spatial Studio',
    headline: (
      <>
        Feel the beat{' '}
        <span className="text-transparent bg-clip-text bg-gradient-to-r from-fuchsia-400 via-rose-400 to-indigo-300">
          in 8D audio
        </span>
      </>
    ),
    description:
      'Immersive 3D spatial headphones soundstage with real-time L/R stereo panning, clickable lyrics, and crisp studio clarity.',
    highlights: ['Interactive 3D Listener', '8D Orbital Panning', 'Live Synced Lyrics'],
    aura: 'from-fuchsia-600/20 via-rose-600/15 to-indigo-700/20',
  },
  {
    id: 'visualizer',
    badge: 'Live Neon & Party Sync',
    headline: (
      <>
        Sync &amp; pulse{' '}
        <span className="text-transparent bg-clip-text bg-gradient-to-r from-emerald-300 via-cyan-300 to-rose-400">
          together live
        </span>
      </>
    ),
    description:
      'High-speed 4096-FFT neon spectrum visualizer paired with real-time room activity feeds and live floating reactions.',
    highlights: ['4096-FFT Neon Bars', 'Live Party Reactions', '<12ms Multi-Device Sync'],
    aura: 'from-emerald-500/20 via-red-600/15 to-cyan-600/15',
  },
];

interface SlideTimelinePillsProps {
  activeSlide: number;
  isAutoPlaying: boolean;
  isPaused: boolean;
  onSelect: (index: number) => void;
  onTogglePause: () => void;
  showCounter?: boolean;
  className?: string;
}

function SlideTimelinePills({
  activeSlide,
  isAutoPlaying,
  isPaused,
  onSelect,
  onTogglePause,
  showCounter = false,
  className = '',
}: SlideTimelinePillsProps) {
  return (
    <div
      className={`items-center gap-2 px-3 py-1.5 rounded-full bg-white/[0.06] backdrop-blur-xl border border-white/15 ${className}`}
      role="tablist"
      aria-label="RhythmX experience slides"
    >
      {ONBOARDING_SLIDES.map((slide, idx) => {
        const isActive = idx === activeSlide;
        return (
          <button
            key={slide.id}
            type="button"
            role="tab"
            aria-selected={isActive}
            aria-label={`Slide ${idx + 1}: ${slide.badge}`}
            onClick={() => onSelect(idx)}
            className="p-1 cursor-pointer focus:outline-none group"
          >
            <span
              className={`relative block h-2 rounded-full overflow-hidden transition-all duration-300 ${
                isActive ? 'w-11 sm:w-12 bg-white/20' : 'w-2 bg-white/25 group-hover:bg-white/50'
              }`}
            >
              {isActive && (
                <span
                  key={`fill-${activeSlide}`}
                  style={{
                    transformOrigin: 'left center',
                    animation: `landing-pill-fill ${SLIDE_DURATION_MS}ms linear forwards`,
                    animationPlayState: isAutoPlaying ? 'running' : 'paused',
                  }}
                  className="absolute inset-0 rounded-full bg-gradient-to-r from-red-500 to-rose-400"
                />
              )}
            </span>
          </button>
        );
      })}

      {showCounter && (
        <span className="text-[11px] font-bold text-white/60 tabular-nums pl-1">
          0{activeSlide + 1}/0{ONBOARDING_SLIDES.length}
        </span>
      )}

      <button
        type="button"
        onClick={onTogglePause}
        aria-label={isPaused ? 'Resume auto-swipe' : 'Pause auto-swipe'}
        title={isPaused ? 'Resume auto-swipe' : 'Pause auto-swipe'}
        className="w-6 h-6 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center text-white/80 hover:text-white transition-colors cursor-pointer"
      >
        {isPaused ? <Play className="w-3 h-3 ml-0.5" /> : <Pause className="w-3 h-3" />}
      </button>
    </div>
  );
}

export default function Home() {
  const { user } = useAuth();
  const [activeSlide, setActiveSlide] = useState(0);
  const [direction, setDirection] = useState(1);
  const [isPaused, setIsPaused] = useState(false);
  const [isStageHovered, setIsStageHovered] = useState(false);
  const remainingMsRef = useRef(SLIDE_DURATION_MS);
  const startTimeRef = useRef(0);
  const rootRef = useRef<HTMLDivElement | null>(null);

  const currentSlide = ONBOARDING_SLIDES[activeSlide];
  const isAutoPlaying = !isPaused && !isStageHovered;

  const goToSlide = useCallback((nextIndex: number, dir?: number) => {
    const normalized = (nextIndex + ONBOARDING_SLIDES.length) % ONBOARDING_SLIDES.length;
    if (normalized === activeSlide) return;
    setDirection(dir ?? (normalized > activeSlide ? 1 : -1));
    remainingMsRef.current = SLIDE_DURATION_MS;
    setActiveSlide(normalized);
  }, [activeSlide]);

  const handleNextSlide = useCallback(() => {
    goToSlide(activeSlide + 1, 1);
  }, [activeSlide, goToSlide]);

  const handlePrevSlide = useCallback(() => {
    goToSlide(activeSlide - 1, -1);
  }, [activeSlide, goToSlide]);

  // Synchronized auto-swipe timer that pauses cleanly while interacting with a slide
  useEffect(() => {
    if (!isAutoPlaying) return;

    startTimeRef.current = performance.now();
    const timer = setTimeout(() => {
      remainingMsRef.current = SLIDE_DURATION_MS;
      setDirection(1);
      setActiveSlide((prev) => (prev + 1) % ONBOARDING_SLIDES.length);
    }, remainingMsRef.current);

    return () => {
      clearTimeout(timer);
      const elapsed = performance.now() - startTimeRef.current;
      remainingMsRef.current = Math.max(200, remainingMsRef.current - elapsed);
    };
  }, [activeSlide, isAutoPlaying]);

  const handleDragEnd = (_: MouseEvent | TouchEvent | PointerEvent, info: PanInfo) => {
    if (info.offset.x < -50 || info.velocity.x < -300) {
      handleNextSlide();
    } else if (info.offset.x > 50 || info.velocity.x > 300) {
      handlePrevSlide();
    }
  };

  return (
    <div
      ref={rootRef}
      tabIndex={0}
      onMouseMove={(e) => {
        if (!rootRef.current) return;
        rootRef.current.style.setProperty('--mx', `${e.clientX}px`);
        rootRef.current.style.setProperty('--my', `${e.clientY}px`);
      }}
      onKeyDown={(e) => {
        if (e.key === 'ArrowRight') handleNextSlide();
        else if (e.key === 'ArrowLeft') handlePrevSlide();
      }}
      className="min-h-[100dvh] w-full bg-[#0a0002] bg-[radial-gradient(circle_at_22%_18%,#8f0a21_0%,#34020d_46%,#090002_100%)] text-white flex flex-col justify-between relative overflow-x-hidden overflow-y-auto focus:outline-none selection:bg-red-500 selection:text-white"
    >
      {/* Dynamic Per-Slide Ambient Aura */}
      <AnimatePresence mode="wait">
        <motion.div
          key={`aura-${currentSlide.id}`}
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.75 }}
          className={`pointer-events-none fixed inset-0 bg-gradient-to-br ${currentSlide.aura}`}
        />
      </AnimatePresence>

      {/* Subtle Cursor Spotlight (CSS-variable driven, zero re-renders) */}
      <div
        className="pointer-events-none fixed inset-0 opacity-75 transition-opacity duration-500"
        style={{
          background:
            'radial-gradient(520px circle at var(--mx, 50%) var(--my, 40%), rgba(244, 63, 94, 0.14), transparent 70%)',
        }}
      />

      {/* Top Navigation */}
      <header className="relative z-20 w-full max-w-6xl mx-auto px-5 sm:px-8 pt-6 sm:pt-8 flex items-center justify-between gap-4">
        <Link href="/player" className="flex flex-col justify-center group shrink-0">
          <div
            className="flex items-center text-2xl sm:text-[26px] tracking-tight uppercase text-white leading-none"
            style={{ fontFamily: "'Pixer', monospace" }}
          >
            RHYTHM
            <span className="text-[#ff4d6d] ml-[1px] relative">
              X
              <span className="absolute -bottom-1 left-0 right-0 h-[2px] bg-[#ff4d6d] group-hover:scale-x-110 transition-transform" />
            </span>
          </div>
        </Link>

        <SlideTimelinePills
          activeSlide={activeSlide}
          isAutoPlaying={isAutoPlaying}
          isPaused={isPaused}
          onSelect={(idx) => goToSlide(idx)}
          onTogglePause={() => setIsPaused((prev) => !prev)}
          showCounter
          className="hidden md:flex"
        />

        {/* Auth / Quick Enter Actions */}
        <div className="flex items-center gap-2.5 shrink-0">
          {user ? (
            <Link
              href="/player"
              className="px-4 sm:px-5 py-2 rounded-full bg-white/[0.1] hover:bg-white/[0.18] backdrop-blur-xl border border-white/15 text-white font-semibold text-xs sm:text-sm transition-all"
            >
              Open Player
            </Link>
          ) : (
            <>
              <Link
                href="/signup"
                className="hidden sm:inline-flex px-4 py-2 rounded-full text-xs sm:text-sm font-semibold text-white/75 hover:text-white transition-colors"
              >
                Create account
              </Link>
              <Link
                href="/signin"
                className="px-4 sm:px-5 py-2 rounded-full bg-white/[0.1] hover:bg-white/[0.18] backdrop-blur-xl border border-white/15 text-white font-semibold text-xs sm:text-sm transition-all"
              >
                Login
              </Link>
            </>
          )}
        </div>
      </header>

      {/* Main Split Interactive Hero Stage */}
      <main className="relative z-10 flex-1 w-full max-w-6xl mx-auto px-5 sm:px-8 py-8 sm:py-10 flex items-center">
        <div className="w-full grid lg:grid-cols-12 gap-8 lg:gap-12 items-center">
          {/* Left Column: Animated Headline, Highlights & CTAs */}
          <div className="lg:col-span-5 flex flex-col items-center lg:items-start text-center lg:text-left">
            <AnimatePresence mode="wait" custom={direction}>
              <motion.div
                key={`copy-${currentSlide.id}`}
                custom={direction}
                initial={{ opacity: 0, x: direction * 28 }}
                animate={{ opacity: 1, x: 0 }}
                exit={{ opacity: 0, x: -direction * 24 }}
                transition={{ duration: 0.34, ease: [0.22, 1, 0.36, 1] }}
                className="flex flex-col items-center lg:items-start"
              >
                <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-white/[0.08] backdrop-blur-xl border border-white/15 text-xs font-bold tracking-wide text-rose-200 mb-5">
                  <Sparkles className="w-3.5 h-3.5 text-rose-400" />
                  <span>{currentSlide.badge}</span>
                </div>

                <h1 className="text-4xl sm:text-5xl lg:text-[54px] font-black tracking-tight leading-[1.06] text-white mb-4">
                  {currentSlide.headline}
                </h1>

                <p className="text-white/70 text-sm sm:text-base leading-relaxed max-w-md mb-6">
                  {currentSlide.description}
                </p>

                <div className="flex flex-wrap items-center justify-center lg:justify-start gap-2 mb-7">
                  {currentSlide.highlights.map((item) => (
                    <span
                      key={item}
                      className="px-3 py-1 rounded-full bg-white/[0.06] border border-white/10 text-[11px] font-medium text-white/80"
                    >
                      {item}
                    </span>
                  ))}
                </div>
              </motion.div>
            </AnimatePresence>

            {/* Primary CTA & Slide Navigation */}
            <div className="flex flex-wrap items-center justify-center lg:justify-start gap-3">
              <Link
                href="/player"
                className="group relative inline-flex items-center gap-2.5 px-7 py-3.5 rounded-full bg-gradient-to-r from-red-600 via-rose-600 to-rose-500 text-white font-bold text-sm shadow-[0_12px_36px_rgba(225,29,72,0.45)] hover:shadow-[0_16px_44px_rgba(244,63,94,0.65)] hover:scale-[1.02] active:scale-[0.98] transition-all"
              >
                <span>Enter RhythmX</span>
                <ArrowRight className="w-4 h-4 group-hover:translate-x-0.5 transition-transform" />
              </Link>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handlePrevSlide}
                  aria-label="Previous slide"
                  className="w-11 h-11 rounded-full bg-white/[0.07] hover:bg-white/[0.15] backdrop-blur-xl border border-white/15 flex items-center justify-center text-white/80 hover:text-white transition-all active:scale-95 cursor-pointer"
                >
                  <ChevronLeft className="w-5 h-5" />
                </button>
                <button
                  type="button"
                  onClick={handleNextSlide}
                  aria-label="Next slide"
                  className="w-11 h-11 rounded-full bg-white/[0.07] hover:bg-white/[0.15] backdrop-blur-xl border border-white/15 flex items-center justify-center text-white/80 hover:text-white transition-all active:scale-95 cursor-pointer"
                >
                  <ChevronRight className="w-5 h-5" />
                </button>
              </div>
            </div>
          </div>

          {/* Right Column: Swipeable & Interactive Frosted Showcase Card */}
          <div className="lg:col-span-7 flex flex-col items-center gap-4">
            <motion.div
              drag="x"
              dragConstraints={{ left: 0, right: 0 }}
              dragElastic={0.14}
              onDragEnd={handleDragEnd}
              onMouseEnter={() => setIsStageHovered(true)}
              onMouseLeave={() => setIsStageHovered(false)}
              className="w-full touch-pan-y cursor-grab active:cursor-grabbing"
            >
              <LandingStage activeSlide={activeSlide} />
            </motion.div>

            <SlideTimelinePills
              activeSlide={activeSlide}
              isAutoPlaying={isAutoPlaying}
              isPaused={isPaused}
              onSelect={(idx) => goToSlide(idx)}
              onTogglePause={() => setIsPaused((prev) => !prev)}
              className="flex md:hidden"
            />
          </div>
        </div>
      </main>

      {/* Bottom Legal & Hint Bar */}
      <footer className="relative z-20 w-full max-w-6xl mx-auto px-5 sm:px-8 pb-6 pt-2 flex flex-col sm:flex-row items-center justify-between gap-2 text-[11px] text-white/45">
        <p className="text-center sm:text-left">
          By entering RhythmX you agree to our{' '}
          <Link href="/terms" className="text-white/75 underline underline-offset-2 hover:text-rose-300 transition-colors">
            Terms &amp; Conditions
          </Link>{' '}
          and{' '}
          <Link href="/privacy" className="text-white/75 underline underline-offset-2 hover:text-rose-300 transition-colors">
            Privacy Policy
          </Link>
          .
        </p>
        <p className="hidden sm:block text-white/40">
          Swipe card, use arrow keys, or auto-plays every 5s
        </p>
      </footer>
    </div>
  );
}
