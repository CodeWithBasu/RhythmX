'use client';

import React, { useRef, useState } from 'react';
import {
  CheckCircle2,
  FolderOpen,
  Link2,
  ListPlus,
  Loader2,
  Music2,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { toast } from 'sonner';
import { API_BASE } from '@/lib/api-base';
import { fetchCachedArtwork } from '@/lib/artwork-cache';
import {
  inferBatchTrackDefaults,
  inspectAudioFileForBatch,
  isSupportedAudioFile,
  runConcurrentQueue,
  uploadMediaAsset,
} from '@/lib/audio-upload';

const LANGUAGES = ['Hindi', 'English', 'Punjabi', 'Spanish', 'Korean', 'Instrumental'];
const MOODS = [
  'Auto',
  'Workout',
  'Feel Good',
  'Energized',
  'Relief',
  'Relax',
  'Romance',
  'Party',
  'Commute',
  'Sad',
  'Focus',
  'Sleep',
];

interface QueuedTrackItem {
  id: string;
  file: File;
  title: string;
  artist: string;
  language: string;
  mood: string;
  duration: number;
  imageUrl: string | null;
  status: 'inspecting' | 'ready' | 'uploading' | 'done' | 'error';
  progress: number;
  error?: string;
}

export interface BatchUploadPanelProps {
  getAuthHeaders: () => Promise<Record<string, string>>;
  useCredentials?: boolean;
  defaultLanguage?: string;
  onSongsPublished: (addedSongs: any[]) => void;
}

export function BatchUploadPanel({
  getAuthHeaders,
  useCredentials = false,
  defaultLanguage = 'Hindi',
  onSongsPublished,
}: BatchUploadPanelProps) {
  const multiInputRef = useRef<HTMLInputElement | null>(null);
  const folderInputRef = useRef<HTMLInputElement | null>(null);

  const [mode, setMode] = useState<'files' | 'urls'>('files');
  const [queue, setQueue] = useState<QueuedTrackItem[]>([]);
  const [globalLang, setGlobalLang] = useState(defaultLanguage);
  const [globalMood, setGlobalMood] = useState('Auto');
  const [isDragging, setIsDragging] = useState(false);
  const [isPublishing, setIsPublishing] = useState(false);

  const [rawUrlBlock, setRawUrlBlock] = useState('');
  const [isImportingUrls, setIsImportingUrls] = useState(false);

  const enqueueAudioFiles = (fileList: FileList | File[]) => {
    const audioFiles = Array.from(fileList).filter(isSupportedAudioFile);
    if (audioFiles.length === 0) {
      toast.error('No supported audio files (.mp3, .m4a, .flac, .wav) found.');
      return;
    }

    const newEntries: QueuedTrackItem[] = audioFiles.map((file, idx) => {
      const prelim = inferBatchTrackDefaults(file.name);
      return {
        id: `${file.name}-${file.size}-${Date.now()}-${idx}`,
        file,
        title: prelim.title,
        artist: prelim.artist,
        language: globalLang,
        mood: globalMood !== 'Auto' ? globalMood : prelim.mood,
        duration: 0,
        imageUrl: null,
        status: 'inspecting',
        progress: 0,
      };
    });

    setQueue((prev) => [...prev, ...newEntries]);

    void runConcurrentQueue(newEntries, 4, async (entry) => {
      const meta = await inspectAudioFileForBatch(entry.file);
      setQueue((prev) =>
        prev.map((q) =>
          q.id === entry.id
            ? {
                ...q,
                title: meta.title,
                artist: meta.artist,
                mood: globalMood !== 'Auto' ? globalMood : meta.mood,
                duration: meta.duration,
                imageUrl: meta.imageUrl,
                status: 'ready',
              }
            : q
        )
      );
    });
  };

  const applyLanguageAll = (lang: string) => {
    setGlobalLang(lang);
    setQueue((prev) => prev.map((q) => (q.status === 'done' ? q : { ...q, language: lang })));
  };

  const applyMoodAll = (mood: string) => {
    setGlobalMood(mood);
    setQueue((prev) => prev.map((q) => (q.status === 'done' ? q : { ...q, mood })));
  };

  const handleUploadBlock = async () => {
    const pending = queue.filter((q) => q.status === 'ready' || q.status === 'error');
    if (pending.length === 0 || isPublishing) return;

    setIsPublishing(true);
    try {
      const headers = await getAuthHeaders();
      const uploadedTracks: any[] = [];

      await runConcurrentQueue(pending, 3, async (item) => {
        setQueue((prev) =>
          prev.map((q) => (q.id === item.id ? { ...q, status: 'uploading', progress: 5, error: undefined } : q))
        );
        try {
          let finalImageUrl = item.imageUrl;
          if (finalImageUrl && finalImageUrl.startsWith('data:image')) {
            finalImageUrl = await uploadMediaAsset({
              fileOrDataUri: finalImageUrl,
              resourceType: 'image',
              getAuthHeaders,
              useCredentials,
              onProgress: (pct) => {
                setQueue((prev) =>
                  prev.map((q) => (q.id === item.id ? { ...q, progress: Math.min(18, Math.round(pct * 0.18)) } : q))
                );
              },
            });
          }

          const audioUrl = await uploadMediaAsset({
            fileOrDataUri: item.file,
            resourceType: 'video',
            getAuthHeaders,
            useCredentials,
            onProgress: (pct) => {
              setQueue((prev) =>
                prev.map((q) =>
                  q.id === item.id ? { ...q, progress: 18 + Math.round(pct * 0.78) } : q
                )
              );
            },
          });

          uploadedTracks.push({
            title: item.title.trim() || item.file.name,
            artist: item.artist.trim() || 'Unknown Artist',
            language: item.language,
            mood: item.mood,
            url: audioUrl,
            imageUrl: finalImageUrl || null,
            duration: item.duration,
          });

          setQueue((prev) =>
            prev.map((q) => (q.id === item.id ? { ...q, status: 'done', progress: 100 } : q))
          );
        } catch (err: any) {
          setQueue((prev) =>
            prev.map((q) =>
              q.id === item.id
                ? { ...q, status: 'error', error: err?.message || 'Upload failed' }
                : q
            )
          );
        }
      });

      if (uploadedTracks.length > 0) {
        const res = await fetch(`${API_BASE}/api/songs`, {
          method: 'POST',
          credentials: useCredentials ? 'include' : undefined,
          headers: {
            'Content-Type': 'application/json',
            ...headers,
          },
          body: JSON.stringify({ tracks: uploadedTracks }),
        });
        const data = await res.json().catch(() => null);
        if (!res.ok || !data?.success) {
          throw new Error(data?.error || 'Failed to save uploaded tracks to MongoDB.');
        }

        const saved = Array.isArray(data.songs) ? data.songs : [];
        onSongsPublished(saved);
        toast.success(
          data.skippedCount > 0
            ? `Published ${data.insertedCount} tracks (${data.skippedCount} duplicates skipped).`
            : `Published ${data.insertedCount} tracks to RhythmX!`
        );
      }
    } catch (err: any) {
      toast.error(err?.message || 'Block upload encountered errors.');
    } finally {
      setIsPublishing(false);
    }
  };

  const handleImportUrlBlock = async () => {
    const lines = rawUrlBlock
      .split(/\r?\n/)
      .map((l) => l.trim())
      .filter(Boolean);
    if (lines.length === 0 || isImportingUrls) return;

    setIsImportingUrls(true);
    try {
      const headers = await getAuthHeaders();
      const parsedItems = await runConcurrentQueue(lines.slice(0, 150), 4, async (line) => {
        const parts = line.split('|').map((p) => p.trim());
        let rawTitle = '';
        let rawArtist = '';
        let lang = globalLang;
        let mediaUrl = '';

        if (parts.length >= 4) {
          [rawTitle, rawArtist, lang, mediaUrl] = parts;
        } else if (parts.length === 3) {
          [rawTitle, rawArtist, mediaUrl] = parts;
        } else if (parts.length === 2) {
          [rawTitle, mediaUrl] = parts;
        } else {
          mediaUrl = parts[0];
          try {
            const u = new URL(mediaUrl);
            rawTitle = decodeURIComponent(u.pathname.split('/').pop() || 'Untitled Track');
          } catch {
            rawTitle = 'Untitled Track';
          }
        }

        if (!/^(\/|https?:\/\/)/i.test(mediaUrl)) return null;
        const meta = inferBatchTrackDefaults(rawTitle, rawArtist);
        const art = await fetchCachedArtwork(meta.title, meta.artist).catch(() => null);
        return {
          title: meta.title,
          artist: meta.artist,
          language: lang || globalLang,
          mood: globalMood !== 'Auto' ? globalMood : meta.mood,
          url: mediaUrl,
          imageUrl: art,
          duration: 0,
        };
      });

      const validTracks = parsedItems.filter(Boolean);
      if (validTracks.length === 0) {
        toast.error('No valid audio URLs found (lines must contain an http(s):// or / URL).');
        return;
      }

      const res = await fetch(`${API_BASE}/api/songs`, {
        method: 'POST',
        credentials: useCredentials ? 'include' : undefined,
        headers: {
          'Content-Type': 'application/json',
          ...headers,
        },
        body: JSON.stringify({ tracks: validTracks }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok || !data?.success) {
        throw new Error(data?.error || 'Failed to save URL block.');
      }

      onSongsPublished(Array.isArray(data.songs) ? data.songs : []);
      setRawUrlBlock('');
      toast.success(
        `Imported ${data.insertedCount} tracks (${data.skippedCount || 0} duplicates skipped).`
      );
    } catch (err: any) {
      toast.error(err?.message || 'Failed to import URL block.');
    } finally {
      setIsImportingUrls(false);
    }
  };

  const readyOrErrorCount = queue.filter((q) => q.status === 'ready' || q.status === 'error').length;
  const inspectingCount = queue.filter((q) => q.status === 'inspecting').length;

  return (
    <div className="rounded-3xl bg-white/[0.05] backdrop-blur-2xl border border-white/15 p-5 sm:p-6 space-y-5 shadow-[0_18px_50px_rgba(0,0,0,0.4)]">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-white flex items-center gap-2">
            <ListPlus className="w-5 h-5 text-rose-400" />
            Block Song Uploader (Multi-Track)
          </h2>
          <p className="text-xs text-white/55 mt-0.5">
            Select multiple audio files or a folder — titles, artists, covers &amp; moods are auto-filled cleanly.
          </p>
        </div>
        <div className="inline-flex p-1 rounded-full bg-black/40 border border-white/12 self-start">
          <button
            type="button"
            onClick={() => setMode('files')}
            className={`px-3.5 py-1.5 rounded-full text-xs font-semibold transition-all ${
              mode === 'files'
                ? 'bg-gradient-to-r from-red-600 to-rose-500 text-white shadow'
                : 'text-white/65 hover:text-white'
            }`}
          >
            Files / Folder
          </button>
          <button
            type="button"
            onClick={() => setMode('urls')}
            className={`px-3.5 py-1.5 rounded-full text-xs font-semibold transition-all ${
              mode === 'urls'
                ? 'bg-gradient-to-r from-red-600 to-rose-500 text-white shadow'
                : 'text-white/65 hover:text-white'
            }`}
          >
            URLs Block
          </button>
        </div>
      </div>

      {/* Shared Block Defaults */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div>
          <label className="text-[11px] font-semibold uppercase tracking-wider text-white/60">
            Block Language
          </label>
          <select
            value={globalLang}
            onChange={(e) => applyLanguageAll(e.target.value)}
            disabled={isPublishing || isImportingUrls}
            className="mt-1 w-full bg-black/45 border border-white/15 rounded-xl px-3 py-2 text-xs text-white focus:outline-none focus:border-rose-400/60"
          >
            {LANGUAGES.map((l) => (
              <option key={l} value={l}>
                {l}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="text-[11px] font-semibold uppercase tracking-wider text-white/60">
            Override Mood (optional)
          </label>
          <select
            value={globalMood}
            onChange={(e) => applyMoodAll(e.target.value)}
            disabled={isPublishing || isImportingUrls}
            className="mt-1 w-full bg-black/45 border border-white/15 rounded-xl px-3 py-2 text-xs text-white focus:outline-none focus:border-rose-400/60"
          >
            {MOODS.map((m) => (
              <option key={m} value={m}>
                {m === 'Auto' ? 'Auto-detect per song' : m}
              </option>
            ))}
          </select>
        </div>
      </div>

      {mode === 'files' ? (
        <>
          <input
            ref={multiInputRef}
            type="file"
            multiple
            accept="audio/*,.mp3,.wav,.flac,.m4a,.ogg,.aac"
            onChange={(e) => {
              if (e.target.files) enqueueAudioFiles(e.target.files);
              e.target.value = '';
            }}
            className="hidden"
          />
          <input
            ref={folderInputRef}
            type="file"
            multiple
            {...({ webkitdirectory: '', directory: '' } as any)}
            onChange={(e) => {
              if (e.target.files) enqueueAudioFiles(e.target.files);
              e.target.value = '';
            }}
            className="hidden"
          />

          <div
            onDragEnter={(e) => {
              e.preventDefault();
              setIsDragging(true);
            }}
            onDragOver={(e) => {
              e.preventDefault();
              setIsDragging(true);
            }}
            onDragLeave={(e) => {
              e.preventDefault();
              setIsDragging(false);
            }}
            onDrop={(e) => {
              e.preventDefault();
              setIsDragging(false);
              if (!isPublishing && e.dataTransfer.files?.length) {
                enqueueAudioFiles(e.dataTransfer.files);
              }
            }}
            className={`rounded-2xl border-2 border-dashed p-5 text-center transition-all ${
              isDragging
                ? 'border-rose-400 bg-rose-500/15'
                : 'border-white/20 bg-black/30 hover:border-rose-400/45'
            }`}
          >
            <p className="text-sm font-bold text-white">
              Drag &amp; drop an album or block of songs here
            </p>
            <p className="text-xs text-white/50 mt-1">
              Supports batch MP3, M4A, FLAC, WAV, OGG &amp; AAC (up to 150 songs per batch)
            </p>
            <div className="mt-4 flex flex-wrap justify-center gap-2.5">
              <button
                type="button"
                disabled={isPublishing}
                onClick={() => multiInputRef.current?.click()}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-full bg-white text-[#120408] text-xs font-bold hover:bg-rose-50 disabled:opacity-50"
              >
                <Upload className="w-3.5 h-3.5" />
                Select Multiple Songs
              </button>
              <button
                type="button"
                disabled={isPublishing}
                onClick={() => folderInputRef.current?.click()}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-full bg-white/10 hover:bg-white/20 border border-white/15 text-xs font-bold text-white disabled:opacity-50"
              >
                <FolderOpen className="w-3.5 h-3.5 text-rose-300" />
                Select Entire Folder
              </button>
            </div>
          </div>

          {queue.length > 0 && (
            <div className="space-y-3">
              <div className="flex items-center justify-between text-xs text-white/70">
                <span>
                  {queue.length} track{queue.length === 1 ? '' : 's'} queued
                  {inspectingCount > 0 ? ` • reading tags (${inspectingCount})...` : ''}
                </span>
                <button
                  type="button"
                  disabled={isPublishing}
                  onClick={() => setQueue([])}
                  className="text-rose-300 hover:text-rose-200 inline-flex items-center gap-1 disabled:opacity-40"
                >
                  <Trash2 className="w-3.5 h-3.5" /> Clear Queue
                </button>
              </div>

              <div className="max-h-72 overflow-y-auto space-y-2 pr-1">
                {queue.map((item) => (
                  <div
                    key={item.id}
                    className="flex items-center gap-3 rounded-2xl bg-black/35 border border-white/10 p-2.5"
                  >
                    <div className="w-10 h-10 rounded-xl bg-white/10 overflow-hidden shrink-0 flex items-center justify-center">
                      {item.imageUrl ? (
                        <img src={item.imageUrl} alt={item.title} className="w-full h-full object-cover" />
                      ) : (
                        <Music2 className="w-4 h-4 text-rose-300" />
                      )}
                    </div>
                    <div className="flex-1 min-w-0 grid grid-cols-1 sm:grid-cols-2 gap-1.5">
                      <input
                        type="text"
                        value={item.title}
                        disabled={isPublishing || item.status === 'done'}
                        onChange={(e) =>
                          setQueue((prev) =>
                            prev.map((q) => (q.id === item.id ? { ...q, title: e.target.value } : q))
                          )
                        }
                        className="bg-white/[0.06] border border-white/10 rounded-lg px-2.5 py-1 text-xs text-white truncate"
                      />
                      <input
                        type="text"
                        value={item.artist}
                        disabled={isPublishing || item.status === 'done'}
                        onChange={(e) =>
                          setQueue((prev) =>
                            prev.map((q) => (q.id === item.id ? { ...q, artist: e.target.value } : q))
                          )
                        }
                        className="bg-white/[0.06] border border-white/10 rounded-lg px-2.5 py-1 text-xs text-white/80 truncate"
                      />
                    </div>
                    <div className="flex items-center gap-2 shrink-0">
                      {item.status === 'inspecting' && (
                        <Loader2 className="w-4 h-4 animate-spin text-white/50" />
                      )}
                      {item.status === 'ready' && (
                        <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-white/10 text-white/75">
                          Ready
                        </span>
                      )}
                      {item.status === 'uploading' && (
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-rose-500/25 text-rose-200">
                          {item.progress}%
                        </span>
                      )}
                      {item.status === 'done' && (
                        <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                      )}
                      {item.status === 'error' && (
                        <span
                          title={item.error}
                          className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-red-500/25 text-red-200"
                        >
                          Error
                        </span>
                      )}
                      {!isPublishing && item.status !== 'done' && (
                        <button
                          type="button"
                          onClick={() => setQueue((prev) => prev.filter((q) => q.id !== item.id))}
                          aria-label="Remove track from queue"
                          className="p-1 rounded-full hover:bg-white/10 text-white/45 hover:text-white"
                        >
                          <X className="w-3.5 h-3.5" />
                        </button>
                      )}
                    </div>
                  </div>
                ))}
              </div>

              <div className="flex justify-end">
                <button
                  type="button"
                  disabled={isPublishing || readyOrErrorCount === 0 || inspectingCount > 0}
                  onClick={handleUploadBlock}
                  className="inline-flex items-center gap-2 px-5 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-xs sm:text-sm font-bold text-white shadow-[0_8px_24px_rgba(220,38,68,0.35)] disabled:opacity-45"
                >
                  {isPublishing ? (
                    <Loader2 className="w-4 h-4 animate-spin" />
                  ) : (
                    <Upload className="w-4 h-4" />
                  )}
                  <span>
                    {isPublishing
                      ? 'Uploading Block...'
                      : `Upload All (${readyOrErrorCount} Track${readyOrErrorCount === 1 ? '' : 's'})`}
                  </span>
                </button>
              </div>
            </div>
          )}
        </>
      ) : (
        <div className="space-y-3">
          <textarea
            rows={5}
            value={rawUrlBlock}
            disabled={isImportingUrls}
            onChange={(e) => setRawUrlBlock(e.target.value)}
            placeholder={
              'Paste one song per line:\nTum Hi Ho | Arijit Singh | Hindi | https://res.cloudinary.com/.../tum-hi-ho.mp3\nhttps://example.com/music/track2.mp3'
            }
            className="w-full rounded-2xl bg-black/40 border border-white/15 p-3.5 text-xs text-white placeholder:text-white/35 focus:outline-none focus:border-rose-400/55 font-mono"
          />
          <div className="flex items-center justify-between gap-3">
            <span className="text-[11px] text-white/50">
              Format: <code className="text-white/75">Title | Artist | Language | AudioURL</code> or plain URL per line
            </span>
            <button
              type="button"
              disabled={isImportingUrls || !rawUrlBlock.trim()}
              onClick={handleImportUrlBlock}
              className="inline-flex items-center gap-1.5 px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-xs font-bold text-white disabled:opacity-45 shrink-0"
            >
              {isImportingUrls ? (
                <Loader2 className="w-3.5 h-3.5 animate-spin" />
              ) : (
                <Link2 className="w-3.5 h-3.5" />
              )}
              <span>{isImportingUrls ? 'Enriching & Saving...' : 'Import Block'}</span>
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
