'use client';

import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { motion } from 'framer-motion';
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

function getCardWidths(containerWidth: number) {
  const isMobile = containerWidth < 640;
  if (isMobile) {
    const centerW = Math.min(290, Math.round(containerWidth * 0.68));
    const peekW = Math.max(84, Math.round(containerWidth * 0.25));
    const outerW = Math.max(58, Math.round(containerWidth * 0.145));
    return {
      isMobile: true,
      centerW,
      peekW,
      outerW,
      gap: 6,
      height: Math.min(365, Math.max(296, Math.round(centerW * 1.24))),
    };
  }

  const isWide = containerWidth >= 1024;
  const centerW = isWide
    ? Math.min(460, Math.round(containerWidth * 0.315))
    : Math.round(containerWidth * 0.39);
  const peekW = isWide
    ? Math.min(300, Math.round(containerWidth * 0.21))
    : Math.round(containerWidth * 0.235);
  const outerW = isWide
    ? Math.min(205, Math.round(containerWidth * 0.142))
    : Math.round(containerWidth * 0.145);
  return {
    isMobile: false,
    centerW,
    peekW,
    outerW,
    gap: 7,
    height: isWide
      ? Math.min(440, Math.max(370, Math.round(centerW * 1.02)))
      : Math.min(410, Math.max(335, Math.round(centerW * 1.1))),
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
  return Math.max(dims.isMobile ? 44 : 84, dims.outerW - (abs - 2) * 44);
}

/** Computes exact cumulative horizontal center position so edge-to-edge card gap stays fixed at every offset. */
function centerXAtOffset(signedOffset: number, dims: ReturnType<typeof getCardWidths>): number {
  const sign = signedOffset < 0 ? -1 : 1;
  const target = Math.abs(signedOffset);
  if (target === 0) return 0;

  // Integral of widthAtDistance(t) + gap from 0 -> target gives exact constant-gap center spacing
  let acc = 0;
  let prev = 0;
  const seg1 = Math.min(target, 1);
  if (seg1 > prev) {
    acc += ((widthAtDistance(prev, dims) + widthAtDistance(seg1, dims)) * 0.5 + dims.gap) * (seg1 - prev);
    prev = seg1;
  }
  const seg2 = Math.min(target, 2);
  if (seg2 > prev) {
    acc += ((widthAtDistance(prev, dims) + widthAtDistance(seg2, dims)) * 0.5 + dims.gap) * (seg2 - prev);
    prev = seg2;
  }
  if (target > prev) {
    acc += ((widthAtDistance(prev, dims) + widthAtDistance(target, dims)) * 0.5 + dims.gap) * (target - prev);
  }
  return sign * acc;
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
    const items = useMemo(() => songs.slice(0, 12), [songs]);
    const containerRef = useRef<HTMLDivElement | null>(null);
    const [containerWidth, setContainerWidth] = useState(960);
    const [virtualIndex, setVirtualIndex] = useState(0);
    const [dragPx, setDragPx] = useState(0);
    const [isDragging, setIsDragging] = useState(false);
    const [isHovered, setIsHovered] = useState(false);

    const dragStateRef = useRef<{
      active: boolean;
      pointerId: number | null;
      startX: number;
      startY: number;
      moved: boolean;
    }>({
      active: false,
      pointerId: null,
      startX: 0,
      startY: 0,
      moved: false,
    });
    const lastInteractionAtRef = useRef<number>(Date.now());
    const didDragRef = useRef(false);

    useEffect(() => {
      setVirtualIndex(0);
      setDragPx(0);
    }, [items.length, items[0]?.id, items[0]?.title]);

    useEffect(() => {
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

    const dims = useMemo(() => getCardWidths(containerWidth), [containerWidth]);
    const slotStepPx = (dims.centerW + dims.peekW) * 0.5 + dims.gap;

    const moveBy = useCallback((delta: number) => {
      if (items.length <= 1 || delta === 0) return;
      lastInteractionAtRef.current = Date.now();
      setVirtualIndex((prev) => prev + delta);
    }, [items.length]);

    // 5-second auto-advance timer (pauses cleanly while hovering or dragging, resets after manual interactions)
    useEffect(() => {
      if (items.length <= 1 || isHovered || isDragging) return;
      const tickMs = 250;
      const timer = window.setInterval(() => {
        if (Date.now() - lastInteractionAtRef.current >= autoIntervalMs) {
          lastInteractionAtRef.current = Date.now();
          setVirtualIndex((prev) => prev + 1);
        }
      }, tickMs);
      return () => window.clearInterval(timer);
    }, [items.length, isHovered, isDragging, autoIntervalMs]);

    const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
      if (items.length <= 1 || e.button > 0) return;
      didDragRef.current = false;
      dragStateRef.current = {
        active: true,
        pointerId: e.pointerId,
        startX: e.clientX,
        startY: e.clientY,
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
          setDragPx(0);
          return;
        }
        st.moved = true;
        didDragRef.current = true;
        setIsDragging(true);
        try {
          e.currentTarget.setPointerCapture(e.pointerId);
        } catch {}
      }
      setDragPx(Math.max(-slotStepPx * 1.4, Math.min(slotStepPx * 1.4, dx)));
    };

    const finishDrag = (e: React.PointerEvent<HTMLDivElement>) => {
      const st = dragStateRef.current;
      if (!st.active || st.pointerId !== e.pointerId) return;
      const dx = e.clientX - st.startX;
      const wasMoved = st.moved;
      st.active = false;
      st.moved = false;
      setIsDragging(false);
      setDragPx(0);
      lastInteractionAtRef.current = Date.now();
      try {
        if (e.currentTarget.hasPointerCapture(e.pointerId)) {
          e.currentTarget.releasePointerCapture(e.pointerId);
        }
      } catch {}

      if (wasMoved && items.length > 1) {
        if (dx <= -42) {
          moveBy(1);
        } else if (dx >= 42) {
          moveBy(-1);
        }
      }
    };

    if (items.length === 0) return null;

    const dragShift = dragPx / Math.max(1, slotStepPx);
    const count = items.length;
    const maxOffset = count === 1 ? 0 : dims.isMobile ? 3 : 4;
    const activeMod = ((virtualIndex % count) + count) % count;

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
          style={{
            height: `${dims.height}px`,
            touchAction: 'pan-y',
            WebkitMaskImage: dims.isMobile
              ? undefined
              : 'linear-gradient(to right, transparent 0%, black 3.5%, black 96.5%, transparent 100%)',
            maskImage: dims.isMobile
              ? undefined
              : 'linear-gradient(to right, transparent 0%, black 3.5%, black 96.5%, transparent 100%)',
          }}
          className="relative w-full overflow-hidden flex items-center justify-center outline-none cursor-grab active:cursor-grabbing"
        >
          {visibleOffsets.map((offset) => {
            const v = virtualIndex + offset;
            const songIdx = ((v % count) + count) % count;
            const song = items[songIdx];
            const continuousU = offset + dragShift;
            const absU = Math.abs(continuousU);
            const cardW = widthAtDistance(absU, dims);
            const x = centerXAtOffset(continuousU, dims);
            const songKey = song.id || song._id || song.title;
            const isCurrent = Boolean(activeSongId && songKey === activeSongId);
            const isFocused = offset === 0;
            const edgeFadeLimit = dims.isMobile ? 2.15 : 3.45;
            const opacity =
              absU <= (dims.isMobile ? 1.5 : 2.35)
                ? 1
                : absU >= edgeFadeLimit + 0.75
                  ? 0
                  : Math.max(0, 1 - (absU - (dims.isMobile ? 1.5 : 2.35)) / (edgeFadeLimit + 0.75 - (dims.isMobile ? 1.5 : 2.35)));
            const dimOpacity = isFocused ? 0 : Math.min(0.28, absU * 0.09);
            const artist = resolveSongArtistName(song);

            return (
              <motion.div
                key={`hero-slot-${v}`}
                initial={false}
                animate={{
                  x,
                  width: cardW,
                  opacity,
                }}
                transition={
                  isDragging
                    ? { duration: 0 }
                    : { type: 'spring', stiffness: 225, damping: 28, mass: 0.9 }
                }
                style={{
                  height: `${dims.height}px`,
                  zIndex: isFocused ? 20 : Math.max(1, 15 - Math.round(absU * 3)),
                  willChange: 'transform, width, opacity',
                }}
                onClick={() => {
                  if (didDragRef.current) {
                    didDragRef.current = false;
                    return;
                  }
                  if (offset !== 0) {
                    moveBy(offset);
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

                {/* GPU-composited dim scrim for off-center cards (no expensive CSS filter repaint) */}
                {dimOpacity > 0 && (
                  <div
                    aria-hidden="true"
                    style={{ opacity: dimOpacity }}
                    className="absolute inset-0 bg-black pointer-events-none"
                  />
                )}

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
              </motion.div>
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
          <div className="flex items-center justify-center gap-1.5 mt-3">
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
