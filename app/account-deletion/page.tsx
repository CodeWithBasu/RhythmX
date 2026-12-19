import Link from 'next/link';
import type { Metadata } from 'next';
import { Mail, ShieldCheck } from 'lucide-react';

export const metadata: Metadata = {
  title: 'Delete Account & Data · RhythmX',
  description:
    'Instructions to permanently delete your RhythmX Android account and associated server data.',
};

export default function AccountDeletionPage() {
  return (
    <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white font-sans selection:bg-rose-500/30 relative overflow-hidden">
      <div className="max-w-3xl mx-auto px-6 py-14 sm:py-20 relative z-10 space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <Link
            href="/"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 text-sm font-semibold text-white transition-all"
          >
            Back to RhythmX
          </Link>
          <div className="flex items-center gap-4 text-xs font-medium text-white/70">
            <Link href="/privacy" className="hover:text-white transition-colors">
              Privacy Policy
            </Link>
            <Link href="/terms" className="hover:text-white transition-colors">
              Terms
            </Link>
          </div>
        </div>

        <header className="space-y-3">
          <p className="text-rose-300/90 text-xs font-semibold uppercase tracking-[0.25em]">
            Google Play Data Safety &amp; Account Control
          </p>
          <h1 className="text-3xl sm:text-5xl font-black tracking-tight">
            Delete Account <span className="text-[#ff4d6d]">&amp; Data</span>
          </h1>
          <p className="text-white/70 text-sm sm:text-base leading-relaxed">
            You can permanently delete your RhythmX account and associated server data directly inside the Android app or by email request below.
          </p>
        </header>

        <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 space-y-4 text-sm text-white/75 leading-relaxed">
          <h2 className="text-lg font-bold text-white flex items-center gap-2.5">
            <ShieldCheck className="w-5 h-5 text-[#ff4d6d]" />
            In-App &amp; Email Deletion
          </h2>
          <p>
            Inside the RhythmX Android app, open{' '}
            <span className="text-white font-semibold">Settings → Account Security → Delete Account</span>{' '}
            to immediately delete your account and associated server data.
          </p>
          <div className="pt-1">
            <a
              href="mailto:basudevmuna111@gmail.com?subject=RhythmX%20Account%20Deletion%20Request"
              className="inline-flex items-center gap-2 px-4 py-2.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 text-xs sm:text-sm font-semibold text-white"
            >
              <Mail className="w-4 h-4 text-rose-300" />
              Request Deletion by Email
            </a>
          </div>
        </section>

        <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 space-y-3 text-sm text-white/75 leading-relaxed">
          <h2 className="text-lg font-bold text-white">What Data Is Deleted vs. Retained</h2>
          <ul className="list-disc list-inside space-y-2">
            <li>
              <span className="text-white font-semibold">Deleted immediately:</span> Your Firebase authentication record (UID, email, display name, avatar URL), tracks uploaded under your UID, your song likes, and local app playback caches.
            </li>
            <li>
              <span className="text-white font-semibold">Temporary / Legal Retention:</span> Ephemeral Party Sync rooms auto-expire within 24 hours; support emails sent to our team may be retained for up to 30 days for ticket resolution or purged immediately on email request to{' '}
              <a href="mailto:basudevmuna111@gmail.com" className="text-rose-300 underline">
                basudevmuna111@gmail.com
              </a>.
            </li>
          </ul>
        </section>
      </div>
    </div>
  );
}
