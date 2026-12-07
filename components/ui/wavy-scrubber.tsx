'use client';

import React, { useEffect, useId, useMemo, useRef, useState } from 'react';

function fmtSliderTime(sec: number) {
  if (!Number.isFinite(sec) || sec < 0) return '0:00';
  const m = Math.floor(sec / 60);
  const s = Math.floor(sec % 60);
  return `${m}:${s < 10 ? '0' : ''}${s}`;
}

export function WavyScrubber({
  progress,
  currentTime = 0,
  duration = 0,
  isPlaying,
  onSeek,
  compact = false,
  showTimes = false,
  accentColor = 'rgba(255, 255, 255, 0.94)',
}: {
  progress?: number;
  currentTime?: number;
  duration?: number;
  isPlaying: boolean;
  onSeek?: (ratio: number) => void;
  compact?: boolean;
  showTimes?: boolean;
  accentColor?: string;
}) {
  const uid = useId().replace(/:/g, '');
  const clipId = `wavy-clip-${uid}`;
  const trackRef = useRef<HTMLDivElement | null>(null);
  const [trackW, setTrackW] = useState(compact ? 180 : 320);
  const [dragRatio, setDragRatio] = useState<number | null>(null);
  const draggingRef = useRef(false);
  const lastSeekAtRef = useRef(0);

  useEffect(() => {
    const el = trackRef.current;
    if (!el) return;
    const sync = () => {
      if (el.clientWidth > 0) setTrackW(el.clientWidth);
    };
    sync();
    const ro = new ResizeObserver(sync);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const baseRatio =
    typeof progress === 'number'
      ? progress
      : duration > 0
        ? currentTime / duration
        : 0;
  const activeRatio = Math.min(1, Math.max(0, dragRatio ?? baseRatio));
  const isDragging = dragRatio !== null;

  const wavelength = compact ? 16 : 24;
  const vbHeight = compact ? 10 : 22;
  const midY = vbHeight / 2;
  const amp = compact ? 2.1 : 3.2;

  // Periodic path starting 2 periods left so CSS translateX(-wavelength -> 0) loops seamlessly at 120fps
  const wavePath = useMemo(() => {
    const startX = -wavelength * 2;
    const endX = Math.ceil(trackW / wavelength) * wavelength + wavelength * 2;
    const step = 2;
    const pts: string[] = [];
    for (let x = startX; x <= endX; x += step) {
      const y = midY + Math.sin((2 * Math.PI * x) / wavelength) * amp;
      pts.push(`${x === startX ? 'M' : 'L'} ${x} ${y.toFixed(2)}`);
    }
    return pts.join(' ');
  }, [trackW, wavelength, midY, amp]);

  const ratioFromClientX = (clientX: number) => {
    const el = trackRef.current;
    if (!el) return 0;
    const rect = el.getBoundingClientRect();
    return Math.min(1, Math.max(0, (clientX - rect.left) / Math.max(1, rect.width)));
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!onSeek || e.button > 0) return;
    e.stopPropagation();
    draggingRef.current = true;
    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch {}
    const r = ratioFromClientX(e.clientX);
    setDragRatio(r);
    lastSeekAtRef.current = Date.now();
    onSeek(r);
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!draggingRef.current || !onSeek) return;
    const r = ratioFromClientX(e.clientX);
    setDragRatio(r);
    const now = Date.now();
    if (now - lastSeekAtRef.current >= 45) {
      lastSeekAtRef.current = now;
      onSeek(r);
    }
  };

  const finishDrag = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!draggingRef.current) return;
    draggingRef.current = false;
    try {
      if (e.currentTarget.hasPointerCapture(e.pointerId)) {
        e.currentTarget.releasePointerCapture(e.pointerId);
      }
    } catch {}
    const r = ratioFromClientX(e.clientX);
    setDragRatio(null);
    onSeek?.(r);
  };

  const thumbX = activeRatio * trackW;
  const thumbGap = compact ? 0 : 7;
  const playedEndX = Math.max(0, thumbX - thumbGap);
  const unplayedStartX = Math.min(trackW, thumbX + thumbGap);
  const displayTime = isDragging && duration > 0 ? activeRatio * duration : currentTime;

  return (
    <div className={`w-full flex items-center ${showTimes ? 'gap-3' : ''}`}>
      {showTimes && (
        <span className="text-xs font-medium text-white/75 tabular-nums shrink-0 min-w-[34px] text-left">
          {fmtSliderTime(displayTime)}
        </span>
      )}

      <div
        ref={trackRef}
        onPointerDown={handlePointerDown}
        onPointerMove={handlePointerMove}
        onPointerUp={finishDrag}
        onPointerCancel={finishDrag}
        onClick={(e) => {
          if (onSeek) e.stopPropagation();
        }}
        role={onSeek ? 'slider' : undefined}
        aria-label={onSeek ? 'Playback progress' : undefined}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.round(activeRatio * 100)}
        style={{ touchAction: onSeek ? 'none' : undefined }}
        className={`relative flex-1 flex items-center select-none ${
          compact ? 'h-2.5' : 'h-6'
        } ${onSeek ? 'cursor-pointer group' : 'pointer-events-none'}`}
      >
        <svg
          width="100%"
          height={vbHeight}
          viewBox={`0 0 ${Math.max(1, trackW)} ${vbHeight}`}
          className="w-full overflow-visible pointer-events-none"
        >
          <defs>
            <clipPath id={clipId}>
              <rect x="0" y="0" width={playedEndX} height={vbHeight} />
            </clipPath>
          </defs>

          {/* Right-side unplayed straight track */}
          {unplayedStartX < trackW && (
            <line
              x1={unplayedStartX}
              y1={midY}
              x2={trackW}
              y2={midY}
              stroke="rgba(255,255,255,0.28)"
              strokeWidth={compact ? 1.8 : 2.6}
              strokeLinecap="round"
            />
          )}

          {/* Left-side played track (animating wave while playing, smooth crisp straight line when paused) */}
          {playedEndX > 0 && (
            <g clipPath={`url(#${clipId})`}>
              <path
                d={wavePath}
                fill="none"
                stroke={accentColor}
                strokeWidth={compact ? 2.1 : 3}
                strokeLinecap="round"
                style={{
                  animation: isPlaying
                    ? `${compact ? 'rhythmx-wave-16 0.72s' : 'rhythmx-wave-24 0.9s'} linear infinite`
                    : 'none',
                  opacity: isPlaying ? 1 : 0,
                  transition: 'opacity 200ms ease',
                  willChange: 'transform, opacity',
                }}
              />
              <line
                x1="0"
                y1={midY}
                x2={playedEndX}
                y2={midY}
                stroke={accentColor}
                strokeWidth={compact ? 2 : 3}
                strokeLinecap="round"
                style={{
                  opacity: isPlaying ? 0 : 1,
                  transition: 'opacity 200ms ease',
                }}
              />
            </g>
          )}
        </svg>

        {/* Exact Material 3 crisp vertical rounded capsule thumb */}
        {!compact && (
          <span
            aria-hidden="true"
            style={{ left: `${thumbX}px` }}
            className={`pointer-events-none absolute top-1/2 -translate-x-1/2 -translate-y-1/2 w-[3.5px] rounded-full bg-white transition-all duration-150 ${
              isDragging
                ? 'h-[20px] shadow-[0_0_12px_rgba(255,255,255,0.85)]'
                : 'h-[16px] group-hover:h-[18px] shadow-[0_1px_6px_rgba(0,0,0,0.45)]'
            }`}
          />
        )}
      </div>

      {showTimes && (
        <span className="text-xs font-medium text-white/75 tabular-nums shrink-0 min-w-[34px] text-right">
          {fmtSliderTime(duration)}
        </span>
      )}
    </div>
  );
}
