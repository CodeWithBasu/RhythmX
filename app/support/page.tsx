'use client';

import React, { useState } from 'react';
import { motion } from 'framer-motion';
import Link from 'next/link';
import { ArrowLeft, Headphones, LifeBuoy, MessageSquare, Sparkles, ThumbsUp } from 'lucide-react';
import { Header } from '@/components/ui/header';
import { Footer } from '@/components/ui/footer';
import { useAuth } from '@/contexts/AuthContext';
import {
  FeedbackStudioPanel,
  LiveChatPanel,
  SupportTicketPanel,
} from '@/components/ui/engagement-suite';

type ViewFilter = 'all' | 'feedback' | 'support' | 'chat';

export default function SupportPage() {
  const { user } = useAuth();
  const [view, setView] = useState<ViewFilter>('all');

  const filterButtons: { id: ViewFilter; label: string; icon?: React.ComponentType<{ className?: string }> }[] = [
    { id: 'all', label: 'All Modules', icon: Sparkles },
    { id: 'feedback', label: 'Feedback', icon: ThumbsUp },
    { id: 'support', label: 'Support', icon: LifeBuoy },
    { id: 'chat', label: 'Live Chat', icon: MessageSquare },
  ];

  return (
    <div className="min-h-screen flex flex-col bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white relative overflow-x-hidden">
      <Header />

      {/* Breathing Atmospheric Lights */}
      <motion.div
        animate={{ scale: [1, 1.08, 1], opacity: [0.16, 0.24, 0.16] }}
        transition={{ duration: 7, repeat: Infinity, ease: 'easeInOut' }}
        className="pointer-events-none fixed top-24 left-1/4 w-[520px] h-[520px] rounded-full bg-rose-600 blur-[140px]"
      />
      <motion.div
        animate={{ scale: [1.06, 0.96, 1.06], opacity: [0.12, 0.2, 0.12] }}
        transition={{ duration: 9, repeat: Infinity, ease: 'easeInOut' }}
        className="pointer-events-none fixed bottom-10 right-1/5 w-[440px] h-[440px] rounded-full bg-fuchsia-700 blur-[140px]"
      />

      <main className="relative z-10 flex-1 w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 pt-24 sm:pt-28 pb-20 space-y-8">
        {/* Hero Header */}
        <motion.div
          initial={{ opacity: 0, y: 18 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
          className="flex flex-col lg:flex-row lg:items-end justify-between gap-6"
        >
          <div className="space-y-3 max-w-2xl">
            <Link
              href="/player"
              className="inline-flex items-center gap-1.5 text-xs font-semibold text-rose-200 hover:text-white transition-colors"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              <span>Back to Web Player</span>
            </Link>
            <div className="inline-flex items-center gap-2 ml-3 px-3 py-1 rounded-full bg-white/[0.08] border border-white/15 text-[11px] font-bold text-rose-200">
              <Headphones className="w-3.5 h-3.5 text-[#ff4d6d]" />
              <span>RhythmX Community &amp; Support Hub</span>
            </div>
            <h1 className="text-3xl sm:text-5xl font-black tracking-tight leading-[1.06]">
              Feedback, Support &amp;{' '}
              <span className="text-transparent bg-clip-text bg-gradient-to-r from-rose-400 via-red-400 to-amber-300">
                Live Studio Chat
              </span>
            </h1>
            <p className="text-white/70 text-sm sm:text-base">
              Share your visualizer &amp; 8D audio ratings, explore quick troubleshooting guides, or chat live with the RhythmX Studio assistant.
            </p>
          </div>

          {/* Animated Module Switcher */}
          <div className="inline-flex flex-wrap gap-1.5 p-1.5 rounded-full bg-white/[0.06] backdrop-blur-xl border border-white/15 self-start">
            {filterButtons.map(({ id, label, icon: Icon }) => {
              const active = view === id;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => setView(id)}
                  className={`relative px-4 py-2 rounded-full text-xs font-bold flex items-center gap-1.5 transition-colors cursor-pointer ${
                    active ? 'text-white' : 'text-white/65 hover:text-white'
                  }`}
                >
                  {active && (
                    <motion.span
                      layoutId="support-page-filter"
                      transition={{ type: 'spring', stiffness: 360, damping: 28 }}
                      className="absolute inset-0 rounded-full bg-gradient-to-r from-red-600 to-rose-500 shadow-[0_0_20px_rgba(225,29,72,0.45)]"
                    />
                  )}
                  <span className="relative z-10 inline-flex items-center gap-1.5">
                    {Icon && <Icon className="w-3.5 h-3.5" />}
                    {label}
                  </span>
                </button>
              );
            })}
          </div>
        </motion.div>

        {/* Staggered Matte-Glass Bento Panels */}
        <div
          className={`grid gap-6 items-stretch ${
            view === 'all' ? 'grid-cols-1 lg:grid-cols-3' : 'grid-cols-1 max-w-2xl mx-auto'
          }`}
        >
          {(view === 'all' || view === 'feedback') && (
            <motion.div
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.4, delay: 0.05 }}
              className="flex flex-col"
            >
              <FeedbackStudioPanel user={user} />
            </motion.div>
          )}

          {(view === 'all' || view === 'support') && (
            <motion.div
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.4, delay: 0.12 }}
              className="flex flex-col"
            >
              <SupportTicketPanel user={user} />
            </motion.div>
          )}

          {(view === 'all' || view === 'chat') && (
            <motion.div
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.4, delay: 0.19 }}
              className="flex flex-col"
            >
              <LiveChatPanel mode="assistant" user={user} />
            </motion.div>
          )}
        </div>
      </main>

      <Footer />
    </div>
  );
}
