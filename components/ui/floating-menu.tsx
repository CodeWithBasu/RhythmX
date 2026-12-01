"use client";

import { useState, useCallback, useRef, useEffect } from "react";
import { motion } from "framer-motion";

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

function MenuButton({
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
      className={`text-[20px] sm:text-[22px] font-bold uppercase leading-none overflow-hidden transition-colors cursor-pointer ${
        active ? "text-[#ff4d6d] drop-shadow-[0_0_12px_rgba(255,77,109,0.5)]" : "text-white/90 hover:text-white"
      }`}
      style={{
        fontFamily: "'Trobika', 'Bebas Neue', sans-serif",
        letterSpacing: "-0.02em",
        height: "1em",
      }}
      animate={{ opacity: isOpen ? 1 : 0 }}
      transition={{
        duration: 0.35,
        delay: isOpen ? 0.25 + 0.05 * index : 0,
        ease,
      }}
    >
      <div className="flex justify-center">
        {chars.map((char, i) => (
          <span
            key={i}
            className="inline-block overflow-hidden"
            style={{ height: "1em" }}
          >
            <span
              className="flex flex-col"
              style={{
                transitionProperty: "transform",
                transitionDuration: hovered ? "700ms" : "0ms",
                transitionDelay: hovered ? `${28 * i}ms` : "0ms",
                transform: hovered ? "translateY(-50%)" : "translateY(0%)",
                transitionTimingFunction: "cubic-bezier(0.22, 1, 0.36, 1)",
              }}
            >
              <span
                className="block whitespace-pre"
                style={{ height: "1em", lineHeight: "1em" }}
              >
                {char === " " ? "\u00A0" : char}
              </span>
              <span
                className="block whitespace-pre"
                style={{ height: "1em", lineHeight: "1em" }}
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
  const containerRef = useRef<HTMLDivElement>(null);

  const menuItems: FloatingMenuItem[] = items ?? [
    { label: "All Songs" },
    { label: "Flight" },
    { label: "Partys" },
    { label: "Sad" },
    { label: "Romantic" },
    { label: "Contact" },
  ];

  const expandedHeight = Math.max(240, 68 + menuItems.length * 40);

  // Close when hidden (e.g., player expanded)
  useEffect(() => {
    if (hidden && isOpen) setIsOpen(false);
  }, [hidden, isOpen]);

  // Close on outside click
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
      initial={{ opacity: 0, y: -16 }}
      animate={{
        opacity: hidden ? 0 : 1,
        y: hidden ? -72 : 0,
      }}
      transition={{ duration: 0.35, ease }}
    >
      <motion.div
        className="relative overflow-hidden flex flex-col backdrop-blur-2xl shadow-[0_12px_40px_rgba(0,0,0,0.45)]"
        onClick={() => {
          if (!isOpen) setIsOpen(true);
        }}
        style={{
          fontFamily: "'Aeonik TRIAL', 'Inter', sans-serif",
          letterSpacing: "-0.02em",
          cursor: isOpen ? "default" : "pointer",
        }}
        animate={{
          width: isOpen ? 270 : 148,
          height: isOpen ? expandedHeight : 44,
          borderRadius: isOpen ? 28 : 999,
          scale: 1,
        }}
        whileHover={isOpen ? undefined : { scale: 1.04 }}
        transition={{
          duration: 0.7,
          ease,
          height: { duration: isOpen ? 0.7 : 0.22, ease },
          scale: { duration: 0.22, ease },
        }}
      >
        {/* Frosted glass crimson base layer */}
        <motion.div
          className="absolute inset-0 pointer-events-none"
          animate={{
            backgroundColor: isOpen
              ? "rgba(28, 3, 9, 0.86)"
              : "rgba(255, 255, 255, 0.08)",
            borderColor: isOpen
              ? "rgba(239, 68, 68, 0.35)"
              : "rgba(255, 255, 255, 0.16)",
          }}
          transition={{ duration: isOpen ? 0.18 : 0.3, ease }}
          style={{
            borderWidth: 1,
            borderStyle: "solid",
            borderRadius: "inherit",
          }}
        />

        {/* Deep crimson circle expanding downward from top */}
        <motion.div
          className="absolute left-1/2 pointer-events-none"
          style={{
            width: "210%",
            height: "210%",
            borderRadius: "50%",
            x: "-50%",
            background:
              "radial-gradient(circle at 50% 25%, rgba(158, 11, 35, 0.65) 0%, rgba(41, 0, 8, 0.94) 65%, rgba(10, 0, 2, 0.98) 100%)",
          }}
          animate={{ top: isOpen ? "-20%" : "-220%" }}
          transition={{
            duration: 0.75,
            ease,
            delay: isOpen ? 0.06 : 0,
          }}
        />

        {/* Top bar: Title + hamburger / close toggle */}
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
            paddingRight: isOpen ? 20 : 16,
            height: 44,
          }}
          transition={{ duration: 0.6, ease }}
        >
          <motion.span
            className="text-[13px] sm:text-[15px] font-semibold leading-none tracking-tight truncate pr-2"
            animate={{ color: isOpen ? "#ffffff" : "rgba(255, 255, 255, 0.9)" }}
            transition={{ duration: 0.25, ease }}
          >
            {title}
          </motion.span>

          <div className="relative w-[22px] h-[22px] flex items-center justify-center shrink-0">
            <motion.span
              className="absolute block w-[16px] h-[2px] rounded-full"
              animate={{
                rotate: isOpen ? 45 : 0,
                y: isOpen ? 0 : -3,
                backgroundColor: isOpen ? "#ff4d6d" : "#ffffff",
              }}
              transition={{ duration: 0.35, ease }}
            />
            <motion.span
              className="absolute block w-[16px] h-[2px] rounded-full"
              animate={{
                rotate: isOpen ? -45 : 0,
                y: isOpen ? 0 : 3,
                backgroundColor: isOpen ? "#ff4d6d" : "#ffffff",
              }}
              transition={{ duration: 0.35, ease }}
            />
          </div>
        </motion.button>

        {/* Expandable menu items */}
        <div
          className="relative z-10 flex flex-col gap-4 items-center justify-center pb-5 pt-1"
          style={{
            pointerEvents: isOpen ? "auto" : "none",
            opacity: isOpen ? 1 : 0,
            flex: isOpen ? 1 : 0,
            overflow: "hidden",
          }}
        >
          {menuItems.map((item, idx) => (
            <MenuButton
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
      </motion.div>
    </motion.div>
  );
}
