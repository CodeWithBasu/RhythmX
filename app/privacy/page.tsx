import React from 'react';
import Link from 'next/link';
import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: 'Privacy Policy · RhythmX',
  description:
    'RhythmX Privacy Policy & Google Play Data Safety disclosures covering account data, audio uploads, Listen Together sync, security controls, and deletion rights.',
};

const DATA_SAFETY_CATEGORIES = [
  {
    category: 'Account Information (When Signed In)',
    collected: 'Firebase User ID (UID), email address, display name, and optional profile photo URL.',
    purpose: 'Account authentication, profile display, track ownership enforcement, and cross-device sync.',
    retention: 'Retained until you delete your account in Settings or via /account-deletion.',
  },
  {
    category: 'User-Uploaded Media & Library Metadata',
    collected: 'Audio files, cover artwork, track titles, artist credits, language/mood tags, and duration.',
    purpose: 'Hosting and streaming tracks you upload to your library and RhythmX discovery.',
    retention: 'Retained while the track remains published; permanently deleted from MongoDB & R2 when removed.',
  },
  {
    category: 'Listening Activity & App Preferences',
    collected: 'Liked track IDs, saved/followed artists, anonymized signed guest identifier (when signed out), equalizer & visual settings, and temporary Listen Together room playback state.',
    purpose: 'Preserving likes/preferences, synchronizing Listen Together sessions, and personalizing Home mixes.',
    retention: 'Listen Together rooms auto-expire in 24 hours; local device data is encrypted/stored until cleared or uninstalled.',
  },
  {
    category: 'Security, Diagnostics & Network Metadata',
    collected: 'Transient IP-derived rate-limit buckets, HTTP error status diagnostics, and optional web traffic telemetry (Google Analytics).',
    purpose: 'Preventing spam, brute-force attacks, API floods, and maintaining service reliability.',
    retention: 'Rate-limit windows expire automatically via TTL within 1 to 15 minutes; not sold or used for ad targeting.',
  },
];

const PRIVACY_PROCESSORS = [
  {
    name: 'Google Firebase Authentication & Identity',
    detail: 'Verifies user sign-in sessions and cryptographically signed ID tokens.',
  },
  {
    name: 'MongoDB Atlas',
    detail: 'Stores track metadata, normalized like records, support messages, ephemeral party state, and TTL rate-limit buckets.',
  },
  {
    name: 'Cloudflare R2 & Cloudinary',
    detail: 'Stores and delivers user-uploaded audio streams and cover art over HTTPS.',
  },
  {
    name: 'Pusher Channels',
    detail: 'Delivers authorized real-time Listen Together playback synchronization and room chat/reactions.',
  },
  {
    name: 'Vercel Hosting & Edge Network',
    detail: 'Serves the web application, API endpoints, TLS encryption, and CDN edge caching.',
  },
  {
    name: 'Public Metadata APIs & Analytics',
    detail: 'LRCLIB, BetterLyrics, YouLy+, and iTunes Search provide public lyrics/artwork metadata; Google Analytics (G-WZCBC7DNZ3) measures aggregate web usage.',
  },
];

export default function PrivacyPolicy() {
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
            <Link href="/terms" className="text-rose-300 hover:text-rose-200 transition-colors">
              Terms of Service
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
            Legal &amp; Google Play Data Safety Compliance
          </p>
          <h1 className="text-4xl sm:text-6xl font-black tracking-tight mb-4 bg-clip-text text-transparent bg-gradient-to-r from-white via-white to-rose-200/75">
            PRIVACY <span className="text-[#ff4d6d]">POLICY</span>
          </h1>
          <p className="text-white/55 text-xs sm:text-sm uppercase tracking-[0.18em]">
            Effective Date: December 9, 2026 &bull; Controller: RhythmX (India)
          </p>
        </header>

        <div className="space-y-6">
          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] backdrop-blur-xl border border-white/12 space-y-3">
            <h2 className="text-lg sm:text-xl font-bold text-white flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              1. Overview &amp; Scope
            </h2>
            <p className="text-white/75 text-sm sm:text-base leading-relaxed">
              This Privacy Policy describes how <strong>RhythmX</strong> (&ldquo;we&rdquo;, &ldquo;our&rdquo;, or &ldquo;the Service&rdquo;) collects, processes, protects, and deletes personal data when you use the RhythmX Android application, the RhythmX web player (<code className="text-rose-200">https://rhythm-x.vercel.app</code>), or related Listen Together features. We do not sell, rent, or trade your personal information to data brokers or third-party advertisers.
            </p>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] backdrop-blur-xl border border-white/12 space-y-4">
            <h2 className="text-lg sm:text-xl font-bold text-white flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              2. Data We Collect &amp; Retention Schedule
            </h2>
            <div className="space-y-3">
              {DATA_SAFETY_CATEGORIES.map((item) => (
                <div key={item.category} className="p-4 rounded-2xl bg-black/25 border border-white/10 space-y-1.5">
                  <h3 className="text-sm sm:text-base font-bold text-white">{item.category}</h3>
                  <p className="text-xs sm:text-sm text-white/75"><span className="text-white font-semibold">Data:</span> {item.collected}</p>
                  <p className="text-xs sm:text-sm text-white/75"><span className="text-white font-semibold">Purpose:</span> {item.purpose}</p>
                  <p className="text-xs sm:text-sm text-rose-200/80"><span className="text-white font-semibold">Retention:</span> {item.retention}</p>
                </div>
              ))}
            </div>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] backdrop-blur-xl border border-white/12 space-y-4">
            <h2 className="text-lg sm:text-xl font-bold text-white flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              3. Infrastructure &amp; Third-Party Processors
            </h2>
            <p className="text-white/70 text-xs sm:text-sm">
              RhythmX transfers strictly necessary operational data to trusted service providers under encrypted connections:
            </p>
            <div className="grid sm:grid-cols-2 gap-3.5">
              {PRIVACY_PROCESSORS.map((provider) => (
                <div
                  key={provider.name}
                  className="p-4 rounded-2xl bg-black/25 border border-white/10"
                >
                  <h3 className="font-bold text-white text-sm mb-1">{provider.name}</h3>
                  <p className="text-white/65 text-xs sm:text-sm leading-relaxed">{provider.detail}</p>
                </div>
              ))}
            </div>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] backdrop-blur-xl border border-white/12 space-y-3">
            <h2 className="text-lg sm:text-xl font-bold text-white flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              4. Security Controls &amp; Permissions
            </h2>
            <ul className="list-disc list-inside space-y-2 text-white/75 text-sm sm:text-base leading-relaxed">
              <li><span className="text-white font-semibold">Encryption in Transit:</span> All Android and web network requests enforce HTTPS / TLS and secure WSS WebSockets (cleartext traffic disabled).</li>
              <li><span className="text-white font-semibold">Local Device Protection:</span> Sensitive guest/session identifiers on Android are stored using hardware-backed AES-256 <code className="text-rose-200">EncryptedSharedPreferences</code>.</li>
              <li><span className="text-white font-semibold">Device Permissions:</span> RhythmX requests notification permission (Android 13+, optional, for playback controls, update alerts, and periodic mood/trending reminders) and local audio/file picker access strictly when you choose to import or upload tracks. We do not access contacts, camera, microphone, or precise GPS location.</li>
            </ul>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] backdrop-blur-xl border border-white/12 space-y-3">
            <h2 className="text-lg sm:text-xl font-bold text-white flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              5. Children&apos;s Privacy (Age 13+)
            </h2>
            <p className="text-white/75 text-sm sm:text-base leading-relaxed">
              RhythmX is not directed to children under 13 years of age (or the minimum digital consent age required in your jurisdiction). We do not knowingly collect personal information from children under 13. If you believe a child under 13 has created an account or submitted personal data, contact us immediately at{' '}
              <a href="mailto:basudevmuna111@gmail.com" className="text-rose-300 underline hover:text-rose-200">
                basudevmuna111@gmail.com
              </a>{' '}
              for prompt removal.
            </p>
          </section>

          <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] backdrop-blur-xl border border-white/12 space-y-3">
            <h2 className="text-lg sm:text-xl font-bold text-white flex items-center gap-3">
              <span className="w-2 h-2 rounded-full bg-[#ff4d6d] shrink-0" />
              6. Your Rights, Deletion &amp; Contact
            </h2>
            <p className="text-white/75 text-sm sm:text-base leading-relaxed">
              Depending on your jurisdiction, you have the right to access, correct, export, or permanently delete your account data, or withdraw consent for optional notifications in Android Settings. You can delete your account and associated server tracks/likes instantly inside the app (<span className="text-white font-semibold">Settings &rarr; Account Security &rarr; Delete Account</span>) or on the web at our{' '}
              <Link href="/account-deletion" className="text-rose-300 underline underline-offset-2 hover:text-rose-200">
                Account &amp; Data Deletion page
              </Link>
              . For privacy inquiries or deletion assistance, email{' '}
              <a href="mailto:basudevmuna111@gmail.com" className="text-rose-300 underline underline-offset-2 hover:text-rose-200">
                basudevmuna111@gmail.com
              </a>{' '}
              (we respond within 7 business days).
            </p>
          </section>
        </div>

        <footer className="mt-16 pt-8 border-t border-white/10 flex flex-col sm:flex-row items-center justify-between gap-4 text-white/45 text-xs uppercase tracking-widest">
          <span>&copy; 2026 RhythmX</span>
          <div className="flex flex-wrap items-center gap-6">
            <Link href="/terms" className="hover:text-white transition-colors">
              Terms of Service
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
