"use client";
import React, { useRef, useState, useEffect, useLayoutEffect, useCallback } from "react";
import { motion } from "framer-motion";
import GlassSurface from "@/components/ui/glass-surface";

export interface TabItem {
  id: string;
  label: string;
  icon?: React.ReactNode;
}

const useIsomorphicLayoutEffect =
  typeof window !== "undefined" ? useLayoutEffect : useEffect;

const SLOT_INACTIVE = 44;
const LEFT_PAD = 12;
const ICON_BOX = 20;
const LABEL_GAP = 7;
const RIGHT_PAD = 15;

// Critically damped-leaning spring (~0.92 damping ratio) for buttery deceleration
const FLUID_SPRING = {
  type: "spring" as const,
  stiffness: 295,
  damping: 28,
  mass: 0.85,
};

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
  const labelRefs = useRef<(HTMLSpanElement | null)[]>([]);
  const [labelWidths, setLabelWidths] = useState<number[]>(() =>
    tabs.map((t) => Math.ceil(t.label.length * 7.4 + 4))
  );

  const measureLabels = useCallback(() => {
    const measured = tabs.map((tab, i) => {
      const el = labelRefs.current[i];
      if (!el) return Math.ceil(tab.label.length * 7.4 + 4);
      const rect = el.getBoundingClientRect();
      return Math.ceil(Math.max(el.scrollWidth, rect.width));
    });
    setLabelWidths((prev) =>
      prev.length === measured.length &&
      prev.every((w, i) => Math.abs(w - measured[i]) < 1)
        ? prev
        : measured
    );
  }, [tabs]);

  useIsomorphicLayoutEffect(() => {
    measureLabels();
  }, [measureLabels]);

  useEffect(() => {
    let active = true;
    const ro =
      typeof ResizeObserver !== "undefined"
        ? new ResizeObserver(() => measureLabels())
        : null;
    labelRefs.current.forEach((el) => {
      if (el && ro) ro.observe(el);
    });
    window.addEventListener("resize", measureLabels);
    if (typeof document !== "undefined" && document.fonts?.ready) {
      document.fonts.ready.then(() => {
        if (active) measureLabels();
      });
    }
    return () => {
      active = false;
      ro?.disconnect();
      window.removeEventListener("resize", measureLabels);
    };
  }, [measureLabels]);

  const activeIdx = Math.max(
    0,
    tabs.findIndex((t) => t.id === activeId)
  );
  const activeItem = tabs[activeIdx] || tabs[0];

  const getActiveSlotWidth = (idx: number) =>
    LEFT_PAD + ICON_BOX + LABEL_GAP + (labelWidths[idx] ?? 42) + RIGHT_PAD;

  // Compute deterministic pill X (relative to left-[6px]) & width with zero layout polling
  const pillX = collapsed ? 0 : activeIdx * SLOT_INACTIVE;
  const pillWidth = collapsed ? SLOT_INACTIVE : getActiveSlotWidth(activeIdx);

  return (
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
      className="mx-auto max-w-full shadow-[0_14px_40px_rgba(0,0,0,0.48)] transition-[background,box-shadow] duration-300 [&>div:last-child]:!p-0"
    >
      <ul
        role="tablist"
        aria-label="Main navigation"
        onClick={(e) => {
          if (collapsed && e.target === e.currentTarget) {
            onExpandClick?.();
          }
        }}
        className={`relative flex w-fit items-center rounded-full p-1.5 bg-[#160208]/25 ${
          collapsed ? "cursor-pointer" : ""
        }`}
      >
        {/* GPU-composited sliding red pill */}
        <motion.li
          aria-hidden="true"
          initial={false}
          animate={{
            x: pillX,
            width: pillWidth,
            opacity: 1,
          }}
          transition={FLUID_SPRING}
          style={{ willChange: "transform, width" }}
          className="pointer-events-none absolute z-0 left-[6px] top-[6px] bottom-[6px] rounded-full bg-gradient-to-r from-red-600 to-rose-500 shadow-[0_2px_18px_rgba(225,29,72,0.52),inset_0_1px_0_rgba(255,255,255,0.28)] list-none"
        />

        {tabs.map((tab, i) => {
          const isActive = tab.id === activeItem?.id;
          const hidden = collapsed && !isActive;
          const showLabel = isActive && !collapsed;
          const slotWidth = hidden
            ? 0
            : showLabel
              ? getActiveSlotWidth(i)
              : SLOT_INACTIVE;

          return (
            <motion.li
              key={tab.id}
              role="presentation"
              aria-hidden={hidden || undefined}
              initial={false}
              animate={{
                width: slotWidth,
                opacity: hidden ? 0 : 1,
                scale: hidden ? 0.65 : 1,
              }}
              transition={
                hidden
                  ? {
                      width: FLUID_SPRING,
                      scale: FLUID_SPRING,
                      opacity: { duration: 0.16, ease: "easeOut" },
                    }
                  : FLUID_SPRING
              }
              style={{ willChange: "width, transform, opacity" }}
              className={`list-none shrink-0 overflow-hidden ${
                hidden ? "pointer-events-none" : ""
              }`}
            >
              <motion.button
                type="button"
                role="tab"
                tabIndex={hidden ? -1 : 0}
                aria-selected={isActive}
                aria-label={collapsed ? `Expand navigation (${tab.label})` : tab.label}
                whileTap={hidden ? undefined : { scale: 0.94 }}
                transition={{ type: "spring", stiffness: 500, damping: 30 }}
                onClick={() => {
                  if (collapsed) {
                    onExpandClick?.();
                  } else {
                    onChange(tab.id);
                  }
                }}
                style={{ paddingLeft: LEFT_PAD }}
                className={`relative z-10 w-full h-[44px] flex items-center justify-start cursor-pointer rounded-full transition-colors duration-200 focus:outline-none focus-visible:text-white ${
                  isActive
                    ? "text-white"
                    : "text-white/65 hover:text-white hover:bg-white/[0.08]"
                }`}
              >
                <motion.span
                  animate={{ scale: isActive ? 1.05 : 1 }}
                  transition={{ type: "spring", stiffness: 360, damping: 24 }}
                  className="w-[20px] h-[20px] shrink-0 flex items-center justify-center"
                >
                  {tab.icon}
                </motion.span>

                <motion.span
                  aria-hidden={!showLabel}
                  initial={false}
                  animate={{
                    width: showLabel ? (labelWidths[i] ?? 42) : 0,
                    marginLeft: showLabel ? LABEL_GAP : 0,
                    opacity: showLabel ? 1 : 0,
                    x: showLabel ? 0 : -6,
                  }}
                  transition={
                    showLabel
                      ? {
                          width: FLUID_SPRING,
                          marginLeft: FLUID_SPRING,
                          opacity: {
                            duration: 0.24,
                            delay: 0.04,
                            ease: [0.22, 1, 0.36, 1],
                          },
                          x: { duration: 0.28, ease: [0.22, 1, 0.36, 1] },
                        }
                      : {
                          width: FLUID_SPRING,
                          marginLeft: FLUID_SPRING,
                          opacity: { duration: 0.14, ease: "easeOut" },
                          x: { duration: 0.16, ease: "easeOut" },
                        }
                  }
                  className="overflow-hidden flex items-center"
                >
                  <span
                    ref={(el) => {
                      labelRefs.current[i] = el;
                    }}
                    className="w-max inline-block text-xs sm:text-sm font-semibold whitespace-nowrap select-none leading-none"
                  >
                    {tab.label}
                  </span>
                </motion.span>
              </motion.button>
            </motion.li>
          );
        })}
      </ul>
    </GlassSurface>
  );
};
