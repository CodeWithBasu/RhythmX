import React from 'react';
import Link from 'next/link';

const PRIVACY_PROVIDERS = [
  {
    name: 'Firebase Auth',
    detail: 'Secures user sign-in, profile avatars, and verified API tokens.',
  },
  {
    name: 'Cloudinary & Cloudflare R2',
    detail: 'Handles uploaded audio files and album artwork storage/streaming.',
  },
  {
    name: 'Pusher',
    detail: 'Powers real-time Party Sync playback updates and live reactions.',
  },
  {
    name: 'MongoDB',
    detail: 'Stores library metadata, party rooms, song likes, and contact messages.',
  },
  {
    name: 'LRCLIB & iTunes Search',
    detail: 'Fetches public synchronized lyrics and fallback track artwork.',
  },
  {
    name: 'Google Analytics',
    detail: 'Measures aggregate web traffic and feature reliability (measurement ID G-WZCBC7DNZ3).',
  },
];

export default function PrivacyPolicy() {
  return (
    <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white font-sans selection:bg-rose-500/30 relative overflow-hidden">
      {/* Ambient Background Blurs */}
      <div className="fixed inset-0 pointer-events-none overflow-hidden opacity-40">
        <div className="absolute top-[-12%] left-[-10%] w-[45%] h-[45%] bg-red-600/20 blur-[140px] rounded-full" />
        <div className="absolute bottom-[-12%] right-[-10%] w-[45%] h-[45%] bg-rose-500/15 blur-[140px] rounded-full" />
      </div>

      <div className="max-w-4xl mx-auto px-6 py-14 sm:py-20 relative z-10">
        <div className="flex flex-wrap items-center justify-between gap-4 mb-12">
          <Link
            href="/player"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 text-sm font-semibold text-white transition-all group"
          >
            <svg
              className="w-4 h-4 transform group-hover:-translate-x-0.5 transition-transform"
              fill="none"
              viewBox="0 0 24 24"
              stroke="currentColor"
            >
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 19l-7-7 7-7" />
            </svg>
            Back to RhythmX
          </Link>

          <div className="flex items-center gap-3 text-xs font-medium text-white/70">
            <Link href="/" className="hover:text-white transition-colors">
              Home
            </Link>
            <span className="text-white/25">•</span>
            <Link href="/terms" className="text-rose-300 hover:text-rose-200 transition-colors">
              Terms &amp; Conditions
            </Link>
          </div>
        </div>

        <header className="mb-12 sm:mb-16">
          <p className="text-rose-300/90 text-xs font-semibold uppercase tracking-[0.25em] mb-3">
            Legal Documentation
          </p>
          <h1 className="text-4xl sm:text-6xl font-black tracking-tight mb-4 bg-clip-text text-transparent bg-gradient-to-r from-white via-white to-rose-200/70">
            PRIVACY <span className="text-[#ff4d6d]">POLICY</span>
          </h1>
          <p className="text-white/50 text-xs sm:text-sm uppercase tracking-[0.2em]">
            Last Updated: December 1, 2026
          </p>
        </header>

        <div className="space-y-5">
          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/12 shadow-[0_12px_36px_rgba(0,0,0,0.25)]">
            <h2 className="text-lg sm:text-xl font-bold text-white mb-2.5 flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              Introduction
            </h2>
            <p className="text-white/75 text-sm sm:text-base leading-relaxed">
              Welcome to RhythmX. Your privacy is important to us. This policy explains what information we store and process to power audio streaming, visualizers, preferences, and Party Sync rooms.
            </p>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/12 shadow-[0_12px_36px_rgba(0,0,0,0.25)]">
            <h2 className="text-lg sm:text-xl font-bold text-white mb-3 flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              Information We Collect
            </h2>
            <p className="text-white/75 text-sm sm:text-base mb-3">
              We collect only the minimum data needed to operate RhythmX:
            </p>
            <ul className="list-disc list-inside space-y-2 text-white/75 text-sm sm:text-base">
              <li>
                <span className="text-white font-semibold">Account Information:</span> Display name, email address, and profile picture provided when signing in.
              </li>
              <li>
                <span className="text-white font-semibold">Audio &amp; Metadata:</span> Track titles, artists, durations, categories, and media URLs uploaded to the library.
              </li>
              <li>
                <span className="text-white font-semibold">Listening State &amp; Likes:</span> Liked tracks (or anonymous guest identifier when not signed in), Party Sync state, and local browser playback preferences.
              </li>
            </ul>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/12 shadow-[0_12px_36px_rgba(0,0,0,0.25)]">
            <h2 className="text-lg sm:text-xl font-bold text-white mb-4 flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              Infrastructure &amp; Third-Party Services
            </h2>
            <div className="grid sm:grid-cols-2 gap-3.5">
              {PRIVACY_PROVIDERS.map((provider) => (
                <div
                  key={provider.name}
                  className="p-4 rounded-2xl bg-white/[0.05] border border-white/10"
                >
                  <h3 className="font-bold text-white text-sm mb-1">{provider.name}</h3>
                  <p className="text-white/65 text-xs sm:text-sm leading-relaxed">{provider.detail}</p>
                </div>
              ))}
            </div>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/12 shadow-[0_12px_36px_rgba(0,0,0,0.25)]">
            <h2 className="text-lg sm:text-xl font-bold text-white mb-2.5 flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              Data Security &amp; Contact
            </h2>
            <p className="text-white/75 text-sm sm:text-base leading-relaxed">
              We do not sell personal data to third parties. Authenticated endpoints verify Firebase tokens and administrative actions are protected server-side. You can manage your profile or delete your account anytime in{' '}
              <Link href="/settings" className="text-rose-300 underline underline-offset-2 hover:text-rose-200">
                Settings
              </Link>{' '}
              or via our web{' '}
              <Link href="/account-deletion" className="text-rose-300 underline underline-offset-2 hover:text-rose-200">
                Account &amp; Data Deletion page
              </Link>
              , or contact us at{' '}
              <a href="mailto:basudevmuna111@gmail.com" className="text-rose-300 underline underline-offset-2 hover:text-rose-200">
                basudevmuna111@gmail.com
              </a>
              .
            </p>
          </section>
        </div>

        <footer className="mt-16 pt-8 border-t border-white/10 flex flex-col sm:flex-row items-center justify-between gap-4 text-white/40 text-xs uppercase tracking-widest">
          <span>&copy; 2026 RhythmX Visualizer</span>
          <div className="flex items-center gap-6">
            <Link href="/terms" className="hover:text-white transition-colors">
              Terms &amp; Conditions
            </Link>
            <Link href="/player" className="hover:text-white transition-colors">
              Launch Player
            </Link>
          </div>
        </footer>
      </div>
    </div>
  );
}
