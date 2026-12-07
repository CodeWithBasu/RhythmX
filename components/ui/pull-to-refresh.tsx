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

export function PullToRefreshBadge({
  pullDistance,
  threshold,
  isRefreshing,
}: {
  pullDistance: number;
  threshold: number;
  isRefreshing: boolean;
}) {
  const progress = Math.min(1, Math.max(0, pullDistance / threshold));
  const visible = isRefreshing || pullDistance > 4;
  if (!visible) return null;

  const translateY = isRefreshing ? 56 : Math.min(72, pullDistance * 0.85) - 12;
  const scale = isRefreshing ? 1 : 0.6 + progress * 0.44;
  const pullRotation = pullDistance * 3.2;

  return (
    <div
      aria-live="polite"
      aria-label={isRefreshing ? 'Refreshing library' : 'Pull down to refresh'}
      style={{
        transform: `translate3d(-50%, ${translateY}px, 0) scale(${scale})`,
        opacity: isRefreshing ? 1 : Math.min(1, progress * 1.25),
      }}
      className="fixed top-3 left-1/2 z-[75] pointer-events-none transition-opacity duration-150"
    >
      <div
        className={`w-11 h-11 rounded-full flex items-center justify-center backdrop-blur-2xl border shadow-[0_10px_28px_rgba(225,29,72,0.4)] transition-colors duration-200 ${
          isRefreshing || progress >= 1
            ? 'bg-gradient-to-br from-red-600/95 to-rose-500/90 border-rose-200/45 text-white'
            : 'bg-[#1a0309]/92 border-white/20 text-rose-200'
        }`}
      >
        {isRefreshing ? (
          <motion.div
            animate={{ rotate: 360, scale: [1, 1.08, 0.96, 1] }}
            transition={{
              rotate: { duration: 1.05, repeat: Infinity, ease: 'linear' },
              scale: { duration: 0.9, repeat: Infinity, ease: 'easeInOut' },
            }}
            className="flex items-center justify-center"
          >
            <ScallopedRosetteSvg />
          </motion.div>
        ) : (
          <div
            style={{ transform: `rotate(${pullRotation}deg)` }}
            className="flex items-center justify-center transition-transform duration-75"
          >
            <ScallopedRosetteSvg />
          </div>
        )}
      </div>
    </div>
  );
}
