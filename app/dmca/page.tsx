'use client';

import React, { useState } from 'react';
import Link from 'next/link';
import { CheckCircle2, Mail, ShieldAlert } from 'lucide-react';
import { toast } from 'sonner';

export default function DmcaPage() {
  const [songId, setSongId] = useState('');
  const [reason, setReason] = useState('Copyright / DMCA Infringement');
  const [email, setEmail] = useState('');
  const [details, setDetails] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [submitted, setSubmitted] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!details.trim()) {
      toast.error('Please describe the track URL/title and ownership claim.');
      return;
    }
    setSubmitting(true);
    try {
      const res = await fetch('/api/report', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          songId: songId.trim() || undefined,
          reason,
          email: email.trim() || undefined,
          details: details.trim(),
        }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) {
        toast.error(data?.error || 'Could not submit report. Email basudevmuna111@gmail.com directly.');
        return;
      }
      setSubmitted(true);
      toast.success('Report logged cleanly. Our team will review and remove infringing items promptly.');
    } catch {
      toast.error('Network error submitting report.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#150409] bg-[radial-gradient(circle_at_20%_15%,_#4a0918_0%,_#18040a_48%,_#070407_100%)] text-white font-sans relative overflow-hidden">
      <div className="max-w-3xl mx-auto px-6 py-14 sm:py-20 space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <Link
            href="/player"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 text-sm font-semibold text-white transition-all"
          >
            &larr; Back to RhythmX
          </Link>
          <div className="flex items-center gap-4 text-xs font-medium text-white/70">
            <Link href="/privacy" className="hover:text-white transition-colors">Privacy Policy</Link>
            <Link href="/terms" className="text-rose-300 hover:text-rose-200 transition-colors">Terms of Service</Link>
          </div>
        </div>

        <header className="space-y-3">
          <p className="text-rose-300/90 text-xs font-semibold uppercase tracking-[0.25em]">
            Intellectual Property &amp; Google Play Compliance
          </p>
          <h1 className="text-3xl sm:text-5xl font-black tracking-tight">
            Copyright &amp; <span className="text-[#ff4d6d]">DMCA Takedown</span>
          </h1>
          <p className="text-white/70 text-sm sm:text-base leading-relaxed">
            RhythmX responds expeditiously to valid notices of copyright infringement. Repeat infringers are permanently banned and have their uploads purged from storage.
          </p>
        </header>

        <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] border border-white/12 space-y-3 text-sm text-white/75 leading-relaxed">
          <h2 className="text-lg font-bold text-white flex items-center gap-2.5">
            <ShieldAlert className="w-5 h-5 text-[#ff4d6d]" />
            Required Notice Information
          </h2>
          <ul className="list-disc list-inside space-y-1.5">
            <li>Identification of the copyrighted work claimed to have been infringed.</li>
            <li>Track title, RhythmX track ID, or URL of the allegedly infringing audio or artwork.</li>
            <li>Your full legal name, contact email address, and electronic statement of good-faith belief under penalty of perjury that the use is unauthorized.</li>
          </ul>
          <p className="pt-1">
            Designated Contact:{' '}
            <a href="mailto:basudevmuna111@gmail.com?subject=DMCA%20Takedown%20Notice" className="text-rose-300 underline inline-flex items-center gap-1">
              <Mail className="w-3.5 h-3.5" /> basudevmuna111@gmail.com
            </a>
          </p>
        </section>

        <section className="p-6 sm:p-7 rounded-3xl bg-white/[0.05] border border-white/12 space-y-4">
          <h2 className="text-lg font-bold text-white">Submit Takedown or Abuse Report</h2>
          {submitted ? (
            <div className="p-4 rounded-2xl bg-emerald-500/15 border border-emerald-400/30 flex items-start gap-3 text-sm text-emerald-100">
              <CheckCircle2 className="w-5 h-5 text-emerald-300 shrink-0 mt-0.5" />
              <div>
                <p className="font-bold">Report received</p>
                <p className="text-xs text-emerald-200/80 mt-1">Our team reviews reports promptly and will follow up if contact details were provided.</p>
              </div>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="space-y-4">
              <div className="grid sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs text-white/65 mb-1.5">Report Category</label>
                  <select
                    value={reason}
                    onChange={(e) => setReason(e.target.value)}
                    className="w-full rounded-xl bg-black/40 border border-white/15 px-3.5 py-2.5 text-sm text-white outline-none focus:border-rose-400"
                  >
                    <option value="Copyright / DMCA Infringement">Copyright / DMCA Infringement</option>
                    <option value="Unauthorized Re-upload">Unauthorized Re-upload</option>
                    <option value="Harmful or Abusive Content">Harmful or Abusive Content</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs text-white/65 mb-1.5">Contact Email</label>
                  <input
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="rights@label.com"
                    className="w-full rounded-xl bg-black/40 border border-white/15 px-3.5 py-2.5 text-sm text-white outline-none focus:border-rose-400"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs text-white/65 mb-1.5">Track ID (Optional 24-character ID)</label>
                <input
                  type="text"
                  value={songId}
                  onChange={(e) => setSongId(e.target.value)}
                  placeholder="6966..."
                  className="w-full rounded-xl bg-black/40 border border-white/15 px-3.5 py-2.5 text-sm text-white outline-none focus:border-rose-400 font-mono"
                />
              </div>
              <div>
                <label className="block text-xs text-white/65 mb-1.5">Track URL, Copyright Work &amp; Good-Faith Statement *</label>
                <textarea
                  rows={4}
                  value={details}
                  onChange={(e) => setDetails(e.target.value)}
                  required
                  placeholder="Include track title/URL and proof of ownership or authorized representation..."
                  className="w-full rounded-xl bg-black/40 border border-white/15 px-3.5 py-2.5 text-sm text-white outline-none focus:border-rose-400"
                />
              </div>
              <button
                type="submit"
                disabled={submitting}
                className="px-6 py-3 rounded-full bg-white text-[#0A090D] hover:bg-neutral-100 text-sm font-bold disabled:opacity-50 cursor-pointer"
              >
                {submitting ? 'Submitting...' : 'Submit Copyright / Abuse Report'}
              </button>
            </form>
          )}
        </section>
      </div>
    </div>
  );
}
