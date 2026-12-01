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
  const lockDuration = 22 * chars.length + 220;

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
      initial={{ opacity: 0, y: -2 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.22, delay: 0.025 * index, ease }}
      whileTap={{ scale: 0.94 }}
      className={`h-[28px] px-2.5 sm:px-3 rounded-full flex items-center justify-center uppercase text-[10px] sm:text-[10.5px] font-medium tracking-[0.09em] transition-all duration-200 cursor-pointer select-none whitespace-nowrap ${
        active
          ? "bg-white/[0.14] text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.22),0_0_12px_rgba(239,68,68,0.28)] ring-1 ring-white/20"
          : "bg-transparent hover:bg-white/[0.07] text-white/60 hover:text-white"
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
                transitionDuration: hovered ? "480ms" : "0ms",
                transitionDelay: hovered ? `${18 * i}ms` : "0ms",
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
    ? Math.max(280, viewportWidth - 28)
    : Math.min(548, viewportWidth - 40);
  const rows = isCompact ? Math.ceil(menuItems.length / 3) : 1;
  const openHeight = isCompact ? 32 + rows * 32 + 8 : 38;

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
      initial={{ opacity: 0, y: -12 }}
      animate={{
        opacity: hidden ? 0 : 1,
        y: hidden ? -64 : 0,
      }}
      transition={{ duration: 0.3, ease }}
    >
      <motion.div
        className="relative overflow-hidden flex flex-col justify-center backdrop-blur-3xl"
        onClick={() => {
          if (!isOpen) setIsOpen(true);
        }}
        style={{
          fontFamily: "'Aeonik TRIAL', 'Inter', sans-serif",
          cursor: isOpen ? "default" : "pointer",
          boxShadow:
            "inset 0 1px 0 rgba(255,255,255,0.16), 0 8px 28px rgba(0,0,0,0.38)",
        }}
        animate={{
          width: isOpen ? openWidth : 108,
          height: isOpen ? openHeight : 32,
          borderRadius: isOpen && isCompact ? 18 : 999,
          scale: 1,
        }}
        whileHover={isOpen ? undefined : { scale: 1.03 }}
        transition={{
          duration: 0.42,
          ease,
          scale: { duration: 0.18, ease },
        }}
      >
        {/* Ultra-minimal clear frosted glass layer */}
        <motion.div
          className="absolute inset-0 pointer-events-none"
          animate={{
            backgroundColor: isOpen
              ? "rgba(18, 2, 6, 0.56)"
              : "rgba(255, 255, 255, 0.05)",
            borderColor: isOpen
              ? "rgba(255, 255, 255, 0.15)"
              : "rgba(255, 255, 255, 0.12)",
          }}
          transition={{ duration: 0.22, ease }}
          style={{
            borderWidth: 1,
            borderStyle: "solid",
            borderRadius: "inherit",
          }}
        />

        {/* Delicate red tint edge */}
        <motion.div
          className="absolute inset-0 pointer-events-none"
          animate={{ opacity: isOpen ? 1 : 0 }}
          transition={{ duration: 0.3, ease }}
          style={{
            borderRadius: "inherit",
            background:
              "linear-gradient(180deg, rgba(239, 68, 68, 0.12) 0%, transparent 100%)",
          }}
        />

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
              transition={{ duration: 0.12 }}
              className="relative z-10 flex items-center justify-between w-full h-[32px] px-3.5 cursor-pointer bg-transparent border-0 outline-none"
            >
              <span className="text-[11px] font-medium tracking-[0.04em] leading-none text-white/85 truncate pr-2">
                {title}
              </span>
              <div className="flex flex-col gap-[3px] items-end shrink-0">
                <span className="block w-3 h-[1.25px] rounded-full bg-white/85" />
                <span className="block w-2 h-[1.25px] rounded-full bg-white/60" />
              </div>
            </motion.button>
          ) : isCompact ? (
            <motion.div
              key="mobile-open"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.18 }}
              className="relative z-10 flex flex-col w-full"
            >
              <div className="flex items-center justify-between px-3.5 h-[30px]">
                <span className="text-[10.5px] font-medium text-white/60 uppercase tracking-[0.1em]">
                  {title}
                </span>
                <button
                  type="button"
                  onClick={() => setIsOpen(false)}
                  aria-label="Close navigation menu"
                  className="w-5 h-5 rounded-full hover:bg-white/10 flex items-center justify-center text-white/55 hover:text-white transition-colors"
                >
                  <span className="text-[10px] leading-none">✕</span>
                </button>
              </div>
              <div className="grid grid-cols-3 gap-1 px-2 pb-2">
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
            <motion.div
              key="desktop-open"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.18 }}
              className="relative z-10 flex items-center gap-1 px-1.5 w-full h-[38px]"
            >
              <div className="flex items-center gap-0.5 flex-1 justify-center">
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
              <div className="w-px h-3.5 bg-white/15 shrink-0" />
              <button
                type="button"
                onClick={() => setIsOpen(false)}
                aria-label="Close navigation menu"
                className="w-6 h-6 shrink-0 rounded-full hover:bg-white/10 flex items-center justify-center text-white/50 hover:text-white transition-colors mr-0.5 cursor-pointer"
              >
                <span className="text-[10px] leading-none">✕</span>
              </button>
            </motion.div>
          )}
        </AnimatePresence>
      </motion.div>
    </motion.div>
  );
}
