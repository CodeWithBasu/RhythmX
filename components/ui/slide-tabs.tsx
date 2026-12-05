"use client";
import React, { useRef, useState, useEffect, useCallback } from "react";
import { motion, AnimatePresence } from "framer-motion";
import GlassSurface from "@/components/ui/glass-surface";

export interface TabItem {
  id: string;
  label: string;
  icon?: React.ReactNode;
}

interface PositionState {
  left: number;
  width: number;
  opacity: number;
}

const SMOOTH_SPRING = { type: "spring" as const, stiffness: 360, damping: 32, mass: 0.85 };

export const SlideTabs = ({
  tabs,
  activeId,
  onChange,
  collapsed = false,
  onExpandClick,
}: {
  tabs: TabItem[];
  activeId: string;
  onChange: (id: string) => void;
  collapsed?: boolean;
  onExpandClick?: () => void;
}) => {
  const [position, setPosition] = useState<PositionState>({
    left: 6,
    width: 44,
    opacity: 0,
  });

  const listRef = useRef<HTMLUListElement | null>(null);
  const tabsRef = useRef<(HTMLButtonElement | null)[]>([]);

  const moveCursorTo = useCallback((el: HTMLButtonElement | null) => {
    if (!el) return;
    setPosition({
      left: el.offsetLeft,
      width: el.offsetWidth,
      opacity: 1,
    });
  }, []);

  const syncPillPosition = useCallback(() => {
    if (collapsed) {
      setPosition({ left: 6, width: 44, opacity: 1 });
      return;
    }
    const idx = tabs.findIndex((t) => t.id === activeId);
    const el = tabsRef.current[idx !== -1 ? idx : 0];
    moveCursorTo(el);
  }, [collapsed, tabs, activeId, moveCursorTo]);

  useEffect(() => {
    syncPillPosition();
    const raf1 = requestAnimationFrame(() => syncPillPosition());
    const t1 = setTimeout(syncPillPosition, 150);
    const t2 = setTimeout(syncPillPosition, 290);
    return () => {
      cancelAnimationFrame(raf1);
      clearTimeout(t1);
      clearTimeout(t2);
    };
  }, [syncPillPosition]);

  useEffect(() => {
    if (!listRef.current) return;
    const ro = new ResizeObserver(() => syncPillPosition());
    ro.observe(listRef.current);
    tabsRef.current.forEach((btn) => {
      if (btn) ro.observe(btn);
    });
    window.addEventListener("resize", syncPillPosition);
    return () => {
      ro.disconnect();
      window.removeEventListener("resize", syncPillPosition);
    };
  }, [syncPillPosition, tabs.length]);

  const activeItem = tabs.find((t) => t.id === activeId) || tabs[0];

  return (
    <motion.div layout transition={SMOOTH_SPRING} className="max-w-full">
      <GlassSurface
        width="fit-content"
        height="auto"
        borderRadius={36}
        refraction={false}
        backgroundOpacity={collapsed ? 0.28 : 0.22}
        saturation={1.1}
        brightness={48}
        opacity={0.96}
        blur={18}
        style={{ colorScheme: "dark" }}
        className="mx-auto max-w-full shadow-[0_14px_40px_rgba(0,0,0,0.48)] [&>div:last-child]:!p-0"
      >
        <ul
          ref={listRef}
          role="tablist"
          aria-label="Main navigation"
          onClick={(e) => {
            if (collapsed && e.target === e.currentTarget) {
              onExpandClick?.();
            }
          }}
          className={`relative flex w-fit items-center rounded-full p-1.5 bg-[#160208]/25 ${collapsed ? "cursor-pointer" : ""}`}
        >
          <AnimatePresence initial={false} mode="popLayout">
            {tabs.map((tab, i) => {
              const isActive = activeId === tab.id;
              if (collapsed && tab.id !== activeItem?.id) return null;
              const showLabel = isActive && !collapsed;

              return (
                <motion.li
                  key={tab.id}
                  layout
                  initial={{ scale: 0.72, opacity: 0 }}
                  animate={{ scale: 1, opacity: 1 }}
                  exit={{ scale: 0.65, opacity: 0 }}
                  transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                  role="presentation"
                  className="list-none shrink-0"
                >
                  <button
                    ref={(el) => {
                      tabsRef.current[i] = el;
                    }}
                    type="button"
                    role="tab"
                    aria-selected={isActive}
                    aria-label={collapsed ? `Expand navigation (${tab.label})` : tab.label}
                    onClick={() => {
                      if (collapsed) {
                        onExpandClick?.();
                      } else {
                        onChange(tab.id);
                      }
                    }}
                    className={`relative z-10 flex items-center justify-center cursor-pointer rounded-full transition-colors duration-200 focus:outline-none focus-visible:text-white ${
                      collapsed
                        ? "w-[44px] h-[44px] p-0"
                        : showLabel
                          ? "h-[44px] px-4 sm:px-5 gap-2"
                          : "h-[44px] px-3.5 sm:px-4"
                    } ${isActive ? "text-white" : "text-white/65 hover:text-white"}`}
                  >
                    <span className="shrink-0 flex items-center justify-center">{tab.icon}</span>
                    <AnimatePresence initial={false}>
                      {showLabel && (
                        <motion.span
                          key={`lbl-${tab.id}`}
                          initial={{ width: 0, opacity: 0 }}
                          animate={{ width: "auto", opacity: 1 }}
                          exit={{ width: 0, opacity: 0 }}
                          transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                          className="text-xs sm:text-sm font-semibold whitespace-nowrap overflow-hidden"
                        >
                          {tab.label}
                        </motion.span>
                      )}
                    </AnimatePresence>
                  </button>
                </motion.li>
              );
            })}
          </AnimatePresence>

          <motion.li
            aria-hidden="true"
            animate={{
              left: position.left,
              width: position.width,
              opacity: position.opacity,
            }}
            transition={{ type: "spring", stiffness: 420, damping: 32 }}
            className="pointer-events-none absolute z-0 top-[6px] bottom-[6px] rounded-full bg-gradient-to-r from-red-600 to-rose-500 shadow-[0_0_16px_rgba(220,38,38,0.5)] list-none"
          />
        </ul>
      </GlassSurface>
    </motion.div>
  );
};
