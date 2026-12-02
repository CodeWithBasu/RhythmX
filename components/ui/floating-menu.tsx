"use client";

import { useState, useCallback, useRef, useEffect } from "react";
import { motion } from "framer-motion";
import GlassSurface from "@/components/ui/glass-surface";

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
  const lockDuration = 30 * chars.length + 300;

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
      animate={{ opacity: isOpen ? 1 : 0 }}
      transition={{
        duration: isOpen ? 0.4 : 0.1,
        delay: isOpen ? 0.4 + 0.06 * index : 0,
        ease,
      }}
      whileTap={{ scale: 0.96 }}
      className={`h-[36px] sm:h-[38px] px-2.5 sm:px-3 rounded-full flex items-center justify-center uppercase text-[11px] sm:text-[12px] font-bold tracking-[0.04em] transition-colors cursor-pointer select-none whitespace-nowrap ${
        active
          ? "bg-gradient-to-r from-[#ef4444]/90 to-[#e11d48]/90 text-white shadow-[0_0_18px_rgba(239,68,68,0.5),inset_0_1px_0_rgba(255,255,255,0.3)]"
          : "bg-white/[0.06] hover:bg-white/[0.15] text-white/85 hover:text-white border border-white/[0.1]"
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
                transitionDuration: hovered ? "800ms" : "0ms",
                transitionDelay: hovered ? `${30 * i}ms` : "0ms",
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
    { label: "Party" },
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
    : Math.min(720, viewportWidth - 40);
  const rows = isCompact ? Math.ceil(menuItems.length / 3) : 1;
  const openHeight = isCompact ? 44 + rows * 44 + 12 : 98;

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
    const keyHandler = (e: KeyboardEvent) => {
      if (e.key === "Escape") setIsOpen(false);
    };
    document.addEventListener("mousedown", handler);
    document.addEventListener("touchstart", handler);
    window.addEventListener("keydown", keyHandler);
    return () => {
      document.removeEventListener("mousedown", handler);
      document.removeEventListener("touchstart", handler);
      window.removeEventListener("keydown", keyHandler);
    };
  }, [isOpen]);

  return (
    <motion.div
      ref={containerRef}
      className="fixed top-4 sm:top-5 left-1/2 z-[70]"
      style={{ x: "-50%", pointerEvents: hidden ? "none" : "auto" }}
      initial={{ opacity: 0, y: -20 }}
      animate={{
        opacity: hidden ? 0 : 1,
        y: hidden ? -72 : 0,
      }}
      transition={{ duration: 0.4, ease }}
    >
      <motion.div
        className="relative"
        onClick={() => {
          if (!isOpen) setIsOpen(true);
        }}
        style={{
          fontFamily: "'Aeonik TRIAL', 'Inter', sans-serif",
          letterSpacing: "-0.02em",
          cursor: isOpen ? "default" : "pointer",
        }}
        animate={{
          width: isOpen ? openWidth : 146,
          height: isOpen ? openHeight : 44,
          borderRadius: isOpen ? 26 : 999,
          scale: 1,
        }}
        whileHover={isOpen ? undefined : { scale: 1.05 }}
        transition={{
          duration: 0.8,
          ease,
          height: { duration: isOpen ? 0.8 : 0.15, ease },
          scale: { duration: 0.25, ease },
        }}
      >
        <GlassSurface
          width="100%"
          height="100%"
          borderRadius={isOpen ? 26 : 22}
          refraction={false}
          backgroundOpacity={isOpen ? 0.34 : 0.24}
          saturation={1.08}
          brightness={48}
          opacity={0.96}
          blur={18}
          style={{ colorScheme: "dark" }}
          className="w-full h-full [&>div:last-child]:!p-0"
        >
          <div className="relative flex flex-col w-full h-full overflow-hidden rounded-[inherit]">
            {/* Translucent dark crimson circle sweep preserving real liquid refraction underneath */}
            <motion.div
              className="absolute left-1/2 pointer-events-none"
              style={{
                width: "200%",
                height: "200%",
                borderRadius: "50%",
                x: "-50%",
                background:
                  "radial-gradient(circle at 50% 35%, rgba(28, 3, 9, 0.55) 0%, rgba(16, 2, 6, 0.42) 100%)",
              }}
              animate={{ top: isOpen ? "-20%" : "-200%" }}
              transition={{
                duration: 0.8,
                ease,
                delay: isOpen ? 0.1 : 0,
              }}
            />

            {/* Top bar: Title + hamburger-to-X toggle */}
            <motion.button
              type="button"
              className="relative z-10 flex items-center justify-between w-full shrink-0 cursor-pointer bg-transparent border-0 outline-none"
              onClick={(e) => {
                e.stopPropagation();
                setIsOpen((prev) => !prev);
              }}
              aria-expanded={isOpen}
              aria-label="Toggle navigation menu"
              animate={{
                paddingLeft: isOpen ? 22 : 18,
                paddingRight: isOpen ? 22 : 18,
                height: 44,
              }}
              transition={{ duration: 0.8, ease }}
            >
              <motion.span
                className="text-[13px] sm:text-[15px] font-bold tracking-wide leading-none truncate pr-2"
                animate={{ color: isOpen ? "#ffffff" : "rgba(255, 255, 255, 0.96)" }}
                transition={{ duration: 0.3, ease }}
              >
                {title}
              </motion.span>

              <div className="relative w-[22px] h-[22px] flex items-center justify-center shrink-0">
                <motion.span
                  className="absolute block w-[17px] h-[2px] rounded-full"
                  animate={{
                    rotate: isOpen ? 45 : 0,
                    y: isOpen ? 0 : -3,
                    backgroundColor: "#ffffff",
                  }}
                  transition={{ duration: 0.4, ease }}
                />
                <motion.span
                  className="absolute block w-[17px] h-[2px] rounded-full"
                  animate={{
                    rotate: isOpen ? -45 : 0,
                    y: isOpen ? 0 : 3,
                    backgroundColor: "#ffffff",
                  }}
                  transition={{ duration: 0.4, ease }}
                />
              </div>
            </motion.button>

            {/* Horizontal tile buttons */}
            <div
              className="relative z-10 grid grid-cols-3 sm:grid-cols-6 gap-1.5 sm:gap-2 w-full px-3 pb-3 pt-0.5 items-center"
              style={{
                pointerEvents: isOpen ? "auto" : "none",
                opacity: isOpen ? 1 : 0,
                flex: isOpen ? 1 : 0,
                overflow: "hidden",
              }}
            >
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
          </div>
        </GlassSurface>
      </motion.div>
    </motion.div>
  );
}
