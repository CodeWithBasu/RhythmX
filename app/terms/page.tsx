import React from 'react';
import Link from 'next/link';
import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: 'Terms & Conditions · RhythmX',
  description:
    'Terms of Service governing use of the RhythmX Android app, web player, user uploads, Listen Together sessions, acceptable use, and copyright compliance.',
};

const TERMS_SECTIONS = [
  {
    title: '1. Eligibility & Acceptance of Terms',
    body: 'By downloading, installing, accessing, or using the RhythmX Android application or web service (https://rhythm-x.vercel.app), creating an account, joining a Listen Together room, or uploading media, you confirm that you are at least 13 years old (or the applicable age of digital consent in your jurisdiction) and agree to these Terms & Conditions and our Privacy Policy.',
  },
  {
    title: '2. Accounts & Security Responsibilities',
    body: 'You are responsible for safeguarding your sign-in credentials and any devices logged into your RhythmX account. You must provide accurate registration details and notify us promptly at basudevmuna111@gmail.com if you suspect unauthorized access. We reserve the right to suspend or terminate accounts involved in unauthorized access, token forgery, or security abuse.',
  },
  {
    title: '3. Acceptable Use & Anti-Abuse Rules',
    body: 'You agree NOT to: (a) circumvent API authentication, host-only room controls, or rate limits; (b) perform automated scraping, denial-of-service floods, credential stuffing, or unauthorized probing against RhythmX APIs or storage buckets; (c) upload executable scripts, HTML/SVG disguises, malware, or files exceeding platform limits; or (d) disrupt Listen Together rooms shared with you.',
  },
  {
    title: '4. User-Uploaded Content & Licensing Warranties',
    body: 'You retain ownership rights to original audio tracks, cover art, and metadata you upload to RhythmX. By uploading or publishing content, you represent and warrant that you own all necessary copyrights, master/publishing permissions, and licenses to store, process, and stream that content via RhythmX without infringing third-party intellectual property rights. You grant RhythmX a limited, non-exclusive, revocable license strictly to host, cache, display, and stream your uploaded media until removed or deleted.',
  },
  {
    title: '5. Copyright & DMCA Takedown Policy',
    body: 'RhythmX respects intellectual property rights and promptly removes content subject to valid copyright/DMCA takedown notices. Rightsholders or authorized agents can report suspected infringement via our Copyright & DMCA Takedown page (/dmca) or by emailing basudevmuna111@gmail.com. Repeat infringers are subject to permanent account and upload termination.',
  },
  {
    title: '6. Listen Together & Real-Time Features',
    body: 'Listen Together rooms create shareable temporary links synchronized across authorized room participants. Room hosts are responsible for controlling who receives invite links. Rooms automatically expire after inactivity, and hosts may end sessions at any time.',
  },
  {
    title: '7. Third-Party Services & Metadata',
    body: 'RhythmX integrates cloud storage, authentication, real-time messaging, and public metadata services (including Firebase Auth, MongoDB Atlas, Cloudflare R2, Cloudinary, Pusher, LRCLIB, and iTunes Search). RhythmX does not guarantee uninterrupted uptime or accuracy of third-party upstream metadata or synced lyrics.',
  },
  {
    title: '8. Disclaimers & Limitation of Liability',
    body: 'THE SERVICE IS PROVIDED ON AN "AS IS" AND "AS AVAILABLE" BASIS WITHOUT WARRANTIES OF ANY KIND, EXPRESS OR IMPLIED. TO THE MAXIMUM EXTENT PERMITTED BY APPLICABLE LAW, RHYTHMX AND ITS DEVELOPERS SHALL NOT BE LIABLE FOR INDIRECT, INCIDENTAL, SPECIAL, CONSEQUENTIAL, OR PUNITIVE DAMAGES, LOST DATA, OR SERVICE INTERRUPTIONS ARISING FROM YOUR USE OF OR INABILITY TO USE THE SERVICE.',
  },
  {
    title: '9. Indemnification & Governing Law',
    body: 'You agree to indemnify and hold harmless RhythmX and its maintainers from claims, damages, or legal costs arising from content you upload or your violation of these Terms or applicable law. These Terms are governed by the laws of India, without regard to conflict-of-law principles.',
  },
  {
    title: '10. Changes & Contact',
    body: 'We may update these Terms from time to time; updated versions take effect when published on this page with an updated effective date. Questions or legal notices may be directed to basudevmuna111@gmail.com.',
  },
];

export default function TermsPage() {
  return (
    <div className="min-h-screen bg-[#150409] bg-[radial-gradient(circle_at_20%_15%,_#4a0918_0%,_#18040a_48%,_#070407_100%)] text-white font-sans selection:bg-rose-500/30 relative overflow-hidden">
      <div className="max-w-4xl mx-auto px-6 py-14 sm:py-20 relative z-10">
        <div className="flex flex-wrap items-center justify-between gap-4 mb-12">
          <Link
            href="/player"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 text-sm font-semibold text-white transition-all"
          >
            &larr; Back to RhythmX
          </Link>

          <div className="flex flex-wrap items-center gap-3 text-xs font-medium text-white/70">
            <Link href="/" className="hover:text-white transition-colors">
              Home
            </Link>
            <span className="text-white/25">&bull;</span>
            <Link href="/privacy" className="text-rose-300 hover:text-rose-200 transition-colors">
              Privacy Policy
            </Link>
            <span className="text-white/25">&bull;</span>
            <Link href="/dmca" className="hover:text-white transition-colors">
              Copyright &amp; DMCA
            </Link>
            <span className="text-white/25">&bull;</span>
            <Link href="/account-deletion" className="hover:text-white transition-colors">
              Delete Account
            </Link>
          </div>
        </div>

        <header className="mb-12 sm:mb-14">
          <p className="text-rose-300/90 text-xs font-semibold uppercase tracking-[0.25em] mb-3">
            Legal Documentation
          </p>
          <h1 className="text-4xl sm:text-6xl font-black tracking-tight mb-4 bg-clip-text text-transparent bg-gradient-to-r from-white via-white to-rose-200/75">
            TERMS &amp; <span className="text-[#ff4d6d]">CONDITIONS</span>
          </h1>
          <p className="text-white/55 text-xs sm:text-sm uppercase tracking-[0.18em]">
            Effective Date: December 9, 2026 &bull; RhythmX (India)
          </p>
        </header>

        <div className="space-y-5">
          {TERMS_SECTIONS.map((section) => (
            <section
              key={section.title}
              className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] backdrop-blur-xl border border-white/12"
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

        <footer className="mt-16 pt-8 border-t border-white/10 flex flex-col sm:flex-row items-center justify-between gap-4 text-white/45 text-xs uppercase tracking-widest">
          <span>&copy; 2026 RhythmX</span>
          <div className="flex flex-wrap items-center gap-6">
            <Link href="/privacy" className="hover:text-white transition-colors">
              Privacy Policy
            </Link>
            <Link href="/dmca" className="hover:text-white transition-colors">
              DMCA &amp; Copyright
            </Link>
            <Link href="/account-deletion" className="hover:text-white transition-colors">
              Account Deletion
            </Link>
          </div>
        </footer>
      </div>
    </div>
  );
}
