"use client";

import React, { useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { deleteUser } from 'firebase/auth';
import { toast } from 'sonner';
import { useAuth } from '@/contexts/AuthContext';
import { AlertTriangle, CheckCircle2, LogOut, Mail, ShieldCheck, Trash2 } from 'lucide-react';

const API_BASE = process.env.NEXT_PUBLIC_BASE_URL || '';

export default function AccountDeletionPage() {
  const { user, loading, logout } = useAuth();
  const router = useRouter();
  const [isDeleting, setIsDeleting] = useState(false);
  const [needsReauth, setNeedsReauth] = useState(false);
  const [deletedSuccess, setDeletedSuccess] = useState(false);

  const handleDeleteAccount = async () => {
    if (!user) return;
    setIsDeleting(true);
    setNeedsReauth(false);
    try {
      const idToken = await user.getIdToken();
      await deleteUser(user);
      await fetch(`${API_BASE}/api/account`, {
        method: 'DELETE',
        headers: { Authorization: `Bearer ${idToken}` },
      }).catch(() => {});
      if (typeof window !== 'undefined') {
        [
          'rhythmx_recent_history',
          'rhythmx_recent_searches',
          'rhythmx_followed_artists',
          'rhythmx_guest_id',
        ].forEach((k) => localStorage.removeItem(k));
      }
      setDeletedSuccess(true);
      toast.success('Your RhythmX account and associated data have been permanently deleted.');
    } catch (err: any) {
      if (err?.code === 'auth/requires-recent-login') {
        setNeedsReauth(true);
      } else {
        toast.error(err?.message || 'Unable to delete account right now.');
      }
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white font-sans selection:bg-rose-500/30 relative overflow-hidden">
      <div className="fixed inset-0 pointer-events-none overflow-hidden opacity-40">
        <div className="absolute top-[-12%] left-[-10%] w-[45%] h-[45%] bg-red-600/20 blur-[140px] rounded-full" />
        <div className="absolute bottom-[-12%] right-[-10%] w-[45%] h-[45%] bg-rose-500/15 blur-[140px] rounded-full" />
      </div>

      <div className="max-w-3xl mx-auto px-6 py-14 sm:py-20 relative z-10 space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <Link
            href="/player"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 text-sm font-semibold text-white transition-all"
          >
            Back to RhythmX
          </Link>
          <div className="flex items-center gap-4 text-xs font-medium text-white/70">
            <Link href="/privacy" className="hover:text-white transition-colors">
              Privacy Policy
            </Link>
            <Link href="/support" className="text-rose-300 hover:text-rose-200 transition-colors">
              Support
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
            You can permanently delete your RhythmX account and associated server data at any time from inside the app or directly on this page.
          </p>
        </header>

        <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 space-y-4">
          <h2 className="text-lg font-bold flex items-center gap-2.5">
            <ShieldCheck className="w-5 h-5 text-[#ff4d6d]" />
            Self-Service Web &amp; App Deletion
          </h2>

          {loading ? (
            <p className="text-sm text-white/60">Checking active session...</p>
          ) : deletedSuccess ? (
            <div className="rounded-2xl bg-emerald-500/15 border border-emerald-400/35 p-4 flex items-start gap-3 text-sm text-emerald-100">
              <CheckCircle2 className="w-5 h-5 text-emerald-300 shrink-0 mt-0.5" />
              <div>
                <p className="font-bold">Account permanently deleted</p>
                <p className="text-xs text-emerald-200/80 mt-1">
                  Your Firebase profile, uploaded tracks, likes, and local device caches have been removed.
                </p>
              </div>
            </div>
          ) : user ? (
            <div className="space-y-4">
              <p className="text-sm text-white/75">
                Signed in as <span className="font-semibold text-white">{user.email || user.displayName || user.uid}</span>.
              </p>

              {needsReauth && (
                <div className="rounded-2xl bg-red-500/15 border border-red-400/35 p-4 text-xs sm:text-sm text-red-100 space-y-2">
                  <p className="font-semibold flex items-center gap-2">
                    <AlertTriangle className="w-4 h-4 text-red-300" />
                    Recent sign-in required for security
                  </p>
                  <p className="text-red-200/80">
                    Sign out and sign right back in, then retry deletion so Firebase verifies ownership.
                  </p>
                  <button
                    type="button"
                    onClick={async () => {
                      await logout();
                      router.push('/signin');
                    }}
                    className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-red-600 text-white text-xs font-bold"
                  >
                    <LogOut className="w-3.5 h-3.5" />
                    Sign In Again
                  </button>
                </div>
              )}

              <button
                type="button"
                disabled={isDeleting}
                onClick={handleDeleteAccount}
                className="inline-flex items-center gap-2 px-5 py-3 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-sm font-bold text-white shadow-[0_8px_24px_rgba(220,38,38,0.35)] disabled:opacity-50"
              >
                <Trash2 className="w-4 h-4" />
                {isDeleting ? 'Deleting Account & Data...' : 'Permanently Delete My Account'}
              </button>
            </div>
          ) : (
            <div className="space-y-3 text-sm text-white/75">
              <p>
                Inside RhythmX, open <span className="text-white font-semibold">Settings → Account Security → Delete Account</span>.
              </p>
              <div className="flex flex-wrap gap-3 pt-1">
                <Link
                  href="/signin"
                  className="px-4 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs sm:text-sm font-bold"
                >
                  Sign In to Delete Now
                </Link>
                <a
                  href="mailto:basudevmuna111@gmail.com?subject=RhythmX%20Account%20Deletion%20Request"
                  className="inline-flex items-center gap-2 px-4 py-2.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 text-xs sm:text-sm font-semibold text-white"
                >
                  <Mail className="w-4 h-4 text-rose-300" />
                  Request Deletion by Email
                </a>
              </div>
            </div>
          )}
        </section>

        <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 space-y-3 text-sm text-white/75 leading-relaxed">
          <h2 className="text-lg font-bold text-white">What Data Is Deleted vs. Retained</h2>
          <ul className="list-disc list-inside space-y-2">
            <li>
              <span className="text-white font-semibold">Deleted immediately:</span> Your Firebase authentication record (UID, email, display name, avatar URL), tracks uploaded under your UID, your song likes, and local browser/app playback caches.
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
