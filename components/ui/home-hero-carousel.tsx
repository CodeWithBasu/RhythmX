'use client';

import React, { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { animate, useMotionValue, useMotionValueEvent, type AnimationPlaybackControls } from 'framer-motion';
import { ChevronLeft, ChevronRight, Disc3, Play } from 'lucide-react';
import { artworkCache, fetchCachedArtwork, resolveSongArtistName } from '@/lib/artwork-cache';

export interface HomeHeroCarouselProps {
  songs: any[];
  onPlay: (song: any) => void;
  activeSongId?: string | null;
  isPlaying?: boolean;
  autoIntervalMs?: number;
}

const DEFAULT_INTERVAL_MS = 5000;
const useIsomorphicLayoutEffect = typeof window !== 'undefined' ? useLayoutEffect : useEffect;

function getCardWidths(containerWidth: number) {
  const isMobile = containerWidth < 640;
  if (isMobile) {
    const centerW = Math.min(Math.round(containerWidth * 0.64), 274);
    const peekW = Math.max(80, Math.round((containerWidth - centerW) * 0.45));
    return {
      isMobile: true,
      centerW,
      peekW,
      outerW: 56,
      gap: 5,
      height: Math.min(340, Math.max(280, Math.round(centerW * 1.24))),
    };
  }

  const isWide = containerWidth >= 1024;
  const centerW = isWide ? 326 : 284;
  const peekW = isWide ? 190 : 150;
  const outerW = isWide ? 112 : 84;
  return {
    isMobile: false,
    centerW,
    peekW,
    outerW,
    gap: 6,
    height: isWide ? 372 : 340,
  };
}

function widthAtDistance(d: number, dims: ReturnType<typeof getCardWidths>): number {
  const abs = Math.abs(d);
  if (abs <= 1) {
    return dims.centerW + (dims.peekW - dims.centerW) * abs;
  }
  if (abs <= 2) {
    return dims.peekW + (dims.outerW - dims.peekW) * (abs - 1);
  }
  return Math.max(44, dims.outerW - (abs - 2) * 34);
}

const HeroCardImage = React.memo(({ song }: { song: any }) => {
  const cleanTitle = (song?.title || '').replace('~/', '').trim();
  const [src, setSrc] = useState<string | null>(
    song?.imageUrl || artworkCache.get(cleanTitle) || null
  );

  useEffect(() => {
    if (song?.imageUrl) {
      setSrc(song.imageUrl);
      return;
    }
    if (artworkCache.has(cleanTitle)) {
      setSrc(artworkCache.get(cleanTitle) ?? null);
      return;
    }
    let mounted = true;
    fetchCachedArtwork(song?.title || '').then((url) => {
      if (mounted && url) setSrc(url);
    });
    return () => {
      mounted = false;
    };
  }, [song?.title, song?.imageUrl, cleanTitle]);

  if (src) {
    return (
      <img
        src={src}
        alt={song?.title || 'Featured track'}
        draggable={false}
        onError={() => setSrc(null)}
        className="absolute inset-0 w-full h-full object-cover object-center pointer-events-none select-none"
      />
    );
  }

  return (
    <div className="absolute inset-0 bg-gradient-to-br from-[#3a0718] via-[#1c040d] to-[#0a0206] flex items-center justify-center pointer-events-none">
      <Disc3 className="w-16 h-16 text-rose-300/25" />
    </div>
  );
});
HeroCardImage.displayName = 'HeroCardImage';

export const HomeHeroCarousel = React.memo(
  ({
    songs,
    onPlay,
    activeSongId,
    isPlaying = false,
    autoIntervalMs = DEFAULT_INTERVAL_MS,
  }: HomeHeroCarouselProps) => {
    const items = useMemo(() => songs.slice(0, 20), [songs]);
    const containerRef = useRef<HTMLDivElement | null>(null);
    const cardElsRef = useRef<Map<number, HTMLDivElement>>(new Map());
    const scrimElsRef = useRef<Map<number, HTMLDivElement>>(new Map());

    const [containerWidth, setContainerWidth] = useState(960);
    const [baseIndex, setBaseIndex] = useState(0);
    const baseIndexRef = useRef(0);
    const [isDragging, setIsDragging] = useState(false);
    const [isHovered, setIsHovered] = useState(false);

    const playhead = useMotionValue(0);
    const targetIndexRef = useRef(0);
    const activeAnimRef = useRef<AnimationPlaybackControls | null>(null);
    const wheelSnapTimerRef = useRef<number | null>(null);

    const dragStateRef = useRef<{
      active: boolean;
      pointerId: number | null;
      startX: number;
      startY: number;
      startPlayhead: number;
      moved: boolean;
    }>({
      active: false,
      pointerId: null,
      startX: 0,
      startY: 0,
      startPlayhead: 0,
      moved: false,
    });
    const lastInteractionAtRef = useRef<number>(Date.now());
    const didDragRef = useRef(false);

    const dims = useMemo(() => getCardWidths(containerWidth), [containerWidth]);
    const dimsRef = useRef(dims);
    dimsRef.current = dims;
    const slotStepPx = (dims.centerW + dims.peekW) * 0.5 + dims.gap;
    const maxOffset = items.length === 1 ? 0 : dims.isMobile ? 2 : 3;
    const maxOffsetRef = useRef(maxOffset);
    maxOffsetRef.current = maxOffset;

    useIsomorphicLayoutEffect(() => {
      const el = containerRef.current;
      if (!el) return;
      const update = () => {
        if (el.clientWidth > 0) setContainerWidth(el.clientWidth);
      };
      update();
      const ro = new ResizeObserver(update);
      ro.observe(el);
      return () => ro.disconnect();
    }, []);

    // Apply exact constant-gap positions across every visible card slot at continuous playhead value `val`
    const applyLayoutAt = useCallback((val: number) => {
      const d = dimsRef.current;
      const mOff = maxOffsetRef.current;
      const base = baseIndexRef.current;
      const s = val - base; // continuous offset in [-0.5, 0.5]
      const step01 = (d.centerW + d.peekW) * 0.5 + d.gap;
      const edgeFadeLimit = d.isMobile ? 1.55 : 2.35;

      const widths = new Map<number, number>();
      const xs = new Map<number, number>();

      for (let k = -mOff; k <= mOff; k++) {
        const u = k - s;
        widths.set(k, widthAtDistance(Math.abs(u), d));
      }

      // Anchor card k = 0 symmetrically so v <-> v+1 transitions match identically across +/- 0.5
      xs.set(0, -s * step01);
      for (let k = 1; k <= mOff; k++) {
        const prevX = xs.get(k - 1) ?? 0;
        const prevW = widths.get(k - 1) ?? d.centerW;
        const curW = widths.get(k) ?? d.peekW;
        xs.set(k, prevX + prevW * 0.5 + d.gap + curW * 0.5);
      }
      for (let k = -1; k >= -mOff; k--) {
        const nextX = xs.get(k + 1) ?? 0;
        const nextW = widths.get(k + 1) ?? d.centerW;
        const curW = widths.get(k) ?? d.peekW;
        xs.set(k, nextX - nextW * 0.5 - d.gap - curW * 0.5);
      }

      for (let k = -mOff; k <= mOff; k++) {
        const v = base + k;
        const cardEl = cardElsRef.current.get(v);
        if (!cardEl) continue;

        const u = k - s;
        const absU = Math.abs(u);
        const w = widths.get(k) ?? d.centerW;
        const x = xs.get(k) ?? 0;
        const opacity =
          absU <= 1.15
            ? 1
            : absU >= edgeFadeLimit + 0.75
              ? 0
              : Math.max(0, 1 - (absU - 1.15) / (edgeFadeLimit + 0.75 - 1.15));

        cardEl.style.transform = `translate3d(${x}px, 0, 0)`;
        cardEl.style.width = `${w}px`;
        cardEl.style.opacity = `${opacity}`;
        cardEl.style.zIndex = `${absU < 0.45 ? 20 : Math.max(1, 15 - Math.round(absU * 3))}`;

        const scrimEl = scrimElsRef.current.get(v);
        if (scrimEl) {
          scrimEl.style.opacity = `${absU < 0.1 ? 0 : Math.min(0.28, absU * 0.09)}`;
        }
      }
    }, []);

    useMotionValueEvent(playhead, 'change', (val) => {
      const nextBase = Math.round(val);
      if (nextBase !== baseIndexRef.current) {
        baseIndexRef.current = nextBase;
        setBaseIndex(nextBase);
      }
      applyLayoutAt(val);
    });

    useIsomorphicLayoutEffect(() => {
      applyLayoutAt(playhead.get());
    }, [baseIndex, dims, items.length, applyLayoutAt, playhead]);

    useEffect(() => {
      activeAnimRef.current?.stop();
      baseIndexRef.current = 0;
      targetIndexRef.current = 0;
      setBaseIndex(0);
      playhead.set(0);
      applyLayoutAt(0);
    }, [items.length, items[0]?.id, items[0]?.title, playhead, applyLayoutAt]);

    useEffect(() => {
      return () => {
        activeAnimRef.current?.stop();
        if (wheelSnapTimerRef.current !== null) window.clearTimeout(wheelSnapTimerRef.current);
      };
    }, []);

    const springToIndex = useCallback(
      (nextTarget: number) => {
        if (items.length <= 1) return;
        targetIndexRef.current = nextTarget;
        lastInteractionAtRef.current = Date.now();
        activeAnimRef.current?.stop();
        activeAnimRef.current = animate(playhead, nextTarget, {
          type: 'spring',
          stiffness: 220,
          damping: 27,
          mass: 0.88,
        });
      },
      [items.length, playhead]
    );

    const moveBy = useCallback(
      (delta: number) => {
        if (items.length <= 1 || delta === 0) return;
        springToIndex(Math.round(targetIndexRef.current) + delta);
      },
      [items.length, springToIndex]
    );

    // 5-second auto-advance timer (pauses cleanly while hovering or dragging, resets after manual interactions)
    useEffect(() => {
      if (items.length <= 1 || isHovered || isDragging) return;
      const tickMs = 250;
      const timer = window.setInterval(() => {
        if (Date.now() - lastInteractionAtRef.current >= autoIntervalMs) {
          lastInteractionAtRef.current = Date.now();
          springToIndex(targetIndexRef.current + 1);
        }
      }, tickMs);
      return () => window.clearInterval(timer);
    }, [items.length, isHovered, isDragging, autoIntervalMs, springToIndex]);

    const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
      if (items.length <= 1 || e.button > 0) return;
      didDragRef.current = false;
      activeAnimRef.current?.stop();
      const cur = playhead.get();
      targetIndexRef.current = cur;
      dragStateRef.current = {
        active: true,
        pointerId: e.pointerId,
        startX: e.clientX,
        startY: e.clientY,
        startPlayhead: cur,
        moved: false,
      };
      lastInteractionAtRef.current = Date.now();
    };

    const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
      const st = dragStateRef.current;
      if (!st.active || st.pointerId !== e.pointerId) return;
      const dx = e.clientX - st.startX;
      const dy = e.clientY - st.startY;
      if (!st.moved) {
        if (Math.abs(dx) < 8) return;
        if (Math.abs(dy) > Math.abs(dx) * 1.15) {
          st.active = false;
          setIsDragging(false);
          springToIndex(Math.round(st.startPlayhead));
          return;
        }
        st.moved = true;
        didDragRef.current = true;
        setIsDragging(true);
        try {
          e.currentTarget.setPointerCapture(e.pointerId);
        } catch {}
      }
      const nextPos = st.startPlayhead - dx / Math.max(1, slotStepPx);
      targetIndexRef.current = nextPos;
      playhead.set(nextPos);
    };

    const finishDrag = (e: React.PointerEvent<HTMLDivElement>) => {
      const st = dragStateRef.current;
      if (!st.active || st.pointerId !== e.pointerId) return;
      const dx = e.clientX - st.startX;
      const wasMoved = st.moved;
      st.active = false;
      st.moved = false;
      setIsDragging(false);
      lastInteractionAtRef.current = Date.now();
      try {
        if (e.currentTarget.hasPointerCapture(e.pointerId)) {
          e.currentTarget.releasePointerCapture(e.pointerId);
        }
      } catch {}

      if (wasMoved && items.length > 1) {
        const cur = playhead.get();
        const delta = cur - st.startPlayhead;
        let snapTarget = Math.round(cur);
        if (Math.abs(dx) >= 36 && snapTarget === Math.round(st.startPlayhead)) {
          snapTarget = Math.round(st.startPlayhead) + (delta > 0 ? 1 : -1);
        }
        springToIndex(snapTarget);
      } else {
        springToIndex(Math.round(playhead.get()));
      }
    };

    const handleWheel = (e: React.WheelEvent<HTMLDivElement>) => {
      if (items.length <= 1) return;
      // Only intercept clearly horizontal scroll gestures so vertical page scrolling stays natural
      if (Math.abs(e.deltaX) <= Math.abs(e.deltaY) || Math.abs(e.deltaX) < 3) return;
      e.preventDefault();
      activeAnimRef.current?.stop();
      lastInteractionAtRef.current = Date.now();
      const nextPos = playhead.get() + e.deltaX / Math.max(1, slotStepPx);
      targetIndexRef.current = nextPos;
      playhead.set(nextPos);
      if (wheelSnapTimerRef.current !== null) window.clearTimeout(wheelSnapTimerRef.current);
      wheelSnapTimerRef.current = window.setTimeout(() => {
        springToIndex(Math.round(playhead.get()));
      }, 130);
    };

    if (items.length === 0) return null;

    const count = items.length;
    const activeMod = ((baseIndex % count) + count) % count;

    const visibleOffsets: number[] = [];
    for (let o = -maxOffset; o <= maxOffset; o++) {
      visibleOffsets.push(o);
    }

    return (
      <section
        aria-label="Featured tracks carousel"
        className="w-full relative select-none"
        onMouseEnter={() => setIsHovered(true)}
        onMouseLeave={() => setIsHovered(false)}
      >
        <div
          ref={containerRef}
          role="region"
          aria-roledescription="carousel"
          tabIndex={0}
          onKeyDown={(e) => {
            if (e.key === 'ArrowRight') {
              e.preventDefault();
              moveBy(1);
            } else if (e.key === 'ArrowLeft') {
              e.preventDefault();
              moveBy(-1);
            }
          }}
          onPointerDown={handlePointerDown}
          onPointerMove={handlePointerMove}
          onPointerUp={finishDrag}
          onPointerCancel={finishDrag}
          onWheel={handleWheel}
          style={{ height: `${dims.height}px`, touchAction: 'pan-y' }}
          className="relative w-full overflow-hidden flex items-center justify-center outline-none cursor-grab active:cursor-grabbing"
        >
          {visibleOffsets.map((offset) => {
            const v = baseIndex + offset;
            const songIdx = ((v % count) + count) % count;
            const song = items[songIdx];
            const songKey = song.id || song._id || song.title;
            const isCurrent = Boolean(activeSongId && songKey === activeSongId);
            const isFocused = offset === 0;
            const artist = resolveSongArtistName(song);

            return (
              <div
                key={`hero-slot-${v}`}
                ref={(el) => {
                  if (el) cardElsRef.current.set(v, el);
                  else cardElsRef.current.delete(v);
                }}
                style={{
                  height: `${dims.height}px`,
                  willChange: 'transform, width, opacity',
                }}
                onClick={() => {
                  if (didDragRef.current) {
                    didDragRef.current = false;
                    return;
                  }
                  if (v !== baseIndex) {
                    springToIndex(v);
                  } else {
                    onPlay(song);
                  }
                }}
                className={`absolute top-0 rounded-[22px] sm:rounded-[26px] overflow-hidden border bg-[#120308] cursor-pointer shadow-[0_22px_50px_rgba(0,0,0,0.62)] ${
                  isFocused
                    ? isCurrent
                      ? 'border-rose-400/60 shadow-[0_24px_60px_rgba(225,29,72,0.35)]'
                      : 'border-white/20'
                    : 'border-white/10'
                }`}
              >
                <HeroCardImage song={song} />

                {/* GPU-composited dim scrim for off-center cards */}
                <div
                  aria-hidden="true"
                  ref={(el) => {
                    if (el) scrimElsRef.current.set(v, el);
                    else scrimElsRef.current.delete(v);
                  }}
                  style={{ opacity: isFocused ? 0 : 0.14 }}
                  className="absolute inset-0 bg-black pointer-events-none"
                />

                {/* Bottom atmospheric dark scrim matching Echo Music */}
                <div className="absolute inset-x-0 bottom-0 h-[52%] bg-gradient-to-t from-black/95 via-black/55 to-transparent pointer-events-none" />

                {/* Active indicator dot when playing */}
                {isFocused && isCurrent && (
                  <div className="absolute top-3.5 right-3.5 px-2.5 py-1 rounded-full bg-red-600/90 backdrop-blur-md border border-white/20 flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-wider text-white pointer-events-none shadow-lg">
                    {isPlaying ? (
                      <>
                        <span className="w-1.5 h-1.5 rounded-full bg-white animate-ping" />
                        <span>Playing</span>
                      </>
                    ) : (
                      <>
                        <Play className="w-2.5 h-2.5 fill-white" />
                        <span>Paused</span>
                      </>
                    )}
                  </div>
                )}

                {/* Bottom-Left Track Title + Artist Overlay */}
                <div className="absolute inset-x-0 bottom-0 p-4 sm:p-5 text-left pointer-events-none">
                  <h3 className="text-base sm:text-xl font-bold text-white leading-tight truncate drop-shadow-[0_2px_10px_rgba(0,0,0,0.9)]">
                    {song.title}
                  </h3>
                  <p className="text-xs sm:text-sm font-medium text-white/80 truncate mt-0.5 drop-shadow-[0_1px_8px_rgba(0,0,0,0.9)]">
                    {artist}
                  </p>
                </div>
              </div>
            );
          })}

          {/* Subtle Desktop Manual Arrow Controls */}
          {count > 1 && (
            <>
              <button
                type="button"
                aria-label="Previous featured track"
                onClick={(e) => {
                  e.stopPropagation();
                  moveBy(-1);
                }}
                className="hidden sm:flex absolute left-4 top-1/2 -translate-y-1/2 z-30 w-10 h-10 rounded-full bg-black/45 hover:bg-black/75 border border-white/15 backdrop-blur-xl items-center justify-center text-white/85 hover:text-white transition-all shadow-lg"
              >
                <ChevronLeft className="w-5 h-5" />
              </button>
              <button
                type="button"
                aria-label="Next featured track"
                onClick={(e) => {
                  e.stopPropagation();
                  moveBy(1);
                }}
                className="hidden sm:flex absolute right-4 top-1/2 -translate-y-1/2 z-30 w-10 h-10 rounded-full bg-black/45 hover:bg-black/75 border border-white/15 backdrop-blur-xl items-center justify-center text-white/85 hover:text-white transition-all shadow-lg"
              >
                <ChevronRight className="w-5 h-5" />
              </button>
            </>
          )}
        </div>

        {/* Clean Minimal Dot Indicators */}
        {count > 1 && (
          <div className="flex flex-wrap items-center justify-center gap-1.5 mt-3 px-4">
            {items.map((item, idx) => {
              const active = idx === activeMod;
              return (
                <button
                  key={`hero-dot-${item.id || idx}`}
                  type="button"
                  aria-label={`Show ${item.title}`}
                  onClick={() => {
                    const rawDiff = idx - activeMod;
                    const half = count / 2;
                    const shortest =
                      rawDiff > half ? rawDiff - count : rawDiff < -half ? rawDiff + count : rawDiff;
                    moveBy(shortest);
                  }}
                  className={`h-1.5 rounded-full transition-all duration-300 ${
                    active ? 'w-5 bg-[#ff4d6d]' : 'w-1.5 bg-white/25 hover:bg-white/45'
                  }`}
                />
              );
            })}
          </div>
        )}
      </section>
    );
  }
);
HomeHeroCarousel.displayName = 'HomeHeroCarousel';
