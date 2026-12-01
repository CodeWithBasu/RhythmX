"use client";

import { useState, useCallback, useRef, useEffect } from "react";
import { motion, AnimatePresence } from "framer-motion";

const ease = [0.22, 1, 0.36, 1] as const;

export interface FloatingMenuItem {
  label: string;
  active?: boolean;
  onClick?: () => void;
}

export interface FloatingMenuProps {
  items?: FloatingMenuItem[];
  title?: string;
  hidden?: boolean;
}

function MenuTileButton({
  label,
  active,
  onClick,
  index,
}: {
  label: string;
  active?: boolean;
  onClick?: () => void;
  index: number;
}) {
  const [hovered, setHovered] = useState(false);
  const animatingRef = useRef(false);
  const pendingLeaveRef = useRef(false);
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const chars = label.split("");
  const lockDuration = 24 * chars.length + 240;

  useEffect(() => {
    return () => {
      if (timerRef.current) clearTimeout(timerRef.current);
    };
  }, []);

  const handleEnter = useCallback(() => {
    pendingLeaveRef.current = false;
    if (hovered) return;
    setHovered(true);
    animatingRef.current = true;
    if (timerRef.current) clearTimeout(timerRef.current);
    timerRef.current = setTimeout(() => {
      animatingRef.current = false;
      if (pendingLeaveRef.current) {
        pendingLeaveRef.current = false;
        setHovered(false);
      }
    }, lockDuration);
  }, [hovered, lockDuration]);

  const handleLeave = useCallback(() => {
    if (animatingRef.current) {
      pendingLeaveRef.current = true;
    } else {
      setHovered(false);
    }
  }, []);

  return (
    <motion.button
      type="button"
      onClick={onClick}
      onMouseEnter={handleEnter}
      onMouseLeave={handleLeave}
      initial={{ opacity: 0, scale: 0.92 }}
      animate={{ opacity: 1, scale: 1 }}
      transition={{ duration: 0.25, delay: 0.03 * index, ease }}
      whileTap={{ scale: 0.95 }}
      className={`h-[32px] px-2.5 sm:px-3.5 rounded-full flex items-center justify-center border uppercase text-[10.5px] sm:text-[11px] font-semibold tracking-[0.06em] transition-colors cursor-pointer select-none whitespace-nowrap ${
        active
          ? "bg-gradient-to-r from-red-600/90 to-rose-500/85 border-red-400/50 text-white shadow-[0_0_14px_rgba(239,68,68,0.4)]"
          : "bg-white/[0.05] hover:bg-white/[0.13] border-white/[0.08] hover:border-white/25 text-white/75 hover:text-white"
      }`}
    >
      <div className="flex justify-center items-center overflow-hidden" style={{ height: "1.2em" }}>
        {chars.map((char, i) => (
          <span
            key={i}
            className="inline-block overflow-hidden"
            style={{ height: "1.2em" }}
          >
            <span
              className="flex flex-col"
              style={{
                transitionProperty: "transform",
                transitionDuration: hovered ? "520ms" : "0ms",
                transitionDelay: hovered ? `${20 * i}ms` : "0ms",
                transform: hovered ? "translateY(-50%)" : "translateY(0%)",
                transitionTimingFunction: "cubic-bezier(0.22, 1, 0.36, 1)",
              }}
            >
              <span
                className="block whitespace-pre"
                style={{ height: "1.2em", lineHeight: "1.2em" }}
              >
                {char === " " ? "\u00A0" : char}
              </span>
              <span
                className="block whitespace-pre"
                style={{ height: "1.2em", lineHeight: "1.2em" }}
                aria-hidden
              >
                {char === " " ? "\u00A0" : char}
              </span>
            </span>
          </span>
        ))}
      </div>
    </motion.button>
  );
}

export default function FloatingMenu({
  items,
  title = "Menu",
  hidden = false,
}: FloatingMenuProps) {
  const [isOpen, setIsOpen] = useState(false);
  const [viewportWidth, setViewportWidth] = useState(1024);
  const containerRef = useRef<HTMLDivElement>(null);

  const menuItems: FloatingMenuItem[] = items ?? [
    { label: "All Songs" },
    { label: "Flight" },
    { label: "Partys" },
    { label: "Sad" },
    { label: "Romantic" },
    { label: "Contact" },
  ];

  useEffect(() => {
    const updateWidth = () => setViewportWidth(window.innerWidth);
    updateWidth();
    window.addEventListener("resize", updateWidth);
    return () => window.removeEventListener("resize", updateWidth);
  }, []);

  const isCompact = viewportWidth < 640;
  const openWidth = isCompact
    ? Math.max(296, viewportWidth - 24)
    : Math.min(680, viewportWidth - 40);
  const rows = isCompact ? Math.ceil(menuItems.length / 3) : 1;
  const openHeight = isCompact ? 38 + rows * 38 + 8 : 44;

  useEffect(() => {
    if (hidden && isOpen) setIsOpen(false);
  }, [hidden, isOpen]);

  useEffect(() => {
    if (!isOpen) return;
    const handler = (e: MouseEvent | TouchEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setIsOpen(false);
      }
    };
    document.addEventListener("mousedown", handler);
    document.addEventListener("touchstart", handler);
    return () => {
      document.removeEventListener("mousedown", handler);
      document.removeEventListener("touchstart", handler);
    };
  }, [isOpen]);

  return (
    <motion.div
      ref={containerRef}
      className="fixed top-4 sm:top-5 left-1/2 z-[70]"
      style={{ x: "-50%", pointerEvents: hidden ? "none" : "auto" }}
      initial={{ opacity: 0, y: -14 }}
      animate={{
        opacity: hidden ? 0 : 1,
        y: hidden ? -72 : 0,
      }}
      transition={{ duration: 0.35, ease }}
    >
      <motion.div
        className="relative overflow-hidden flex flex-col justify-center backdrop-blur-2xl"
        onClick={() => {
          if (!isOpen) setIsOpen(true);
        }}
        style={{
          fontFamily: "'Aeonik TRIAL', 'Inter', sans-serif",
          letterSpacing: "-0.01em",
          cursor: isOpen ? "default" : "pointer",
          boxShadow:
            "inset 0 1px 0 rgba(255,255,255,0.14), 0 10px 32px rgba(0,0,0,0.45)",
        }}
        animate={{
          width: isOpen ? openWidth : 130,
          height: isOpen ? openHeight : 36,
          borderRadius: isOpen && isCompact ? 20 : 999,
          scale: 1,
        }}
        whileHover={isOpen ? undefined : { scale: 1.04 }}
        transition={{
          duration: 0.48,
          ease,
          scale: { duration: 0.2, ease },
        }}
      >
        {/* Sleek glass base layer */}
        <motion.div
          className="absolute inset-0 pointer-events-none"
          animate={{
            backgroundColor: isOpen
              ? "rgba(22, 2, 7, 0.78)"
              : "rgba(255, 255, 255, 0.07)",
            borderColor: isOpen
              ? "rgba(255, 255, 255, 0.16)"
              : "rgba(255, 255, 255, 0.14)",
          }}
          transition={{ duration: 0.25, ease }}
          style={{
            borderWidth: 1,
            borderStyle: "solid",
            borderRadius: "inherit",
          }}
        />

        {/* Subtle crimson sheen */}
        <motion.div
          className="absolute inset-0 pointer-events-none"
          animate={{ opacity: isOpen ? 1 : 0 }}
          transition={{ duration: 0.35, ease }}
          style={{
            borderRadius: "inherit",
            background:
              "radial-gradient(ellipse at 50% 0%, rgba(220, 38, 38, 0.22) 0%, transparent 70%)",
          }}
        />

        {/* Closed Pill Trigger (Desktop & Mobile) */}
        <AnimatePresence initial={false} mode="popLayout">
          {!isOpen ? (
            <motion.button
              key="closed-trigger"
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                setIsOpen(true);
              }}
              aria-expanded={false}
              aria-label="Open navigation menu"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.15 }}
              className="relative z-10 flex items-center justify-between w-full h-[36px] px-4 cursor-pointer bg-transparent border-0 outline-none"
            >
              <span className="text-[12px] sm:text-[13px] font-medium leading-none text-white/90 truncate pr-2">
                {title}
              </span>
              <div className="flex flex-col gap-[3.5px] items-end shrink-0">
                <span className="block w-3.5 h-[1.5px] rounded-full bg-white/90" />
                <span className="block w-2.5 h-[1.5px] rounded-full bg-white/70" />
              </div>
            </motion.button>
          ) : isCompact ? (
            /* Mobile Open: Slim header + 3x2 rounded pill tiles */
            <motion.div
              key="mobile-open"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.2 }}
              className="relative z-10 flex flex-col w-full"
            >
              <div className="flex items-center justify-between px-4 h-[34px]">
                <span className="text-[12px] font-medium text-white/75 tracking-wide">
                  {title}
                </span>
                <button
                  type="button"
                  onClick={() => setIsOpen(false)}
                  aria-label="Close navigation menu"
                  className="w-6 h-6 rounded-full bg-white/[0.08] hover:bg-white/[0.18] flex items-center justify-center text-white/80 hover:text-white transition-colors"
                >
                  <span className="text-xs leading-none">✕</span>
                </button>
              </div>
              <div className="grid grid-cols-3 gap-1.5 px-2.5 pb-2.5">
                {menuItems.map((item, idx) => (
                  <MenuTileButton
                    key={item.label}
                    label={item.label}
                    active={item.active}
                    onClick={() => {
                      item.onClick?.();
                      setIsOpen(false);
                    }}
                    index={idx}
                  />
                ))}
              </div>
            </motion.div>
          ) : (
            /* Desktop Open: Single ultra-sleek horizontal pill row */
            <motion.div
              key="desktop-open"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.2 }}
              className="relative z-10 flex items-center justify-between gap-1.5 px-2 w-full h-[44px]"
            >
              <div className="flex items-center gap-1.5 flex-1 justify-center">
                {menuItems.map((item, idx) => (
                  <MenuTileButton
                    key={item.label}
                    label={item.label}
                    active={item.active}
                    onClick={() => {
                      item.onClick?.();
                      setIsOpen(false);
                    }}
                    index={idx}
                  />
                ))}
              </div>
              <button
                type="button"
                onClick={() => setIsOpen(false)}
                aria-label="Close navigation menu"
                className="w-[30px] h-[30px] shrink-0 rounded-full bg-white/[0.06] hover:bg-white/[0.16] border border-white/[0.08] flex items-center justify-center text-white/70 hover:text-white transition-colors mr-0.5 cursor-pointer"
              >
                <span className="text-[11px] leading-none">✕</span>
              </button>
            </motion.div>
          )}
        </AnimatePresence>
      </motion.div>
    </motion.div>
  );
}
