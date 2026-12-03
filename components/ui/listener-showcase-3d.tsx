"use client";

import React, { useRef, useState } from "react";
import { motion, useMotionValue, useSpring, useTransform } from "framer-motion";
import { Music, Music2, AudioLines, Disc3, Sparkles } from "lucide-react";

/**
 * Interactive 3D hover showcase depicting a stylized listener wearing studio
 * headphones with glowing music icons floating in mid-air.
 */
export default function ListenerShowcase3D({
  variant = "card",
  interactiveHover = true,
}: {
  variant?: "card" | "frameless";
  interactiveHover?: boolean;
} = {}) {
  const containerRef = useRef<HTMLDivElement>(null);
  const [hovered, setHovered] = useState(false);

  const mouseX = useMotionValue(0);
  const mouseY = useMotionValue(0);

  const springConfig = { stiffness: 220, damping: 24, mass: 0.6 };
  const smoothX = useSpring(mouseX, springConfig);
  const smoothY = useSpring(mouseY, springConfig);

  const rotateX = useTransform(smoothY, [-0.5, 0.5], interactiveHover ? [14, -14] : [0, 0]);
  const rotateY = useTransform(smoothX, [-0.5, 0.5], interactiveHover ? [-14, 14] : [0, 0]);
  const glareX = useTransform(smoothX, [-0.5, 0.5], ["15%", "85%"]);
  const glareY = useTransform(smoothY, [-0.5, 0.5], ["15%", "85%"]);

  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    if (!interactiveHover) return;
    const rect = containerRef.current?.getBoundingClientRect();
    if (!rect) return;
    const nx = (e.clientX - rect.left) / rect.width - 0.5;
    const ny = (e.clientY - rect.top) / rect.height - 0.5;
    mouseX.set(Math.max(-0.5, Math.min(0.5, nx)));
    mouseY.set(Math.max(-0.5, Math.min(0.5, ny)));
  };

  const handleMouseLeave = () => {
    if (!interactiveHover) return;
    setHovered(false);
    mouseX.set(0);
    mouseY.set(0);
  };

  const isFrameless = variant === "frameless";

  return (
    <div
      ref={containerRef}
      onMouseEnter={() => {
        if (interactiveHover) setHovered(true);
      }}
      onMouseMove={handleMouseMove}
      onMouseLeave={handleMouseLeave}
      className="relative w-full max-w-[390px] aspect-square select-none"
      style={{ perspective: "1100px" }}
    >
      {/* Ambient aura behind showcase */}
      <motion.div
        animate={{
          scale: hovered ? 1.08 : 1,
          opacity: hovered ? 0.95 : 0.72,
        }}
        transition={{ duration: 0.4 }}
        className="absolute -inset-6 rounded-full bg-[radial-gradient(circle,rgba(255,77,109,0.28)_0%,rgba(158,11,35,0.12)_48%,transparent_72%)] blur-2xl pointer-events-none"
      />

      {/* Tilting 3D Stage */}
      <motion.div
        style={{
          rotateX: interactiveHover ? rotateX : 5,
          rotateY: interactiveHover ? rotateY : -8,
          transformStyle: "preserve-3d",
        }}
        animate={{ scale: interactiveHover && hovered ? 1.03 : 1 }}
        transition={{ scale: { type: "spring", stiffness: 260, damping: 22 } }}
        className={
          isFrameless
            ? "relative w-full h-full overflow-visible"
            : "relative w-full h-full rounded-[32px] bg-[radial-gradient(circle_at_30%_20%,rgba(158,11,35,0.34),rgba(28,3,10,0.86)_60%,rgba(10,0,2,0.95)_100%)] backdrop-blur-2xl border border-white/15 shadow-[0_28px_70px_rgba(0,0,0,0.65),inset_0_1px_1px_rgba(255,255,255,0.18)] overflow-visible"
        }
      >
        {/* Dynamic hover specular glare clipped cleanly to card */}
        <div
          className={
            isFrameless
              ? "absolute inset-0 overflow-visible pointer-events-none"
              : "absolute inset-0 rounded-[32px] overflow-hidden pointer-events-none"
          }
        >
          {interactiveHover && !isFrameless && (
            <motion.div
              style={{
                left: glareX,
                top: glareY,
                opacity: hovered ? 0.42 : 0.14,
              }}
              className="absolute -translate-x-1/2 -translate-y-1/2 w-64 h-64 rounded-full bg-[radial-gradient(circle,rgba(255,140,165,0.45)_0%,rgba(255,77,109,0.12)_45%,transparent_70%)] blur-xl transition-opacity duration-300"
            />
          )}
          {/* Subtle architectural concentric soundwave rings */}
          <div
            className="absolute inset-0 flex items-center justify-center"
            style={{ transform: "translateZ(-10px)" }}
          >
            <motion.div
              animate={{ scale: [0.92, 1.06, 0.92], opacity: [0.22, 0.45, 0.22] }}
              transition={{ duration: 4, repeat: Infinity, ease: "easeInOut" }}
              className="w-60 h-60 rounded-full border border-rose-400/20"
            />
            <motion.div
              animate={{ scale: [1.05, 0.9, 1.05], opacity: [0.14, 0.32, 0.14] }}
              transition={{ duration: 5.5, repeat: Infinity, ease: "easeInOut" }}
              className="absolute w-80 h-80 rounded-full border border-red-400/15"
            />
          </div>
        </div>

        {/* Mid-Depth 3D Character Layer: Stylized Man Wearing Headphones */}
        <motion.div
          animate={{ y: hovered ? -6 : [0, -5, 0] }}
          transition={
            hovered
              ? { type: "spring", stiffness: 220, damping: 20 }
              : { duration: 4.5, repeat: Infinity, ease: "easeInOut" }
          }
          className="relative w-full h-full flex items-center justify-center pointer-events-none"
          style={{ transform: "translateZ(42px)" }}
        >
          <svg
            viewBox="0 0 400 400"
            className="w-[88%] h-[88%] drop-shadow-[0_24px_34px_rgba(0,0,0,0.65)]"
            aria-label="3D stylized listener wearing headphones with floating music notes"
          >
            <defs>
              {/* Soft studio rim halo */}
              <radialGradient id="rxHaloGrad" cx="50%" cy="44%" r="44%">
                <stop offset="0%" stopColor="#ff4d6d" stopOpacity="0.45" />
                <stop offset="55%" stopColor="#b91c1c" stopOpacity="0.16" />
                <stop offset="100%" stopColor="#290008" stopOpacity="0" />
              </radialGradient>

              {/* 3D Skin gradient (warm key light + crimson rim bounce) */}
              <radialGradient id="rxSkinGrad" cx="38%" cy="32%" r="68%">
                <stop offset="0%" stopColor="#ffd7be" />
                <stop offset="48%" stopColor="#e8a684" />
                <stop offset="82%" stopColor="#b86b5e" />
                <stop offset="100%" stopColor="#7a323b" />
              </radialGradient>

              {/* Neck shadow */}
              <linearGradient id="rxNeckGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor="#cc846a" />
                <stop offset="55%" stopColor="#9d534b" />
                <stop offset="100%" stopColor="#5d232b" />
              </linearGradient>

              {/* Glossy 3D Hair */}
              <linearGradient id="rxHairGrad" x1="20%" y1="0%" x2="85%" y2="100%">
                <stop offset="0%" stopColor="#43303d" />
                <stop offset="45%" stopColor="#1f121b" />
                <stop offset="100%" stopColor="#0e060b" />
              </linearGradient>

              {/* 3D Hoodie Fabric */}
              <linearGradient id="rxHoodieGrad" x1="15%" y1="0%" x2="85%" y2="100%">
                <stop offset="0%" stopColor="#351924" />
                <stop offset="45%" stopColor="#1b0a12" />
                <stop offset="100%" stopColor="#090205" />
              </linearGradient>

              {/* Crimson Inner Hoodie Accent */}
              <linearGradient id="rxCollarAccent" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor="#ff4d6d" stopOpacity="0.85" />
                <stop offset="100%" stopColor="#9e0b23" stopOpacity="0.95" />
              </linearGradient>

              {/* Metallic Headphone Band */}
              <linearGradient id="rxBandGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor="#63636e" />
                <stop offset="35%" stopColor="#27272f" />
                <stop offset="70%" stopColor="#121218" />
                <stop offset="100%" stopColor="#4c313b" />
              </linearGradient>

              {/* 3D Glossy Earcup */}
              <radialGradient id="rxCupGrad" cx="35%" cy="30%" r="72%">
                <stop offset="0%" stopColor="#484852" />
                <stop offset="55%" stopColor="#18181f" />
                <stop offset="100%" stopColor="#08080c" />
              </radialGradient>

              {/* Neon crimson glow filter */}
              <filter id="rxNeonGlow" x="-40%" y="-40%" width="180%" height="180%">
                <feGaussianBlur stdDeviation="4.5" result="blur" />
                <feMerge>
                  <feMergeNode in="blur" />
                  <feMergeNode in="SourceGraphic" />
                </feMerge>
              </filter>
            </defs>

            {/* Studio Back Glow */}
            <circle cx="200" cy="182" r="158" fill="url(#rxHaloGrad)" />

            {/* Subtle Back Visualizer Bars behind shoulders */}
            <g opacity="0.35">
              {[104, 120, 136, 264, 280, 296].map((xPos, idx) => {
                const heights = [36, 56, 44, 44, 58, 34];
                const h = heights[idx];
                return (
                  <rect
                    key={xPos}
                    x={xPos}
                    y={235 - h}
                    width="7"
                    height={h}
                    rx="3.5"
                    fill="#ff4d6d"
                  />
                );
              })}
            </g>

            {/* Shoulders & Streetwear Hoodie */}
            <path
              d="M90,378 C95,308 134,272 200,272 C266,272 305,308 310,378 Z"
              fill="url(#rxHoodieGrad)"
              stroke="rgba(255,140,165,0.22)"
              strokeWidth="1.5"
            />
            {/* Rim highlight along left/right shoulder curve */}
            <path
              d="M94,376 C100,313 136,278 198,276"
              fill="none"
              stroke="rgba(255,190,205,0.25)"
              strokeWidth="2.5"
              strokeLinecap="round"
            />
            <path
              d="M210,276 C266,278 300,313 306,376"
              fill="none"
              stroke="rgba(255,77,109,0.45)"
              strokeWidth="2.5"
              strokeLinecap="round"
            />

            {/* Hoodie Folded Collar */}
            <path
              d="M144,278 C154,255 246,255 256,278 C248,306 226,318 200,318 C174,318 152,306 144,278 Z"
              fill="#220b15"
              stroke="rgba(255,255,255,0.12)"
              strokeWidth="1.2"
            />
            {/* Crimson collar trim */}
            <path
              d="M156,282 C170,305 230,305 244,282"
              fill="none"
              stroke="url(#rxCollarAccent)"
              strokeWidth="2.5"
              strokeLinecap="round"
            />
            {/* Hoodie drawstrings */}
            <path
              d="M181,304 L177,345"
              stroke="rgba(255,255,255,0.55)"
              strokeWidth="3"
              strokeLinecap="round"
            />
            <path
              d="M219,304 L223,345"
              stroke="rgba(255,255,255,0.55)"
              strokeWidth="3"
              strokeLinecap="round"
            />
            <circle cx="177" cy="347" r="3" fill="#ff4d6d" />
            <circle cx="223" cy="347" r="3" fill="#ff4d6d" />

            {/* Neck & Chin Shadow */}
            <path
              d="M178,236 L222,236 L224,280 C216,294 184,294 176,280 Z"
              fill="url(#rxNeckGrad)"
            />
            <ellipse cx="200" cy="245" rx="23" ry="11" fill="rgba(55,10,20,0.45)" />

            {/* Back Hair Silhouettes */}
            <path
              d="M140,165 C135,112 162,92 200,92 C238,92 265,112 260,165 Z"
              fill="url(#rxHairGrad)"
            />

            {/* 3D Sculpted Face */}
            <path
              d="M148,162 C148,125 170,108 200,108 C230,108 252,125 252,162 C252,208 232,245 200,247 C168,245 148,208 148,162 Z"
              fill="url(#rxSkinGrad)"
            />

            {/* Cheek warm blush & subtle crimson edge reflection */}
            <ellipse cx="168" cy="192" rx="12" ry="7" fill="#ff4d6d" opacity="0.16" />
            <ellipse cx="232" cy="192" rx="12" ry="7" fill="#ff4d6d" opacity="0.18" />

            {/* Expressive Hair Fringe / Swept Top */}
            <path
              d="M144,164 C142,118 168,94 202,94 C236,94 260,118 256,162 C250,142 238,132 222,130 C209,144 190,147 175,135 C163,146 152,150 144,164 Z"
              fill="url(#rxHairGrad)"
            />
            {/* Hair 3D Specular Lock */}
            <path
              d="M168,113 C186,101 214,101 232,114"
              fill="none"
              stroke="rgba(255,255,255,0.22)"
              strokeWidth="4"
              strokeLinecap="round"
            />

            {/* Calm Vibing Brows & Eyes (enjoying the music) */}
            <path
              d="M165,165 Q176,159 187,164"
              fill="none"
              stroke="#241219"
              strokeWidth="3.2"
              strokeLinecap="round"
            />
            <path
              d="M213,164 Q224,159 235,165"
              fill="none"
              stroke="#241219"
              strokeWidth="3.2"
              strokeLinecap="round"
            />

            {/* Closed eyes immersed in sound */}
            <path
              d="M167,178 Q177,185 186,178"
              fill="none"
              stroke="#2d1720"
              strokeWidth="3.5"
              strokeLinecap="round"
            />
            <path
              d="M214,178 Q223,185 233,178"
              fill="none"
              stroke="#2d1720"
              strokeWidth="3.5"
              strokeLinecap="round"
            />

            {/* Soft Sculpted Nose Shadow */}
            <path
              d="M200,175 C203,186 205,193 200,199 C197,201 194,200 193,198"
              fill="none"
              stroke="rgba(120,48,54,0.5)"
              strokeWidth="2.6"
              strokeLinecap="round"
            />

            {/* Confident Relaxed Smile */}
            <path
              d="M185,214 Q200,226 216,213"
              fill="none"
              stroke="#6b232e"
              strokeWidth="3.2"
              strokeLinecap="round"
            />

            {/* Subtle Chin Highlights */}
            <ellipse cx="200" cy="233" rx="9" ry="4" fill="rgba(255,235,220,0.3)" />

            {/* 3D Over-Ear Studio Headphone Arch */}
            <path
              d="M126,176 C120,104 148,66 200,66 C252,66 280,104 274,176"
              fill="none"
              stroke="url(#rxBandGrad)"
              strokeWidth="18"
              strokeLinecap="round"
            />
            {/* Headband inner soft cushion */}
            <path
              d="M150,92 C168,75 232,75 250,92"
              fill="none"
              stroke="#0f0f14"
              strokeWidth="8"
              strokeLinecap="round"
            />
            {/* Metallic Rim Specular Shine on Headband */}
            <path
              d="M152,72 C178,59 222,59 248,72"
              fill="none"
              stroke="rgba(255,255,255,0.42)"
              strokeWidth="2.5"
              strokeLinecap="round"
            />

            {/* Left Metallic Hinge Arm */}
            <rect x="119" y="138" width="11" height="24" rx="5" fill="#71717a" />
            {/* Right Metallic Hinge Arm */}
            <rect x="270" y="138" width="11" height="24" rx="5" fill="#71717a" />

            {/* Left Plush Cushion + 3D Earcup */}
            <ellipse cx="144" cy="186" rx="14" ry="34" fill="#111117" />
            <ellipse
              cx="132"
              cy="186"
              rx="22"
              ry="37"
              fill="url(#rxCupGrad)"
              stroke="rgba(255,255,255,0.22)"
              strokeWidth="1.5"
            />
            {/* Left Glowing Crimson LED Ring */}
            <ellipse
              cx="128"
              cy="186"
              rx="14"
              ry="26"
              fill="none"
              stroke="#ff4d6d"
              strokeWidth="3"
              filter="url(#rxNeonGlow)"
            />
            <ellipse cx="127" cy="186" rx="7" ry="13" fill="#ff4d6d" opacity="0.25" />

            {/* Right Plush Cushion + 3D Earcup */}
            <ellipse cx="256" cy="186" rx="14" ry="34" fill="#111117" />
            <ellipse
              cx="268"
              cy="186"
              rx="22"
              ry="37"
              fill="url(#rxCupGrad)"
              stroke="rgba(255,255,255,0.22)"
              strokeWidth="1.5"
            />
            {/* Right Glowing Crimson LED Ring */}
            <ellipse
              cx="272"
              cy="186"
              rx="14"
              ry="26"
              fill="none"
              stroke="#ff4d6d"
              strokeWidth="3"
              filter="url(#rxNeonGlow)"
            />
            <ellipse cx="273" cy="186" rx="7" ry="13" fill="#ff4d6d" opacity="0.25" />
          </svg>
        </motion.div>

        {/* Foreground Floating 3D Music Icons (Higher Z-depth for parallax pop on hover) */}
        <motion.div
          animate={{ y: [0, -12, 0], rotate: [-8, -2, -8] }}
          transition={{ duration: 3.6, repeat: Infinity, ease: "easeInOut" }}
          style={{ transform: "translateZ(88px)" }}
          className="absolute -top-3 left-6 w-14 h-14 rounded-2xl bg-gradient-to-br from-red-500/35 to-rose-900/60 backdrop-blur-xl border border-white/25 shadow-[0_14px_30px_rgba(255,77,109,0.35)] flex items-center justify-center pointer-events-none"
        >
          <Music2 className="w-7 h-7 text-white drop-shadow-[0_0_10px_rgba(255,77,109,0.9)]" />
        </motion.div>

        <motion.div
          animate={{ y: [0, -16, 0], rotate: [10, 18, 10] }}
          transition={{ duration: 4.1, delay: 0.4, repeat: Infinity, ease: "easeInOut" }}
          style={{ transform: "translateZ(104px)" }}
          className="absolute top-6 -right-3 w-12 h-12 rounded-2xl bg-gradient-to-br from-rose-400/35 to-red-950/70 backdrop-blur-xl border border-white/25 shadow-[0_14px_28px_rgba(220,38,38,0.4)] flex items-center justify-center pointer-events-none"
        >
          <Music className="w-6 h-6 text-rose-100 drop-shadow-[0_0_10px_rgba(255,77,109,0.9)]" />
        </motion.div>

        <motion.div
          animate={{ y: [0, -10, 0], rotate: [-4, 4, -4] }}
          transition={{ duration: 3.2, delay: 0.8, repeat: Infinity, ease: "easeInOut" }}
          style={{ transform: "translateZ(72px)" }}
          className="absolute top-1/2 -left-4 -translate-y-1/2 px-3 py-2.5 rounded-2xl bg-white/[0.1] backdrop-blur-xl border border-white/20 shadow-[0_12px_28px_rgba(0,0,0,0.45)] flex items-center gap-2 pointer-events-none"
        >
          <AudioLines className="w-5 h-5 text-[#ff4d6d] animate-pulse" />
          <span className="text-[11px] font-bold text-white/90 tracking-wide">8D Audio</span>
        </motion.div>

        <motion.div
          animate={{ y: [0, -13, 0], rotate: [6, -4, 6] }}
          transition={{ duration: 4.4, delay: 1.1, repeat: Infinity, ease: "easeInOut" }}
          style={{ transform: "translateZ(95px)" }}
          className="absolute bottom-16 -right-4 w-12 h-12 rounded-full bg-white/[0.1] backdrop-blur-xl border border-rose-300/30 shadow-[0_12px_28px_rgba(255,77,109,0.3)] flex items-center justify-center pointer-events-none"
        >
          <Disc3 className="w-6 h-6 text-rose-200 animate-spin" style={{ animationDuration: "8s" }} />
        </motion.div>

        <motion.div
          animate={{ y: [0, -8, 0] }}
          transition={{ duration: 3.8, delay: 0.2, repeat: Infinity, ease: "easeInOut" }}
          style={{ transform: "translateZ(68px)" }}
          className="absolute bottom-5 left-1/2 -translate-x-1/2 px-4 py-1.5 rounded-full bg-black/50 backdrop-blur-xl border border-white/15 shadow-[0_8px_24px_rgba(0,0,0,0.5)] flex items-center gap-2 whitespace-nowrap pointer-events-none"
        >
          <Sparkles className="w-3.5 h-3.5 text-[#ff4d6d]" />
          <span className="text-xs font-semibold text-white/85">Immersive Sonic Studio</span>
        </motion.div>
      </motion.div>
    </div>
  );
}
