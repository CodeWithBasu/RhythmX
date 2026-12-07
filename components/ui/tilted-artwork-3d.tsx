'use client';

import React, { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, type PanInfo } from 'framer-motion';
import { Headphones } from 'lucide-react';

export function TiltedArtwork3D({
  src,
  alt,
  shadowRgba,
  is8DMode = false,
  onNext,
  onPrev,
  onTogglePlay,
}: {
  src?: string | null;
  alt: string;
  shadowRgba: string;
  is8DMode?: boolean;
  onNext?: () => void;
  onPrev?: () => void;
  onTogglePlay?: () => void;
}) {
  const cardRef = useRef<HTMLDivElement | null>(null);
  const rafRef = useRef<number>(0);
  const isDraggingRef = useRef(false);
  const swipeDirRef = useRef<1 | -1>(1);
  const [imgFailed, setImgFailed] = useState(false);
  const [tilt, setTilt] = useState({ rotateX: 0, rotateY: 0, glareX: 50, glareY: 35, hovered: false });

  useEffect(() => {
    setImgFailed(false);
  }, [src]);

  useEffect(() => () => cancelAnimationFrame(rafRef.current), []);

  const canSwipe = Boolean(onNext || onPrev);

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (isDraggingRef.current) return;
    const el = cardRef.current;
    if (!el || rafRef.current) return;
    const { clientX, clientY } = e;
    rafRef.current = requestAnimationFrame(() => {
      rafRef.current = 0;
      const rect = el.getBoundingClientRect();
      if (rect.width <= 0 || rect.height <= 0) return;
      const px = Math.min(1, Math.max(0, (clientX - rect.left) / rect.width));
      const py = Math.min(1, Math.max(0, (clientY - rect.top) / rect.height));
      setTilt({
        rotateX: (0.5 - py) * 18,
        rotateY: (px - 0.5) * 18,
        glareX: Math.round(px * 100),
        glareY: Math.round(py * 100),
        hovered: true,
      });
    });
  };

  const resetTilt = () => {
    cancelAnimationFrame(rafRef.current);
    rafRef.current = 0;
    setTilt({ rotateX: 0, rotateY: 0, glareX: 50, glareY: 35, hovered: false });
  };

  const handleDragStart = () => {
    isDraggingRef.current = true;
    resetTilt();
  };

  const handleDragEnd = (_: MouseEvent | TouchEvent | PointerEvent, info: PanInfo) => {
    window.setTimeout(() => {
      isDraggingRef.current = false;
    }, 60);

    if (info.offset.x < -64 || info.velocity.x < -360) {
      swipeDirRef.current = 1;
      onNext?.();
    } else if (info.offset.x > 64 || info.velocity.x > 360) {
      swipeDirRef.current = -1;
      onPrev?.();
    }
  };

  const artKey = src || alt || 'default-art';

  return (
    <motion.div
      style={{ perspective: '950px', touchAction: 'pan-y' }}
      drag={canSwipe ? 'x' : false}
      dragDirectionLock
      dragConstraints={{ left: 0, right: 0 }}
      dragElastic={0.34}
      dragTransition={{ bounceStiffness: 420, bounceDamping: 32 }}
      onDragStart={handleDragStart}
      onDragEnd={handleDragEnd}
      whileDrag={{ scale: 0.97, rotate: 0 }}
      onTap={() => {
        if (!isDraggingRef.current) onTogglePlay?.();
      }}
      className="flex flex-col items-center justify-center pointer-events-auto select-none"
    >
      <div
        ref={cardRef}
        onPointerMove={handlePointerMove}
        onPointerLeave={resetTilt}
        onPointerCancel={resetTilt}
        style={{
          transform: `rotateX(${tilt.rotateX.toFixed(2)}deg) rotateY(${tilt.rotateY.toFixed(2)}deg) scale(${tilt.hovered ? 1.03 : 1})`,
          boxShadow: `0 28px 82px -12px ${shadowRgba}, 0 12px 32px rgba(0,0,0,0.48)`,
          transformStyle: 'preserve-3d',
          willChange: 'transform',
        }}
        className="relative w-[240px] h-[240px] sm:w-[300px] sm:h-[300px] md:w-[340px] md:h-[340px] rounded-[24px] overflow-hidden border border-white/20 bg-white/5 flex items-center justify-center transition-[transform,box-shadow] duration-200 ease-out cursor-grab active:cursor-grabbing"
      >
        <AnimatePresence mode="popLayout" initial={false}>
          <motion.div
            key={artKey}
            initial={{ opacity: 0, x: swipeDirRef.current * 24, scale: 0.96 }}
            animate={{ opacity: 1, x: 0, scale: 1 }}
            exit={{ opacity: 0, x: -swipeDirRef.current * 24, scale: 0.96 }}
            transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
            className="absolute inset-0 flex items-center justify-center"
          >
            {src && !imgFailed ? (
              <img
                src={src}
                alt={alt}
                draggable={false}
                onError={() => setImgFailed(true)}
                className="w-full h-full object-cover select-none pointer-events-none"
              />
            ) : (
              <Headphones className="w-16 h-16 text-white/40" />
            )}
          </motion.div>
        </AnimatePresence>

        {/* Cursor-reactive specular highlight glare */}
        <div
          aria-hidden="true"
          style={{
            opacity: tilt.hovered ? 1 : 0.35,
            background: `radial-gradient(circle at ${tilt.glareX}% ${tilt.glareY}%, rgba(255,255,255,0.34) 0%, rgba(255,255,255,0.08) 34%, transparent 64%)`,
          }}
          className="pointer-events-none absolute inset-0 transition-opacity duration-200 mix-blend-screen z-10"
        />

        {is8DMode && (
          <div className="absolute top-3 right-3 z-20 px-2.5 py-0.5 rounded-full bg-red-600/85 backdrop-blur-md border border-white/20 text-[10px] font-bold tracking-widest text-white shadow-md pointer-events-none">
            8D
          </div>
        )}
      </div>
    </motion.div>
  );
}
