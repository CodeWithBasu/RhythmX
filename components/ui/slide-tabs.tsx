"use client";
import React, { useRef, useState, useEffect, useCallback } from "react";
import { motion } from "framer-motion";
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

export const SlideTabs = ({
  tabs,
  activeId,
  onChange,
}: {
  tabs: TabItem[];
  activeId: string;
  onChange: (id: string) => void;
}) => {
  const [position, setPosition] = useState<PositionState>({
    left: 0,
    width: 0,
    opacity: 0,
  });

  const tabsRef = useRef<(HTMLButtonElement | null)[]>([]);
  const tabSignature = tabs.map((t) => `${t.id}:${t.label}`).join("|");

  const syncActivePosition = useCallback(() => {
    const activeIndex = tabs.findIndex((t) => t.id === activeId);
    const selectedTab = tabsRef.current[activeIndex !== -1 ? activeIndex : 0];
    if (selectedTab) {
      setPosition({
        left: selectedTab.offsetLeft,
        width: selectedTab.offsetWidth,
        opacity: 1,
      });
    }
  }, [activeId, tabSignature]);

  useEffect(() => {
    syncActivePosition();
  }, [syncActivePosition]);

  useEffect(() => {
    window.addEventListener("resize", syncActivePosition);
    return () => window.removeEventListener("resize", syncActivePosition);
  }, [syncActivePosition]);

  return (
    <GlassSurface
      width="fit-content"
      height="auto"
      borderRadius={36}
      refraction={false}
      backgroundOpacity={0.22}
      saturation={1.08}
      brightness={48}
      opacity={0.96}
      blur={18}
      style={{ colorScheme: "dark" }}
      className="mx-auto max-w-full [&>div:last-child]:!p-0"
    >
      <ul
        role="tablist"
        aria-label="Main navigation"
        onMouseLeave={syncActivePosition}
        className="relative flex w-fit items-center rounded-full p-1.5"
      >
        {tabs.map((tab, i) => (
          <li key={tab.id} role="presentation" className="relative z-10 list-none">
            <Tab
              ref={(el) => {
                tabsRef.current[i] = el;
              }}
              setPosition={setPosition}
              onClick={() => onChange(tab.id)}
              isActive={activeId === tab.id}
            >
              <div className="flex items-center justify-center gap-1.5 sm:gap-2 whitespace-nowrap">
                {tab.icon}
                <span className="text-xs sm:text-sm font-medium">{tab.label}</span>
              </div>
            </Tab>
          </li>
        ))}

        <Cursor position={position} />
      </ul>
    </GlassSurface>
  );
};

const Tab = React.forwardRef<
  HTMLButtonElement,
  {
    children: React.ReactNode;
    setPosition: React.Dispatch<React.SetStateAction<PositionState>>;
    onClick: () => void;
    isActive: boolean;
  }
>(({ children, setPosition, onClick, isActive }, ref) => {
  return (
    <button
      ref={ref}
      type="button"
      role="tab"
      aria-selected={isActive}
      onClick={onClick}
      onMouseEnter={() => {
        if (!ref || !("current" in ref) || !ref.current) return;
        setPosition({
          left: ref.current.offsetLeft,
          width: ref.current.offsetWidth,
          opacity: 1,
        });
      }}
      className={`relative z-10 block cursor-pointer px-3.5 py-2 sm:px-5 sm:py-2.5 transition-colors focus:outline-none focus-visible:text-white ${
        isActive ? "text-white" : "text-white/60 hover:text-white/90"
      }`}
    >
      {children}
    </button>
  );
});
Tab.displayName = "Tab";

const Cursor = ({ position }: { position: PositionState }) => {
  return (
    <motion.li
      aria-hidden="true"
      animate={{
        left: position.left,
        width: position.width,
        opacity: position.opacity,
      }}
      transition={{ type: "spring", stiffness: 400, damping: 30 }}
      className="pointer-events-none absolute z-0 top-[6px] bottom-[6px] rounded-full bg-gradient-to-r from-red-600 to-red-500 shadow-[0_0_15px_rgba(220,38,38,0.5)] list-none"
    />
  );
};