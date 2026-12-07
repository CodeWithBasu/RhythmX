'use client';

import React, { useMemo } from 'react';

export function WavyScrubber({
  progress,
  isPlaying,
  onSeek,
  compact = false,
  accentColor = '#ff4d6d',
}: {
  progress: number;
  isPlaying: boolean;
  onSeek?: (ratio: number) => void;
  compact?: boolean;
  accentColor?: string;
}) {
  const clamped = Math.min(1, Math.max(0, progress));
  const vbWidth = compact ? 180 : 280;
  const vbHeight = compact ? 10 : 14;
  const midY = vbHeight / 2;
  const amp = isPlaying ? (compact ? 2.2 : 3.1) : 0;

  // Build crisp smooth SVG sinusoidal path across the full scrubber track
  const wavePath = useMemo(() => {
    const freq = compact ? 0.19 : 0.14;
    const pts: string[] = [];
    for (let x = 0; x <= vbWidth; x += 4) {
      const y = midY + Math.sin(x * freq) * amp;
      pts.push(`${x === 0 ? 'M' : 'L'} ${x} ${y.toFixed(2)}`);
    }
    return pts.join(' ');
  }, [vbWidth, midY, amp, compact]);

  const handlePointerSeek = (e: React.MouseEvent<HTMLDivElement>) => {
    if (!onSeek) return;
    e.stopPropagation();
    const rect = e.currentTarget.getBoundingClientRect();
    const ratio = Math.min(1, Math.max(0, (e.clientX - rect.left) / rect.width));
    onSeek(ratio);
  };

  return (
    <div
      onClick={handlePointerSeek}
      role={onSeek ? 'slider' : undefined}
      aria-label={onSeek ? 'Playback progress' : undefined}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(clamped * 100)}
      className={`relative w-full flex items-center select-none ${
        compact ? 'h-2.5' : 'h-4 py-0.5'
      } ${onSeek ? 'cursor-pointer group' : 'pointer-events-none'}`}
    >
      <svg
        viewBox={`0 0 ${vbWidth} ${vbHeight}`}
        preserveAspectRatio="none"
        className="w-full h-full overflow-visible"
      >
        <defs>
          <clipPath id={`wavy-clip-${compact ? 'c' : 'f'}`}>
            <rect x="0" y="0" width={Math.max(2, clamped * vbWidth)} height={vbHeight} />
          </clipPath>
        </defs>
        {/* Unplayed subtle track */}
        <line
          x1="0"
          y1={midY}
          x2={vbWidth}
          y2={midY}
          stroke="rgba(255,255,255,0.22)"
          strokeWidth={compact ? 1.8 : 2.5}
          strokeLinecap="round"
        />
        {/* Active animated wavy track clipped to played percentage */}
        <path
          d={wavePath}
          fill="none"
          stroke={accentColor}
          strokeWidth={compact ? 2.1 : 2.8}
          strokeLinecap="round"
          clipPath={`url(#wavy-clip-${compact ? 'c' : 'f'})`}
        />
        {!compact && (
          <circle
            cx={clamped * vbWidth}
            cy={midY + Math.sin(clamped * vbWidth * 0.14) * amp}
            r={4.2}
            fill="#ffffff"
            className="transition-transform group-hover:scale-125"
          />
        )}
      </svg>
    </div>
  );
}
