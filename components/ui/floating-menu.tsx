"use client";

import { useState, useCallback, useRef, useEffect } from "react";
import { motion } from "framer-motion";
import { ListMusic, Maximize2, Pause, Play, SkipBack, SkipForward, X } from "lucide-react";
import GlassSurface from "@/components/ui/glass-surface";
import { WavyScrubber } from "@/components/ui/wavy-scrubber";

const ease = [0.22, 1, 0.36, 1] as const;

export interface FloatingMenuItem {
  label: string;
  active?: boolean;
  onClick?: () => void;
}

export interface FloatingMenuNowPlaying {
  title: string;
  artist: string;
  artUrl?: string | null;
  isPlaying: boolean;
  currentTime: number;
  duration: number;
  lyricLine?: string | null;
  accentColor?: string;
  queue: any[];
  onTogglePlay: () => void;
  onNext: () => void;
  onPrev: () => void;
  onSeek: (ratio: number) => void;
  onPlayQueueItem: (index: number) => void;
  onRemoveQueueItem: (index: number) => void;
  onExpand: () => void;
}

export interface FloatingMenuProps {
  items?: FloatingMenuItem[];
  title?: string;
  hidden?: boolean;
  nowPlaying?: FloatingMenuNowPlaying | null;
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

function fmtTime(sec: number) {
  if (!Number.isFinite(sec) || sec < 0) return "0:00";
  const m = Math.floor(sec / 60);
  const s = Math.floor(sec % 60);
  return `${m}:${s < 10 ? "0" : ""}${s}`;
}

export default function FloatingMenu({
  items,
  title = "Menu",
  hidden = false,
  nowPlaying = null,
}: FloatingMenuProps) {
  const [panelMode, setPanelMode] = useState<"closed" | "menu" | "notch">("closed");
  const isOpen = panelMode !== "closed";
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

  useEffect(() => {
    if (!nowPlaying && panelMode === "notch") {
      setPanelMode("closed");
    }
  }, [nowPlaying, panelMode]);

  const isCompact = viewportWidth < 640;
  const closedWidth = nowPlaying
    ? isCompact
      ? Math.min(286, viewportWidth - 28)
      : 350
    : 146;
  const openMenuWidth = isCompact
    ? Math.max(300, viewportWidth - 24)
    : Math.min(720, viewportWidth - 40);
  const rows = isCompact ? Math.ceil(menuItems.length / 3) : 1;
  const openMenuHeight = isCompact ? 44 + rows * 44 + 12 : 98;

  const queuePreview = nowPlaying?.queue ?? [];
  const notchWidth = isCompact ? Math.max(300, viewportWidth - 24) : 408;
  const notchHeight = queuePreview.length > 0 ? 304 : 244;

  const targetWidth =
    panelMode === "menu" ? openMenuWidth : panelMode === "notch" ? notchWidth : closedWidth;
  const targetHeight =
    panelMode === "menu" ? openMenuHeight : panelMode === "notch" ? notchHeight : 44;

  useEffect(() => {
    if (hidden && isOpen) setPanelMode("closed");
  }, [hidden, isOpen]);

  useEffect(() => {
    if (!isOpen) return;
    const handler = (e: MouseEvent | TouchEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setPanelMode("closed");
      }
    };
    const keyHandler = (e: KeyboardEvent) => {
      if (e.key === "Escape") setPanelMode("closed");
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

  const progressRatio = nowPlaying
    ? Math.min(1, Math.max(0, nowPlaying.currentTime / (nowPlaying.duration || 1)))
    : 0;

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
          if (panelMode === "closed") {
            setPanelMode(nowPlaying ? "notch" : "menu");
          }
        }}
        style={{
          fontFamily: "'Aeonik TRIAL', 'Inter', sans-serif",
          letterSpacing: "-0.02em",
          cursor: isOpen ? "default" : "pointer",
        }}
        animate={{
          width: targetWidth,
          height: targetHeight,
          borderRadius: isOpen ? 26 : 999,
          scale: 1,
        }}
        whileHover={isOpen ? undefined : { scale: 1.03 }}
        transition={{
          duration: 0.62,
          ease,
          height: { duration: isOpen ? 0.55 : 0.22, ease },
          scale: { duration: 0.25, ease },
        }}
      >
        <GlassSurface
          width="100%"
          height="100%"
          borderRadius={isOpen ? 26 : 22}
          refraction={false}
          backgroundOpacity={isOpen ? 0.36 : 0.26}
          saturation={1.08}
          brightness={48}
          opacity={0.96}
          blur={18}
          style={{ colorScheme: "dark" }}
          className="w-full h-full [&>div:last-child]:!p-0"
        >
          <div className="relative flex flex-col w-full h-full overflow-hidden rounded-[inherit]">
            {/* Translucent dark crimson circle sweep */}
            <motion.div
              className="absolute left-1/2 pointer-events-none"
              style={{
                width: "200%",
                height: "200%",
                borderRadius: "50%",
                x: "-50%",
                background:
                  "radial-gradient(circle at 50% 35%, rgba(28, 3, 9, 0.58) 0%, rgba(16, 2, 6, 0.45) 100%)",
              }}
              animate={{ top: isOpen ? "-20%" : "-200%" }}
              transition={{
                duration: 0.65,
                ease,
                delay: isOpen ? 0.08 : 0,
              }}
            />

            {/* Top Bar: Dynamic Notch Strip (when playing) OR Classic Menu Pill */}
            <div className="relative z-10 flex items-center justify-between w-full h-[44px] shrink-0 px-2.5 sm:px-3 gap-2">
              {nowPlaying && panelMode !== "menu" ? (
                <>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      setPanelMode((p) => (p === "notch" ? "closed" : "notch"));
                    }}
                    aria-label="Toggle dynamic notch mini player"
                    className="flex items-center gap-2 min-w-0 flex-1 text-left cursor-pointer bg-transparent border-0 outline-none"
                  >
                    <div className="w-7 h-7 rounded-full overflow-hidden shrink-0 border border-white/20 bg-white/10">
                      {nowPlaying.artUrl ? (
                        <img src={nowPlaying.artUrl} alt="" className="w-full h-full object-cover" />
                      ) : (
                        <div className="w-full h-full bg-rose-500/30" />
                      )}
                    </div>
                    <div className="min-w-0 flex-1 flex flex-col justify-center">
                      <div className="text-[11px] font-semibold text-white truncate leading-tight">
                        {nowPlaying.lyricLine || nowPlaying.title}
                      </div>
                      <WavyScrubber
                        progress={progressRatio}
                        isPlaying={nowPlaying.isPlaying}
                        accentColor={nowPlaying.accentColor || "#ff4d6d"}
                        compact
                      />
                    </div>
                  </button>

                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      nowPlaying.onTogglePlay();
                    }}
                    aria-label={nowPlaying.isPlaying ? "Pause" : "Play"}
                    className="w-7 h-7 rounded-full bg-white text-[#120408] flex items-center justify-center shrink-0 hover:scale-105 transition-transform cursor-pointer"
                  >
                    {nowPlaying.isPlaying ? (
                      <Pause className="w-3.5 h-3.5 fill-current" />
                    ) : (
                      <Play className="w-3.5 h-3.5 fill-current ml-0.5" />
                    )}
                  </button>

                  <span className="h-4 w-px bg-white/15 shrink-0" />
                </>
              ) : (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    setPanelMode((prev) => (prev === "menu" ? "closed" : "menu"));
                  }}
                  className="flex-1 text-left pl-2 pr-1 text-[13px] sm:text-[15px] font-bold tracking-wide text-white/95 truncate cursor-pointer bg-transparent border-0 outline-none"
                >
                  {title}
                </button>
              )}

              {/* Menu Hamburger Toggle */}
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  setPanelMode((prev) => (prev === "menu" ? "closed" : "menu"));
                }}
                aria-expanded={panelMode === "menu"}
                aria-label="Toggle navigation menu"
                className="relative w-7 h-7 flex items-center justify-center shrink-0 cursor-pointer bg-transparent border-0 outline-none rounded-full hover:bg-white/10 transition-colors"
              >
                <motion.span
                  className="absolute block w-[16px] h-[2px] rounded-full bg-white"
                  animate={{
                    rotate: panelMode === "menu" ? 45 : 0,
                    y: panelMode === "menu" ? 0 : -3,
                  }}
                  transition={{ duration: 0.35, ease }}
                />
                <motion.span
                  className="absolute block w-[16px] h-[2px] rounded-full bg-white"
                  animate={{
                    rotate: panelMode === "menu" ? -45 : 0,
                    y: panelMode === "menu" ? 0 : 3,
                  }}
                  transition={{ duration: 0.35, ease }}
                />
              </button>
            </div>

            {/* Menu Navigation Drawer */}
            {panelMode === "menu" && (
              <div className="relative z-10 grid grid-cols-3 sm:grid-cols-6 gap-1.5 sm:gap-2 w-full px-3 pb-3 pt-0.5 items-center flex-1 overflow-hidden">
                {menuItems.map((item, idx) => (
                  <MenuTileButton
                    key={item.label}
                    label={item.label}
                    active={item.active}
                    onClick={() => {
                      item.onClick?.();
                      setPanelMode("closed");
                    }}
                    isOpen={panelMode === "menu"}
                    index={idx}
                  />
                ))}
              </div>
            )}

            {/* Dynamic Notch & Tray Mini Player Drawer (Wavy Scrubber, Live Lyric, Up Next Queue) */}
            {panelMode === "notch" && nowPlaying && (
              <div className="relative z-10 flex flex-col gap-2.5 px-3.5 pb-3.5 pt-1 flex-1 overflow-hidden text-white">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-11 h-11 rounded-xl overflow-hidden shrink-0 border border-white/15 bg-white/10 shadow-md">
                    {nowPlaying.artUrl && (
                      <img src={nowPlaying.artUrl} alt="" className="w-full h-full object-cover" />
                    )}
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="text-sm font-bold text-white truncate">{nowPlaying.title}</div>
                    <div className="text-xs text-white/65 truncate">{nowPlaying.artist}</div>
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      setPanelMode("closed");
                      nowPlaying.onExpand();
                    }}
                    aria-label="Open full visualizer"
                    title="Expand Visualizer"
                    className="w-8 h-8 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center text-white/85 shrink-0 transition-colors cursor-pointer"
                  >
                    <Maximize2 className="w-3.5 h-3.5" />
                  </button>
                </div>

                <div className="px-2.5 py-1 rounded-lg bg-white/[0.06] border border-white/10 text-[11px] text-rose-200/90 truncate">
                  {nowPlaying.lyricLine ? `♪ ${nowPlaying.lyricLine}` : "Live studio soundstage active"}
                </div>

                <div className="space-y-1">
                  <WavyScrubber
                    progress={progressRatio}
                    isPlaying={nowPlaying.isPlaying}
                    accentColor={nowPlaying.accentColor || "#ff4d6d"}
                    onSeek={nowPlaying.onSeek}
                  />
                  <div className="flex items-center justify-between text-[10px] text-white/55 tabular-nums">
                    <span>{fmtTime(nowPlaying.currentTime)}</span>
                    <div className="flex items-center gap-3">
                      <button
                        type="button"
                        onClick={nowPlaying.onPrev}
                        aria-label="Previous"
                        className="p-1 text-white/80 hover:text-white cursor-pointer"
                      >
                        <SkipBack className="w-3.5 h-3.5 fill-current" />
                      </button>
                      <button
                        type="button"
                        onClick={nowPlaying.onTogglePlay}
                        aria-label={nowPlaying.isPlaying ? "Pause" : "Play"}
                        className="w-7 h-7 rounded-full bg-white text-[#120408] flex items-center justify-center hover:scale-105 transition-transform cursor-pointer"
                      >
                        {nowPlaying.isPlaying ? (
                          <Pause className="w-3.5 h-3.5 fill-current" />
                        ) : (
                          <Play className="w-3.5 h-3.5 fill-current ml-0.5" />
                        )}
                      </button>
                      <button
                        type="button"
                        onClick={nowPlaying.onNext}
                        aria-label="Next"
                        className="p-1 text-white/80 hover:text-white cursor-pointer"
                      >
                        <SkipForward className="w-3.5 h-3.5 fill-current" />
                      </button>
                    </div>
                    <span>{fmtTime(nowPlaying.duration)}</span>
                  </div>
                </div>

                {/* Up Next Queue Controls */}
                <div className="border-t border-white/10 pt-2">
                  <div className="flex items-center justify-between text-[10px] font-bold uppercase tracking-wider text-white/55 mb-1.5">
                    <span className="flex items-center gap-1">
                      <ListMusic className="w-3 h-3 text-rose-400" />
                      Up Next ({queuePreview.length})
                    </span>
                  </div>
                  {queuePreview.length > 0 ? (
                    <div className="space-y-1 max-h-[54px] overflow-y-auto hide-scrollbar">
                      {queuePreview.slice(0, 3).map((qItem, qIdx) => (
                        <div
                          key={`notch-q-${qItem.id || qIdx}-${qIdx}`}
                          onClick={() => nowPlaying.onPlayQueueItem(qIdx)}
                          className="flex items-center justify-between gap-2 px-2 py-1 rounded-lg bg-white/[0.06] hover:bg-white/[0.12] cursor-pointer text-[11px]"
                        >
                          <span className="truncate text-white/90">{qItem.title}</span>
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              nowPlaying.onRemoveQueueItem(qIdx);
                            }}
                            aria-label={`Remove ${qItem.title}`}
                            className="text-white/45 hover:text-rose-300 shrink-0"
                          >
                            <X className="w-3 h-3" />
                          </button>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <p className="text-[11px] text-white/45 truncate">
                      Queue empty — add tracks from player options.
                    </p>
                  )}
                </div>
              </div>
            )}
          </div>
        </GlassSurface>
      </motion.div>
    </motion.div>
  );
}
