'use client';

import React from 'react';
import { motion } from 'framer-motion';

/** Smooth 12-lobe Material 3 Expressive wavy rosette matching the reference loader & Play/Pause button. */
export function ScallopedRosetteSvg({
  size = 24,
  className = '',
}: {
  size?: number | string;
  className?: string;
}) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 100 100"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      className={className}
    >
      <path
        d="M50 6 C55 6 58 13 62 15 C66 17 72 12 77 15 C81 18 79 25 82 29 C85 33 92 31 94 36 C96 41 90 46 90 50 C90 54 96 59 94 64 C92 69 85 67 82 71 C79 75 81 82 77 85 C72 88 66 83 62 85 C58 87 55 94 50 94 C45 94 42 87 38 85 C34 83 28 88 23 85 C19 82 21 75 18 71 C15 67 8 69 6 64 C4 59 10 54 10 50 C10 46 4 41 6 36 C8 31 15 33 18 29 C21 25 19 18 23 15 C28 12 34 17 38 15 C42 13 45 6 50 6 Z"
        fill="currentColor"
      />
    </svg>
  );
}

export function RhythmHeadphoneBuddySvg({
  size = 110,
  isAwake = true,
  isBlinking = false,
  eyeOffsetX = 0,
  eyeOffsetY = 0,
}: {
  size?: number;
  isAwake?: boolean;
  isBlinking?: boolean;
  eyeOffsetX?: number;
  eyeOffsetY?: number;
}) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 120 120"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
    >
      <defs>
        <radialGradient id="rxBuddyShadow" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stopColor="rgba(0,0,0,0.45)" />
          <stop offset="100%" stopColor="rgba(0,0,0,0)" />
        </radialGradient>
        <linearGradient id="rxHeadband" x1="20" y1="10" x2="100" y2="54" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FFFFFF" />
          <stop offset="100%" stopColor="#E4E7F0" />
        </linearGradient>
        <radialGradient id="rxHeadBody" cx="42%" cy="32%" r="68%">
          <stop offset="0%" stopColor="#FFFFFF" />
          <stop offset="68%" stopColor="#F5F7FC" />
          <stop offset="100%" stopColor="#D7DCEB" />
        </radialGradient>
        <linearGradient id="rxCup" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#FB7185" />
          <stop offset="100%" stopColor="#E11D48" />
        </linearGradient>
      </defs>

      {/* Soft floor shadow */}
      <ellipse cx="60" cy="110" rx="28" ry="6" fill="url(#rxBuddyShadow)" />

      {/* Headphone arc */}
      <path
        d="M22 61 C22 30, 98 30, 98 61"
        stroke="url(#rxHeadband)"
        strokeWidth="9.5"
        strokeLinecap="round"
      />
      <path
        d="M32 37 C46 27, 74 27, 88 37"
        stroke="#FF4D6D"
        strokeWidth="3.2"
        strokeLinecap="round"
        opacity="0.9"
      />

      {/* Left & Right ear cups */}
      <rect x="11" y="50" width="14" height="32" rx="7" fill="url(#rxCup)" />
      <rect x="95" y="50" width="14" height="32" rx="7" fill="url(#rxCup)" />
      <rect x="20" y="53" width="6" height="26" rx="3" fill="#FFFFFF" />
      <rect x="94" y="53" width="6" height="26" rx="3" fill="#FFFFFF" />

      {/* Plump white buddy face */}
      <rect x="24" y="34" width="72" height="68" rx="33" fill="url(#rxHeadBody)" />
      {/* Subtle brow sheen */}
      <ellipse cx="48" cy="46" rx="14" ry="5" fill="#FFFFFF" opacity="0.7" />

      {/* Rosy cheeks when awake */}
      <ellipse cx="36" cy="74" rx="5.5" ry="3.2" fill="#FB7185" opacity={isAwake ? 0.36 : 0.16} />
      <ellipse cx="84" cy="74" rx="5.5" ry="3.2" fill="#FB7185" opacity={isAwake ? 0.36 : 0.16} />

      {/* Expressive eyes */}
      {!isAwake || isBlinking ? (
        <g stroke="#111827" strokeWidth="3.8" strokeLinecap="round">
          <path d="M40 65 Q46 72 52 65" />
          <path d="M68 65 Q74 72 80 65" />
        </g>
      ) : (
        <g>
          {/* Left eye */}
          <ellipse cx="46" cy="64" rx="6.4" ry="7.4" fill="#0F172A" />
          <circle cx={44.2 + eyeOffsetX} cy={61.2 + eyeOffsetY} r="2.2" fill="#FFFFFF" />
          <circle cx={48.4 + eyeOffsetX * 0.6} cy={66.4 + eyeOffsetY * 0.6} r="1.1" fill="#FDA4AF" />

          {/* Right eye */}
          <ellipse cx="74" cy="64" rx="6.4" ry="7.4" fill="#0F172A" />
          <circle cx={72.2 + eyeOffsetX} cy={61.2 + eyeOffsetY} r="2.2" fill="#FFFFFF" />
          <circle cx={76.4 + eyeOffsetX * 0.6} cy={66.4 + eyeOffsetY * 0.6} r="1.1" fill="#FDA4AF" />
        </g>
      )}

      {/* Happy smile */}
      {isAwake ? (
        <path
          d="M55 77 Q60 82 65 77"
          stroke="#1E293B"
          strokeWidth="2.8"
          strokeLinecap="round"
          fill="none"
        />
      ) : (
        <line x1="56" y1="77" x2="64" y2="77" stroke="#64748B" strokeWidth="2.4" strokeLinecap="round" />
      )}
    </svg>
  );
}

export function PullToRefreshBadge({
  pullDistance,
  threshold,
  isRefreshing,
}: {
  pullDistance: number;
  threshold: number;
  isRefreshing: boolean;
}) {
  const [isBlinking, setIsBlinking] = React.useState(false);

  React.useEffect(() => {
    if (!isRefreshing) {
      setIsBlinking(false);
      return;
    }
    const id = window.setInterval(() => {
      setIsBlinking(true);
      window.setTimeout(() => setIsBlinking(false), 140);
    }, 1150);
    return () => window.clearInterval(id);
  }, [isRefreshing]);

  const progress = Math.min(1, Math.max(0, pullDistance / threshold));

  if (isRefreshing) {
    return (
      <div
        role="status"
        aria-live="polite"
        aria-label="Refreshing RhythmX library and mixes"
        className="fixed inset-0 z-[90] flex flex-col items-center justify-center overflow-hidden bg-[#0E1015]/94 backdrop-blur-2xl pointer-events-auto"
      >
        {/* Diagonal window light & studio shadows inspired by the buddy animation */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 -left-16 h-[130%] w-64 rotate-[24deg] bg-gradient-to-b from-white/[0.06] via-white/[0.02] to-transparent"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 right-4 h-[130%] w-48 rotate-[24deg] bg-gradient-to-b from-rose-500/[0.11] via-transparent to-transparent"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute h-72 w-72 rounded-full bg-rose-600/20 blur-3xl"
        />

        <motion.div
          animate={{
            y: [0, -10, 0, -5, 0],
            rotate: [-2.5, 2.5, -1.5, 2, -2.5],
            scale: [0.96, 1.03, 1, 1.02, 0.96],
          }}
          transition={{ duration: 1.45, repeat: Infinity, ease: 'easeInOut' }}
          className="relative flex items-center justify-center"
        >
          <RhythmHeadphoneBuddySvg size={136} isAwake={true} isBlinking={isBlinking} />
        </motion.div>

        <div className="mt-5 flex flex-col items-center gap-1.5 text-center px-6">
          <div className="inline-flex items-center gap-2 rounded-full border border-rose-400/30 bg-rose-500/15 px-3.5 py-1 text-[11px] font-semibold tracking-wider uppercase text-rose-200">
            <span className="h-1.5 w-1.5 rounded-full bg-rose-400 animate-ping" />
            RhythmX Refresh
          </div>
          <p className="text-sm font-medium text-white/85">
            Refreshing fresh tunes &amp; catalog...
          </p>
        </div>
      </div>
    );
  }

  if (pullDistance <= 4) return null;

  const translateY = Math.min(78, pullDistance * 0.85) - 6;
  const scale = 0.72 + progress * 0.34;
  const awakePull = progress >= 0.82;

  return (
    <div
      aria-live="polite"
      aria-label="Pull down to refresh"
      style={{
        transform: `translate3d(-50%, ${translateY}px, 0) scale(${scale})`,
        opacity: Math.min(1, progress * 1.3),
      }}
      className="fixed top-3 left-1/2 z-[75] pointer-events-none transition-opacity duration-150"
    >
      <div
        className={`flex items-center gap-2.5 rounded-full px-3.5 py-1.5 backdrop-blur-2xl border shadow-[0_12px_32px_rgba(225,29,72,0.38)] transition-colors duration-200 ${
          awakePull
            ? 'bg-[#1f070e]/95 border-rose-300/45 text-white'
            : 'bg-[#12131a]/92 border-white/15 text-white/85'
        }`}
      >
        <div
          style={{ transform: `rotate(${(progress - 0.5) * 8}deg)` }}
          className="shrink-0 transition-transform duration-100"
        >
          <RhythmHeadphoneBuddySvg size={38} isAwake={awakePull} />
        </div>
        <span className="pr-1 text-xs font-semibold tracking-tight whitespace-nowrap">
          {awakePull ? 'Release to refresh!' : 'Pull to refresh'}
        </span>
      </div>
    </div>
  );
}
