"use client";

import { useState, useCallback, useRef, useEffect } from "react";
import { motion } from "framer-motion";

const ease = [0.22, 1, 0.36, 1] as const;
const capsuleSpring = { type: "spring" as const, stiffness: 340, damping: 30, mass: 0.8 };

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
  isOpen,
  index,
}: {
  label: string;
  active?: boolean;
  onClick?: () => void;
  isOpen: boolean;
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
      tabIndex={isOpen ? 0 : -1}
      initial={false}
      animate={{
        opacity: isOpen ? 1 : 0,
        scale: isOpen ? 1 : 0.88,
        y: isOpen ? 0 : -4,
      }}
      transition={{
        duration: isOpen ? 0.3 : 0.14,
        delay: isOpen ? 0.08 + 0.025 * index : 0,
        ease,
      }}
      whileTap={{ scale: 0.95 }}
      className={`h-[34px] px-3 sm:px-4 rounded-full flex items-center justify-center uppercase text-[11px] sm:text-[12px] font-bold tracking-[0.05em] transition-colors duration-200 cursor-pointer select-none whitespace-nowrap ${
        active
          ? "bg-gradient-to-r from-[#ef4444] to-[#e11d48] text-white shadow-[0_0_20px_rgba(239,68,68,0.55),inset_0_1px_0_rgba(255,255,255,0.3)]"
          : "bg-transparent hover:bg-white/[0.1] text-white/75 hover:text-white"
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
                transitionDuration: hovered ? "500ms" : "0ms",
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
    ? Math.max(300, viewportWidth - 24)
    : Math.min(700, viewportWidth - 40);
  const rows = isCompact ? Math.ceil(menuItems.length / 3) : 1;
  const openHeight = isCompact ? 38 + rows * 38 + 8 : 46;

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
        className="relative overflow-hidden backdrop-blur-3xl"
        onClick={() => {
          if (!isOpen) setIsOpen(true);
        }}
        style={{
          fontFamily: "'Aeonik TRIAL', 'Inter', sans-serif",
          letterSpacing: "-0.01em",
          cursor: isOpen ? "default" : "pointer",
          boxShadow:
            "inset 0 1px 0 rgba(255,255,255,0.22), inset 0 -1px 0 rgba(255,255,255,0.05), 0 14px 40px rgba(0,0,0,0.65)",
        }}
        animate={{
          width: isOpen ? openWidth : 138,
          height: isOpen ? openHeight : 38,
          borderRadius: isOpen && isCompact ? 22 : 999,
          scale: 1,
        }}
        whileHover={isOpen ? undefined : { scale: 1.04 }}
        whileTap={isOpen ? undefined : { scale: 0.97 }}
        transition={{
          width: { ...capsuleSpring, delay: isOpen ? 0 : 0.04 },
          height: { ...capsuleSpring, delay: isOpen ? 0 : 0.04 },
          borderRadius: { duration: 0.35, ease },
          scale: { duration: 0.18, ease },
        }}
      >
        {/* Obsidian crimson glass base layer */}
        <motion.div
          className="absolute inset-0 pointer-events-none"
          animate={{
            backgroundColor: isOpen
              ? "rgba(14, 2, 6, 0.88)"
              : "rgba(18, 2, 8, 0.52)",
            borderColor: isOpen
              ? "rgba(255, 255, 255, 0.2)"
              : "rgba(255, 255, 255, 0.18)",
          }}
          transition={{ duration: 0.3, ease }}
          style={{
            borderWidth: 1,
            borderStyle: "solid",
            borderRadius: "inherit",
          }}
        />

        {/* Crisp crimson top reflection */}
        <motion.div
          className="absolute inset-0 pointer-events-none"
          animate={{ opacity: isOpen ? 1 : 0.45 }}
          transition={{ duration: 0.35, ease }}
          style={{
            borderRadius: "inherit",
            background:
              "linear-gradient(180deg, rgba(255,255,255,0.09) 0%, rgba(220,38,38,0.14) 55%, transparent 100%)",
          }}
        />

        {/* Closed Pill Trigger Layer */}
        <motion.button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            setIsOpen(true);
          }}
          tabIndex={isOpen ? -1 : 0}
          aria-expanded={isOpen}
          aria-label="Open navigation menu"
          initial={false}
          animate={{
            opacity: isOpen ? 0 : 1,
            scale: isOpen ? 0.86 : 1,
            filter: isOpen ? "blur(4px)" : "blur(0px)",
          }}
          transition={{
            duration: isOpen ? 0.15 : 0.25,
            delay: isOpen ? 0 : 0.14,
            ease,
          }}
          style={{ pointerEvents: isOpen ? "none" : "auto" }}
          className="absolute inset-0 z-10 flex items-center justify-between w-full h-full px-4 cursor-pointer bg-transparent border-0 outline-none"
        >
          <span className="text-[13px] font-bold tracking-wide leading-none text-white truncate pr-2">
            {title}
          </span>
          <div className="flex flex-col gap-[4px] items-end shrink-0">
            <span className="block w-4 h-[2px] rounded-full bg-white" />
            <span className="block w-2.5 h-[2px] rounded-full bg-white/80" />
          </div>
        </motion.button>

        {/* Open Menu Layer */}
        <motion.div
          initial={false}
          animate={{
            opacity: isOpen ? 1 : 0,
            scale: isOpen ? 1 : 0.94,
          }}
          transition={{
            duration: isOpen ? 0.28 : 0.14,
            delay: isOpen ? 0.05 : 0,
            ease,
          }}
          style={{ pointerEvents: isOpen ? "auto" : "none" }}
          className={`absolute inset-0 z-10 flex ${
            isCompact ? "flex-col justify-between" : "items-center justify-between gap-1 px-1.5"
          }`}
        >
          {isCompact ? (
            <>
              <div className="flex items-center justify-between px-4 h-[34px] shrink-0">
                <span className="text-[12px] font-bold text-white/90 tracking-wider uppercase">
                  {title}
                </span>
                <motion.button
                  type="button"
                  onClick={() => setIsOpen(false)}
                  tabIndex={isOpen ? 0 : -1}
                  aria-label="Close navigation menu"
                  animate={{ rotate: isOpen ? 0 : -45, scale: isOpen ? 1 : 0.7 }}
                  transition={{ duration: 0.25, ease }}
                  className="w-6 h-6 rounded-full bg-white/[0.08] hover:bg-red-500/25 flex items-center justify-center text-white/85 hover:text-white transition-colors"
                >
                  <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.8" strokeLinecap="round">
                    <path d="M18 6L6 18M6 6l12 12" />
                  </svg>
                </motion.button>
              </div>
              <div className="grid grid-cols-3 gap-1 px-2 pb-2.5">
                {menuItems.map((item, idx) => (
                  <MenuTileButton
                    key={item.label}
                    label={item.label}
                    active={item.active}
                    onClick={() => {
                      item.onClick?.();
                      setIsOpen(false);
                    }}
                    isOpen={isOpen}
                    index={idx}
                  />
                ))}
              </div>
            </>
          ) : (
            <>
              <div className="flex items-center gap-1 flex-1 justify-center">
                {menuItems.map((item, idx) => (
                  <MenuTileButton
                    key={item.label}
                    label={item.label}
                    active={item.active}
                    onClick={() => {
                      item.onClick?.();
                      setIsOpen(false);
                    }}
                    isOpen={isOpen}
                    index={idx}
                  />
                ))}
              </div>
              <motion.button
                type="button"
                onClick={() => setIsOpen(false)}
                tabIndex={isOpen ? 0 : -1}
                aria-label="Close navigation menu"
                animate={{
                  rotate: isOpen ? 0 : -90,
                  scale: isOpen ? 1 : 0.65,
                  opacity: isOpen ? 1 : 0,
                }}
                transition={{ duration: 0.28, delay: isOpen ? 0.14 : 0, ease }}
                className="w-[32px] h-[32px] shrink-0 rounded-full bg-white/[0.08] hover:bg-red-500/25 border border-white/10 flex items-center justify-center text-white/80 hover:text-white transition-colors mr-0.5 cursor-pointer"
              >
                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.8" strokeLinecap="round">
                  <path d="M18 6L6 18M6 6l12 12" />
                </svg>
              </motion.button>
            </>
          )}
        </motion.div>
      </motion.div>
    </motion.div>
  );
}
