'use client';

import { useState, useRef } from 'react';
import Link from 'next/link';

const ONBOARDING_SLIDES = [
  {
    headline: (
      <>
        Listen in pure <br /> harmony
      </>
    ),
    description:
      'Zero-latency playback, curated moods, and a live audio visualizer built for everyday listening.',
  },
  {
    headline: (
      <>
        A soundtrack for <br /> every mood
      </>
    ),
    description:
      'Switch effortlessly between Flight, Party, Sad, and Romantic mixes without missing a beat.',
  },
  {
    headline: (
      <>
        Feel the beat <br /> in 8D audio
      </>
    ),
    description:
      'Immersive spatial motion, synced lyrics, and glassmorphic controls right at your fingertips.',
  },
  {
    headline: (
      <>
        Build your own <br /> cloud library
      </>
    ),
    description:
      'Upload tracks, save your favorites, and keep your playlists synced across every session.',
  },
];

export default function Home() {
  const [activeSlide, setActiveSlide] = useState(0);
  const touchStartX = useRef<number | null>(null);
  const currentSlide = ONBOARDING_SLIDES[activeSlide];

  const handleNextSlide = () => {
    setActiveSlide((prev) => (prev + 1) % ONBOARDING_SLIDES.length);
  };

  const handlePrevSlide = () => {
    setActiveSlide((prev) => (prev - 1 + ONBOARDING_SLIDES.length) % ONBOARDING_SLIDES.length);
  };

  return (
    <div
      className="h-[100dvh] w-full bg-white flex flex-col relative overflow-hidden font-sans selection:bg-blue-200"
      onTouchStart={(e) => {
        touchStartX.current = e.touches[0]?.clientX ?? null;
      }}
      onTouchEnd={(e) => {
        if (touchStartX.current === null) return;
        const delta = (e.changedTouches[0]?.clientX ?? touchStartX.current) - touchStartX.current;
        touchStartX.current = null;
        if (Math.abs(delta) > 45) {
          if (delta < 0) handleNextSlide();
          else handlePrevSlide();
        }
      }}
      onKeyDown={(e) => {
        if (e.key === 'ArrowRight') handleNextSlide();
        else if (e.key === 'ArrowLeft') handlePrevSlide();
      }}
    >
      {/* Background Bottom Clouds */}
      <div className="absolute bottom-0 left-0 w-full h-[50vh] pointer-events-none z-0 flex items-end">
        <svg
          viewBox="0 0 100 100"
          preserveAspectRatio="none"
          className="absolute bottom-0 w-[150%] h-full text-[#F4F7FB] -ml-[25%]"
        >
          <path
            d="M0,100 L100,100 L100,50 Q90,30 80,50 Q70,20 50,45 Q35,15 20,40 Q5,20 0,50 Z"
            fill="currentColor"
          />
        </svg>
        <svg
          viewBox="0 0 100 100"
          preserveAspectRatio="none"
          className="absolute bottom-0 w-[120%] h-[80%] text-[#EBF1F8] -ml-[10%]"
        >
          <path
            d="M0,100 L100,100 L100,60 Q85,40 70,60 Q55,35 40,55 Q20,30 0,60 Z"
            fill="currentColor"
          />
        </svg>
      </div>

      {/* Top Navigation */}
      <div className="absolute top-0 left-0 w-full px-6 pt-8 sm:pt-12 flex justify-between items-center z-20">
        <Link
          href="/player"
          className="text-sm font-black tracking-tight text-[#0B192C] hover:text-[#2563EB] transition-colors"
        >
          RhythmX
        </Link>

        {/* Interactive Pagination Dots */}
        <div
          className="flex items-center gap-1"
          role="tablist"
          aria-label="Onboarding highlights"
        >
          {ONBOARDING_SLIDES.map((_, idx) => {
            const isActive = idx === activeSlide;
            return (
              <button
                key={idx}
                type="button"
                role="tab"
                aria-selected={isActive}
                aria-label={`Slide ${idx + 1} of ${ONBOARDING_SLIDES.length}`}
                onClick={() => setActiveSlide(idx)}
                className="p-1.5 cursor-pointer group focus:outline-none"
              >
                <span
                  className={`block h-2 rounded-full transition-all duration-300 ${
                    isActive
                      ? 'w-6 bg-[#2563EB]'
                      : 'w-2 bg-gray-200 group-hover:bg-blue-300'
                  }`}
                />
              </button>
            );
          })}
        </div>

        <Link
          href="/signin"
          className="px-5 py-2 bg-[#F0F5FF] text-[#2563EB] font-bold rounded-full text-sm hover:bg-blue-100 transition-colors"
        >
          Login
        </Link>
      </div>

      {/* Center Mascot (Tap or swipe to preview next slide) */}
      <div className="flex-1 relative z-10 flex items-center justify-center pt-16 sm:pt-20">
        <button
          type="button"
          onClick={handleNextSlide}
          aria-label="Next RhythmX feature highlight"
          className="relative w-44 h-44 sm:w-48 sm:h-48 flex items-center justify-center cursor-pointer transition-transform duration-300 hover:scale-105 active:scale-95 focus:outline-none"
        >
          {/* Cloud Mascot Body */}
          <svg
            viewBox="0 0 200 200"
            className="w-full h-full text-[#2563EB]"
            fill="currentColor"
          >
            <path d="M140,150 C160,150 170,135 170,120 C170,105 160,95 150,95 C155,80 145,60 120,60 C110,40 85,35 70,55 C50,55 35,70 35,90 C20,95 10,110 15,125 C20,140 35,150 50,145 C60,155 80,160 95,150 C110,160 130,155 140,150 Z" />
          </svg>

          {/* Eyes */}
          <div className="absolute top-[48%] left-[42%] w-3 h-3 bg-white rounded-full transition-transform duration-300" />
          <div className="absolute top-[48%] left-[52%] w-3 h-3 bg-white rounded-full transition-transform duration-300" />

          {/* Phone & Hand */}
          <div className="absolute top-[52%] left-[62%] w-8 h-14 bg-[#111827] rounded-md border-2 border-[#1F2937] shadow-xl transform rotate-12">
            <div className="absolute top-1 right-1 w-2 h-2 bg-[#60A5FA] rounded-sm" />
          </div>

          {/* Hand overlapping phone */}
          <div className="absolute top-[65%] left-[58%] w-8 h-10 bg-[#2563EB] rounded-full transform -rotate-12 shadow-sm" />
          <div className="absolute top-[60%] left-[75%] w-5 h-8 bg-[#2563EB] rounded-full transform rotate-45 shadow-sm" />
        </button>
      </div>

      {/* Bottom Content */}
      <div className="w-full flex flex-col items-center justify-end pb-8 sm:pb-10 relative z-20 px-8">
        <h1 className="text-[38px] sm:text-[44px] leading-[1.08] font-black text-[#0B192C] text-center tracking-tight mb-4 sm:mb-6 transition-opacity duration-200">
          {currentSlide.headline}
        </h1>
        <p className="text-[#4A5568] text-center text-[15px] mb-8 sm:mb-10 max-w-[320px] leading-relaxed">
          {currentSlide.description}
        </p>

        {/* Primary CTA */}
        <div className="flex items-center gap-3 mb-7 sm:mb-9">
          <Link
            href="/player"
            className="inline-flex items-center gap-2 px-7 py-3.5 bg-[#2563EB] hover:bg-blue-700 text-white font-bold text-sm rounded-full shadow-lg shadow-blue-500/25 transition-all hover:scale-[1.02] active:scale-[0.98]"
          >
            <span>Enter RhythmX</span>
            <svg
              viewBox="0 0 20 20"
              fill="currentColor"
              className="w-4 h-4"
              aria-hidden="true"
            >
              <path
                fillRule="evenodd"
                d="M3 10a.75.75 0 01.75-.75h10.638L10.23 5.29a.75.75 0 111.04-1.08l5.5 5.25a.75.75 0 010 1.08l-5.5 5.25a.75.75 0 11-1.04-1.08l4.158-3.96H3.75A.75.75 0 013 10z"
                clipRule="evenodd"
              />
            </svg>
          </Link>
        </div>

        <p className="text-[#9CA3AF] text-[11px] text-center leading-relaxed max-w-[320px]">
          By joining RhythmX you acknowledge that you have read and agree to RhythmX&apos;s{' '}
          <Link
            href="/terms"
            className="text-[#4A5568] underline underline-offset-2 hover:text-[#2563EB] transition-colors"
          >
            Terms &amp; Conditions
          </Link>{' '}
          and{' '}
          <Link
            href="/privacy"
            className="text-[#4A5568] underline underline-offset-2 hover:text-[#2563EB] transition-colors"
          >
            Privacy Policy
          </Link>
          .
        </p>
      </div>
    </div>
  );
}
