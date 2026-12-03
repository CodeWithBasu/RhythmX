"use client";

import React, { useState, useEffect, useRef } from 'react';
import { useAuth } from '@/contexts/AuthContext';
import { useRouter } from 'next/navigation';
import Link from 'next/link';
import { updateProfile, deleteUser } from 'firebase/auth';
import { toast } from 'sonner';
import {
  ArrowLeft, User, Shield, Music, Monitor,
  LogOut, Trash2, Camera, ChevronRight, Save,
  CheckCircle2, AlertCircle, AlertTriangle, X, RefreshCw
} from 'lucide-react';

const API_BASE = process.env.NEXT_PUBLIC_BASE_URL || '';

export default function SettingsPage() {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const { user, loading: authLoading, logout } = useAuth();
  const router = useRouter();

  const [isUploadingAvatar, setIsUploadingAvatar] = useState(false);
  const [prefsLoaded, setPrefsLoaded] = useState(false);

  // Settings States
  const [hardwareAcceleration, setHardwareAcceleration] = useState(true);
  const [showLyrics, setShowLyrics] = useState(false);
  const [streamingQuality, setStreamingQuality] = useState('High Quality');
  const [crossfade, setCrossfade] = useState(3);

  const [activeTab, setActiveTab] = useState('profile');
  const [displayName, setDisplayName] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const [saveMessage, setSaveMessage] = useState('');

  const [isDeleteModalOpen, setIsDeleteModalOpen] = useState(false);
  const [isDeletingAccount, setIsDeletingAccount] = useState(false);
  const [needsReauth, setNeedsReauth] = useState(false);
  const saveTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const flashSaveMessage = (msg: string) => {
    setSaveMessage(msg);
    if (saveTimerRef.current) clearTimeout(saveTimerRef.current);
    saveTimerRef.current = setTimeout(() => setSaveMessage(''), 3000);
  };

  useEffect(() => {
    return () => {
      if (saveTimerRef.current) clearTimeout(saveTimerRef.current);
    };
  }, []);

  // Load settings from localStorage first (before enabling auto-save)
  useEffect(() => {
    if (typeof window !== 'undefined') {
      const savedHardware = localStorage.getItem('rhythmx_hardware_accel');
      if (savedHardware !== null) setHardwareAcceleration(savedHardware === 'true');

      const savedLyrics = localStorage.getItem('rhythmx_show_lyrics');
      if (savedLyrics !== null) setShowLyrics(savedLyrics === 'true');

      const savedQuality = localStorage.getItem('rhythmx_streaming_quality');
      if (savedQuality) setStreamingQuality(savedQuality);

      const savedCrossfade = localStorage.getItem('rhythmx_crossfade');
      if (savedCrossfade !== null) {
        const parsed = parseInt(savedCrossfade, 10);
        if (!Number.isNaN(parsed)) setCrossfade(parsed);
      }

      setPrefsLoaded(true);
    }
  }, []);

  // Persist settings to localStorage only after initial hydration
  useEffect(() => {
    if (prefsLoaded && typeof window !== 'undefined') {
      localStorage.setItem('rhythmx_hardware_accel', hardwareAcceleration.toString());
      localStorage.setItem('rhythmx_show_lyrics', showLyrics.toString());
      localStorage.setItem('rhythmx_streaming_quality', streamingQuality);
      localStorage.setItem('rhythmx_crossfade', crossfade.toString());
    }
  }, [prefsLoaded, hardwareAcceleration, showLyrics, streamingQuality, crossfade]);

  // Sync user state / redirect unauthenticated visitors once auth resolves
  useEffect(() => {
    if (!authLoading && !user) {
      router.push('/signin');
    } else if (user) {
      setDisplayName(user.displayName || '');
    }
  }, [authLoading, user, router]);

  const handleAvatarUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file || !user) return;

    if (!file.type.startsWith('image/')) {
      toast.error('Please select a valid image file.');
      return;
    }

    if (file.size > 5 * 1024 * 1024) {
      toast.error('Avatar image must be under 5 MB.');
      return;
    }

    setIsUploadingAvatar(true);
    setSaveMessage('Uploading picture...');
    try {
      const cloudName = process.env.NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME || 'dlmpk5juu';
      const uploadPreset = process.env.NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET || 'rhythmx_unsigned';

      const formData = new FormData();
      formData.append('file', file);
      formData.append('upload_preset', uploadPreset);

      const res = await fetch(`https://api.cloudinary.com/v1_1/${cloudName}/image/upload`, {
        method: 'POST',
        body: formData
      });

      if (!res.ok) throw new Error('Upload failed');
      const data = await res.json();
      const imageUrl = data.secure_url;

      await updateProfile(user, { photoURL: imageUrl });

      flashSaveMessage('Profile picture updated successfully!');
      toast.success('Profile picture updated.');
    } catch (err) {
      console.error(err);
      flashSaveMessage('Failed to update picture.');
      toast.error('Failed to update profile picture.');
    } finally {
      setIsUploadingAvatar(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  if (authLoading || !user) {
    return (
      <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white flex items-center justify-center">
        <div className="flex flex-col items-center gap-4">
          <div className="w-8 h-8 rounded-full border-2 border-rose-500 border-t-transparent animate-spin" />
          <p className="text-white/50 text-xs uppercase tracking-[0.2em]">Verifying Session</p>
        </div>
      </div>
    );
  }

  const avatarUrl =
    user.photoURL ||
    `https://ui-avatars.com/api/?name=${encodeURIComponent(user.displayName || user.email || 'User')}&background=9e0b23&color=fff`;

  const handleUpdateProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;

    const trimmed = displayName.trim();
    if (!trimmed) {
      toast.error('Display name cannot be empty.');
      return;
    }

    setIsSaving(true);
    try {
      await updateProfile(user, { displayName: trimmed });
      flashSaveMessage('Profile updated successfully!');
      toast.success('Profile saved.');
    } catch (error) {
      console.error(error);
      flashSaveMessage('Failed to update profile.');
      toast.error('Failed to update profile.');
    } finally {
      setIsSaving(false);
    }
  };

  const handleLogout = async () => {
    await logout();
    toast.success('Signed out.');
    router.push('/');
  };

  const handleClearLocalCache = () => {
    if (typeof window === 'undefined') return;
    [
      'rhythmx_recent_history',
      'rhythmx_recent_searches',
      'rhythmx_followed_artists',
    ].forEach((k) => localStorage.removeItem(k));
    toast.success('Cleared local history, searches & followed artists.');
  };

  const handleDeleteAccount = async () => {
    if (!user) return;
    setIsDeletingAccount(true);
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
      toast.success('Your RhythmX account and server data have been deleted.');
      setIsDeleteModalOpen(false);
      router.push('/');
    } catch (err: any) {
      console.error(err);
      if (err?.code === 'auth/requires-recent-login') {
        setNeedsReauth(true);
      } else {
        toast.error(err?.message || 'Failed to delete account.');
        setIsDeleteModalOpen(false);
      }
    } finally {
      setIsDeletingAccount(false);
    }
  };

  const tabs = [
    { id: 'profile', label: 'My Profile', icon: User },
    { id: 'preferences', label: 'Preferences', icon: Monitor },
    { id: 'audio', label: 'Audio Quality', icon: Music },
    { id: 'account', label: 'Account Security', icon: Shield },
  ];

  return (
    <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white font-sans selection:bg-rose-500/30">
      {/* Header */}
      <header className="sticky top-0 z-40 bg-[#120105]/80 backdrop-blur-2xl border-b border-white/10">
        <div className="max-w-6xl mx-auto px-4 h-16 flex items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <Link
              href="/player"
              className="p-2 bg-white/[0.08] hover:bg-white/[0.15] rounded-full transition-colors border border-white/15"
              aria-label="Back to Player"
            >
              <ArrowLeft className="w-5 h-5 text-white/80" />
            </Link>
            <h1 className="text-xl font-bold tracking-tight text-white">Settings</h1>
          </div>
          <Link href="/privacy" className="text-xs text-white/55 hover:text-white transition-colors">
            Privacy &amp; Terms
          </Link>
        </div>
      </header>

      <main className="max-w-6xl mx-auto px-4 py-8 md:py-12 flex flex-col md:flex-row gap-8">
        {/* Sidebar Navigation */}
        <aside className="w-full md:w-64 shrink-0">
          <nav className="flex md:flex-col gap-2 overflow-x-auto pb-4 md:pb-0 [&::-webkit-scrollbar]:hidden" style={{ scrollbarWidth: 'none' }}>
            {tabs.map((tab) => {
              const Icon = tab.icon;
              const isActive = activeTab === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => setActiveTab(tab.id)}
                  className={`flex items-center gap-3 px-4 py-3.5 rounded-2xl transition-all duration-200 whitespace-nowrap outline-none ${
                    isActive
                      ? 'bg-gradient-to-r from-red-600/25 to-rose-500/10 text-white border border-red-500/35 shadow-lg shadow-red-600/10'
                      : 'text-white/60 hover:text-white hover:bg-white/[0.06] border border-transparent'
                  }`}
                >
                  <Icon className={`w-5 h-5 ${isActive ? 'text-[#ff4d6d]' : 'text-white/40'}`} />
                  <span className="font-semibold text-sm tracking-wide">{tab.label}</span>
                  {isActive && <ChevronRight className="w-4 h-4 ml-auto hidden md:block text-white/35" />}
                </button>
              );
            })}
          </nav>
        </aside>

        {/* Main Content Area */}
        <section className="flex-1 max-w-2xl transition-all duration-300">
          {activeTab === 'profile' && (
            <div className="space-y-8">
              <div className="bg-white/[0.06] backdrop-blur-2xl border border-white/15 rounded-3xl p-6 sm:p-8 shadow-[0_20px_60px_rgba(0,0,0,0.45)] relative overflow-hidden">
                <div className="absolute top-0 right-0 w-64 h-64 bg-red-600/15 blur-[100px] rounded-full pointer-events-none" />

                <h2 className="text-xl font-bold mb-8 flex items-center gap-3 relative">
                  <div className="p-2 bg-red-600/20 border border-red-500/25 rounded-xl">
                    <User className="text-rose-300 w-5 h-5" />
                  </div>
                  Public Profile
                </h2>

                <div className="flex flex-col sm:flex-row items-center sm:items-start gap-6 sm:gap-8 mb-8 relative">
                  <label className={`relative group cursor-pointer shrink-0 ${isUploadingAvatar ? 'pointer-events-none' : ''}`}>
                    <div
                      className={`w-24 h-24 sm:w-28 sm:h-28 rounded-full overflow-hidden border-2 border-white/15 ring-4 ring-white/5 group-hover:ring-red-500/40 transition-all duration-300 ${
                        isUploadingAvatar ? 'opacity-50' : ''
                      }`}
                    >
                      <img src={avatarUrl} alt="Avatar" className="w-full h-full object-cover" referrerPolicy="no-referrer" />
                    </div>
                    <div
                      className={`absolute inset-0 bg-black/60 rounded-full flex items-center justify-center transition-opacity duration-200 ${
                        isUploadingAvatar ? 'opacity-100' : 'opacity-0 group-hover:opacity-100'
                      }`}
                    >
                      {isUploadingAvatar ? (
                        <div className="w-6 h-6 rounded-full border-2 border-white/80 border-t-transparent animate-spin" />
                      ) : (
                        <Camera className="w-6 h-6 text-white/85" />
                      )}
                    </div>
                    <input ref={fileInputRef} type="file" onChange={handleAvatarUpload} accept="image/*" className="hidden" />
                  </label>

                  <div className="text-center sm:text-left flex-1">
                    <h3 className="text-2xl font-bold tracking-tight">{user.displayName || 'RhythmX Listener'}</h3>
                    <p className="text-white/55 mt-1 text-sm">{user.email}</p>
                    <div className="mt-4 flex items-center justify-center sm:justify-start gap-2">
                      <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-red-600/20 text-rose-200 text-xs font-semibold border border-red-500/30">
                        <Shield className="w-3 h-3" />
                        Verified Member
                      </span>
                    </div>
                  </div>
                </div>

                <form onSubmit={handleUpdateProfile} className="space-y-6 border-t border-white/10 pt-8 relative">
                  <div>
                    <label className="block text-[10px] font-semibold text-white/50 uppercase tracking-widest mb-2 ml-1">
                      Display Name
                    </label>
                    <input
                      type="text"
                      value={displayName}
                      onChange={(e) => setDisplayName(e.target.value)}
                      className="w-full bg-black/35 border border-white/15 rounded-xl px-4 py-3.5 text-white text-sm focus:outline-none focus:border-red-500/60 transition-colors focus:ring-1 focus:ring-red-500/50"
                      placeholder="Enter your name"
                    />
                  </div>

                  <div className="flex flex-col sm:flex-row items-center gap-4 pt-2">
                    <button
                      type="submit"
                      disabled={isSaving || displayName.trim() === (user.displayName || '')}
                      className="w-full sm:w-auto flex items-center justify-center gap-2 px-6 py-3 bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white font-bold text-sm rounded-full disabled:opacity-50 transition-all shadow-[0_8px_24px_rgba(220,38,38,0.35)]"
                    >
                      {isSaving ? <div className="w-4 h-4 rounded-full border-2 border-white border-t-transparent animate-spin" /> : <Save className="w-4 h-4" />}
                      Save Changes
                    </button>
                    {saveMessage && (
                      <span className={`text-sm font-medium flex items-center gap-2 ${saveMessage.includes('Failed') ? 'text-red-300' : 'text-emerald-300'}`}>
                        {saveMessage.includes('Failed') ? <AlertCircle className="w-4 h-4" /> : <CheckCircle2 className="w-4 h-4" />}
                        {saveMessage}
                      </span>
                    )}
                  </div>
                </form>
              </div>
            </div>
          )}

          {activeTab === 'preferences' && (
            <div className="space-y-6">
              <div className="bg-white/[0.06] backdrop-blur-2xl border border-white/15 rounded-3xl p-6 sm:p-8 shadow-[0_20px_60px_rgba(0,0,0,0.45)] relative overflow-hidden">
                <div className="absolute top-0 right-0 w-64 h-64 bg-red-600/15 blur-[100px] rounded-full pointer-events-none" />

                <h2 className="text-xl font-bold mb-8 flex items-center gap-3 relative">
                  <div className="p-2 bg-red-600/20 border border-red-500/25 rounded-xl">
                    <Monitor className="text-rose-300 w-5 h-5" />
                  </div>
                  App Preferences
                </h2>

                <div className="space-y-4 relative">
                  <button
                    type="button"
                    onClick={() => setHardwareAcceleration(!hardwareAcceleration)}
                    className="w-full text-left flex items-center justify-between p-5 rounded-2xl bg-white/[0.04] border border-white/10 hover:bg-white/[0.08] transition-colors cursor-pointer"
                  >
                    <div>
                      <h3 className="font-semibold text-sm">Hardware Acceleration</h3>
                      <p className="text-xs text-white/50 mt-1">Enable smoother glow &amp; full-fps visualizer effects</p>
                    </div>
                    <div className={`w-12 h-6 rounded-full relative shadow-inner transition-colors duration-300 ${hardwareAcceleration ? 'bg-red-600' : 'bg-black/50 border border-white/15'}`}>
                      <div className={`absolute top-1 w-4 h-4 rounded-full shadow-sm transition-all duration-300 ${hardwareAcceleration ? 'right-1 bg-white' : 'left-1 bg-white/40'}`} />
                    </div>
                  </button>

                  <button
                    type="button"
                    onClick={() => setShowLyrics(!showLyrics)}
                    className="w-full text-left flex items-center justify-between p-5 rounded-2xl bg-white/[0.04] border border-white/10 hover:bg-white/[0.08] transition-colors cursor-pointer"
                  >
                    <div>
                      <h3 className="font-semibold text-sm">Show Lyrics by Default</h3>
                      <p className="text-xs text-white/50 mt-1">Auto-expand lyrics view when lyrics load in the player</p>
                    </div>
                    <div className={`w-12 h-6 rounded-full relative shadow-inner transition-colors duration-300 ${showLyrics ? 'bg-red-600' : 'bg-black/50 border border-white/15'}`}>
                      <div className={`absolute top-1 w-4 h-4 rounded-full shadow-sm transition-all duration-300 ${showLyrics ? 'right-1 bg-white' : 'left-1 bg-white/40'}`} />
                    </div>
                  </button>

                  <button
                    type="button"
                    onClick={handleClearLocalCache}
                    className="w-full text-left flex items-center justify-between p-5 rounded-2xl bg-white/[0.04] border border-white/10 hover:bg-white/[0.08] transition-colors cursor-pointer"
                  >
                    <div>
                      <h3 className="font-semibold text-sm">Clear Listening &amp; Search History</h3>
                      <p className="text-xs text-white/50 mt-1">Reset recent tracks, searches, and followed artists cached on this device</p>
                    </div>
                    <Trash2 className="w-4 h-4 text-rose-300 shrink-0" />
                  </button>
                </div>
              </div>
            </div>
          )}

          {activeTab === 'audio' && (
            <div className="space-y-6">
              <div className="bg-white/[0.06] backdrop-blur-2xl border border-white/15 rounded-3xl p-6 sm:p-8 shadow-[0_20px_60px_rgba(0,0,0,0.45)] relative overflow-hidden">
                <div className="absolute top-0 right-0 w-64 h-64 bg-rose-500/15 blur-[100px] rounded-full pointer-events-none" />

                <h2 className="text-xl font-bold mb-8 flex items-center gap-3 relative">
                  <div className="p-2 bg-red-600/20 border border-red-500/25 rounded-xl">
                    <Music className="text-rose-300 w-5 h-5" />
                  </div>
                  Audio Settings
                </h2>

                <div className="space-y-8 relative">
                  <div>
                    <label className="block text-[10px] font-semibold text-white/50 uppercase tracking-widest mb-4 ml-1">
                      Streaming Quality
                    </label>
                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                      {['Data Saver', 'High Quality', 'Lossless'].map((quality) => (
                        <button
                          key={quality}
                          type="button"
                          onClick={() => setStreamingQuality(quality)}
                          className={`py-3.5 px-4 rounded-2xl border text-sm font-semibold transition-all ${
                            streamingQuality === quality
                              ? 'bg-gradient-to-b from-red-600/30 to-rose-600/10 border-red-500/50 text-white shadow-lg shadow-red-600/15'
                              : 'bg-white/[0.04] border-white/10 text-white/55 hover:bg-white/[0.08] hover:text-white'
                          }`}
                        >
                          {quality}
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="pt-6 border-t border-white/10">
                    <div className="flex items-center justify-between mb-2">
                      <h3 className="font-semibold text-sm">Audio Fade-In on Track Change</h3>
                      <span className="text-rose-300 text-xs font-semibold bg-red-600/20 px-2.5 py-0.5 rounded-full border border-red-500/30">{crossfade}s</span>
                    </div>
                    <p className="text-xs text-white/50 mb-5">Smoothly fades audio volume in when switching songs (0s for instant start)</p>
                    <input
                      type="range"
                      min="0"
                      max="10"
                      value={crossfade}
                      onChange={(e) => setCrossfade(parseInt(e.target.value, 10))}
                      className="w-full accent-red-500 h-1.5 bg-white/15 rounded-full appearance-none cursor-pointer"
                    />
                  </div>
                </div>
              </div>
            </div>
          )}

          {activeTab === 'account' && (
            <div className="space-y-6">
              <div className="bg-white/[0.06] backdrop-blur-2xl border border-white/15 rounded-3xl p-6 sm:p-8 shadow-[0_20px_60px_rgba(0,0,0,0.45)] relative overflow-hidden">
                <div className="absolute top-0 right-0 w-64 h-64 bg-red-500/15 blur-[100px] rounded-full pointer-events-none" />

                <h2 className="text-xl font-bold mb-8 flex items-center gap-3 relative">
                  <div className="p-2 bg-red-600/20 border border-red-500/25 rounded-xl">
                    <Shield className="text-rose-300 w-5 h-5" />
                  </div>
                  Security &amp; Access
                </h2>

                <div className="space-y-4 relative">
                  <button
                    type="button"
                    onClick={handleLogout}
                    className="w-full flex items-center justify-between p-5 rounded-2xl bg-white/[0.04] hover:bg-white/[0.08] border border-white/10 transition-all group shadow-sm"
                  >
                    <div className="flex items-center gap-4">
                      <div className="p-2 bg-white/10 rounded-xl group-hover:bg-white/15 transition-colors">
                        <LogOut className="w-4 h-4 text-white/70 group-hover:text-white" />
                      </div>
                      <span className="font-semibold text-sm text-white/85 group-hover:text-white">Sign Out on this device</span>
                    </div>
                    <ChevronRight className="w-4 h-4 text-white/30 group-hover:text-white/60 transition-colors" />
                  </button>

                  <div className="pt-8 mt-8 border-t border-red-500/20">
                    <h3 className="text-red-300 font-semibold mb-2 text-sm">Danger Zone</h3>
                    <p className="text-white/50 text-xs mb-5 leading-relaxed">
                      Permanently delete your Firebase authentication account. This action cannot be undone.
                    </p>
                    <button
                      type="button"
                      onClick={() => {
                        setNeedsReauth(false);
                        setIsDeleteModalOpen(true);
                      }}
                      className="flex items-center gap-2 px-5 py-3 bg-red-600/15 hover:bg-red-600/25 text-red-300 text-sm font-semibold rounded-full transition-colors border border-red-500/30 shadow-sm"
                    >
                      <Trash2 className="w-4 h-4" />
                      Delete Account
                    </button>
                  </div>
                </div>
              </div>
            </div>
          )}
        </section>
      </main>

      {/* Account Deletion Confirmation Modal */}
      {isDeleteModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
          onClick={() => !isDeletingAccount && setIsDeleteModalOpen(false)}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-3xl bg-[#1a0207]/95 backdrop-blur-2xl border border-white/15 p-6 shadow-[0_24px_64px_rgba(0,0,0,0.65)] space-y-5"
          >
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-full bg-red-600/20 border border-red-500/35 flex items-center justify-center text-red-400 shrink-0">
                  <AlertTriangle size={20} />
                </div>
                <div>
                  <h3 className="text-lg font-bold text-white">Delete Account</h3>
                  <p className="text-xs text-white/55">Permanent account removal</p>
                </div>
              </div>
              <button
                type="button"
                disabled={isDeletingAccount}
                onClick={() => setIsDeleteModalOpen(false)}
                className="p-2 rounded-full bg-white/5 hover:bg-white/15 text-white/60 hover:text-white transition-colors"
              >
                <X size={16} />
              </button>
            </div>

            {needsReauth ? (
              <div className="rounded-2xl bg-red-500/15 border border-red-500/30 p-4 space-y-2 text-sm text-red-100">
                <p className="font-semibold">Recent sign-in required</p>
                <p className="text-xs text-red-200/80 leading-relaxed">
                  For your security, please sign out and sign right back in to verify it&apos;s you before permanently deleting <span className="font-semibold">{user.email}</span>.
                </p>
              </div>
            ) : (
              <p className="text-sm text-white/75 leading-relaxed">
                Are you sure you want to permanently delete <span className="font-semibold text-white">{user.email}</span>? You will need to sign up again if you return.
              </p>
            )}

            <div className="flex items-center justify-end gap-3 pt-2">
              <button
                type="button"
                disabled={isDeletingAccount}
                onClick={() => setIsDeleteModalOpen(false)}
                className="px-4 py-2.5 rounded-full bg-white/[0.07] hover:bg-white/[0.14] text-sm font-medium text-white/85 transition-colors"
              >
                Cancel
              </button>
              {needsReauth ? (
                <button
                  type="button"
                  onClick={async () => {
                    await logout();
                    router.push('/signin');
                  }}
                  className="px-5 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-sm font-bold text-white shadow-[0_8px_24px_rgba(220,38,38,0.35)] inline-flex items-center gap-2"
                >
                  <LogOut size={15} />
                  Sign In Again
                </button>
              ) : (
                <button
                  type="button"
                  disabled={isDeletingAccount}
                  onClick={handleDeleteAccount}
                  className="px-5 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-sm font-bold text-white shadow-[0_8px_24px_rgba(220,38,38,0.35)] disabled:opacity-50 inline-flex items-center gap-2"
                >
                  {isDeletingAccount ? <RefreshCw size={15} className="animate-spin" /> : <Trash2 size={15} />}
                  Delete Account
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

