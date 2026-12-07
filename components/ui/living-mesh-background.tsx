'use client';

import React, { useMemo } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';

export interface LivingMeshBackgroundProps {
  orbColors: [number, number, number][];
  animate?: boolean;
  intensity?: number;
  className?: string;
}

interface OrbSpec {
  top: string;
  left: string;
  size: string;
  alpha: number;
  midAlpha: number;
  dx: number[];
  dy: number[];
  scale: number[];
  duration: number;
}

const ORB_SPECS: OrbSpec[] = [
  {
    top: '-18%',
    left: '-14%',
    size: '78vmax',
    alpha: 0.72,
    midAlpha: 0.36,
    dx: [0, 90, -25, 0],
    dy: [0, 55, 110, 0],
    scale: [1, 1.14, 0.96, 1],
    duration: 19,
  },
  {
    top: '28%',
    left: '34%',
    size: '76vmax',
    alpha: 0.64,
    midAlpha: 0.3,
    dx: [0, -85, 35, 0],
    dy: [0, -65, 45, 0],
    scale: [1.04, 0.92, 1.16, 1.04],
    duration: 23,
  },
  {
    top: '-8%',
    left: '42%',
    size: '68vmax',
    alpha: 0.54,
    midAlpha: 0.24,
    dx: [0, -60, 45, 0],
    dy: [0, 80, -30, 0],
    scale: [0.95, 1.12, 1.0, 0.95],
    duration: 21,
  },
  {
    top: '48%',
    left: '-18%',
    size: '72vmax',
    alpha: 0.58,
    midAlpha: 0.28,
    dx: [0, 75, 20, 0],
    dy: [0, -75, -15, 0],
    scale: [1.0, 1.18, 0.94, 1.0],
    duration: 25,
  },
  {
    top: '14%',
    left: '10%',
    size: '64vmax',
    alpha: 0.44,
    midAlpha: 0.18,
    dx: [0, 50, -55, 0],
    dy: [0, -40, 65, 0],
    scale: [0.92, 1.1, 1.04, 0.92],
    duration: 17,
  },
  {
    top: '55%',
    left: '38%',
    size: '70vmax',
    alpha: 0.5,
    midAlpha: 0.22,
    dx: [0, -65, 40, 0],
    dy: [0, -55, 30, 0],
    scale: [1.06, 0.94, 1.15, 1.06],
    duration: 27,
  },
];

/**
 * 6-orb animated radial gradient backdrop inspired by Echo Music's `GLOW_ANIMATED` mode.
 * Uses GPU-composited transforms and crossfading gradient containers with zero filter:blur passes.
 */
export function LivingMeshBackground({
  orbColors,
  animate = true,
  intensity = 1,
  className = '',
}: LivingMeshBackgroundProps) {
  const prefersReduced = useReducedMotion();
  const shouldMove = animate && !prefersReduced;

  const normalizedColors = useMemo(() => {
    const safe = orbColors.length > 0 ? orbColors : [[184, 52, 92] as [number, number, number]];
    return ORB_SPECS.map((_, idx) => safe[idx % safe.length]);
  }, [orbColors]);

  const paletteKey = useMemo(
    () => normalizedColors.map((c) => c.join(',')).join('|'),
    [normalizedColors]
  );

  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none absolute inset-0 overflow-hidden ${className}`}
    >
      <AnimatePresence mode="sync" initial={false}>
        <motion.div
          key={paletteKey}
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 1.05, ease: [0.22, 1, 0.36, 1] }}
          className="absolute inset-0"
        >
          {ORB_SPECS.map((spec, idx) => {
            const [r, g, b] = normalizedColors[idx];
            const a1 = Math.min(0.9, spec.alpha * intensity).toFixed(3);
            const a2 = Math.min(0.6, spec.midAlpha * intensity).toFixed(3);
            return (
              <motion.div
                key={idx}
                style={{
                  position: 'absolute',
                  top: spec.top,
                  left: spec.left,
                  width: spec.size,
                  height: spec.size,
                  borderRadius: '9999px',
                  background: `radial-gradient(circle at center, rgba(${r}, ${g}, ${b}, ${a1}) 0%, rgba(${r}, ${g}, ${b}, ${a2}) 42%, transparent 74%)`,
                  willChange: 'transform',
                }}
                animate={
                  shouldMove
                    ? {
                        x: spec.dx,
                        y: spec.dy,
                        scale: spec.scale,
                      }
                    : { x: 0, y: 0, scale: 1 }
                }
                transition={
                  shouldMove
                    ? {
                        duration: spec.duration,
                        repeat: Infinity,
                        repeatType: 'mirror',
                        ease: 'easeInOut',
                      }
                    : { duration: 0.6 }
                }
              />
            );
          })}
        </motion.div>
      </AnimatePresence>

      {/* Subtle legibility veil keeping foreground lyrics and controls crisp */}
      <div
        className="absolute inset-0"
        style={{
          background:
            'linear-gradient(180deg, rgba(6,3,8,0.16) 0%, rgba(6,3,8,0.08) 45%, rgba(6,3,8,0.42) 100%)',
        }}
      />
    </div>
  );
}

export default LivingMeshBackground;
