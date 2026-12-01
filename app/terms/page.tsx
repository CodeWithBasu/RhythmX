import React from 'react';
import Link from 'next/link';

const TERMS_SECTIONS = [
  {
    title: '1. Acceptance of Terms',
    body: 'By accessing or using RhythmX, creating an account, joining a Party Sync session, or uploading audio tracks, you agree to be bound by these Terms & Conditions and our Privacy Policy. If you do not agree with any part of these terms, please discontinue use of the service.',
  },
  {
    title: '2. Platform Use & Party Sync',
    body: 'RhythmX provides real-time audio visualization, spatial audio controls, lyrics lookup, and synchronized multi-device listening rooms ("Party Sync"). When hosting or joining a party room via a shared link, you are responsible for keeping room links limited to people you intend to listen with.',
  },
  {
    title: '3. User-Uploaded Content & Licensing',
    body: 'You retain ownership of any audio files, artwork, or metadata you upload to RhythmX. By uploading content, you confirm that you own the necessary rights or have permission to store and stream that media through the platform, and you agree not to upload unlawful, harmful, or infringing material.',
  },
  {
    title: '4. Accounts & Security',
    body: 'You are responsible for maintaining the confidentiality of your account credentials. We reserve the right to suspend accounts or remove tracks that violate these terms, abuse API endpoints, or disrupt playback reliability for other listeners.',
  },
  {
    title: '5. Third-Party Integrations',
    body: 'RhythmX relies on third-party infrastructure to deliver media storage, real-time synchronization, authentication, album artwork, and synced lyrics (including Firebase, MongoDB, Pusher, Cloudinary/Cloudflare R2, LRCLIB, and iTunes Search). Service availability may occasionally depend on those upstream providers.',
  },
  {
    title: '6. Limitation of Liability',
    body: 'RhythmX is provided on an "as is" and "as available" basis without warranties of any kind. To the maximum extent permitted by law, RhythmX and its contributors shall not be liable for indirect, incidental, or consequential damages resulting from interrupted streams, lost playlists, or third-party service outages.',
  },
  {
    title: '7. Updates & Contact',
    body: 'We may revise these Terms & Conditions as RhythmX evolves. Material changes take effect once published on this page. Questions about these terms can be sent via email to basudevmuna111@gmail.com or through our GitHub repository.',
  },
];

export default function TermsPage() {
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
            <Link href="/privacy" className="text-rose-300 hover:text-rose-200 transition-colors">
              Privacy Policy
            </Link>
          </div>
        </div>

        <header className="mb-12 sm:mb-16">
          <p className="text-rose-300/90 text-xs font-semibold uppercase tracking-[0.25em] mb-3">
            Legal Documentation
          </p>
          <h1 className="text-4xl sm:text-6xl font-black tracking-tight mb-4 bg-clip-text text-transparent bg-gradient-to-r from-white via-white to-rose-200/70">
            TERMS &amp; <span className="text-[#ff4d6d]">CONDITIONS</span>
          </h1>
          <p className="text-white/50 text-xs sm:text-sm uppercase tracking-[0.2em]">
            Last Updated: December 1, 2026
          </p>
        </header>

        <div className="space-y-5">
          {TERMS_SECTIONS.map((section) => (
            <section
              key={section.title}
              className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/12 shadow-[0_12px_36px_rgba(0,0,0,0.25)]"
            >
              <h2 className="text-lg sm:text-xl font-bold text-white mb-2.5 flex items-center gap-3">
                <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
                {section.title}
              </h2>
              <p className="text-white/75 text-sm sm:text-base leading-relaxed">
                {section.body}
              </p>
            </section>
          ))}
        </div>

        <footer className="mt-16 pt-8 border-t border-white/10 flex flex-col sm:flex-row items-center justify-between gap-4 text-white/40 text-xs uppercase tracking-widest">
          <span>&copy; 2026 RhythmX Visualizer</span>
          <div className="flex items-center gap-6">
            <Link href="/privacy" className="hover:text-white transition-colors">
              Privacy Policy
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
