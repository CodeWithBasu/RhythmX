"use client";

import React, { useRef, useEffect } from 'react';
import Link from "next/link";
import { Github, Mail, Shield, Music } from "lucide-react";

export function Footer() {
  const spotlightRef = useRef<HTMLDivElement>(null);
  const rafRef = useRef<number>(0);

  useEffect(() => () => cancelAnimationFrame(rafRef.current), []);

  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    const el = spotlightRef.current;
    if (!el || rafRef.current) return;
    const { clientX, clientY } = e;
    const target = e.currentTarget;
    rafRef.current = requestAnimationFrame(() => {
      rafRef.current = 0;
      const rect = target.getBoundingClientRect();
      const x = ((clientX - rect.left) / rect.width) * 100;
      const y = ((clientY - rect.top) / rect.height) * 100;
      el.style.setProperty('--mouse-x', `${x}%`);
      el.style.setProperty('--mouse-y', `${y}%`);
    });
  };

  return (
    <footer className="w-full bg-[#120105]/90 backdrop-blur-xl text-white py-12 px-6 md:px-12 relative z-20 border-t border-white/10 font-sans overflow-hidden">
      <div className="max-w-7xl mx-auto flex flex-col gap-16 md:gap-24">
        
        {/* Top Section - 5 Columns for better text balance */}
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-5 gap-12 lg:gap-8">
          
          {/* Column 1: Brand & Socials (Takes up 2 columns on large screens) */}
          <div className="flex flex-col gap-6 lg:col-span-2 md:pr-10">
            <Link href="/">
              <div className="flex flex-col justify-center">
                <div className="flex items-center text-3xl tracking-tight uppercase text-white leading-none mb-1" style={{ fontFamily: "'Pixer', monospace" }}>
                  RHYTHM<span className="text-[#ff4d6d] ml-[1px] relative">
                    X
                    <span className="absolute -bottom-1 left-0 right-0 h-[3px] bg-[#ff4d6d]"></span>
                  </span>
                </div>
                <div className="text-white/45 text-[10px] tracking-[0.2em]" style={{ fontFamily: "'Pixer', monospace" }}>
                  SONIC REALITY ENGINE
                </div>
              </div>
            </Link>
            
            <p className="text-white/55 text-xs sm:text-sm leading-relaxed font-medium">
              Welcome to RhythmX, where sonic reality meets visual precision. Experience real-time Web Audio visualizers with 8D spatial panning, synced lyrics, and zero-latency Party Sync across devices.
            </p>
            
            <div className="flex items-center gap-3 mt-2">
              <Link aria-label="Launch Player" href="/player" className="p-2 border border-white/10 rounded-lg hover:bg-red-500/20 hover:text-rose-300 hover:border-red-500/30 transition-all text-white/70">
                <Music className="w-4 h-4" />
              </Link>
              <Link aria-label="Privacy & Security" href="/privacy" className="p-2 border border-white/10 rounded-lg hover:bg-red-500/20 hover:text-rose-300 hover:border-red-500/30 transition-all text-white/70">
                <Shield className="w-4 h-4" />
              </Link>
              <a aria-label="Email Support" href="mailto:basudevmuna111@gmail.com" className="p-2 border border-white/10 rounded-lg hover:bg-red-500/20 hover:text-rose-300 hover:border-red-500/30 transition-all text-white/70">
                <Mail className="w-4 h-4" />
              </a>
              <a aria-label="Github" href="https://github.com/CodeWithBasu/RhythmX" target="_blank" rel="noreferrer" className="p-2 border border-white/10 rounded-lg hover:bg-white/20 hover:text-white hover:border-white/30 transition-all text-white/70">
                <Github className="w-4 h-4" />
              </a>
            </div>
          </div>

          {/* Column 2: Product */}
          <div className="flex flex-col gap-4">
            <h3 className="font-semibold text-lg text-white">Product</h3>
            <Link href="/player" className="text-white/60 hover:text-white transition-colors text-sm">Web Player</Link>
            <Link href="/settings" className="text-white/60 hover:text-white transition-colors text-sm">Audio Settings</Link>
            <Link href="/player?party=open" className="text-white/60 hover:text-white transition-colors text-sm">Party Sync</Link>
          </div>

          {/* Column 3: Resources */}
          <div className="flex flex-col gap-4">
            <h3 className="font-semibold text-lg text-white">Resources</h3>
            <Link href="/support" className="text-white/60 hover:text-white transition-colors text-sm">Support &amp; Chat</Link>
            <a href="https://github.com/CodeWithBasu/RhythmX/releases" target="_blank" rel="noreferrer" className="text-white/60 hover:text-white transition-colors text-sm">Mobile Releases</a>
            <a href="https://github.com/CodeWithBasu/RhythmX#readme" target="_blank" rel="noreferrer" className="text-white/60 hover:text-white transition-colors text-sm">Product Docs</a>
            <a href="https://github.com/CodeWithBasu/RhythmX" target="_blank" rel="noreferrer" className="text-white/60 hover:text-white transition-colors text-sm">GitHub Repo</a>
          </div>

          {/* Column 4: Legal & Access */}
          <div className="flex flex-col gap-4">
            <h3 className="font-semibold text-lg text-white">Account &amp; Legal</h3>
            <Link href="/signin" className="text-white/60 hover:text-white transition-colors text-sm">Sign In</Link>
            <Link href="/privacy" className="text-white/60 hover:text-white transition-colors text-sm">Privacy Policy</Link>
            <Link href="/terms" className="text-white/60 hover:text-white transition-colors text-sm">Terms of Service</Link>
            <Link href="/dmca" className="text-white/60 hover:text-white transition-colors text-sm">Copyright &amp; DMCA</Link>
            <Link href="/account-deletion" className="text-white/60 hover:text-white transition-colors text-sm">Delete Account</Link>
          </div>

        </div>

        <style dangerouslySetInnerHTML={{__html: `
          @keyframes mobileShine {
            0% { background-position-x: -100%; opacity: 0; }
            5% { opacity: 1; }
            40% { background-position-x: 200%; opacity: 1; }
            45% { opacity: 0; }
            100% { background-position-x: 200%; opacity: 0; }
          }
          .mobile-shine-text {
            animation: mobileShine 3s infinite ease-in-out;
          }
        `}} />

        {/* Middle Section - Giant Outlined Text */}
        <div 
          ref={spotlightRef}
          className="w-full flex justify-center py-4 sm:py-8 overflow-hidden select-none relative cursor-default group"
          onMouseMove={handleMouseMove}
        >
          {/* Base Text - Outline Only */}
          <h2 
            className="text-[19vw] sm:text-[18vw] md:text-[15vw] leading-none font-bold tracking-tighter relative z-10"
            style={{
              WebkitTextStroke: '2px rgba(255,255,255,0.4)',
              WebkitMaskImage: 'linear-gradient(to bottom, black 40%, transparent 100%)',
              maskImage: 'linear-gradient(to bottom, black 40%, transparent 100%)',
              WebkitTextFillColor: 'transparent',
              color: 'transparent'
            }}
          >
            RHYTHMX
          </h2>

          {/* DESKTOP: Hover Text - Spotlight Fill Overlay */}
          <h2 
            className="hidden md:flex absolute inset-0 items-center justify-center text-[19vw] sm:text-[18vw] md:text-[15vw] leading-none font-bold tracking-tighter z-20 opacity-0 group-hover:opacity-100 transition-opacity duration-700 pointer-events-none"
            style={{
              WebkitTextStroke: '2px rgba(255,77,109,0.55)',
              WebkitMaskImage: 'linear-gradient(to bottom, black 40%, transparent 100%)',
              maskImage: 'linear-gradient(to bottom, black 40%, transparent 100%)',
              backgroundImage: 'radial-gradient(circle at var(--mouse-x, 50%) var(--mouse-y, 50%), rgba(255,77,109,1) 0%, transparent 20%)',
              WebkitBackgroundClip: 'text',
              backgroundClip: 'text',
              WebkitTextFillColor: 'transparent',
              color: 'transparent'
            }}
          >
            RHYTHMX
          </h2>

          {/* MOBILE: Auto-Shining Sweep Overlay (Every 3 seconds) */}
          <h2 
            className="md:hidden absolute inset-0 flex items-center justify-center text-[19vw] sm:text-[18vw] md:text-[15vw] leading-none font-bold tracking-tighter z-20 pointer-events-none mobile-shine-text"
            style={{
              WebkitTextStroke: '2px rgba(255,77,109,0.55)',
              WebkitMaskImage: 'linear-gradient(to bottom, black 40%, transparent 100%)',
              maskImage: 'linear-gradient(to bottom, black 40%, transparent 100%)',
              backgroundImage: 'linear-gradient(90deg, transparent 0%, transparent 35%, rgba(255,77,109,1) 50%, transparent 65%, transparent 100%)',
              backgroundSize: '200% 100%',
              WebkitBackgroundClip: 'text',
              backgroundClip: 'text',
              WebkitTextFillColor: 'transparent',
              color: 'transparent'
            }}
          >
            RHYTHMX
          </h2>
        </div>

        {/* Bottom Section - Legal & Copyright */}
        <div className="flex flex-col md:flex-row items-center justify-between gap-4 pt-8 border-t border-white/10 text-xs text-white/50">
          <p>© {new Date().getFullYear()} RhythmX / Reject all substitutes</p>
          <div className="flex flex-wrap items-center gap-6">
            <Link href="/privacy" className="hover:text-white transition-colors">Privacy policy</Link>
            <Link href="/terms" className="hover:text-white transition-colors">Terms of service</Link>
            <Link href="/dmca" className="hover:text-white transition-colors">Copyright &amp; DMCA</Link>
            <Link href="/account-deletion" className="hover:text-white transition-colors">Delete account</Link>
            <Link href="/player" className="hover:text-white transition-colors">Launch player</Link>
          </div>
        </div>

      </div>
    </footer>
  );
}







