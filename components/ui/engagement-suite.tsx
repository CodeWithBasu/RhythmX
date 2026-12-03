'use client';

import React, { useEffect, useMemo, useRef, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import Link from 'next/link';
import {
  Activity,
  ArrowUpRight,
  Bot,
  CheckCircle2,
  ChevronDown,
  Github,
  Headphones,
  LifeBuoy,
  Mail,
  MessageSquare,
  Send,
  Sparkles,
  ThumbsUp,
  Users,
} from 'lucide-react';
import { toast } from 'sonner';

const API_BASE = process.env.NEXT_PUBLIC_BASE_URL || '';

export interface ChatMessageItem {
  id: string;
  sender: 'user' | 'assistant' | 'peer';
  author: string;
  text: string;
  time: string;
}

interface EngagementUser {
  displayName?: string | null;
  email?: string | null;
}

type SuiteTabId = 'feedback' | 'support' | 'chat';

const FEEDBACK_RATINGS = [
  { score: 5, emoji: '🔥', label: 'Unreal' },
  { score: 4, emoji: '✨', label: 'Smooth' },
  { score: 3, emoji: '👍', label: 'Solid' },
  { score: 2, emoji: '🎧', label: 'Okay' },
  { score: 1, emoji: '🛠️', label: 'Fix' },
];

const FEEDBACK_TOPICS = [
  '120fps Visualizer',
  '8D Spatial Audio',
  'Synced Lyrics',
  'Party Sync',
  'Matte Glass UI',
  'Offline ID3 Studio',
];

const SENTIMENT_BREAKDOWN = [
  { label: 'Visualizer Responsiveness', pct: 98, grad: 'from-rose-500 to-amber-400' },
  { label: 'Matte Glass Aesthetics', pct: 96, grad: 'from-fuchsia-500 to-rose-500' },
  { label: '8D & Audio Clarity', pct: 95, grad: 'from-emerald-400 to-cyan-400' },
];

const FAQ_ITEMS = [
  {
    id: '8d-audio',
    category: 'Audio & 8D',
    q: 'How does 8D Spatial Audio work on tracks?',
    a: 'Tap "8D AUDIO" in the expanded player controls. RhythmX routes your track through a live StereoPannerNode inside the Web Audio graph, smoothly orbiting stereo balance left and right in real time without audio dropouts.',
  },
  {
    id: 'party-sync',
    category: 'Party Sync',
    q: 'How do I listen in sync with friends across devices?',
    a: 'Start playing any cloud track, open Menu -> Party Sync, and click "Host a New Party". Copy the generated invite link and send it to friends — latency compensation keeps playback aligned across devices.',
  },
  {
    id: 'offline-id3',
    category: 'Uploads & ID3',
    q: 'Can I play or upload local MP3/FLAC files offline?',
    a: 'Yes. Open Library or Create in the bottom navigation dock to drag and drop MP3, WAV, M4A, or FLAC files. RhythmX automatically extracts embedded ID3 titles, artists, and album cover art right in your browser.',
  },
  {
    id: 'shortcuts',
    category: 'Audio & 8D',
    q: 'What keyboard shortcuts are available in the Web Player?',
    a: 'Press Space to Play/Pause, "/" to jump straight to Search, "M" to Mute/Unmute, Left/Right arrows to seek 5s (hold Shift + Arrow for Previous/Next track), and Escape to close overlays.',
  },
];

const SUPPORT_CATEGORIES = ['Audio & Visualizer', 'Party Sync', 'Track Request', 'Bug Report'];

const ASSISTANT_PROMPTS = [
  'How does 8D audio work?',
  'Party Sync setup guide',
  'Keyboard shortcuts',
  'Visualizer themes',
];

function getAssistantReply(rawText: string): string {
  const q = rawText.toLowerCase();
  if (q.includes('8d') || q.includes('spatial')) {
    return 'Expand any track on /player and tap "8D AUDIO" to activate real-time stereo orbital panning — you can even toggle Speed (0.85x / 1x / 1.25x) right beside it!';
  }
  if (q.includes('party') || q.includes('sync') || q.includes('friend')) {
    return 'In /player, open Menu -> Party Sync and click "Host a New Party". Share the invite URL and adjust the millisecond Sync Offset slider if needed.';
  }
  if (q.includes('shortcut') || q.includes('key')) {
    return 'Player shortcuts: Space (Play/Pause), "/" (Search), "M" (Mute), Left/Right (±5s seek), Shift+Left/Right (Skip track), and Esc (Minimize/Back).';
  }
  if (q.includes('theme') || q.includes('visual') || q.includes('equalizer')) {
    return 'You can switch between Neon, Synthwave, Matrix, and Ocean palettes in real time right below the visualizer bars on /player!';
  }
  if (q.includes('upload') || q.includes('local') || q.includes('mp3')) {
    return 'Head to Create or Library -> Drag-and-Drop Audio Studio to load local MP3/WAV/FLAC tracks with automatic ID3 artwork parsing or publish them to your cloud library.';
  }
  return 'Got it! Our Sonic Studio team monitors requests daily. You can explore /player, use the Support tab to log a priority ticket, or try our Party Sync rooms anytime.';
}

async function submitContactPayload(payload: { name: string; email: string; message: string }) {
  const res = await fetch(`${API_BASE}/api/contact`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data?.error || 'Could not submit your request.');
  }
  return data;
}

/**
 * Feedback6-inspired interactive listener feedback & sentiment telemetry card.
 */
export function FeedbackStudioPanel({ user }: { user?: EngagementUser | null }) {
  const [rating, setRating] = useState(5);
  const [selectedTags, setSelectedTags] = useState<string[]>(['120fps Visualizer']);
  const [name, setName] = useState(user?.displayName || '');
  const [email, setEmail] = useState(user?.email || '');
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [submittedCount, setSubmittedCount] = useState(0);

  useEffect(() => {
    if (user?.displayName && !name) setName(user.displayName);
    if (user?.email && !email) setEmail(user.email);
  }, [user?.displayName, user?.email, name, email]);

  const toggleTag = (tag: string) => {
    setSelectedTags((prev) =>
      prev.includes(tag) ? prev.filter((t) => t !== tag) : [...prev, tag]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!comment.trim()) return;
    setSubmitting(true);
    try {
      const tagText = selectedTags.length > 0 ? selectedTags.join(', ') : 'General';
      await submitContactPayload({
        name: name.trim() || 'RhythmX Listener',
        email: email.trim() || 'listener@rhythmx.app',
        message: `[Feedback6 | ${rating}/5 ★ | ${tagText}] ${comment.trim()}`,
      });
      setSubmittedCount((c) => c + 1);
      setComment('');
      toast.success('Feedback saved! Thank you for tuning RhythmX.');
    } catch (err: any) {
      toast.error(err?.message || 'Unable to send feedback.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 p-5 sm:p-6 shadow-[0_24px_60px_rgba(0,0,0,0.45)] flex flex-col gap-5 relative overflow-hidden">
      <div className="pointer-events-none absolute -top-20 -right-16 w-56 h-56 rounded-full bg-rose-500/20 blur-3xl" />

      <div className="flex items-start justify-between gap-3 relative z-10">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-2xl bg-gradient-to-br from-rose-500/30 to-amber-500/20 border border-rose-400/35 flex items-center justify-center text-rose-300">
            <ThumbsUp className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base sm:text-lg font-bold text-white leading-tight">Listener Feedback</h3>
            <p className="text-xs text-white/55">Rate the visualizer, 8D spatial mix &amp; glass UI</p>
          </div>
        </div>
        <span className="px-2.5 py-1 rounded-full bg-emerald-500/15 border border-emerald-400/30 text-emerald-300 text-[10px] font-bold flex items-center gap-1.5 shrink-0">
          <Activity className="w-3 h-3 animate-pulse" />
          4.9 ★ Avg
        </span>
      </div>

      {/* Animated Sentiment Breakdown Bars */}
      <div className="rounded-2xl bg-black/30 border border-white/10 p-4 space-y-2.5 relative z-10">
        {SENTIMENT_BREAKDOWN.map((item, idx) => (
          <div key={item.label} className="space-y-1">
            <div className="flex justify-between text-[11px]">
              <span className="text-white/75 font-medium">{item.label}</span>
              <span className="text-white font-bold tabular-nums">{item.pct}%</span>
            </div>
            <div className="h-1.5 w-full rounded-full bg-white/10 overflow-hidden">
              <motion.div
                initial={{ scaleX: 0 }}
                animate={{ scaleX: item.pct / 100 }}
                transition={{ duration: 0.75, delay: idx * 0.12, ease: [0.22, 1, 0.36, 1] }}
                style={{ originX: 0 }}
                className={`h-full w-full rounded-full bg-gradient-to-r ${item.grad}`}
              />
            </div>
          </div>
        ))}
      </div>

      {submittedCount > 0 ? (
        <motion.div
          initial={{ opacity: 0, scale: 0.92 }}
          animate={{ opacity: 1, scale: 1 }}
          className="rounded-2xl bg-emerald-500/10 border border-emerald-400/30 p-5 text-center space-y-2.5 relative z-10"
        >
          <motion.div
            initial={{ scale: 0 }}
            animate={{ scale: [0, 1.2, 1] }}
            transition={{ duration: 0.45 }}
          >
            <CheckCircle2 className="w-9 h-9 text-emerald-400 mx-auto" />
          </motion.div>
          <p className="text-sm font-bold text-white">Thanks for your {rating}/5 ★ rating!</p>
          <p className="text-xs text-white/60">Your sonic pulse feedback was recorded successfully.</p>
          <button
            type="button"
            onClick={() => setSubmittedCount(0)}
            className="mt-1 px-4 py-1.5 rounded-full bg-white/10 hover:bg-white/20 text-xs font-semibold text-white transition-colors cursor-pointer"
          >
            Send Another Note
          </button>
        </motion.div>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-4 relative z-10">
          {/* Interactive Rating Selector */}
          <div className="grid grid-cols-5 gap-1.5">
            {FEEDBACK_RATINGS.map((item) => {
              const active = rating === item.score;
              return (
                <button
                  key={item.score}
                  type="button"
                  onClick={() => setRating(item.score)}
                  className={`relative py-2 rounded-2xl border flex flex-col items-center gap-0.5 transition-colors cursor-pointer ${
                    active ? 'border-rose-400/60 text-white' : 'bg-white/[0.04] border-white/10 text-white/60 hover:bg-white/[0.1]'
                  }`}
                >
                  {active && (
                    <motion.span
                      layoutId="feedback-rating-pill"
                      transition={{ type: 'spring', stiffness: 360, damping: 28 }}
                      className="absolute inset-0 rounded-2xl bg-gradient-to-b from-rose-500/30 to-red-600/25 -z-10 shadow-[0_0_20px_rgba(244,63,94,0.3)]"
                    />
                  )}
                  <motion.span
                    animate={{ scale: active ? 1.18 : 1 }}
                    transition={{ type: 'spring', stiffness: 400, damping: 18 }}
                    className="text-base leading-none"
                  >
                    {item.emoji}
                  </motion.span>
                  <span className="text-[10px] font-bold">{item.label}</span>
                </button>
              );
            })}
          </div>

          {/* Highlight Tags */}
          <div className="flex flex-wrap gap-1.5">
            {FEEDBACK_TOPICS.map((tag) => {
              const selected = selectedTags.includes(tag);
              return (
                <motion.button
                  key={tag}
                  type="button"
                  whileTap={{ scale: 0.94 }}
                  onClick={() => toggleTag(tag)}
                  className={`px-2.5 py-1 rounded-full text-[11px] font-semibold border transition-all cursor-pointer ${
                    selected
                      ? 'bg-rose-500/25 border-rose-400/50 text-rose-100'
                      : 'bg-white/[0.04] border-white/10 text-white/60 hover:text-white hover:bg-white/[0.1]'
                  }`}
                >
                  {tag}
                </motion.button>
              );
            })}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
            <input
              type="text"
              required
              placeholder="Your Name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="w-full bg-black/30 border border-white/15 rounded-xl px-3.5 py-2 text-xs text-white placeholder-white/40 focus:outline-none focus:border-rose-400/60"
            />
            <input
              type="email"
              required
              placeholder="Your Email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full bg-black/30 border border-white/15 rounded-xl px-3.5 py-2 text-xs text-white placeholder-white/40 focus:outline-none focus:border-rose-400/60"
            />
          </div>

          <textarea
            required
            rows={2}
            placeholder="Tell us what felt awesome or what we can polish next..."
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            className="w-full bg-black/30 border border-white/15 rounded-xl px-3.5 py-2.5 text-xs sm:text-sm text-white placeholder-white/40 focus:outline-none focus:border-rose-400/60 resize-none"
          />

          <button
            type="submit"
            disabled={submitting || !comment.trim()}
            className="w-full py-3 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white font-bold text-xs sm:text-sm flex items-center justify-center gap-2 shadow-[0_10px_28px_rgba(225,29,72,0.35)] transition-all disabled:opacity-50 cursor-pointer"
          >
            <Sparkles className="w-4 h-4" />
            <span>{submitting ? 'Submitting Feedback...' : 'Submit Feedback'}</span>
          </button>
        </form>
      )}
    </div>
  );
}

/**
 * Support5-inspired modern help center with animated FAQ accordions & instant support ticketing.
 */
export function SupportTicketPanel({ user }: { user?: EngagementUser | null }) {
  const [faqFilter, setFaqFilter] = useState<string>('All');
  const [openFaqId, setOpenFaqId] = useState<string | null>('8d-audio');
  const [category, setCategory] = useState(SUPPORT_CATEGORIES[0]);
  const [name, setName] = useState(user?.displayName || '');
  const [email, setEmail] = useState(user?.email || '');
  const [message, setMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [ticketReceipt, setTicketReceipt] = useState<string | null>(null);

  useEffect(() => {
    if (user?.displayName && !name) setName(user.displayName);
    if (user?.email && !email) setEmail(user.email);
  }, [user?.displayName, user?.email, name, email]);

  const filteredFaqs = useMemo(
    () => (faqFilter === 'All' ? FAQ_ITEMS : FAQ_ITEMS.filter((item) => item.category === faqFilter)),
    [faqFilter]
  );

  const handleTicketSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!message.trim()) return;
    setSubmitting(true);
    try {
      const res = await submitContactPayload({
        name: name.trim(),
        email: email.trim(),
        message: `[Support5 | ${category}] ${message.trim()}`,
      });
      const receiptId = typeof res?.id === 'string' ? res.id.slice(-6).toUpperCase() : 'RXSYNC';
      setTicketReceipt(`#RX-${receiptId}`);
      setMessage('');
      toast.success(`Support ticket #RX-${receiptId} created!`);
    } catch (err: any) {
      toast.error(err?.message || 'Unable to submit support ticket.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 p-5 sm:p-6 shadow-[0_24px_60px_rgba(0,0,0,0.45)] flex flex-col gap-5 relative overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-2xl bg-gradient-to-br from-sky-500/25 to-rose-500/20 border border-sky-400/35 flex items-center justify-center text-sky-300">
            <LifeBuoy className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base sm:text-lg font-bold text-white leading-tight">Support &amp; Help Desk</h3>
            <p className="text-xs text-white/55">Instant answers or priority studio support ticket</p>
          </div>
        </div>
        <span className="px-2.5 py-1 rounded-full bg-emerald-500/15 border border-emerald-400/30 text-emerald-300 text-[10px] font-bold flex items-center gap-1.5">
          <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse" />
          All Systems Live
        </span>
      </div>

      {/* Interactive Filter & Animated FAQ Accordions */}
      <div className="space-y-2.5">
        <div className="flex flex-wrap gap-1.5">
          {['All', 'Audio & 8D', 'Party Sync', 'Uploads & ID3'].map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setFaqFilter(cat)}
              className={`px-2.5 py-1 rounded-full text-[11px] font-semibold border transition-all cursor-pointer ${
                faqFilter === cat
                  ? 'bg-white text-black border-white'
                  : 'bg-white/[0.05] border-white/10 text-white/65 hover:text-white'
              }`}
            >
              {cat}
            </button>
          ))}
        </div>

        <div className="space-y-2">
          {filteredFaqs.map((faq) => {
            const isOpen = openFaqId === faq.id;
            return (
              <div
                key={faq.id}
                className="rounded-2xl bg-black/30 border border-white/10 overflow-hidden"
              >
                <button
                  type="button"
                  onClick={() => setOpenFaqId(isOpen ? null : faq.id)}
                  className="w-full px-3.5 py-2.5 flex items-center justify-between gap-2 text-left text-xs font-bold text-white/90 hover:text-white cursor-pointer"
                >
                  <span>{faq.q}</span>
                  <motion.span
                    animate={{ rotate: isOpen ? 180 : 0 }}
                    transition={{ duration: 0.22 }}
                    className="text-white/50 shrink-0"
                  >
                    <ChevronDown className="w-4 h-4" />
                  </motion.span>
                </button>
                <AnimatePresence initial={false}>
                  {isOpen && (
                    <motion.div
                      initial={{ height: 0, opacity: 0 }}
                      animate={{ height: 'auto', opacity: 1 }}
                      exit={{ height: 0, opacity: 0 }}
                      transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                      className="overflow-hidden"
                    >
                      <p className="px-3.5 pb-3 text-[11px] sm:text-xs text-white/65 leading-relaxed border-t border-white/5 pt-2">
                        {faq.a}
                      </p>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>
            );
          })}
        </div>
      </div>

      {/* Priority Support Ticket Form */}
      {ticketReceipt ? (
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          className="rounded-2xl bg-emerald-500/10 border border-emerald-400/30 p-4 flex items-center justify-between gap-3"
        >
          <div className="space-y-0.5">
            <p className="text-xs font-bold text-emerald-300">Ticket {ticketReceipt} Logged</p>
            <p className="text-[11px] text-white/65">Saved to RhythmX Admin Inbox. We will follow up by email.</p>
          </div>
          <button
            type="button"
            onClick={() => setTicketReceipt(null)}
            className="px-3 py-1.5 rounded-full bg-white/10 hover:bg-white/20 text-[11px] font-bold text-white shrink-0 cursor-pointer"
          >
            New Ticket
          </button>
        </motion.div>
      ) : (
        <form onSubmit={handleTicketSubmit} className="space-y-3 pt-2 border-t border-white/10">
          <div className="flex flex-wrap gap-1.5">
            {SUPPORT_CATEGORIES.map((c) => (
              <button
                key={c}
                type="button"
                onClick={() => setCategory(c)}
                className={`px-2.5 py-1 rounded-full text-[10px] font-bold border transition-colors cursor-pointer ${
                  category === c
                    ? 'bg-red-600/30 border-rose-400/50 text-rose-100'
                    : 'bg-white/[0.04] border-white/10 text-white/55 hover:text-white'
                }`}
              >
                {c}
              </button>
            ))}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
            <input
              type="text"
              required
              placeholder="Your Name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="w-full bg-black/30 border border-white/15 rounded-xl px-3.5 py-2 text-xs text-white placeholder-white/40 focus:outline-none focus:border-rose-400/60"
            />
            <input
              type="email"
              required
              placeholder="Your Email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full bg-black/30 border border-white/15 rounded-xl px-3.5 py-2 text-xs text-white placeholder-white/40 focus:outline-none focus:border-rose-400/60"
            />
          </div>

          <textarea
            required
            rows={2}
            placeholder={`Describe your ${category.toLowerCase()} question or song request...`}
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            className="w-full bg-black/30 border border-white/15 rounded-xl px-3.5 py-2 text-xs sm:text-sm text-white placeholder-white/40 focus:outline-none focus:border-rose-400/60 resize-none"
          />

          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-[11px] text-white/55">
              <a href="mailto:basudevmuna111@gmail.com" className="inline-flex items-center gap-1 hover:text-white transition-colors">
                <Mail className="w-3.5 h-3.5 text-rose-400" />
                <span>Direct Email</span>
              </a>
              <span>•</span>
              <a href="https://github.com/CodeWithBasu/RhythmX/issues" target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 hover:text-white transition-colors">
                <Github className="w-3.5 h-3.5" />
                <span>GitHub</span>
              </a>
            </div>
            <button
              type="submit"
              disabled={submitting || !message.trim()}
              className="px-5 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white font-bold text-xs flex items-center gap-1.5 shadow-[0_8px_24px_rgba(220,38,38,0.35)] disabled:opacity-50 cursor-pointer"
            >
              <Send className="w-3.5 h-3.5" />
              <span>{submitting ? 'Sending...' : 'Create Ticket'}</span>
            </button>
          </div>
        </form>
      )}
    </div>
  );
}

/**
 * Chat6-inspired animated conversational studio chat supporting both Assistant mode and live Pusher Party Room mode.
 */
export function LiveChatPanel({
  mode = 'assistant',
  user,
  partyMessages,
  onSendPartyMessage,
}: {
  mode?: 'assistant' | 'party';
  user?: EngagementUser | null;
  partyMessages?: ChatMessageItem[];
  onSendPartyMessage?: (text: string) => void;
}) {
  const [localMessages, setLocalMessages] = useState<ChatMessageItem[]>([
    {
      id: 'welcome-1',
      sender: 'assistant',
      author: 'RhythmX Studio',
      text: 'Hey! Ask me about 8D Spatial Audio, Party Sync rooms, visualizer themes, or offline ID3 playback.',
      time: 'Just now',
    },
  ]);
  const [draft, setDraft] = useState('');
  const [isTyping, setIsTyping] = useState(false);
  const replyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const scrollRef = useRef<HTMLDivElement | null>(null);

  const messages = mode === 'party' ? (partyMessages || []) : localMessages;

  useEffect(() => {
    return () => {
      if (replyTimerRef.current) clearTimeout(replyTimerRef.current);
    };
  }, []);

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTo({ top: scrollRef.current.scrollHeight, behavior: 'smooth' });
    }
  }, [messages.length, isTyping]);

  const sendMessage = (rawText: string) => {
    const trimmed = rawText.trim();
    if (!trimmed) return;
    setDraft('');

    if (mode === 'party' && onSendPartyMessage) {
      onSendPartyMessage(trimmed);
      return;
    }

    const nowLabel = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    const userMsg: ChatMessageItem = {
      id: `u-${Date.now()}`,
      sender: 'user',
      author: user?.displayName || 'You',
      text: trimmed,
      time: nowLabel,
    };
    setLocalMessages((prev) => [...prev, userMsg]);
    setIsTyping(true);

    if (replyTimerRef.current) clearTimeout(replyTimerRef.current);
    replyTimerRef.current = setTimeout(() => {
      setIsTyping(false);
      setLocalMessages((prev) => [
        ...prev,
        {
          id: `a-${Date.now()}`,
          sender: 'assistant',
          author: 'RhythmX Studio',
          text: getAssistantReply(trimmed),
          time: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        },
      ]);
    }, 520);
  };

  return (
    <div className="rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 p-5 sm:p-6 shadow-[0_24px_60px_rgba(0,0,0,0.45)] flex flex-col gap-4 h-full">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-2xl bg-gradient-to-br from-fuchsia-500/25 to-rose-500/25 border border-fuchsia-400/35 flex items-center justify-center text-rose-200">
            {mode === 'party' ? <Users className="w-5 h-5" /> : <Bot className="w-5 h-5" />}
          </div>
          <div>
            <h3 className="text-base sm:text-lg font-bold text-white leading-tight">
              {mode === 'party' ? 'Live Party Room Chat' : 'Sonic Studio Chat'}
            </h3>
            <p className="text-xs text-white/55">
              {mode === 'party' ? 'Synced instantly across connected listeners' : 'Instant tips & interactive RhythmX helper'}
            </p>
          </div>
        </div>
        <span className="px-2.5 py-1 rounded-full bg-rose-500/15 border border-rose-400/30 text-rose-200 text-[10px] font-bold flex items-center gap-1.5">
          <span className="w-1.5 h-1.5 rounded-full bg-rose-400 animate-ping" />
          LIVE
        </span>
      </div>

      {/* Message Feed */}
      <div
        ref={scrollRef}
        className="flex-1 min-h-[210px] max-h-[270px] overflow-y-auto pr-1 space-y-2.5 rounded-2xl bg-black/30 border border-white/10 p-3.5 hide-scrollbar"
      >
        {messages.length === 0 && (
          <div className="h-full flex flex-col items-center justify-center text-center py-8 text-white/45 text-xs">
            <MessageSquare className="w-6 h-6 mb-2 text-rose-400/60" />
            <p>Say hi to everyone listening in this Party Sync room!</p>
          </div>
        )}

        <AnimatePresence initial={false}>
          {messages.map((msg) => {
            const isUser = msg.sender === 'user';
            return (
              <motion.div
                key={msg.id}
                layout
                initial={{ opacity: 0, y: 10, scale: 0.94 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                transition={{ type: 'spring', stiffness: 360, damping: 26 }}
                className={`flex flex-col ${isUser ? 'items-end' : 'items-start'}`}
              >
                <div className="flex items-center gap-1.5 px-1 mb-0.5 text-[10px] text-white/45">
                  <span className="font-semibold text-white/65">{msg.author}</span>
                  <span>{msg.time}</span>
                </div>
                <div
                  className={`max-w-[85%] rounded-2xl px-3.5 py-2 text-xs sm:text-[13px] leading-relaxed ${
                    isUser
                      ? 'bg-gradient-to-r from-red-600 to-rose-500 text-white rounded-br-sm shadow-[0_8px_20px_rgba(225,29,72,0.3)]'
                      : 'bg-white/[0.09] border border-white/10 text-white/90 rounded-bl-sm'
                  }`}
                >
                  {msg.text}
                </div>
              </motion.div>
            );
          })}
        </AnimatePresence>

        {isTyping && (
          <motion.div
            initial={{ opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
            className="inline-flex items-center gap-1.5 rounded-2xl bg-white/[0.08] border border-white/10 px-3.5 py-2.5"
          >
            {[0, 1, 2].map((dot) => (
              <motion.span
                key={dot}
                animate={{ y: [0, -4, 0], opacity: [0.4, 1, 0.4] }}
                transition={{ duration: 0.65, delay: dot * 0.14, repeat: Infinity }}
                className="w-1.5 h-1.5 rounded-full bg-rose-300"
              />
            ))}
          </motion.div>
        )}
      </div>

      {/* Quick Prompt / Emoji Strip */}
      <div className="flex gap-1.5 overflow-x-auto pb-0.5 hide-scrollbar">
        {(mode === 'party' ? ['🔥 Fire drop!', '🎧 Vibing!', '❤️ Love this track', '⚡ Crank 8D!'] : ASSISTANT_PROMPTS).map(
          (chip) => (
            <button
              key={chip}
              type="button"
              onClick={() => sendMessage(chip)}
              className="shrink-0 px-3 py-1 rounded-full bg-white/[0.06] hover:bg-white/[0.15] border border-white/10 text-[11px] font-medium text-white/80 hover:text-white transition-colors cursor-pointer"
            >
              {chip}
            </button>
          )
        )}
      </div>

      {/* Composer */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          sendMessage(draft);
        }}
        className="flex items-center gap-2"
      >
        <input
          type="text"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder={mode === 'party' ? 'Message the party room...' : 'Ask RhythmX Studio anything...'}
          className="flex-1 bg-black/35 border border-white/15 rounded-full px-4 py-2.5 text-xs sm:text-sm text-white placeholder-white/40 focus:outline-none focus:border-rose-400/60"
        />
        <motion.button
          whileTap={{ scale: 0.92 }}
          type="submit"
          disabled={!draft.trim()}
          aria-label="Send chat message"
          className="w-10 h-10 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white flex items-center justify-center shadow-[0_6px_18px_rgba(225,29,72,0.4)] disabled:opacity-45 cursor-pointer shrink-0"
        >
          <Send className="w-4 h-4" />
        </motion.button>
      </form>
    </div>
  );
}

/**
 * Compact tabbed container uniting Support5, Feedback6, and Chat6 cleanly inside modals or embedded views.
 */
export function EngagementSuiteHub({
  user,
  initialTab = 'support',
}: {
  user?: EngagementUser | null;
  initialTab?: SuiteTabId;
}) {
  const [activeTab, setActiveTab] = useState<SuiteTabId>(initialTab);

  const tabs: { id: SuiteTabId; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
    { id: 'support', label: 'Support', icon: LifeBuoy },
    { id: 'feedback', label: 'Feedback', icon: ThumbsUp },
    { id: 'chat', label: 'Live Chat', icon: MessageSquare },
  ];

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <div className="inline-flex p-1 rounded-full bg-black/40 border border-white/10">
          {tabs.map(({ id, label, icon: Icon }) => {
            const active = activeTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => setActiveTab(id)}
                className={`relative px-3.5 py-1.5 rounded-full text-xs font-bold flex items-center gap-1.5 transition-colors cursor-pointer ${
                  active ? 'text-white' : 'text-white/60 hover:text-white'
                }`}
              >
                {active && (
                  <motion.span
                    layoutId="engagement-hub-tab"
                    transition={{ type: 'spring', stiffness: 380, damping: 30 }}
                    className="absolute inset-0 rounded-full bg-gradient-to-r from-red-600 to-rose-500 shadow-[0_0_16px_rgba(225,29,72,0.45)]"
                  />
                )}
                <span className="relative z-10 inline-flex items-center gap-1.5">
                  <Icon className="w-3.5 h-3.5" />
                  {label}
                </span>
              </button>
            );
          })}
        </div>

        <Link
          href="/support"
          className="text-[11px] font-semibold text-rose-300 hover:text-white inline-flex items-center gap-1 transition-colors"
        >
          <Headphones className="w-3.5 h-3.5" />
          <span>Full Support Center</span>
          <ArrowUpRight className="w-3 h-3" />
        </Link>
      </div>

      <AnimatePresence mode="wait">
        <motion.div
          key={activeTab}
          initial={{ opacity: 0, y: 10, scale: 0.985 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={{ opacity: 0, y: -8, scale: 0.985 }}
          transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
        >
          {activeTab === 'support' && <SupportTicketPanel user={user} />}
          {activeTab === 'feedback' && <FeedbackStudioPanel user={user} />}
          {activeTab === 'chat' && <LiveChatPanel mode="assistant" user={user} />}
        </motion.div>
      </AnimatePresence>
    </div>
  );
}
