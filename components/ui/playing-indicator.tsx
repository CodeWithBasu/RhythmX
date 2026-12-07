'use client';

import React from 'react';
import { motion, useReducedMotion } from 'framer-motion';

export interface PlayingIndicatorProps {
  isPlaying?: boolean;
  color?: string;
  bars?: number;
  className?: string;
}

const BAR_PATTERNS: number[][] = [
  [0.24, 0.92, 0.38, 0.76, 0.24],
  [0.52, 0.28, 1.0, 0.44, 0.52],
  [0.82, 0.36, 0.64, 0.24, 0.82],
  [0.34, 0.86, 0.3, 0.95, 0.34],
];

const BAR_DURATIONS = [0.76, 0.62, 0.84, 0.68];

/**
 * Smooth GPU-composited equalizer indicator adapted from Echo Music's PlayingIndicator.
 * Animates via `scaleY` transforms only so list scrolling stays 90/120Hz jank-free.
 */
export function PlayingIndicator({
  isPlaying = true,
  color = 'currentColor',
  bars = 3,
  className = '',
}: PlayingIndicatorProps) {
  const prefersReduced = useReducedMotion();
  const count = Math.max(2, Math.min(4, bars));

  return (
    <span
      aria-label={isPlaying ? 'Playing' : 'Paused'}
      className={`inline-flex items-end gap-[2.5px] h-3.5 shrink-0 ${className}`}
    >
      {Array.from({ length: count }).map((_, i) => {
        const pattern = BAR_PATTERNS[i % BAR_PATTERNS.length];
        const duration = BAR_DURATIONS[i % BAR_DURATIONS.length];
        return (
          <motion.span
            key={i}
            style={{
              backgroundColor: color,
              transformOrigin: 'bottom center',
              willChange: 'transform',
            }}
            className="w-[2.5px] h-full rounded-full block"
            initial={{ scaleY: pattern[0] }}
            animate={
              isPlaying && !prefersReduced
                ? { scaleY: pattern }
                : { scaleY: isPlaying ? 0.65 : 0.28 }
            }
            transition={
              isPlaying && !prefersReduced
                ? {
                    duration,
                    repeat: Infinity,
                    repeatType: 'mirror',
                    ease: 'easeInOut',
                    delay: i * 0.08,
                  }
                : { duration: 0.2 }
            }
          />
        );
      })}
    </span>
  );
}

export default PlayingIndicator;
