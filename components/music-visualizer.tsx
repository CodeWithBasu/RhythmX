"use client"

import { SlideTabs } from "@/components/ui/slide-tabs";
import GlassSurface from "@/components/ui/glass-surface";
import React, { useState, useEffect, useRef, useMemo, useCallback } from "react"
import { motion, AnimatePresence, LayoutGroup } from "framer-motion"
import { Upload, Home, Search, Library, PlusCircle, Database, Share2, Users, SkipBack, SkipForward, Shuffle, Repeat, Headphones, ChevronDown, ChevronUp, User, ChevronLeft, ChevronRight, X, Send, Heart, AlertCircle, RotateCcw, Sparkles, Clock, FolderOpen, ListMusic, Disc3, Play, Pause, FileAudio, ImagePlus, Trash2, Pencil, Volume2, VolumeX, Calendar, Copy, ExternalLink, Gauge, Globe2, Music2, Radio, ArrowDown, Download, Moon, MoreVertical, FileText, BookmarkPlus, BookmarkCheck, Check } from "lucide-react"
import Link from "next/link"
import { ProfileDropdown } from "@/components/ui/profile-dropdown";
import PulseHeart from "@/components/ui/pulse-heart";
import FloatingMenu, { type FloatingMenuItem } from "@/components/ui/floating-menu";
import { HomeHeroCarousel } from "@/components/ui/home-hero-carousel";
import { LivingMeshBackground } from "@/components/ui/living-mesh-background";
import { BatchUploadPanel } from "@/components/ui/batch-upload-panel";
import { PlayingIndicator } from "@/components/ui/playing-indicator";
import { PullToRefreshBadge, ScallopedRosetteSvg } from "@/components/ui/pull-to-refresh";
import { TiltedArtwork3D } from "@/components/ui/tilted-artwork-3d";
import { WavyScrubber } from "@/components/ui/wavy-scrubber";
import { EngagementSuiteHub, LiveChatPanel, type ChatMessageItem } from "@/components/ui/engagement-suite";
import { API_BASE } from "@/lib/api-base";
import { uploadMediaAsset } from "@/lib/audio-upload";
import {
  buildRotatingShelf,
  buildTrendingCarouselTracks,
  extractCanonicalBaseTitle,
  extractPrimaryArtistKey,
  rankAndDeduplicateTracks,
} from "@/lib/track-ranking";
import {
  artworkCache,
  computeDynamicThemeColors,
  DYNAMIC_PALETTE_OPTIONS,
  extractArtworkColor,
  extractArtworkPalette,
  fetchCachedArtwork,
  peekArtworkColor,
  peekArtworkPalette,
  resolveSongArtistName as resolveSongArtist,
  type DynamicPaletteMode,
} from "@/lib/artwork-cache";
import { useAuth } from "@/contexts/AuthContext";
import { useDevice } from "@/hooks/use-device"
import { getPusherClient, setPusherBearerToken, setPusherJoinToken } from "@/lib/pusher-client"
import { toast } from "sonner"

const getSongKey = (song: any): string => String(song?.id || song?._id || song?.title || '');

const WORLD_DISCOVER_CATEGORIES = [
  { id: 'trending', label: 'Trending Hits' },
  { id: 'odia', label: 'Odia' },
  { id: 'hindi90s', label: '90s Hindi' },
  { id: 'punjabi', label: 'Punjabi' },
  { id: 'english', label: 'English' },
  { id: 'instrumental', label: 'Instrumental' },
] as const;

interface TrackInsights {
  artistName?: string;
  albumName?: string;
  genre?: string;
  releaseYear?: string;
  country?: string;
  artworkUrl?: string;
  artistBio?: string;
  wikiUrl?: string;
  artistThumbnail?: string;
}

const trackInsightsCache = new Map<string, TrackInsights>();

const formatRowDuration = (seconds?: number) => {
  if (!seconds || isNaN(seconds) || seconds <= 0) return null;
  const m = Math.floor(seconds / 60);
  const s = Math.floor(seconds % 60);
  return `${m}:${s.toString().padStart(2, '0')}`;
};

const getSongSubtitle = (song: any) => {
  const artist = resolveSongArtist(song);
  const parts = [artist];
  if (song?.language && song.language !== 'Unknown') parts.push(song.language);
  const dur = formatRowDuration(song?.duration);
  if (dur) parts.push(dur);
  return parts.join(' • ');
};

const GridAlbumArt = ({ song }: { song: any }) => {
  const cleanTitle = (song?.title || '').replace('~/', '').trim();
  const [imgUrl, setImgUrl] = React.useState<string | null>(
    song.imageUrl || artworkCache.get(cleanTitle) || null
  );

  React.useEffect(() => {
    if (song.imageUrl) {
      setImgUrl(song.imageUrl);
      return;
    }
    if (artworkCache.has(cleanTitle)) {
      setImgUrl(artworkCache.get(cleanTitle) ?? null);
      return;
    }

    let isMounted = true;
    fetchCachedArtwork(song.title || '').then((url) => {
      if (isMounted && url) setImgUrl(url);
    });
    return () => {
      isMounted = false;
    };
  }, [song.title, song.imageUrl, cleanTitle]);

  if (imgUrl) {
    return (
      <img
        src={imgUrl}
        alt={song.title}
        onError={() => setImgUrl(null)}
        className="w-full h-full object-cover group-hover:scale-110 transition-transform duration-500"
      />
    );
  }

  return <Headphones className="text-white/25 w-6 h-6 m-auto absolute inset-0 group-hover:scale-110 transition-transform duration-500" />;
};




const SONG_SCROLL_INITIAL = { opacity: 0.2, scale: 0.84 };
const SONG_SCROLL_VISIBLE = { opacity: 1, scale: 1 };
const SONG_SCROLL_TRANSITION = { type: "spring" as const, stiffness: 220, damping: 26, mass: 0.75 };
const SONG_SCROLL_TAP = { scale: 0.97 };

/** Animates a song item smoothly from a smaller scale up to full size as it scrolls into view. */
const ScrollScaleItem = React.memo(({
  children,
  scrollContainerRef,
  onClick,
  className,
}: {
  children: React.ReactNode;
  scrollContainerRef: React.RefObject<HTMLDivElement | null>;
  onClick?: () => void;
  className?: string;
}) => {
  const viewport = useMemo(
    () => ({ root: scrollContainerRef, once: true, amount: 0.08 as const }),
    [scrollContainerRef]
  );

  return (
    <motion.div
      initial={SONG_SCROLL_INITIAL}
      whileInView={SONG_SCROLL_VISIBLE}
      whileTap={SONG_SCROLL_TAP}
      viewport={viewport}
      transition={SONG_SCROLL_TRANSITION}
      onClick={onClick}
      className={`will-change-transform origin-center ${className || ''}`}
    >
      {children}
    </motion.div>
  );
});
ScrollScaleItem.displayName = 'ScrollScaleItem';

const SongCarousel = React.memo(({
  title,
  songs,
  onPlay,
  scrollContainerRef,
  activeSongId,
  isPlaying,
  defaultExpanded = false,
}: {
  title: string;
  songs: any[];
  onPlay: (song: any) => void;
  scrollContainerRef: React.RefObject<HTMLDivElement | null>;
  activeSongId?: string | null;
  isPlaying?: boolean;
  defaultExpanded?: boolean;
}) => {
  const [expanded, setExpanded] = useState(defaultExpanded);
  const previewLimit = 5;
  const visibleSongs = expanded ? songs : songs.slice(0, previewLimit);

  return (
    <section className="px-6 mt-4">
      <div className="flex items-center justify-between mb-4">
        <h2 className="text-lg font-bold text-white">{title}</h2>
        {songs.length > previewLimit && (
          <button
            type="button"
            onClick={() => setExpanded((prev) => !prev)}
            className="text-xs font-medium text-white/60 hover:text-white transition-colors cursor-pointer"
          >
            {expanded ? "Show less" : `View all (${songs.length})`}
          </button>
        )}
      </div>
      <div className="flex flex-col gap-3">
        {visibleSongs.map((song, index) => {
          const songKey = song.id || song._id || song.title;
          const isCurrent = Boolean(activeSongId && songKey === activeSongId);

          return (
            <ScrollScaleItem
              key={`list-${title}-${song.id || song._id || index}`}
              scrollContainerRef={scrollContainerRef}
              onClick={() => onPlay(song)}
              className={`flex items-center gap-4 p-2 backdrop-blur-2xl border shadow-[0_8px_24px_rgba(0,0,0,0.2)] rounded-[24px] cursor-pointer group transition-colors ${
                isCurrent
                  ? "bg-white/[0.15] border-red-500/45 shadow-[0_8px_28px_rgba(239,68,68,0.2)]"
                  : "bg-white/[0.08] border-white/10 hover:bg-white/[0.12]"
              }`}
            >
              <div className={`w-12 h-12 shrink-0 rounded-full overflow-hidden shadow-md border relative bg-white/5 ${isCurrent ? "border-red-400/50" : "border-white/5"}`}>
                <GridAlbumArt song={song} />
              </div>
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2 min-w-0">
                  <h4 className={`font-bold text-sm truncate ${isCurrent ? "text-[#ff6b85]" : "text-white"}`}>{song.title}</h4>
                  {isCurrent && (
                    <PlayingIndicator isPlaying={Boolean(isPlaying)} color="#fb7185" bars={3} />
                  )}
                </div>
                <p className="text-white/60 text-[10px] truncate mt-0.5">{getSongSubtitle(song)}</p>
              </div>
              <button
                type="button"
                aria-label={isCurrent && isPlaying ? `Pause ${song.title}` : `Play ${song.title}`}
                className={`w-8 h-8 mr-2 rounded-full backdrop-blur-xl border shadow-[0_4px_12px_rgba(0,0,0,0.2)] flex items-center justify-center text-white transition-all shrink-0 ${
                  isCurrent
                    ? "bg-red-600/90 border-red-400/50 opacity-100"
                    : "bg-white/[0.1] border-white/[0.2] opacity-80 group-hover:opacity-100 group-hover:bg-white/[0.2]"
                }`}
              >
                {isCurrent && isPlaying ? (
                  <svg width="11" height="11" viewBox="0 0 24 24" fill="white"><path d="M6 4h4v16H6V4zm8 0h4v16h-4V4z" /></svg>
                ) : (
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="white" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polygon points="5 3 19 12 5 21 5 3"></polygon></svg>
                )}
              </button>
            </ScrollScaleItem>
          );
        })}
      </div>
    </section>
  );
});
SongCarousel.displayName = 'SongCarousel';

export default function Component() {

  const { user, loading: authLoading } = useAuth();
  const device = useDevice()
  const activeBars = device === 'mobile' ? 48 : device === 'tablet' ? 68 : 88;

  const barsRef = useRef(activeBars)

  useEffect(() => {
    barsRef.current = activeBars
    audioDataRef.current = new Array(activeBars).fill(0.02)
  }, [activeBars])

  const [isPlaying, setIsPlaying] = useState(false)
  const audioDataRef = useRef<number[]>(new Array(88).fill(0.02))
  const [currentTrack, setCurrentTrack] = useState<string>("")
  const [hasAudio, setHasAudio] = useState(false)
  const [isInitialized, setIsInitialized] = useState(false)
  const [currentTime, setCurrentTime] = useState(0)
  const [duration, setDuration] = useState(0)
  const [songs, setSongs] = useState<any[]>([])
  const [playQueue, setPlayQueue] = useState<any[]>([])
  const [audioError, setAudioError] = useState<string | null>(null)
  const [isMuted, setIsMuted] = useState(false)
  const [isLoadingSongs, setIsLoadingSongs] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [activeTab, setActiveTab] = useState("home");
  const [activeCategory, setActiveCategory] = useState<"all" | "flight" | "sad" | "romantic">("all");
  const [isPartyModalOpen, setIsPartyModalOpen] = useState(false);
  const [partyModalTab, setPartyModalTab] = useState<'controls' | 'chat'>('controls');
  const [partyChatMessages, setPartyChatMessages] = useState<ChatMessageItem[]>([]);
  const [joinPartyInput, setJoinPartyInput] = useState("");
  const [isContactModalOpen, setIsContactModalOpen] = useState(false);
  const [contactModalTab, setContactModalTab] = useState<'support' | 'feedback' | 'chat'>('support');
  const [isNotificationsOpen, setIsNotificationsOpen] = useState(false);
  const [notificationsRead, setNotificationsRead] = useState(false);
  const notifContainerRef = useRef<HTMLDivElement | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [followedArtists, setFollowedArtists] = useState<string[]>([]);
  const [editingTrack, setEditingTrack] = useState<any | null>(null);
  const [editTrackForm, setEditTrackForm] = useState({ title: '', artist: '', language: 'English', mood: 'Auto' });
  const [savingTrackEdit, setSavingTrackEdit] = useState(false);
  const [deletingTrack, setDeletingTrack] = useState<any | null>(null);
  const [deletingTrackBusy, setDeletingTrackBusy] = useState(false);
  const hardwareAccelRef = useRef(true);
  const streamingQualityRef = useRef('High Quality');
  const crossfadeSecRef = useRef(3);
  const autoShowLyricsRef = useRef(false);
  const fadeIntervalRef = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    const loadSettingsFromStorage = () => {
      try {
        const hw = localStorage.getItem('rhythmx_hardware_accel');
        if (hw !== null) hardwareAccelRef.current = hw === 'true';

        const sq = localStorage.getItem('rhythmx_streaming_quality');
        if (sq) {
          streamingQualityRef.current = sq;
          if (audioRef.current) {
            audioRef.current.preload = sq === 'Data Saver' ? 'metadata' : 'auto';
          }
        }

        const sl = localStorage.getItem('rhythmx_show_lyrics');
        if (sl !== null) autoShowLyricsRef.current = sl === 'true';

        const cf = localStorage.getItem('rhythmx_crossfade');
        if (cf !== null) {
          const parsed = parseInt(cf, 10);
          if (!Number.isNaN(parsed)) crossfadeSecRef.current = Math.max(0, Math.min(10, parsed));
        }

        const followedRaw = localStorage.getItem('rhythmx_followed_artists');
        if (followedRaw) {
          const parsed = JSON.parse(followedRaw);
          if (Array.isArray(parsed)) setFollowedArtists(parsed);
        }
      } catch {}
    };

    loadSettingsFromStorage();
    window.addEventListener('focus', loadSettingsFromStorage);
    window.addEventListener('storage', loadSettingsFromStorage);
    return () => {
      window.removeEventListener('focus', loadSettingsFromStorage);
      window.removeEventListener('storage', loadSettingsFromStorage);
      if (fadeIntervalRef.current) clearInterval(fadeIntervalRef.current);
      localObjectUrlsRef.current.forEach((url) => URL.revokeObjectURL(url));
      if (audioContextRef.current && audioContextRef.current.state !== 'closed') {
        audioContextRef.current.close().catch(() => {});
      }
    };
    }, []);
    const [isLyricsExpanded, setIsLyricsExpanded] = useState(false)
    const [likedSongs, setLikedSongs] = useState<string[]>([])
    const [songLikeCounts, setSongLikeCounts] = useState<Record<string, number>>({})
    const [recentHistoryKeys, setRecentHistoryKeys] = useState<string[]>([])
    const [recentSearchTerms, setRecentSearchTerms] = useState<string[]>([])
    const [libraryFilter, setLibraryFilter] = useState<'all' | 'uploads' | 'liked' | 'recent' | 'local'>('all')
    const [localTracks, setLocalTracks] = useState<any[]>([])
    const localObjectUrlsRef = useRef<string[]>([])
    const searchInputRef = useRef<HTMLInputElement | null>(null)
    const [isDockCollapsed, setIsDockCollapsed] = useState(false)
    const lastScrollTopRef = useRef(0)
    const scrollDirAccumRef = useRef(0)
    const [pullDistance, setPullDistance] = useState(0)
    const pullDistanceRef = useRef(0)
    const [isRefreshing, setIsRefreshing] = useState(false)
    const isRefreshingRef = useRef(false)
    const pullGestureRef = useRef<{ active: boolean; mode: 'touch' | 'mouse'; startX: number; startY: number; pulling: boolean }>({
      active: false,
      mode: 'touch',
      startX: 0,
      startY: 0,
      pulling: false,
    })
    const wheelOverscrollRef = useRef<{ accum: number; lastAt: number }>({ accum: 0, lastAt: 0 })
    const PTR_THRESHOLD = 54
    const [miniDragY, setMiniDragY] = useState(0)
    const miniDragYRef = useRef(0)
    const [isMiniDragging, setIsMiniDragging] = useState(false)
    const miniDragRef = useRef<{
      active: boolean;
      pointerId: number | null;
      startX: number;
      startY: number;
      moved: boolean;
    }>({ active: false, pointerId: null, startX: 0, startY: 0, moved: false })
    const miniDidDragRef = useRef(false)

    const getOrCreateGuestId = useCallback(() => {
      if (typeof window === 'undefined') return '';
      try {
        let guestId = localStorage.getItem('rhythmx_guest_id');
        if (!guestId || !/^[a-zA-Z0-9_-]{8,64}$/.test(guestId)) {
          guestId = typeof crypto !== 'undefined' && crypto.randomUUID
            ? crypto.randomUUID()
            : `guest_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
          localStorage.setItem('rhythmx_guest_id', guestId);
        }
        return guestId;
      } catch {
        return '';
      }
    }, []);

    useEffect(() => {
      try {
        const saved = localStorage.getItem('rhythmx_liked_songs')
        if (saved) setLikedSongs(JSON.parse(saved))
        const savedHistory = localStorage.getItem('rhythmx_recent_history')
        if (savedHistory) {
          const parsed = JSON.parse(savedHistory)
          if (Array.isArray(parsed)) setRecentHistoryKeys(parsed)
        }
        const savedSearches = localStorage.getItem('rhythmx_recent_searches')
        if (savedSearches) {
          const parsed = JSON.parse(savedSearches)
          if (Array.isArray(parsed)) setRecentSearchTerms(parsed.filter((item) => typeof item === 'string'))
        }
      } catch (e) {}
    }, [])

    useEffect(() => {
      if (authLoading) return;
      let cancelled = false;

      const syncLikesFromBackend = async () => {
        try {
          const headers: Record<string, string> = {};
          if (user) {
            const token = await user.getIdToken();
            if (token) headers['Authorization'] = `Bearer ${token}`;
          }
          let storedGuestToken = '';
          try {
            storedGuestToken = localStorage.getItem('rhythmx_guest_token') || '';
          } catch {}
          if (storedGuestToken) headers['x-guest-token'] = storedGuestToken;

          const res = await fetch(`${API_BASE}/api/songs/like`, {
            headers,
            credentials: 'include',
            cache: 'no-store',
          });
          if (!res.ok) return;
          const data = await res.json();
          if (cancelled) return;

          if (typeof data.guestToken === 'string' && data.guestToken) {
            try {
              localStorage.setItem('rhythmx_guest_token', data.guestToken);
            } catch {}
          }
          if (Array.isArray(data.likedIds)) {
            setLikedSongs(data.likedIds);
            try {
              localStorage.setItem('rhythmx_liked_songs', JSON.stringify(data.likedIds));
            } catch (e) {}
          }
          if (data.counts && typeof data.counts === 'object') {
            setSongLikeCounts(prev => ({ ...prev, ...data.counts }));
          }
        } catch (err) {
          console.error('Failed to load liked songs from backend:', err);
        }
      };

      syncLikesFromBackend();
      return () => {
        cancelled = true;
      };
    }, [user, authLoading]);

    const handleSongLike = useCallback(async (songObj: any, nextLiked: boolean, nextCount: number) => {
      const songKey = getSongKey(songObj);
      if (!songKey) return;

      const prevLiked = likedSongs.includes(songKey);
      const prevCount = songLikeCounts[songKey] ?? songObj?.likesCount ?? 0;

      setLikedSongs(prev => {
        const next = nextLiked
          ? (prev.includes(songKey) ? prev : [...prev, songKey])
          : prev.filter(id => id !== songKey);
        try {
          localStorage.setItem('rhythmx_liked_songs', JSON.stringify(next));
        } catch (e) {}
        return next;
      });
      setSongLikeCounts(prev => ({ ...prev, [songKey]: Math.max(0, nextCount) }));

      const mongoId = songObj?.id;
      if (!mongoId || !/^[a-fA-F0-9]{24}$/.test(mongoId)) return;

      try {
        const headers: Record<string, string> = { 'Content-Type': 'application/json' };
        if (user) {
          const token = await user.getIdToken();
          if (token) headers['Authorization'] = `Bearer ${token}`;
        }
        try {
          const storedGuestToken = localStorage.getItem('rhythmx_guest_token');
          if (storedGuestToken) headers['x-guest-token'] = storedGuestToken;
        } catch {}

        const res = await fetch(`${API_BASE}/api/songs/like`, {
          method: 'POST',
          credentials: 'include',
          headers,
          body: JSON.stringify({ songId: mongoId, liked: nextLiked }),
        });

        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();

        if (typeof data.guestToken === 'string' && data.guestToken) {
          try {
            localStorage.setItem('rhythmx_guest_token', data.guestToken);
          } catch {}
        }

        setLikedSongs(prev => {
          const next = data.liked
            ? (prev.includes(songKey) ? prev : [...prev, songKey])
            : prev.filter(id => id !== songKey);
          try {
            localStorage.setItem('rhythmx_liked_songs', JSON.stringify(next));
          } catch (e) {}
          return next;
        });
        if (typeof data.likesCount === 'number') {
          setSongLikeCounts(prev => ({ ...prev, [songKey]: data.likesCount }));
        }
      } catch (err) {
        console.error('Failed to update song like:', err);
        setLikedSongs(prev => {
          const reverted = prevLiked
            ? (prev.includes(songKey) ? prev : [...prev, songKey])
            : prev.filter(id => id !== songKey);
          try {
            localStorage.setItem('rhythmx_liked_songs', JSON.stringify(reverted));
          } catch (e) {}
          return reverted;
        });
        setSongLikeCounts(prev => ({ ...prev, [songKey]: prevCount }));
        toast.error('Could not update like. Please try again.');
      }
    }, [user, likedSongs, songLikeCounts, getOrCreateGuestId]);
  const [isBuffering, setIsBuffering] = useState(false)
  const [syncOffset, setSyncOffset] = useState(0)
  const syncOffsetRef = useRef(0)
  syncOffsetRef.current = syncOffset
  const serverClockRef = useRef<{ offsetFromPerfMs: number; bestRttMs: number; calibrated: boolean }>({
    offsetFromPerfMs: 0,
    bestRttMs: Number.POSITIVE_INFINITY,
    calibrated: false,
  })
  const guestAnchorRef = useRef<{
    songId: string;
    baseTimeSec: number;
    anchorServerMs: number;
    isPlaying: boolean;
    playbackRate: number;
    syncSeq: number;
  } | null>(null)
  const hostSyncSeqRef = useRef(0)
  const lastAppliedSeqRef = useRef(0)
  const lastAppliedServerMsRef = useRef(0)
  const lastRemoteSeekPerfRef = useRef(0)
  const pendingGuestSnapRef = useRef(false)
  const isGuestWarpingRef = useRef(false)
  const lastRestPutPerfRef = useRef(0)
  const [dragActive, setDragActive] = useState(false)
  const [newSongMeta, setNewSongMeta] = useState({ title: '', artist: '', url: '', imageUrl: '', language: 'English', mood: 'Auto' })
  const [selectedFile, setSelectedFile] = useState<File | null>(null)
  const [uploadProgress, setUploadProgress] = useState(0)
  const [uploadStage, setUploadStage] = useState('')
  const [isUploadingTrack, setIsUploadingTrack] = useState(false)
  const [createDragActive, setCreateDragActive] = useState(false)
  const [createDetectedDuration, setCreateDetectedDuration] = useState(0)
  const [createAudioPreviewUrl, setCreateAudioPreviewUrl] = useState<string | null>(null)
  const [isCreatePreviewPlaying, setIsCreatePreviewPlaying] = useState(false)
  const createPreviewAudioRef = useRef<HTMLAudioElement | null>(null)
  const createAudioInputRef = useRef<HTMLInputElement | null>(null)
  const createCoverInputRef = useRef<HTMLInputElement | null>(null)
  const [searchQuery, setSearchQuery] = useState("")
  const [discoverTracks, setDiscoverTracks] = useState<any[]>([])
  const [isDiscovering, setIsDiscovering] = useState(false)
  const [discoverCategory, setDiscoverCategory] = useState<string>('trending')
  const [homeWorldTracks, setHomeWorldTracks] = useState<any[]>([])
  const [isHomeWorldLoading, setIsHomeWorldLoading] = useState(false)
  const [homeWorldCategory, setHomeWorldCategory] = useState<string>('odia')
  const [homeMixSeed, setHomeMixSeed] = useState<number>(1)
  const [savingExternalKeys, setSavingExternalKeys] = useState<Record<string, boolean>>({})

  useEffect(() => {
    setHomeMixSeed(Math.floor(Date.now() / 1000) ^ Math.floor(Math.random() * 0x7fffffff));
    const timer = window.setInterval(() => {
      setHomeMixSeed((prev) => prev + 1);
    }, 150_000);
    return () => window.clearInterval(timer);
  }, []);
  const localFileRef = useRef<HTMLInputElement>(null)
  const [theme, setTheme] = useState("neon")
  const themeRef = useRef(theme)
  useEffect(() => { themeRef.current = theme }, [theme])
  
  const isPlayingRef = useRef(isPlaying)
  useEffect(() => { isPlayingRef.current = isPlaying }, [isPlaying])
  const [isShuffle, setIsShuffle] = useState(false)
  const [isRepeat, setIsRepeat] = useState(false)
  const [is8DMode, setIs8DMode] = useState(false)
  const [playbackRate, setPlaybackRate] = useState<number>(1)
  const [albumArtUrl, setAlbumArtUrl] = useState<string | null>(null)
  const [ambientRgb, setAmbientRgb] = useState<[number, number, number]>([184, 52, 92])
  const [ambientPalette, setAmbientPalette] = useState<[number, number, number][]>(() => peekArtworkPalette(null, 'RhythmX'))
  const [dynamicPalette, setDynamicPalette] = useState<DynamicPaletteMode>('expressive')
  const dynamicThemeColors = useMemo(
    () => computeDynamicThemeColors(ambientRgb, dynamicPalette, ambientPalette),
    [ambientRgb, dynamicPalette, ambientPalette]
  )
  const [playerViewMode, setPlayerViewMode] = useState<'song' | 'visualizer' | 'lyrics'>('visualizer')
  const [sleepMinutes, setSleepMinutes] = useState<number | null>(null)
  const [isPlayerMoreOpen, setIsPlayerMoreOpen] = useState(false)
  const [isPlayerQueueOpen, setIsPlayerQueueOpen] = useState(false)
  const stageLyricsRef = useRef<HTMLDivElement | null>(null)

  useEffect(() => {
    try {
      const savedPalette = localStorage.getItem('rhythmx_dynamic_palette') as DynamicPaletteMode | null;
      if (savedPalette && ['monochrome', 'tonal', 'vibrant', 'expressive', 'aurora', 'glow'].includes(savedPalette)) {
        setDynamicPalette(savedPalette);
      }
    } catch {}
  }, [])
  const [trackInsights, setTrackInsights] = useState<TrackInsights | null>(null)
  const [isFetchingInsights, setIsFetchingInsights] = useState(false)
  const [isArtistBioExpanded, setIsArtistBioExpanded] = useState(false)
  const [isPlayerExpanded, setIsPlayerExpanded] = useState(false)
  const detailsSectionRef = useRef<HTMLDivElement | null>(null)

  useEffect(() => {
    if (!sleepMinutes || sleepMinutes <= 0) return;
    const timer = window.setTimeout(() => {
      if (audioRef.current && !audioRef.current.paused) {
        audioRef.current.pause();
      }
      setIsPlaying(false);
      setSleepMinutes(null);
      toast.info('Sleep timer finished — playback paused.');
    }, sleepMinutes * 60 * 1000);
    return () => window.clearTimeout(timer);
  }, [sleepMinutes]);

  const activeModal = editingTrack
    ? 'edit'
    : deletingTrack
      ? 'delete'
      : isPartyModalOpen
        ? 'party'
        : isContactModalOpen
          ? 'contact'
          : null;

  const isHistoryInitRef = useRef(false);

  const minimizePlayer = useCallback(() => {
    const ui = typeof window !== 'undefined' ? window.history.state?.rhythmxUi : null;
    if (ui?.expanded && !ui?.modal) {
      window.history.back();
      return;
    }
    setIsPlayerExpanded(false);
  }, []);

  // Sync browser/mobile back button & swipe-back gestures with player overlay, tabs, and modals
  useEffect(() => {
    if (typeof window === 'undefined') return;
    if (!window.history.state?.rhythmxUi) {
      window.history.replaceState(
        { ...window.history.state, rhythmxUi: { tab: activeTab, expanded: isPlayerExpanded, modal: activeModal } },
        '',
        window.location.href
      );
    }

    const handlePopState = (e: PopStateEvent) => {
      const ui = e.state?.rhythmxUi;
      if (ui) {
        setActiveTab(ui.tab || 'home');
        setIsPlayerExpanded(Boolean(ui.expanded));
        if (ui.modal !== 'edit') setEditingTrack(null);
        if (ui.modal !== 'delete') setDeletingTrack(null);
        setIsPartyModalOpen(ui.modal === 'party');
        setIsContactModalOpen(ui.modal === 'contact');
        return;
      }
      setIsPlayerExpanded(false);
      setEditingTrack(null);
      setDeletingTrack(null);
      setIsPartyModalOpen(false);
      setIsContactModalOpen(false);
      setActiveTab('home');
    };

    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    if (!isHistoryInitRef.current) {
      isHistoryInitRef.current = true;
      return;
    }

    const cur = window.history.state?.rhythmxUi;
    const nextUi = { tab: activeTab, expanded: isPlayerExpanded, modal: activeModal };

    if (
      cur &&
      cur.tab === nextUi.tab &&
      Boolean(cur.expanded) === Boolean(nextUi.expanded) &&
      (cur.modal ?? null) === nextUi.modal
    ) {
      return;
    }

    const wentDeeper =
      !cur ||
      (!cur.modal && nextUi.modal) ||
      (!cur.expanded && nextUi.expanded) ||
      (!nextUi.expanded && !nextUi.modal && nextUi.tab !== cur.tab);

    const nextState = { ...window.history.state, rhythmxUi: nextUi };
    if (wentDeeper) {
      window.history.pushState(nextState, '', window.location.href);
    } else {
      window.history.replaceState(nextState, '', window.location.href);
    }
  }, [activeTab, isPlayerExpanded, activeModal]);

  
  const formatTime = (time: number) => {
    if (!Number.isFinite(time) || time <= 0) return "0:00";
    const minutes = Math.floor(time / 60);
    const seconds = Math.floor(time % 60);
    return `${minutes}:${seconds.toString().padStart(2, '0')}`;
  };

  const toggleFollowArtist = useCallback((artistName: string) => {
    const normalized = artistName.trim();
    if (!normalized) return;
    setFollowedArtists((prev) => {
      const exists = prev.includes(normalized);
      const next = exists ? prev.filter((a) => a !== normalized) : [...prev, normalized];
      try {
        localStorage.setItem('rhythmx_followed_artists', JSON.stringify(next));
      } catch {}
      toast.success(exists ? `Unfollowed ${normalized}` : `Following ${normalized}`);
      return next;
    });
  }, []);

  const [partyId, setPartyId] = useState<string | null>(null)
  const [partyHostKey, setPartyHostKey] = useState<string | null>(null)
  const [partyJoining, setPartyJoining] = useState(false)
  const [isHost, setIsHost] = useState(false)
  const [currentSongObj, setCurrentSongObj] = useState<any>(null)
  const [hasJoinedMobile, setHasJoinedMobile] = useState(false)

  // Real-Time Social Reactions & Party Chat
  const sharedChannelRef = useRef<any>(null);
  const [reactions, setReactions] = useState<{id: string, emoji: string, x: number}[]>([]);

  const addReaction = (emoji: string) => {
    const id = Date.now().toString() + Math.random().toString();
    const x = Math.random() * 80 + 10;
    setReactions(prev => [...prev, { id, emoji, x }]);
    setTimeout(() => setReactions(prev => prev.filter(r => r.id !== id)), 2500);
  };

  const handleSendReaction = (emoji: string) => {
    addReaction(emoji);
    if (sharedChannelRef.current) {
      sharedChannelRef.current.trigger('client-reaction', { emoji });
    }
  };

  const appendIncomingChatMessage = useCallback((payload: any) => {
    if (!payload?.text) return;
    setPartyChatMessages((prev) => [
      ...prev.slice(-40),
      {
        id: payload.id || `peer-${Date.now()}`,
        sender: 'peer',
        author: payload.author || 'Guest',
        text: String(payload.text).slice(0, 500),
        time: payload.time || new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
      },
    ]);
  }, []);

  const handleSendPartyChat = useCallback((text: string) => {
    const trimmed = text.trim();
    if (!trimmed) return;
    const nowLabel = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    const author = user?.displayName || user?.email?.split('@')[0] || (isHost ? 'Host' : 'Listener');
    const msg: ChatMessageItem = {
      id: `chat-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
      sender: 'user',
      author,
      text: trimmed,
      time: nowLabel,
    };
    setPartyChatMessages((prev) => [...prev.slice(-40), msg]);
    if (sharedChannelRef.current) {
      sharedChannelRef.current.trigger('client-chat', {
        id: msg.id,
        author,
        text: trimmed,
        time: nowLabel,
      });
    }
  }, [user?.displayName, user?.email, isHost]);

  useEffect(() => {
    if (typeof window !== 'undefined') {
      const params = new URLSearchParams(window.location.search);
      const pId = params.get('party');
      if (pId === 'open') {
        setIsPartyModalOpen(true);
        params.delete('party');
        const nextUrl = new URL(window.location.href);
        nextUrl.search = params.toString();
        window.history.replaceState(window.history.state, '', nextUrl.toString());
      } else if (pId && /^[0-9a-fA-F]{24}$/.test(pId)) {
        setPartyId(pId);
        setIsHost(false);
        setIsPartyModalOpen(true);
      }
    }
  }, []);

  const currentSongObjRef = useRef(currentSongObj);
  useEffect(() => { currentSongObjRef.current = currentSongObj; }, [currentSongObj]);

  const isInitializedRef = useRef(isInitialized);
  useEffect(() => { isInitializedRef.current = isInitialized; }, [isInitialized]);

  const leaveOrEndParty = useCallback(async (notify = true) => {
    const currentRoom = partyId;
    const currentHostKey = partyHostKey;
    const wasHost = isHost;

    if (sharedChannelRef.current) {
      sharedChannelRef.current.unbind_all();
      sharedChannelRef.current = null;
    }
    setPartyId(null);
    setPartyHostKey(null);
    setPusherJoinToken(null);
    setIsHost(false);
    setHasJoinedMobile(false);

    if (typeof window !== 'undefined') {
      const url = new URL(window.location.href);
      url.searchParams.delete('party');
      window.history.replaceState(window.history.state, '', url.toString());
    }

    if (wasHost && currentRoom && currentHostKey) {
      fetch(`${API_BASE}/api/party?id=${currentRoom}`, {
        method: 'DELETE',
        headers: { 'x-party-key': currentHostKey },
      }).catch(() => {});
    }
    if (notify) {
      toast.info(wasHost ? 'Party Sync ended.' : 'Left Party Sync room.');
    }
  }, [partyId, partyHostKey, isHost]);

  const joinPartyRoom = async (rawInput: string) => {
    const raw = rawInput.trim();
    if (!raw || partyJoining) return;
    let extractedId = raw;
    try {
      const pathMatch = raw.match(/\/party\/([0-9a-fA-F]{24})/i);
      if (pathMatch?.[1]) {
        extractedId = pathMatch[1];
      } else {
        const parsed = new URL(raw);
        extractedId = parsed.searchParams.get('party') || raw;
      }
    } catch {}

    if (!/^[0-9a-fA-F]{24}$/.test(extractedId)) {
      toast.error('Please enter a valid Party Sync ID or invite link.');
      return;
    }

    setPartyJoining(true);
    try {
      const res = await fetch(`${API_BASE}/api/party?id=${extractedId}`);
      const data = await res.json().catch(() => null);
      if (!res.ok || !data) {
        toast.error(data?.error || 'Party room not found or has ended.');
        return;
      }
      setPusherJoinToken(typeof data?.joinToken === 'string' ? data.joinToken : null);
      setPartyId(extractedId);
      setPartyHostKey(null);
      setIsHost(false);
      setHasJoinedMobile(true);
      setJoinPartyInput('');
      const url = new URL(window.location.href);
      url.searchParams.set('party', extractedId);
      window.history.replaceState(window.history.state, '', url.toString());
      toast.success('Connected to Party Sync!');
    } catch {
      toast.error('Unable to reach Party Sync server.');
    } finally {
      setPartyJoining(false);
    }
  };

  const recordServerClockSample = useCallback((t0Perf: number, serverTimeMs: number, t1Perf: number) => {
    if (!Number.isFinite(serverTimeMs) || serverTimeMs <= 0 || t1Perf < t0Perf) return;
    const rtt = t1Perf - t0Perf;
    const prev = serverClockRef.current;
    if (rtt > 2500 && prev.calibrated) return;
    const sampleOffset = serverTimeMs - (t0Perf + rtt / 2);
    if (!prev.calibrated || rtt <= prev.bestRttMs) {
      serverClockRef.current = { offsetFromPerfMs: sampleOffset, bestRttMs: rtt, calibrated: true };
    } else if (rtt <= prev.bestRttMs + 80) {
      serverClockRef.current = {
        offsetFromPerfMs: prev.offsetFromPerfMs * 0.7 + sampleOffset * 0.3,
        bestRttMs: prev.bestRttMs,
        calibrated: true,
      };
    }
  }, []);

  const getEstimatedServerMs = useCallback(() => {
    const c = serverClockRef.current;
    return c.calibrated ? performance.now() + c.offsetFromPerfMs : Date.now();
  }, []);

  const calibrateServerClock = useCallback(async (samples = 3) => {
    for (let i = 0; i < samples; i++) {
      const t0 = performance.now();
      try {
        const res = await fetch(`${API_BASE}/api/party?ping=1`, { cache: 'no-store' });
        const t1 = performance.now();
        if (res.ok) {
          const data = await res.json();
          if (typeof data?.serverTime === 'number') {
            recordServerClockSample(t0, data.serverTime, t1);
          }
        }
      } catch {}
    }
  }, [recordServerClockSample]);

  const applyGuestPhaseLock = useCallback((isSnapWindow: boolean) => {
    const audio = audioRef.current;
    const anchor = guestAnchorRef.current;
    if (!audio || !anchor || isHost || !partyId) return;
    const activeSongId = String(currentSongObjRef.current?.id || currentSongObjRef.current?._id || '');
    if (activeSongId && activeSongId !== anchor.songId) return;
    if (audio.readyState < 2) return;

    const nowSrvMs = getEstimatedServerMs();
    const elapsedSec = anchor.isPlaying
      ? Math.min(120, Math.max(0, (nowSrvMs - anchor.anchorServerMs) / 1000)) * anchor.playbackRate
      : 0;
    const targetSec = Math.max(0, anchor.baseTimeSec + elapsedSec + syncOffsetRef.current);
    const drift = targetSec - audio.currentTime;
    const absDrift = Math.abs(drift);
    const baseRate = Math.min(2, Math.max(0.5, anchor.playbackRate || 1));

    if ((isSnapWindow && absDrift > 0.075) || absDrift > 0.85) {
      const nowPerf = performance.now();
      const cooldown = isSnapWindow ? 220 : 650;
      if (nowPerf - lastRemoteSeekPerfRef.current > cooldown) {
        lastRemoteSeekPerfRef.current = nowPerf;
        pendingGuestSnapRef.current = false;
        isGuestWarpingRef.current = false;
        try {
          audio.currentTime = Math.max(0, targetSec + 0.03);
        } catch {}
        audio.playbackRate = baseRate;
      }
      return;
    }

    const threshold = isGuestWarpingRef.current ? 0.022 : 0.042;
    if (absDrift > threshold && anchor.isPlaying) {
      pendingGuestSnapRef.current = false;
      isGuestWarpingRef.current = true;
      const rawDelta = Math.max(-0.07, Math.min(0.07, drift / 1.4));
      const bounded = Math.abs(rawDelta) < 0.025 ? (drift > 0 ? 0.025 : -0.025) : rawDelta;
      try {
        (audio as any).preservesPitch = true;
        audio.playbackRate = Math.min(2, Math.max(0.5, baseRate + bounded));
      } catch {}
    } else {
      pendingGuestSnapRef.current = false;
      if (isGuestWarpingRef.current || Math.abs(audio.playbackRate - baseRate) > 0.008) {
        audio.playbackRate = baseRate;
      }
      isGuestWarpingRef.current = false;
    }
  }, [getEstimatedServerMs, isHost, partyId]);

  // Party Guest Sync via Pusher
  useEffect(() => {
    if (!partyId || isHost || !hasJoinedMobile) return;
    let active = true;
    lastAppliedSeqRef.current = 0;
    lastAppliedServerMsRef.current = 0;

    const channelName = `private-party-${partyId}`;
    let activeChannel: any = null;
    let pusherInstance: any = null;

    const connectPusherChannel = async () => {
      if (user) {
        try {
          setPusherBearerToken(await user.getIdToken());
        } catch {}
      } else {
        setPusherBearerToken(null);
      }
      if (!active) return;
      const pusher = getPusherClient();
      pusherInstance = pusher;
      let channel = pusher.channel(channelName);
      if (!channel) {
        channel = pusher.subscribe(channelName);
      }
      activeChannel = channel;
      channel.bind('client-sync', (data: any) => {
        processSyncEvent(data, false);
      });
      channel.bind('sync', (data: any) => {
        processSyncEvent(data, false);
      });
      channel.bind('client-reaction', (data: any) => {
        addReaction(data.emoji);
      });
      channel.bind('client-chat', (data: any) => {
        appendIncomingChatMessage(data);
      });
      channel.bind('party-ended', () => {
        toast.info('Host ended this Party Sync room.');
        leaveOrEndParty(false);
      });
      sharedChannelRef.current = channel;
    };

    const fetchInitial = async () => {
      await calibrateServerClock(3);
      const t0 = performance.now();
      try {
        const res = await fetch(`${API_BASE}/api/party?id=${partyId}`, { cache: 'no-store' });
        const t1 = performance.now();
        if (!res.ok) {
          if (active && res.status === 404) {
            toast.error('Party room no longer exists or has ended.');
            leaveOrEndParty(false);
          }
          return;
        }
        const data = await res.json();
        if (typeof data?.joinToken === 'string') {
          setPusherJoinToken(data.joinToken);
        }
        if (typeof data?.serverTime === 'number') {
          recordServerClockSample(t0, data.serverTime, t1);
        }
        if (active) {
          processSyncEvent(data, true);
          await connectPusherChannel();
        }
      } catch (e) {
        console.error('Initial sync error', e);
      }
    };
    fetchInitial();

    const phaseTicker = setInterval(() => {
      if (active) applyGuestPhaseLock(pendingGuestSnapRef.current);
    }, 180);

    const calInterval = setInterval(() => {
      if (active) void calibrateServerClock(2);
    }, 35_000);

    const pollFallback = setInterval(() => {
      if (!active) return;
      const t0 = performance.now();
      fetch(`${API_BASE}/api/party?id=${partyId}`, { cache: 'no-store' })
        .then(async (res) => {
          const t1 = performance.now();
          if (!res.ok) return;
          const data = await res.json();
          if (typeof data?.joinToken === 'string') setPusherJoinToken(data.joinToken);
          if (typeof data?.serverTime === 'number') recordServerClockSample(t0, data.serverTime, t1);
          if (active) processSyncEvent(data, true);
        })
        .catch(() => {});
    }, 12_000);

    return () => {
      active = false;
      clearInterval(phaseTicker);
      clearInterval(calInterval);
      clearInterval(pollFallback);
      if (activeChannel) activeChannel.unbind_all();
      if (pusherInstance) pusherInstance.unsubscribe(channelName);
    };
  }, [partyId, isHost, hasJoinedMobile, calibrateServerClock, recordServerClockSample, applyGuestPhaseLock]);

  // Immediately apply Manual Sync Calibration to audio playback when slider is moved
  const prevSyncOffsetRef = useRef(syncOffset);
  useEffect(() => {
    if (audioRef.current && !isHost && partyId) {
      const diff = syncOffset - prevSyncOffsetRef.current;
      if (diff !== 0) {
        audioRef.current.currentTime = Math.max(0, audioRef.current.currentTime + diff);
        prevSyncOffsetRef.current = syncOffset;
      }
    }
  }, [syncOffset, isHost, partyId]);

  const processSyncEvent = async (data: any, fromServer = false) => {
    const incomingId = data.song ? String(data.song.id || data.song._id || '') : '';
    const currentId = currentSongObjRef.current ? String(currentSongObjRef.current.id || currentSongObjRef.current._id || '') : '';
    const incomingUrl = data.song?.url ? String(data.song.url) : '';
    const currentUrl = currentSongObjRef.current?.url ? String(currentSongObjRef.current.url) : '';
    const hasNewSong = Boolean(
      data.song &&
        (!currentSongObjRef.current ||
          currentId !== incomingId ||
          (incomingUrl && incomingUrl !== currentUrl))
    );

    const eventSeq = typeof data.syncSeq === 'number' ? data.syncSeq : 0;
    const eventServerMs =
      typeof data.updatedAt === 'number' && data.updatedAt > 0
        ? data.updatedAt
        : typeof data.serverTime === 'number' && data.serverTime > 0
          ? data.serverTime
          : getEstimatedServerMs();

    if (!hasNewSong && eventSeq > 0 && eventSeq < lastAppliedSeqRef.current) return;
    if (!hasNewSong && fromServer && eventServerMs > 0 && eventServerMs < lastAppliedServerMsRef.current - 120) return;

    if (eventSeq > lastAppliedSeqRef.current) lastAppliedSeqRef.current = eventSeq;
    if (eventServerMs > lastAppliedServerMsRef.current) lastAppliedServerMsRef.current = eventServerMs;

    const songKey = incomingId || currentId;
    const rate = Math.min(2, Math.max(0.5, Number(data.playbackRate) || 1));
    const anchor = {
      songId: songKey,
      baseTimeSec: Math.max(0, Number(data.currentTime) || 0),
      anchorServerMs: eventServerMs,
      isPlaying: Boolean(data.isPlaying),
      playbackRate: rate,
      syncSeq: eventSeq,
    };
    guestAnchorRef.current = anchor;

    if (hasNewSong) {
      pendingGuestSnapRef.current = true;
      setCurrentSongObj(data.song);
      setAlbumArtUrl(data.song.imageUrl || null);

      let songUrl = data.song.url;
      if (!songUrl) {
        songUrl = `${API_BASE}/api/songs/${data.song.id}/stream`;
      }
      if (audioRef.current) {
        const audio = audioRef.current;
        audio.src = songUrl;
        audio.load();
        setIsBuffering(true);
        setAudioError(null);

        const applyInitialSeekAndPlay = async () => {
          const liveNow = getEstimatedServerMs();
          const liveElapsed = anchor.isPlaying
            ? Math.min(120, Math.max(0, (liveNow - anchor.anchorServerMs) / 1000)) * anchor.playbackRate
            : 0;
          const liveTarget = Math.max(0, anchor.baseTimeSec + liveElapsed + syncOffsetRef.current);
          try {
            audio.currentTime = liveTarget;
            audio.playbackRate = anchor.playbackRate;
          } catch {}
          if (audioContextRef.current?.state === 'suspended') {
            await audioContextRef.current.resume().catch(() => {});
          }
          if (!isInitializedRef.current) {
            await initializeAudioContext();
          }
          if (data.isPlaying) {
            audio.play().catch(() => {});
            setIsPlaying(true);
          }
        };

        const onPlayingSnap = () => {
          audio.removeEventListener('playing', onPlayingSnap);
          applyGuestPhaseLock(true);
        };
        audio.addEventListener('playing', onPlayingSnap);

        if (audio.readyState >= 1) {
          await applyInitialSeekAndPlay();
        } else {
          const onMeta = () => {
            audio.removeEventListener('loadedmetadata', onMeta);
            void applyInitialSeekAndPlay();
          };
          audio.addEventListener('loadedmetadata', onMeta);
        }

        setCurrentTrack(`~/ ${data.song.title}`);
        setHasAudio(true);
      }
    } else if (audioRef.current) {
      if (data.isPlaying && audioRef.current.paused) {
        await audioRef.current.play().catch(() => {});
        setIsPlaying(true);
      } else if (!data.isPlaying && !audioRef.current.paused) {
        audioRef.current.pause();
        setIsPlaying(false);
      }
      applyGuestPhaseLock(pendingGuestSnapRef.current);
    }
  };

  // Party Host Sync
  const channelRef = useRef<any>(null);

  useEffect(() => {
    if (!partyId || !isHost || !audioRef.current || !currentSongObj) return;
    let active = true;
    void calibrateServerClock(3);

    const pusher = getPusherClient();
    const channelName = `private-party-${partyId}`;
    let channel = pusher.channel(channelName);
    if (!channel) {
      channel = pusher.subscribe(channelName);
    }
    channelRef.current = channel;
    sharedChannelRef.current = channel;

    channel.bind('client-reaction', (data: any) => {
      addReaction(data.emoji);
    });
    channel.bind('client-chat', (data: any) => {
      appendIncomingChatMessage(data);
    });

    const broadcast = async (forceRest = false) => {
      if (!audioRef.current || !active) return;
      const srvMs = getEstimatedServerMs();
      const seq = ++hostSyncSeqRef.current;
      // Never include partyHostKey in client-side Pusher broadcasts!
      const payload = {
        id: partyId,
        song: currentSongObj,
        currentTime: audioRef.current.currentTime,
        isPlaying: !audioRef.current.paused,
        playbackRate: audioRef.current.playbackRate || 1,
        syncSeq: seq,
        clientTime: Date.now(),
        updatedAt: srvMs,
        serverTime: srvMs,
      };

      channelRef.current?.trigger('client-sync', payload);

      const nowPerf = performance.now();
      if (forceRest || nowPerf - lastRestPutPerfRef.current >= 12_000) {
        lastRestPutPerfRef.current = nowPerf;
        try {
          const t0 = performance.now();
          const res = await fetch(`${API_BASE}/api/party`, {
            method: 'PUT',
            headers: {
              'Content-Type': 'application/json',
              ...(partyHostKey ? { 'x-party-key': partyHostKey } : {}),
            },
            body: JSON.stringify(payload),
          });
          const t1 = performance.now();
          if (res.ok) {
            const d = await res.json().catch(() => null);
            if (typeof d?.serverTime === 'number') recordServerClockSample(t0, d.serverTime, t1);
          }
        } catch (e) {
          console.error('Failed to host sync', e);
        }
      }
    };

    void broadcast(true);
    const interval = setInterval(() => {
      if (audioRef.current && !audioRef.current.paused) void broadcast(false);
    }, 5000);
    const calInterval = setInterval(() => {
      void calibrateServerClock(2);
    }, 35_000);
    const handleActionImmediate = () => {
      void broadcast(true);
    };

    const audioEl = audioRef.current;
    if (audioEl) {
      audioEl.addEventListener('play', handleActionImmediate);
      audioEl.addEventListener('playing', handleActionImmediate);
      audioEl.addEventListener('pause', handleActionImmediate);
      audioEl.addEventListener('seeked', handleActionImmediate);
      audioEl.addEventListener('ratechange', handleActionImmediate);
    }

    return () => {
      active = false;
      clearInterval(interval);
      clearInterval(calInterval);
      if (audioEl) {
        audioEl.removeEventListener('play', handleActionImmediate);
        audioEl.removeEventListener('playing', handleActionImmediate);
        audioEl.removeEventListener('pause', handleActionImmediate);
        audioEl.removeEventListener('seeked', handleActionImmediate);
        audioEl.removeEventListener('ratechange', handleActionImmediate);
      }
      pusher.unsubscribe(channelName);
    };
  }, [partyId, partyHostKey, isHost, currentSongObj, calibrateServerClock, getEstimatedServerMs, recordServerClockSample]);

  const startParty = async () => {
    if (partyId) {
      const shareUrl = `${window.location.origin}/party/${partyId}`;
      navigator.clipboard?.writeText(shareUrl).catch(() => {});
      toast.success('Party link copied to clipboard! Share it with friends.');
      return;
    }

    if (!currentSongObj) {
      toast.info('Select and play a song first to start a Party Sync room.');
      return;
    }

    if (currentSongObj.isLocal || String(currentSongObj.url || '').startsWith('blob:')) {
      toast.error('Local offline files cannot be shared in Party Sync. Publish or choose a cloud track first.');
      return;
    }

    try {
      const res = await fetch(`${API_BASE}/api/party`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          song: currentSongObj,
          currentTime: audioRef.current?.currentTime || 0,
          isPlaying: audioRef.current ? !audioRef.current.paused : false,
        }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok || !data?.id) {
        throw new Error(data?.error || 'Party request failed');
      }
      setPusherJoinToken(typeof data.joinToken === 'string' ? data.joinToken : null);
      setPartyId(data.id);
      setPartyHostKey(data.hostKey || null);
      setIsHost(true);

      const url = new URL(window.location.href);
      url.searchParams.set('party', data.id);
      window.history.replaceState(window.history.state, '', url.toString());

      const shareUrl = `${window.location.origin}/party/${data.id}`;
      navigator.clipboard?.writeText(shareUrl).catch(() => {});
      toast.success('Party started and invite link copied!');
    } catch (err: any) {
      toast.error(err?.message || 'Failed to start party. Please check your connection and try again.');
    }
  };

  // Synced Lyrics State
  interface LyricLine {
    time: number // in seconds
    text: string
  }
  const [lyrics, setLyrics] = useState<LyricLine[]>([])
  const [currentLyricIndex, setCurrentLyricIndex] = useState<number>(-1)
  const [isFetchingLyrics, setIsFetchingLyrics] = useState(false)
  const [lyricOffsetSec, setLyricOffsetSec] = useState<number>(0)

  // Parse standard .lrc file format (supports multiple timestamps per line and sorts chronologically)
  const parseLRC = (lrcString: string): LyricLine[] => {
    const lines = lrcString.split('\n');
    const parsedLyrics: LyricLine[] = [];
    const tagRegex = /\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]/g;

    lines.forEach((line) => {
      const timestamps: number[] = [];
      let match: RegExpExecArray | null;
      tagRegex.lastIndex = 0;
      while ((match = tagRegex.exec(line)) !== null) {
        const minutes = parseInt(match[1], 10);
        const seconds = parseInt(match[2], 10);
        const fracRaw = match[3] || '0';
        const frac = parseInt(fracRaw, 10) / (fracRaw.length === 2 ? 100 : fracRaw.length === 3 ? 1000 : 10);
        timestamps.push(minutes * 60 + seconds + frac);
      }
      if (timestamps.length === 0) return;
      const text = line.replace(tagRegex, '').trim();
      if (!text) return;
      timestamps.forEach((time) => parsedLyrics.push({ time, text }));
    });

    parsedLyrics.sort((a, b) => a.time - b.time);
    return parsedLyrics;
  };

  // Fetch synced lyrics via multi-provider backend stack (LRCLIB -> BetterLyrics -> YouLyPlus -> Unison)
  const fetchSyncedLyrics = async (songTitleRaw: string, signal?: AbortSignal, trackObj?: any) => {
    try {
      setIsFetchingLyrics(true);
      setLyrics([]);
      setCurrentLyricIndex(-1);
      setLyricOffsetSec(0);

      const cleanTitle = songTitleRaw.replace('~/', '').trim();
      const artistName =
        trackObj?.artist && trackObj.artist !== 'Unknown Artist' && trackObj.artist !== 'Local Audio File'
          ? String(trackObj.artist).trim()
          : '';
      const durSec = trackObj?.duration > 0 ? Math.round(Number(trackObj.duration)) : 0;

      const params = new URLSearchParams({ title: cleanTitle });
      if (artistName) params.set('artist', artistName);
      if (durSec > 0) params.set('duration', String(durSec));

      let syncedLyricsText: string | null = null;
      let plainLyricsText: string | null = null;
      let fallbackDuration = durSec || 180;

      try {
        const apiRes = await fetch(`${API_BASE}/api/lyrics?${params.toString()}`, { signal });
        if (apiRes.ok && !signal?.aborted) {
          const payload = await apiRes.json();
          syncedLyricsText = payload?.syncedLyrics || null;
          plainLyricsText = payload?.plainLyrics || null;
          if (typeof payload?.duration === 'number' && payload.duration > 0) {
            fallbackDuration = payload.duration;
          }
        }
      } catch (innerErr: any) {
        if (innerErr?.name === 'AbortError') return;
      }

      if (!syncedLyricsText && !plainLyricsText && !signal?.aborted) {
        const query = `${cleanTitle}${artistName ? ` ${artistName}` : ''}`.trim();
        const res = await fetch(`https://lrclib.net/api/search?q=${encodeURIComponent(query)}`, { signal });
        if (res.ok && !signal?.aborted) {
          const data = await res.json();
          if (Array.isArray(data) && data.length > 0) {
            const bestSynced = data.find((d: any) => d.syncedLyrics);
            const bestPlain = data.find((d: any) => d.plainLyrics);
            syncedLyricsText = bestSynced?.syncedLyrics || null;
            plainLyricsText = bestPlain?.plainLyrics || null;
            if (!trackObj?.duration && bestPlain?.duration) {
              fallbackDuration = bestPlain.duration;
            }
          }
        }
      }

      if (signal?.aborted) return;

      if (syncedLyricsText) {
        const parsed = parseLRC(syncedLyricsText);
        setLyrics(parsed);
        if (autoShowLyricsRef.current && parsed.length > 0) setPlayerViewMode('lyrics');
      } else if (plainLyricsText) {
        const rawLines = plainLyricsText
          .split('\n')
          .map((l: string) => l.trim())
          .filter((l: string) => l.length > 0);
        const parsed: LyricLine[] = rawLines.map((text: string, index: number) => ({
          time: (index / Math.max(rawLines.length, 1)) * fallbackDuration,
          text,
        }));
        setLyrics(parsed);
        if (autoShowLyricsRef.current && parsed.length > 0) setPlayerViewMode('lyrics');
      }
    } catch (error: any) {
      if (error?.name !== 'AbortError') {
        console.error('Failed to fetch lyrics:', error);
      }
    } finally {
      if (!signal?.aborted) {
        setIsFetchingLyrics(false);
      }
    }
  };

  // Fetch real track metadata (iTunes) & artist biography summary (Wikipedia) with clean cache + abort support
  const fetchTrackInsights = async (title: string, songObj: any, signal?: AbortSignal) => {
    const cleanTitle = title.replace('~/', '').trim();
    if (!cleanTitle) return;

    setIsArtistBioExpanded(false);
    const cached = trackInsightsCache.get(cleanTitle);
    if (cached) {
      setTrackInsights(cached);
      if (!songObj?.imageUrl && cached.artworkUrl) {
        setAlbumArtUrl(cached.artworkUrl);
      }
      return;
    }

    setTrackInsights(null);
    setIsFetchingInsights(true);
    try {
      const nextInsights: TrackInsights = {};
      if (!songObj?.imageUrl && streamingQualityRef.current !== 'Data Saver') {
        setAlbumArtUrl(null);
      }

      const rawArtist = resolveSongArtist(songObj);
      const searchHint = rawArtist !== 'RhythmX' && !cleanTitle.toLowerCase().includes(rawArtist.toLowerCase())
        ? `${cleanTitle} ${rawArtist}`
        : cleanTitle;

      try {
        const res = await fetch(
          `https://itunes.apple.com/search?term=${encodeURIComponent(searchHint)}&entity=song&limit=1`,
          { signal }
        );
        const data = await res.json();
        if (signal?.aborted) return;
        const hit = data?.results?.[0];
        if (hit) {
          if (hit.artworkUrl100) {
            nextInsights.artworkUrl = hit.artworkUrl100.replace('100x100', '600x600');
            if (!songObj?.imageUrl && streamingQualityRef.current !== 'Data Saver') {
              setAlbumArtUrl(nextInsights.artworkUrl || null);
            }
          }
          if (hit.artistName) nextInsights.artistName = hit.artistName;
          if (hit.collectionName) nextInsights.albumName = hit.collectionName;
          if (hit.primaryGenreName) nextInsights.genre = hit.primaryGenreName;
          if (typeof hit.releaseDate === 'string' && hit.releaseDate.length >= 4) {
            nextInsights.releaseYear = hit.releaseDate.slice(0, 4);
          }
          if (hit.country) nextInsights.country = hit.country;
        }
      } catch (e: any) {
        if (e?.name === 'AbortError') return;
      }

      const artistForWiki = resolveSongArtist(songObj, nextInsights.artistName)
        .split(/[,&]|feat\.?|ft\.?/i)[0]
        ?.trim();

      if (artistForWiki && artistForWiki !== 'RhythmX' && streamingQualityRef.current !== 'Data Saver') {
        try {
          const wikiRes = await fetch(
            `https://en.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(artistForWiki)}`,
            { signal }
          );
          if (wikiRes.ok) {
            const wikiData = await wikiRes.json();
            if (signal?.aborted) return;
            if (wikiData?.type !== 'disambiguation' && typeof wikiData?.extract === 'string' && wikiData.extract.trim()) {
              nextInsights.artistBio = wikiData.extract.trim();
              nextInsights.wikiUrl = wikiData?.content_urls?.desktop?.page;
              nextInsights.artistThumbnail = wikiData?.thumbnail?.source;
            }
          }
        } catch (e: any) {
          if (e?.name === 'AbortError') return;
        }
      }

      if (!signal?.aborted) {
        trackInsightsCache.set(cleanTitle, nextInsights);
        setTrackInsights(nextInsights);
      }
    } finally {
      if (!signal?.aborted) {
        setIsFetchingInsights(false);
      }
    }
  };

  // Listen for track changes to refetch lyrics, album art, and artist/song insights cleanly
  useEffect(() => {
    if (!currentTrack) return;
    const controller = new AbortController();
    fetchSyncedLyrics(currentTrack, controller.signal, currentSongObjRef.current);
    if (currentSongObjRef.current?.imageUrl) {
      setAlbumArtUrl(currentSongObjRef.current.imageUrl);
    }
    fetchTrackInsights(currentTrack, currentSongObjRef.current, controller.signal);
    return () => controller.abort();
  }, [currentTrack]);

  useEffect(() => {
    let active = true;
    const artSrc = albumArtUrl || currentSongObj?.imageUrl || null;
    extractArtworkColor(artSrc, currentTrack).then((rgb) => {
      if (active) setAmbientRgb(rgb);
    });
    extractArtworkPalette(artSrc, currentTrack).then((palette) => {
      if (active && palette.length > 0) setAmbientPalette(palette);
    });
    return () => {
      active = false;
    };
  }, [albumArtUrl, currentSongObj?.imageUrl, currentTrack]);



  const fetchSongs = useCallback((opts?: { silent?: boolean; timeoutMs?: number }) => {
    const silent = Boolean(opts?.silent);
    if (!silent) setIsLoadingSongs(true);
    const timeoutMs = opts?.timeoutMs ?? (silent ? 3500 : 15000);
    let timeoutId: number | undefined;
    const timeoutPromise = new Promise<never>((_, reject) => {
      timeoutId = window.setTimeout(() => reject(new Error('Songs request timed out')), timeoutMs);
    });

    return Promise.race([
      fetch(`${API_BASE}/api/songs`, { cache: 'no-store' }),
      timeoutPromise,
    ])
      .then(res => {
        if (!res.ok) throw new Error(`HTTP error! status: ${res.status}`)
        return res.json()
      })
      .then(data => {
        setSongs(data)
        const counts: Record<string, number> = {}
        data.forEach((s: any) => {
          if (s?.id) counts[s.id] = typeof s.likesCount === 'number' ? s.likesCount : 0
        })
        setSongLikeCounts(prev => ({ ...counts, ...prev }))
        setError(null)
      })
      .catch(err => {
        const isAbort = err?.name === 'AbortError' || String(err?.message || '').toLowerCase().includes('abort');
        if (!isAbort && !silent) {
          console.warn("Failed to load songs:", err?.message || err)
          setError("Network error. Please check your connection.")
        }
      })
      .finally(() => {
        if (timeoutId !== undefined) window.clearTimeout(timeoutId);
        if (!silent) setIsLoadingSongs(false);
      });
  }, []);

  const triggerPullRefresh = useCallback(() => {
    if (isRefreshingRef.current) return;
    isRefreshingRef.current = true;
    setIsRefreshing(true);
    pullDistanceRef.current = 0;
    setPullDistance(0);
    let settled = false;
    const finish = () => {
      if (settled) return;
      settled = true;
      isRefreshingRef.current = false;
      setIsRefreshing(false);
    };
    const safetyTimer = window.setTimeout(finish, 3600);
    Promise.all([
      Promise.race([
        fetchSongs({ silent: true, timeoutMs: 2800 }),
        new Promise<void>((resolve) => setTimeout(resolve, 2800)),
      ]),
      new Promise<void>((resolve) => setTimeout(resolve, 1650)),
    ]).finally(() => {
      window.clearTimeout(safetyTimer);
      finish();
    });
  }, [fetchSongs]);

  useEffect(() => {
    fetchSongs()
  }, [fetchSongs])

  const handleDrag = (e: React.DragEvent) => {
    e.preventDefault()
    e.stopPropagation()
    if (e.type === "dragenter" || e.type === "dragover") {
      setDragActive(true)
    } else if (e.type === "dragleave") {
      setDragActive(false)
    }
  }

  const extractFileMetadata = useCallback((file: File): Promise<{ title?: string; artist?: string; imageUrl?: string | null }> => {
    return new Promise((resolve) => {
      try {
        const jsmediatags = require('jsmediatags/dist/jsmediatags.min.js');
        if (!jsmediatags) {
          resolve({});
          return;
        }
        jsmediatags.read(file, {
          onSuccess: (tag: any) => {
            const tags = tag?.tags || {};
            const title = typeof tags.title === 'string' && tags.title.trim() ? tags.title.trim() : undefined;
            const artist = typeof tags.artist === 'string' && tags.artist.trim() ? tags.artist.trim() : undefined;
            let imageUrl: string | null = null;
            const picture = tags.picture;
            if (picture?.data) {
              let binary = '';
              for (let i = 0; i < picture.data.length; i++) {
                binary += String.fromCharCode(picture.data[i]);
              }
              imageUrl = `data:${picture.format};base64,${btoa(binary)}`;
            }
            resolve({ title, artist, imageUrl });
          },
          onError: () => resolve({}),
        });
      } catch {
        resolve({});
      }
    });
  }, []);

  const loadLocalAudioFiles = useCallback(async (fileList: FileList | File[]) => {
    const audioFiles = Array.from(fileList).filter(
      (f) => f.type.startsWith('audio/') || /\.(mp3|wav|ogg|m4a|flac|aac)$/i.test(f.name)
    );

    if (audioFiles.length === 0) {
      toast.error('Please choose valid audio files (.mp3, .wav, .m4a, .flac).');
      return;
    }

    const createdTracks = await Promise.all(
      audioFiles.map(async (file, idx) => {
        const audioUrl = URL.createObjectURL(file);
        localObjectUrlsRef.current.push(audioUrl);
        const fallbackTitle = file.name.replace(/\.[^/.]+$/, '');

        const [durationSec, meta] = await Promise.all([
          new Promise<number>((resolve) => {
            const probe = new Audio();
            let settled = false;
            const done = (sec: number) => {
              if (settled) return;
              settled = true;
              clearTimeout(timer);
              probe.onloadedmetadata = null;
              probe.onerror = null;
              resolve(sec);
            };
            const timer = window.setTimeout(() => done(0), 5000);
            probe.onloadedmetadata = () => {
              done(Number.isFinite(probe.duration) ? Math.floor(probe.duration) : 0);
            };
            probe.onerror = () => done(0);
            probe.src = audioUrl;
          }),
          extractFileMetadata(file),
        ]);

        return {
          id: `local-${Date.now()}-${idx}-${Math.random().toString(36).slice(2, 6)}`,
          title: meta.title || fallbackTitle,
          artist: meta.artist || 'Local Audio File',
          language: 'Offline',
          duration: durationSec,
          url: audioUrl,
          imageUrl: meta.imageUrl || null,
          isLocal: true,
        };
      })
    );

    setLocalTracks((prev) => [...createdTracks, ...prev]);
    setLibraryFilter('local');
    toast.success(
      createdTracks.length === 1
        ? `Playing "${createdTracks[0].title}" from your device`
        : `Loaded ${createdTracks.length} audio tracks into Offline Studio`
    );
    playSongRef.current(createdTracks[0]);
  }, [extractFileMetadata]);

  // Audio refs
  const audioRef = useRef<HTMLAudioElement>(null);
  const audioContextRef = useRef<AudioContext | null>(null);
  const analyserRef = useRef<AnalyserNode | null>(null);
  const sourceRef = useRef<MediaElementAudioSourceNode | null>(null);
  const pannerRef = useRef<StereoPannerNode | null>(null);
  const gainNodeRef = useRef<GainNode | null>(null);
  const audioInitPromiseRef = useRef<Promise<void> | null>(null);
  const isMutedRef = useRef(isMuted);
  isMutedRef.current = isMuted;
  const visualizerCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const visualizerSizeRef = useRef<{ width: number; height: number }>({ width: 0, height: 0 });
  const visualizerGradientRef = useRef<{ theme: string; width: number; gradient: CanvasGradient } | null>(null);
  const freqDataBufferRef = useRef<Uint8Array<ArrayBuffer> | null>(null);

  const dismissMiniPlayer = useCallback(() => {
    if (fadeIntervalRef.current) {
      clearInterval(fadeIntervalRef.current);
      fadeIntervalRef.current = null;
    }
    currentSongObjRef.current = null;
    setCurrentSongObj(null);
    setHasAudio(false);
    setIsPlaying(false);
    setIsBuffering(false);
    setAudioError(null);
    setCurrentTrack('');
    setCurrentTime(0);
    setDuration(0);
    miniDragYRef.current = 0;
    setMiniDragY(0);
    setIsMiniDragging(false);

    if (audioRef.current) {
      audioRef.current.pause();
      audioRef.current.currentTime = 0;
      audioRef.current.removeAttribute('src');
      audioRef.current.load();
    }
    if (typeof navigator !== 'undefined' && 'mediaSession' in navigator) {
      try {
        navigator.mediaSession.metadata = null;
        navigator.mediaSession.playbackState = 'none';
      } catch {}
    }
  }, []);

  const removeLocalTrack = useCallback((track: any) => {
    if (!track?.url) return;
    setLocalTracks((prev) => prev.filter((t) => t.id !== track.id));
    try {
      URL.revokeObjectURL(track.url);
    } catch {}
    localObjectUrlsRef.current = localObjectUrlsRef.current.filter((u) => u !== track.url);
    if (currentSongObjRef.current?.id === track.id) {
      dismissMiniPlayer();
    }
    toast.info(`Removed "${track.title}" from Offline Studio.`);
  }, [dismissMiniPlayer]);

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setDragActive(false);

    if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
      loadLocalAudioFiles(e.dataTransfer.files);
    }
  };

  const initializeAudioContext = useCallback(async () => {
    if (!audioRef.current || isInitializedRef.current) return;
    if (audioInitPromiseRef.current) return audioInitPromiseRef.current;

    audioInitPromiseRef.current = (async () => {
      try {
        if (!audioRef.current) return;
        if (!audioContextRef.current || audioContextRef.current.state === 'closed') {
          const Ctx = window.AudioContext || (window as any).webkitAudioContext;
          audioContextRef.current = new Ctx();
        }

        if (audioContextRef.current.state === 'suspended') {
          await audioContextRef.current.resume();
        }

        if (!analyserRef.current) {
          analyserRef.current = audioContextRef.current.createAnalyser();
          analyserRef.current.fftSize = 4096;
          analyserRef.current.smoothingTimeConstant = 0.32;
        }

        if (!sourceRef.current && audioRef.current) {
          sourceRef.current = audioContextRef.current.createMediaElementSource(audioRef.current);
          pannerRef.current = audioContextRef.current.createStereoPanner();
          gainNodeRef.current = audioContextRef.current.createGain();
          gainNodeRef.current.gain.value = isMutedRef.current ? 0 : 1;

          sourceRef.current.connect(analyserRef.current);
          analyserRef.current.connect(pannerRef.current);
          pannerRef.current.connect(gainNodeRef.current);
          gainNodeRef.current.connect(audioContextRef.current.destination);
        }

        isInitializedRef.current = true;
        setIsInitialized(true);
      } catch (error) {
        console.error('Error initializing audio context:', error);
      } finally {
        audioInitPromiseRef.current = null;
      }
    })();

    return audioInitPromiseRef.current;
  }, []);

  const getCanvasGradient = useCallback((ctx: CanvasRenderingContext2D, width: number, activeTheme: string) => {
    const cached = visualizerGradientRef.current;
    if (cached && cached.theme === activeTheme && cached.width === width) {
      return cached.gradient;
    }
    const grad = ctx.createLinearGradient(0, 0, Math.max(1, width), 0);
    if (activeTheme === 'synthwave') {
      grad.addColorStop(0, 'hsl(320, 92%, 62%)');
      grad.addColorStop(0.5, 'hsl(10, 92%, 62%)');
      grad.addColorStop(1, 'hsl(60, 92%, 62%)');
    } else if (activeTheme === 'matrix') {
      grad.addColorStop(0, 'hsl(120, 100%, 52%)');
      grad.addColorStop(1, 'hsl(120, 100%, 66%)');
    } else if (activeTheme === 'ocean') {
      grad.addColorStop(0, 'hsl(220, 92%, 60%)');
      grad.addColorStop(0.5, 'hsl(190, 92%, 62%)');
      grad.addColorStop(1, 'hsl(160, 92%, 64%)');
    } else {
      // Classic neon spectrum: Violet (280) -> Blue (218) -> Cyan (172) -> Green (125) -> Yellow (72) -> Orange (30)
      grad.addColorStop(0, 'hsl(280, 92%, 62%)');
      grad.addColorStop(0.25, 'hsl(218, 92%, 62%)');
      grad.addColorStop(0.45, 'hsl(172, 92%, 62%)');
      grad.addColorStop(0.65, 'hsl(125, 92%, 62%)');
      grad.addColorStop(0.84, 'hsl(72, 92%, 62%)');
      grad.addColorStop(1, 'hsl(30, 92%, 62%)');
    }
    visualizerGradientRef.current = { theme: activeTheme, width, gradient: grad };
    return grad;
  }, []);

  const drawVisualizerFrame = useCallback((dtMs: number): boolean => {
    const canvas = visualizerCanvasRef.current;
    if (!canvas) return false;
    const ctx = canvas.getContext('2d');
    if (!ctx) return false;

    const { width, height } = visualizerSizeRef.current;
    if (width <= 0 || height <= 0) return false;

    const bars = barsRef.current;
    if (audioDataRef.current.length !== bars) {
      audioDataRef.current = new Array(bars).fill(0.02);
    }

    const dtFactor = Math.min(2.5, Math.max(0.4, dtMs / 16.667));
    const playing = isPlayingRef.current;
    const analyser = analyserRef.current;
    const targets = new Array<number>(bars).fill(0.02);

    if (playing && analyser) {
      const bufferLength = analyser.frequencyBinCount;
      if (!freqDataBufferRef.current || freqDataBufferRef.current.length !== bufferLength) {
        freqDataBufferRef.current = new Uint8Array(bufferLength);
      }
      const dataArray = freqDataBufferRef.current;
      analyser.getByteFrequencyData(dataArray);

      const sampleRate = audioContextRef.current?.sampleRate || 44100;
      const nyquist = sampleRate / 2;
      const minFreq = 24;
      const maxFreq = Math.min(13500, nyquist * 0.85);
      const ratio = maxFreq / minFreq;

      for (let i = 0; i < bars; i++) {
        const f0 = minFreq * Math.pow(ratio, i / bars);
        const f1 = minFreq * Math.pow(ratio, (i + 1) / bars);
        const exact0 = (f0 / nyquist) * bufferLength;
        const exact1 = (f1 / nyquist) * bufferLength;
        const bin0 = Math.max(1, Math.min(bufferLength - 1, Math.floor(exact0)));
        const bin1 = Math.max(bin0, Math.min(bufferLength - 1, Math.ceil(exact1)));

        let combinedNorm = 0;
        if (exact1 - exact0 < 1.2) {
          // Smooth sub-bass interpolation across integer FFT bins so low bars never plateau identically
          const center = (exact0 + exact1) * 0.5;
          const lowIdx = Math.max(1, Math.min(bufferLength - 2, Math.floor(center)));
          const frac = Math.max(0, Math.min(1, center - lowIdx));
          const interp = (dataArray[lowIdx] || 0) * (1 - frac) + (dataArray[lowIdx + 1] || 0) * frac;
          combinedNorm = interp / 255;
        } else {
          let peakBin = 0;
          let sumBin = 0;
          for (let b = bin0; b <= bin1; b++) {
            const val = dataArray[b] || 0;
            if (val > peakBin) peakBin = val;
            sumBin += val;
          }
          const avgBin = sumBin / (bin1 - bin0 + 1);
          combinedNorm = (peakBin * 0.65 + avgBin * 0.35) / 255;
        }

        // Emphasize lower/bass bars without hard ceiling clamp so kicks stay punchy and expressive
        const normPos = i / Math.max(1, bars - 1);
        const bassWeight = normPos < 0.36 ? 1.32 - normPos * 0.35 : normPos > 0.68 ? 1.0 + (normPos - 0.68) * 0.36 : 1.04;
        const cleanSignal = Math.max(0, combinedNorm - 0.08) / 0.92;
        const shaped = Math.tanh(Math.pow(cleanSignal * bassWeight, 0.84) * 1.58) * 0.97;
        targets[i] = Math.max(0.02, Math.min(0.98, shaped));
      }

      // Light 3-tap spatial smoothing keeps bar heights organic and jitter-free
      for (let i = 1; i < bars - 1; i++) {
        targets[i] = targets[i - 1] * 0.16 + targets[i] * 0.68 + targets[i + 1] * 0.16;
      }
    }

    // Fast beat attack + smooth elastic release compensated for 60-120fps refresh rates
    const attackAlpha = 1 - Math.pow(1 - 0.72, dtFactor);
    const releaseAlpha = 1 - Math.pow(1 - 0.28, dtFactor);
    let maxEnergy = 0;

    for (let i = 0; i < bars; i++) {
      const prev = audioDataRef.current[i] || 0.02;
      const tgt = targets[i];
      const next = tgt > prev
        ? prev + (tgt - prev) * attackAlpha
        : prev + (tgt - prev) * releaseAlpha;
      audioDataRef.current[i] = next;
      if (next > maxEnergy) maxEnergy = next;
    }

    // Clear canvas & draw crisp real-time vertical spectrum bars
    ctx.clearRect(0, 0, width, height);

    const activeTheme = themeRef.current;

    const maxBarHeight = Math.max(24, height - 10);
    const slotWidth = width / bars;
    const maxBarW = bars >= 84 ? 7.0 : bars >= 64 ? 5.8 : 4.6;
    const barW = Math.min(maxBarW, Math.max(2.5, slotWidth * 0.52));
    const startX = (slotWidth - barW) * 0.5;
    const radius = Math.min(barW * 0.45, 3.2);
    const grad = getCanvasGradient(ctx, width, activeTheme);

    const canRoundRect = typeof ctx.roundRect === 'function';
    const traceBars = (padX: number, padY: number, minH: number, rad: number) => {
      ctx.beginPath();
      for (let i = 0; i < bars; i++) {
        const val = audioDataRef.current[i];
        if (padX > 0 && val <= 0.04) continue;
        const barH = Math.max(minH, val * maxBarHeight) + padY;
        const x = startX + i * slotWidth - padX;
        const y = Math.max(0, height - barH);
        const w = barW + padX * 2;
        if (canRoundRect) {
          ctx.roundRect(x, y, w, barH, [rad, rad, 1, 1]);
        } else {
          ctx.rect(x, y, w, barH);
        }
      }
      ctx.fill();
    };

    if (playing && hardwareAccelRef.current) {
      ctx.save();
      ctx.fillStyle = grad;
      ctx.globalAlpha = 0.16;
      traceBars(1.0, 1.5, 4, radius + 0.5);
      ctx.restore();
    }

    ctx.save();
    ctx.fillStyle = playing ? grad : 'rgba(255, 255, 255, 0.22)';
    ctx.globalAlpha = playing ? 0.96 : 0.45;
    traceBars(0, 0, 3, radius);
    ctx.restore();

    return playing || maxEnergy > 0.025;
  }, [getCanvasGradient]);

  // Size canvas cleanly to match container DPI using true layout size (unaffected by expand scale)
  useEffect(() => {
    const canvas = visualizerCanvasRef.current;
    if (!canvas || !isPlayerExpanded) return;
    const parent = canvas.parentElement;
    if (!parent) return;

    const syncSize = () => {
      const w = parent.clientWidth;
      const h = parent.clientHeight;
      if (w <= 0 || h <= 0) return;
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.round(w * dpr);
      canvas.height = Math.round(h * dpr);
      const ctx = canvas.getContext('2d');
      if (ctx) {
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      }
      visualizerSizeRef.current = { width: w, height: h };
      visualizerGradientRef.current = null;
      drawVisualizerFrame(16.667);
    };

    syncSize();
    const observer = new ResizeObserver(syncSize);
    observer.observe(parent);
    return () => observer.disconnect();
  }, [isPlayerExpanded, activeBars, theme, drawVisualizerFrame]);

  // Unthrottled 60-120fps requestAnimationFrame spectrum loop
  useEffect(() => {
    if (!isPlayerExpanded) return;
    let animationFrame = 0;
    let lastTime = performance.now();

    const loop = (now: number) => {
      const dt = Math.max(4, now - lastTime);
      lastTime = now;
      const shouldContinue = drawVisualizerFrame(dt);
      if (shouldContinue) {
        animationFrame = requestAnimationFrame(loop);
      }
    };

    animationFrame = requestAnimationFrame(loop);
    return () => {
      if (animationFrame) cancelAnimationFrame(animationFrame);
    };
  }, [isPlaying, isInitialized, isPlayerExpanded, theme, drawVisualizerFrame]);

  // 8D Audio Animation Loop (stops cleanly when paused)
  useEffect(() => {
    let animationFrame = 0;
    const animate8D = () => {
      if (!is8DMode || !pannerRef.current || !isPlaying) return;
      pannerRef.current.pan.value = Math.sin(performance.now() / 1500) * 0.8;
      animationFrame = requestAnimationFrame(animate8D);
    };

    if (is8DMode && isPlaying) {
      animationFrame = requestAnimationFrame(animate8D);
    } else if (pannerRef.current) {
      pannerRef.current.pan.value = 0;
    }

    return () => {
      if (animationFrame) cancelAnimationFrame(animationFrame);
    };
  }, [is8DMode, isPlaying]);

  const handleFileUpload = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const files = event.target.files;
    if (!files || files.length === 0) return;
    await loadLocalAudioFiles(files);
    event.target.value = '';
  };

  const toggleMute = useCallback(() => {
    setIsMuted((prev) => {
      const next = !prev;
      if (gainNodeRef.current && audioContextRef.current) {
        gainNodeRef.current.gain.setValueAtTime(next ? 0 : 1, audioContextRef.current.currentTime);
      }
      if (audioRef.current) {
        audioRef.current.muted = next;
      }
      return next;
    });
  }, []);

  const cyclePlaybackRate = useCallback(() => {
    setPlaybackRate((prev) => (prev === 1 ? 1.25 : prev === 1.25 ? 0.85 : 1));
  }, []);

  useEffect(() => {
    if (audioRef.current) {
      audioRef.current.playbackRate = playbackRate;
    }
  }, [playbackRate, currentTrack]);

  const addToQueue = useCallback((song: any) => {
    if (!song) return;
    setPlayQueue((prev) => [...prev, song]);
    toast.success(`Added "${song.title}" to Up Next queue`);
  }, []);

  const removeFromQueue = useCallback((idx: number) => {
    setPlayQueue((prev) => prev.filter((_, i) => i !== idx));
  }, []);

  const playSong = async (song: any) => {
    const cleanTitle = String(song?.title || '').replace('~/', '').trim();
    const initialArt = song.imageUrl || artworkCache.get(cleanTitle) || null;
    setCurrentSongObj(song);
    setAlbumArtUrl(initialArt);
    setAmbientRgb(peekArtworkColor(initialArt, `~/ ${song?.title || ''}`));
    setAudioError(null);
    const playedKey = song?.id || song?._id || song?.title;
    if (playedKey) {
      setRecentHistoryKeys((prev) => {
        const next = [playedKey, ...prev.filter((k) => k !== playedKey)].slice(0, 30);
        try {
          localStorage.setItem('rhythmx_recent_history', JSON.stringify(next));
        } catch {}
        return next;
      });
    }
    if (audioRef.current) {
      let songUrl = song.url;
      if (!songUrl) {
        setIsBuffering(true);
        songUrl = `${API_BASE}/api/songs/${song.id}/stream`;
      } else if (songUrl.startsWith('/') && API_BASE) {
        songUrl = `${API_BASE}${songUrl}`;
      }

      audioRef.current.preload = streamingQualityRef.current === 'Data Saver' ? 'metadata' : 'auto';
      audioRef.current.src = songUrl;
      audioRef.current.load();
      setCurrentTrack(`~/ ${song.title}`);
      setHasAudio(true);

      try {
        if (!isInitialized) {
          await initializeAudioContext();
        }
        if (audioContextRef.current?.state === 'suspended') {
          await audioContextRef.current.resume();
        }

        if (fadeIntervalRef.current) {
          clearInterval(fadeIntervalRef.current);
          fadeIntervalRef.current = null;
        }

        const fadeSec = crossfadeSecRef.current;
        const targetVol = isMuted ? 0 : 1;

        if (gainNodeRef.current && audioContextRef.current) {
          const ctxTime = audioContextRef.current.currentTime;
          gainNodeRef.current.gain.cancelScheduledValues(ctxTime);
          if (fadeSec > 0 && targetVol > 0) {
            const curveSteps = 32;
            const curve = new Float32Array(curveSteps);
            for (let i = 0; i < curveSteps; i++) {
              const t = i / (curveSteps - 1);
              curve[i] = Math.max(0.05, Math.sin(t * (Math.PI / 2)) * targetVol);
            }
            gainNodeRef.current.gain.setValueCurveAtTime(curve, ctxTime, fadeSec);
          } else {
            gainNodeRef.current.gain.setValueAtTime(targetVol, ctxTime);
          }
          audioRef.current.volume = 1;
        } else if (fadeSec > 0) {
          audioRef.current.volume = 0.08;
        } else {
          audioRef.current.volume = 1;
        }

        const playPromise = audioRef.current.play();
        if (playPromise !== undefined) {
          playPromise
            .then(() => {
              setIsPlaying(true);
              if (!gainNodeRef.current && fadeSec > 0 && audioRef.current) {
                const durationMs = fadeSec * 1000;
                const stepMs = 50;
                const steps = Math.max(1, Math.round(durationMs / stepMs));
                let step = 0;
                fadeIntervalRef.current = setInterval(() => {
                  step += 1;
                  if (!audioRef.current || step >= steps) {
                    if (audioRef.current) audioRef.current.volume = 1;
                    if (fadeIntervalRef.current) {
                      clearInterval(fadeIntervalRef.current);
                      fadeIntervalRef.current = null;
                    }
                    return;
                  }
                  const ratio = step / steps;
                  audioRef.current.volume = Math.min(1, Math.max(0.08, Math.sin(ratio * (Math.PI / 2))));
                }, stepMs);
              }
            })
            .catch((error) => {
              if (error.name !== 'AbortError') {
                console.error('Error auto-playing song:', error);
              }
              setIsPlaying(false);
            });
        }
      } catch (error) {
        console.error('Error auto-playing song setup:', error);
        setIsPlaying(false);
      }
    }
  };

  const mainScrollRef = useRef<HTMLDivElement | null>(null);
  const playSongRef = useRef(playSong);
  playSongRef.current = playSong;
  const currentSongKeyRef = useRef<string | null>(null);
  currentSongKeyRef.current = currentSongObj ? getSongKey(currentSongObj) : null;

  const handleSelectSong = useCallback((song: any) => {
    const clickedKey = song.id || song._id || song.title;
    const isMobileViewport =
      typeof window !== 'undefined' ? window.innerWidth < 768 : device === 'mobile';

    if (currentSongKeyRef.current && clickedKey === currentSongKeyRef.current && audioRef.current) {
      if (isMobileViewport) {
        setIsPlayerExpanded(true);
        if (audioRef.current.paused) {
          audioRef.current.play().catch(() => {});
        }
      } else if (audioRef.current.paused) {
        audioRef.current.play().catch(() => {});
      } else {
        setIsPlayerExpanded(true);
      }
      return;
    }
    playSongRef.current(song);
    if (isMobileViewport) {
      setIsPlayerExpanded(true);
    }
  }, [device]);

  const cycleSleepTimer = useCallback(() => {
    const steps: (number | null)[] = [15, 30, 60, null];
    setSleepMinutes((prev) => {
      const idx = steps.indexOf(prev);
      const next = steps[(idx + 1) % steps.length];
      toast.info(next ? `Sleep timer set for ${next} min` : 'Sleep timer turned off');
      return next;
    });
  }, []);

  const handleDownloadCurrentTrack = useCallback(() => {
    const song = currentSongObjRef.current;
    if (!song) return;
    const rawUrl = song.url || (song.id ? `${API_BASE}/api/songs/${song.id}/stream` : '');
    if (!rawUrl) {
      toast.info('Download is unavailable for this track.');
      return;
    }
    try {
      const a = document.createElement('a');
      a.href = rawUrl;
      a.download = `${(song.title || 'RhythmX-Track').replace(/[\\/:*?"<>|]/g, '').trim()}.mp3`;
      a.rel = 'noopener noreferrer';
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      toast.success(`Downloading "${song.title || 'Track'}"...`);
    } catch {
      toast.info('Unable to trigger download on this device.');
    }
  }, []);

  const openCreatePage = useCallback(() => {
    setIsPlayerExpanded(false);
    setActiveTab('create');
    mainScrollRef.current?.scrollTo({ top: 0, behavior: 'smooth' });
  }, []);

  const stopCreatePreview = useCallback(() => {
    if (createPreviewAudioRef.current) {
      createPreviewAudioRef.current.pause();
      createPreviewAudioRef.current.currentTime = 0;
    }
    setIsCreatePreviewPlaying(false);
  }, []);

  useEffect(() => {
    if (!createAudioPreviewUrl) {
      if (createPreviewAudioRef.current) {
        createPreviewAudioRef.current.pause();
        createPreviewAudioRef.current.onended = null;
        createPreviewAudioRef.current = null;
      }
      setIsCreatePreviewPlaying(false);
      return;
    }

    const previewAudio = new Audio(createAudioPreviewUrl);
    previewAudio.onended = () => setIsCreatePreviewPlaying(false);
    createPreviewAudioRef.current = previewAudio;

    return () => {
      previewAudio.pause();
      previewAudio.onended = null;
      URL.revokeObjectURL(createAudioPreviewUrl);
      if (createPreviewAudioRef.current === previewAudio) {
        createPreviewAudioRef.current = null;
      }
      setIsCreatePreviewPlaying(false);
    };
  }, [createAudioPreviewUrl]);

  useEffect(() => {
    if (activeTab !== 'create') {
      stopCreatePreview();
    }
  }, [activeTab, stopCreatePreview]);

  useEffect(() => {
    if (isPlaying) {
      stopCreatePreview();
    }
  }, [isPlaying, stopCreatePreview]);

  const probeAudioDuration = useCallback((file: File): Promise<number> => {
    return new Promise((resolve) => {
      const blobUrl = URL.createObjectURL(file);
      const probe = new Audio();
      probe.preload = 'metadata';
      let settled = false;

      const finalize = (durationSec: number) => {
        if (settled) return;
        settled = true;
        clearTimeout(timer);
        probe.onloadedmetadata = null;
        probe.onerror = null;
        URL.revokeObjectURL(blobUrl);
        resolve(durationSec);
      };

      const timer = window.setTimeout(() => finalize(0), 6000);
      probe.onloadedmetadata = () => {
        const dur = Number.isFinite(probe.duration) ? Math.floor(probe.duration) : 0;
        finalize(Math.max(0, dur));
      };
      probe.onerror = () => finalize(0);
      probe.src = blobUrl;
    });
  }, []);

  const toggleCreatePreview = useCallback(() => {
    const preview = createPreviewAudioRef.current;
    if (!preview || !createAudioPreviewUrl) return;
    if (isCreatePreviewPlaying) {
      preview.pause();
      setIsCreatePreviewPlaying(false);
      return;
    }
    if (audioRef.current && !audioRef.current.paused) {
      audioRef.current.pause();
      setIsPlaying(false);
    }
    preview
      .play()
      .then(() => setIsCreatePreviewPlaying(true))
      .catch(() => {
        setIsCreatePreviewPlaying(false);
        toast.error("Could not preview this audio file in browser.");
      });
  }, [createAudioPreviewUrl, isCreatePreviewPlaying]);

  const handleCreateAudioSelect = useCallback(
    (file: File | null | undefined) => {
      if (!file) return;
      const isAudio =
        file.type.startsWith('audio/') || /\.(mp3|wav|ogg|m4a|flac|aac)$/i.test(file.name);
      if (!isAudio) {
        toast.error("Please select an audio file (.mp3, .wav, .flac, .m4a, .aac).");
        return;
      }

      setUploadError(null);
      setSelectedFile(file);
      setCreateDetectedDuration(0);
      setIsCreatePreviewPlaying(false);
      setCreateAudioPreviewUrl(URL.createObjectURL(file));

      const fallbackTitle = file.name.replace(/\.[^/.]+$/, "");
      setNewSongMeta((prev) => ({ ...prev, title: fallbackTitle, imageUrl: '' }));

      probeAudioDuration(file).then((dur) => setCreateDetectedDuration(dur));

      extractFileMetadata(file).then(({ title: extractedTitle, artist: extractedArtist, imageUrl: extractedImage }) => {
        setNewSongMeta((prev) => ({
          ...prev,
          title: extractedTitle || prev.title,
          artist: extractedArtist || prev.artist,
          imageUrl: extractedImage || prev.imageUrl,
        }));
      });
    },
    [probeAudioDuration, extractFileMetadata]
  );

  const handleCreateCoverSelect = useCallback((file: File | null | undefined) => {
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      toast.error("Please choose an image file (PNG, JPG, WebP).");
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      toast.error("Cover image must be under 5 MB.");
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        const encoded = reader.result;
        setNewSongMeta((prev) => ({ ...prev, imageUrl: encoded }));
      }
    };
    reader.readAsDataURL(file);
  }, []);

  const resetCreateStudio = useCallback(() => {
    stopCreatePreview();
    setSelectedFile(null);
    setCreateAudioPreviewUrl(null);
    setCreateDetectedDuration(0);
    setUploadError(null);
    setUploadProgress(0);
    setUploadStage('');
    setNewSongMeta({ title: '', artist: '', url: '', imageUrl: '', language: 'English', mood: 'Auto' });
    if (createAudioInputRef.current) createAudioInputRef.current.value = '';
    if (createCoverInputRef.current) createCoverInputRef.current.value = '';
  }, [stopCreatePreview]);

  const handleCreateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedFile || !user || isUploadingTrack) return;

    const trimmedTitle = newSongMeta.title.trim();
    if (!trimmedTitle) {
      setUploadError("Please enter a track title.");
      return;
    }

    stopCreatePreview();
    setIsUploadingTrack(true);
    setUploadError(null);
    setUploadProgress(6);
    setUploadStage('Reading audio metadata...');

    try {
      const trackDuration =
        createDetectedDuration > 0 ? createDetectedDuration : await probeAudioDuration(selectedFile);

      const token = await user.getIdToken(true);
      const getAuthHeaders = async () => ({ Authorization: `Bearer ${token}` });

      let uploadedImageUrl: string | null = null;
      if (newSongMeta.imageUrl && newSongMeta.imageUrl.startsWith('data:image')) {
        setUploadStage('Uploading cover artwork...');
        setUploadProgress(12);
        uploadedImageUrl = await uploadMediaAsset({
          fileOrDataUri: newSongMeta.imageUrl,
          resourceType: 'image',
          getAuthHeaders,
        });
      }

      setUploadStage('Uploading master audio...');
      setUploadProgress(16);

      const uploadedUrl = await uploadMediaAsset({
        fileOrDataUri: selectedFile,
        resourceType: 'video',
        getAuthHeaders,
        onProgress: (pct) => {
          setUploadProgress(16 + Math.round(pct * 0.76));
        },
      });

      setUploadStage('Publishing to RhythmX...');
      setUploadProgress(96);

      const dbRes = await fetch(`${API_BASE}/api/songs`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          title: trimmedTitle,
          artist: newSongMeta.artist.trim() || 'Unknown Artist',
          language: newSongMeta.language,
          mood: newSongMeta.mood,
          url: uploadedUrl,
          imageUrl: uploadedImageUrl || null,
          duration: trackDuration,
        }),
      });

      const dbData = await dbRes.json().catch(() => null);
      if (!dbRes.ok || !dbData?.song) {
        throw new Error(dbData?.error || 'Failed to save track to database.');
      }

      setSongs((prev) => [...prev, dbData.song]);
      setUploadProgress(100);
      setUploadStage('Published!');
      toast.success(`"${trimmedTitle}" published to RhythmX!`);
      resetCreateStudio();
    } catch (err: any) {
      const message = err?.message || 'Failed to upload track. Please try again.';
      setUploadError(message);
      toast.error(message);
      console.error(err);
    } finally {
      setIsUploadingTrack(false);
      setUploadProgress(0);
      setUploadStage('');
    }
  };

  const recentlyPlayedSongs = useMemo(() => {
    if (recentHistoryKeys.length === 0) return [...songs].reverse();
    const byKey = new Map<string, any>();
    songs.forEach((s) => {
      const k = s.id || s._id || s.title;
      if (k) byKey.set(k, s);
    });
    const ordered: any[] = [];
    const seen = new Set<string>();
    recentHistoryKeys.forEach((k) => {
      const matched = byKey.get(k);
      if (matched && !seen.has(k)) {
        ordered.push(matched);
        seen.add(k);
      }
    });
    songs.forEach((s) => {
      const k = s.id || s._id || s.title;
      if (!seen.has(k)) ordered.push(s);
    });
    return ordered;
  }, [songs, recentHistoryKeys]);
  const prioritizeSongs = useCallback((list: any[], keywords: string[], fallbackSort?: (a: any, b: any) => number) => {
    const matched = list.filter(s => keywords.some(k => `${s.title || ''} ${s.artist || ''} ${s.mood || ''}`.toLowerCase().includes(k)));
    const rest = list.filter(s => !matched.includes(s));
    if (fallbackSort) rest.sort(fallbackSort);
    return [...matched, ...rest];
  }, []);

  const todaysHitsSongs = useMemo(
    () => buildRotatingShelf(songs, homeMixSeed, 'todays-hits'),
    [songs, homeMixSeed]
  );
  const sadSongs = useMemo(() => {
    const matched = prioritizeSongs(songs, ['sad', 'jhol', 'tu hai kahan', 'shikayat', 'kahani suno', 'long time no see', 'dard', 'tujhe', 'bewafa', 'broken', 'alone', 'faded', 'cry', 'dil']);
    return buildRotatingShelf(matched.slice(0, Math.min(matched.length, 32)), homeMixSeed, 'sad');
  }, [songs, prioritizeSongs, homeMixSeed]);
  const feelGoodRelaxSongs = useMemo(() => {
    const matched = songs.filter((s) =>
      /\b(feel good|relax|relief|chill|maand|pal pal|heeriye|bom diggy|kar gayi|kesariya|o maahi|apna bana|pasoori|golden hour|levitating|as it was)\b/i.test(
        `${s.mood || ''} ${s.title || ''} ${s.artist || ''}`
      )
    );
    const pool = matched.length >= 10 ? matched : songs;
    return buildRotatingShelf(pool, homeMixSeed, 'feelgood-relax');
  }, [songs, homeMixSeed]);
  const flightSongs = useMemo(() => {
    const matched = prioritizeSongs(songs, ['flight', 'focus', 'commute', 'departure lane', 'dj', 'swag', 'faded', 'marey', 'walker', 'club', 'bass', 'chill', 'drive']);
    return buildRotatingShelf(matched.slice(0, Math.min(matched.length, 32)), homeMixSeed, 'flight');
  }, [songs, prioritizeSongs, homeMixSeed]);
  const romanticSongs = useMemo(() => {
    const matched = prioritizeSongs(songs, ['love', 'romance', 'romantic', 'alfaaz', 'wishes', 'pyaar', 'ishq', 'raanjhan', 'sahiba', 'husn', 'chaleya', 'tera', 'mera', 'jaan', 'diggy', 'chashma', 'heart', 'dil']);
    return buildRotatingShelf(matched.slice(0, Math.min(matched.length, 32)), homeMixSeed, 'romantic');
  }, [songs, prioritizeSongs, homeMixSeed]);
  const indiasBestSongs = useMemo(() => {
    const hindiOrDesi = songs.filter((s) =>
      /(hindi|punjabi|urdu|odia)/i.test(String(s.language || ''))
    );
    return buildRotatingShelf(hindiOrDesi.length >= 8 ? hindiOrDesi : songs, homeMixSeed, 'india-best');
  }, [songs, homeMixSeed]);
  const internationalHitsSongs = useMemo(() => {
    const english = songs.filter((s) => /english/i.test(String(s.language || '')));
    return buildRotatingShelf(english.length >= 6 ? english : songs, homeMixSeed, 'intl-hits');
  }, [songs, homeMixSeed]);
  const heroCarouselSongs = useMemo(() => {
    const source =
      activeCategory === 'flight'
        ? flightSongs
        : activeCategory === 'sad'
          ? sadSongs
          : activeCategory === 'romantic'
            ? romanticSongs
            : songs;
    return buildTrendingCarouselTracks(source, homeMixSeed, 18);
  }, [songs, activeCategory, flightSongs, sadSongs, romanticSongs, homeMixSeed]);

  const addRecentSearch = useCallback((term: string) => {
    const trimmed = term.trim();
    if (!trimmed) return;
    setRecentSearchTerms((prev) => {
      const next = [trimmed, ...prev.filter((t) => t.toLowerCase() !== trimmed.toLowerCase())].slice(0, 8);
      try {
        localStorage.setItem('rhythmx_recent_searches', JSON.stringify(next));
      } catch {}
      return next;
    });
  }, []);

  const removeRecentSearch = useCallback((term: string) => {
    setRecentSearchTerms((prev) => {
      const next = prev.filter((t) => t !== term);
      try {
        localStorage.setItem('rhythmx_recent_searches', JSON.stringify(next));
      } catch {}
      return next;
    });
  }, []);

  const clearRecentSearches = useCallback(() => {
    setRecentSearchTerms([]);
    try {
      localStorage.removeItem('rhythmx_recent_searches');
    } catch {}
  }, []);

  const matchesSearchTerm = useCallback((song: any, rawQuery: string) => {
    const q = rawQuery.trim().toLowerCase();
    if (!q) return true;
    const moodKeywords: Record<string, string[]> = {
      romantic: ['love', 'romantic', 'pyaar', 'ishq', 'tera', 'mera', 'jaan', 'diggy', 'chashma', 'heart', 'dil'],
      sad: ['sad', 'dard', 'tujhe', 'bewafa', 'broken', 'alone', 'faded', 'cry', 'dil'],
      flight: ['flight', 'dj', 'swag', 'faded', 'marey', 'walker', 'club', 'bass', 'chill', 'drive'],
      party: ['party', 'partys', 'dj', 'swag', 'waley', 'chashma', 'chull', 'chaamdi', 'marey', 'dance', 'club'],
    };
    const haystack = `${song.title || ''} ${song.artist || ''} ${song.language || ''} ${song.mood || ''}`.toLowerCase();
    const tokens = q.split(/\s+/).filter(Boolean);
    return tokens.every((token) => {
      if (haystack.includes(token)) return true;
      const aliases = moodKeywords[token];
      return aliases ? aliases.some((kw) => haystack.includes(kw)) : false;
    });
  }, []);

  const filteredSearchSongs = useMemo(
    () =>
      searchQuery.trim()
        ? rankAndDeduplicateTracks(
            songs.filter((s) => matchesSearchTerm(s, searchQuery)),
            searchQuery,
            60
          )
        : [],
    [songs, searchQuery, matchesSearchTerm]
  );

  useEffect(() => {
    if (activeTab !== 'search') return;
    const trimmed = searchQuery.trim();
    if (trimmed.length === 1) return;

    const controller = new AbortController();
    const timer = window.setTimeout(async () => {
      setIsDiscovering(true);
      try {
        const endpoint = trimmed
          ? `${API_BASE}/api/discover?q=${encodeURIComponent(trimmed)}&limit=24`
          : `${API_BASE}/api/discover?category=${encodeURIComponent(discoverCategory)}&limit=20`;
        const res = await fetch(endpoint, { signal: controller.signal });
        if (!res.ok) return;
        const data = await res.json();
        if (Array.isArray(data?.tracks)) {
          setDiscoverTracks(data.tracks);
        }
      } catch (err: any) {
        if (err?.name !== 'AbortError') {
          console.warn('[Discover] Search fallback error:', err);
        }
      } finally {
        if (!controller.signal.aborted) {
          setIsDiscovering(false);
        }
      }
    }, trimmed ? 320 : 0);

    return () => {
      controller.abort();
      clearTimeout(timer);
    };
  }, [activeTab, searchQuery, discoverCategory]);

  useEffect(() => {
    const controller = new AbortController();
    setIsHomeWorldLoading(true);
    fetch(`${API_BASE}/api/discover?category=${encodeURIComponent(homeWorldCategory)}&limit=14&seed=${homeMixSeed}`, {
      signal: controller.signal,
    })
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (Array.isArray(data?.tracks)) {
          setHomeWorldTracks(data.tracks);
        }
      })
      .catch(() => {})
      .finally(() => {
        if (!controller.signal.aborted) {
          setIsHomeWorldLoading(false);
        }
      });
    return () => controller.abort();
  }, [homeWorldCategory, homeMixSeed]);

  const savedTrackLookup = useMemo(() => {
    const urls = new Set<string>();
    const titles = new Set<string>();
    songs.forEach((s) => {
      if (s.url) urls.add(String(s.url).trim().toLowerCase());
      if (s.title) titles.add(String(s.title).trim().toLowerCase());
    });
    return { urls, titles };
  }, [songs]);

  const isTrackSavedInLibrary = useCallback(
    (song: any): boolean => {
      if (!song?.isExternal) return true;
      const u = String(song.url || '').trim().toLowerCase();
      const t = String(song.title || '').trim().toLowerCase();
      return Boolean((u && savedTrackLookup.urls.has(u)) || (t && savedTrackLookup.titles.has(t)));
    },
    [savedTrackLookup]
  );

  const handleSaveDiscoverTrack = useCallback(
    async (song: any) => {
      const key = getSongKey(song);
      if (!song?.isExternal || isTrackSavedInLibrary(song)) {
        toast.info(`"${song?.title || 'Track'}" is already in your Library.`);
        return;
      }
      if (!user) {
        toast.info('Please sign in first to save tracks to your RhythmX Library.');
        return;
      }
      if (savingExternalKeys[key]) return;

      setSavingExternalKeys((prev) => ({ ...prev, [key]: true }));
      try {
        const token = await user.getIdToken(true);
        const res = await fetch(`${API_BASE}/api/songs`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${token}`,
          },
          body: JSON.stringify({
            title: String(song.title || '').trim(),
            artist: String(song.artist || 'Unknown Artist').trim(),
            language: String(song.language || 'Unknown').trim(),
            mood: song.mood || 'Auto',
            url: song.url,
            imageUrl: song.imageUrl || null,
            duration: Number(song.duration) || 0,
          }),
        });
        const data = await res.json().catch(() => null);
        if (!res.ok || !data?.song) {
          throw new Error(data?.error || 'Could not save track.');
        }
        setSongs((prev) => {
          const id = data.song.id || data.song._id;
          if (prev.some((s) => (s.id || s._id) === id)) return prev;
          return [...prev, data.song];
        });
        toast.success(
          data.alreadyExists
            ? `"${song.title}" was already in Library.`
            : `Saved "${song.title}" to RhythmX Library!`
        );
      } catch (err: any) {
        toast.error(err?.message || 'Failed to save track.');
      } finally {
        setSavingExternalKeys((prev) => {
          const next = { ...prev };
          delete next[key];
          return next;
        });
      }
    },
    [user, savingExternalKeys, isTrackSavedInLibrary]
  );

  const resolvedArtistName = useMemo(
    () => resolveSongArtist(currentSongObj, trackInsights?.artistName),
    [currentSongObj, trackInsights?.artistName]
  );

  const { artistCatalogTracks, relatedMixTracks } = useMemo(() => {
    const currentKey = currentSongObj?.id || currentSongObj?._id || currentSongObj?.title;
    const artistLower = resolvedArtistName.toLowerCase();
    const primaryArtistToken = artistLower.split(/[,&]|feat\.?|ft\.?/i)[0]?.trim() || '';
    const hasRealArtist = artistLower !== 'rhythmx' && primaryArtistToken.length > 1;

    const byArtist = hasRealArtist
      ? songs.filter((s) => {
          const sKey = s.id || s._id || s.title;
          if (sKey === currentKey) return false;
          const sArtist = resolveSongArtist(s).toLowerCase();
          return sArtist.includes(primaryArtistToken) || String(s.title || '').toLowerCase().includes(primaryArtistToken);
        })
      : [];

    const curLang = currentSongObj?.language;
    const curMood = currentSongObj?.mood;
    const byVibe = songs
      .filter((s) => {
        const sKey = s.id || s._id || s.title;
        if (sKey === currentKey) return false;
        if (byArtist.some((a) => (a.id || a._id || a.title) === sKey)) return false;
        return (curMood && s.mood === curMood) || (curLang && s.language === curLang);
      })
      .slice(0, 6);

    return { artistCatalogTracks: byArtist, relatedMixTracks: byVibe };
  }, [songs, currentSongObj, resolvedArtistName]);

  const searchSuggestionChips = useMemo(() => {
    const baseMoods = ['Romantic', 'Sad', 'Flight', 'Party'];
    const langs = Array.from(
      new Set(
        songs
          .map((s) => (typeof s.language === 'string' ? s.language.trim() : ''))
          .filter((lang) => lang && lang.toLowerCase() !== 'unknown')
      )
    ).slice(0, 4);
    const combined = Array.from(new Set([...baseMoods, ...langs]));
    return combined
      .map((label) => ({
        label,
        count: songs.filter((s) => matchesSearchTerm(s, label)).length,
      }))
      .filter((chip) => chip.count > 0);
  }, [songs, matchesSearchTerm]);

  const topSearchArtists = useMemo(() => {
    const counts = new Map<string, number>();
    songs.forEach((s) => {
      const artist = typeof s.artist === 'string' ? s.artist.trim() : '';
      if (!artist || artist.toLowerCase() === 'unknown artist' || artist.toLowerCase() === 'rhythmx') return;
      counts.set(artist, (counts.get(artist) || 0) + 1);
    });
    return Array.from(counts.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 6)
      .map(([name, count]) => ({ name, count }));
  }, [songs]);

  const suggestedSongs = useMemo(() => {
    if (songs.length === 0) return [];
    if (recentHistoryKeys.length > 0) return recentlyPlayedSongs.slice(0, 8);
    return [...songs]
      .sort((a, b) => (b.likesCount || 0) - (a.likesCount || 0))
      .slice(0, 8);
  }, [songs, recentHistoryKeys, recentlyPlayedSongs]);

  const selectCategory = useCallback((cat: "all" | "flight" | "sad" | "romantic") => {
    setActiveTab("home");
    setActiveCategory(cat);
    mainScrollRef.current?.scrollTo({ top: 0, behavior: "smooth" });
  }, []);

  const floatingMenuItems: FloatingMenuItem[] = useMemo(() => [
    {
      label: "All Songs",
      active: activeTab === "home" && activeCategory === "all",
      onClick: () => selectCategory("all"),
    },
    {
      label: "Flight",
      active: activeTab === "home" && activeCategory === "flight",
      onClick: () => selectCategory("flight"),
    },
    {
      label: "Party",
      active: isPartyModalOpen || Boolean(partyId),
      onClick: () => setIsPartyModalOpen(true),
    },
    {
      label: "Sad",
      active: activeTab === "home" && activeCategory === "sad",
      onClick: () => selectCategory("sad"),
    },
    {
      label: "Romantic",
      active: activeTab === "home" && activeCategory === "romantic",
      onClick: () => selectCategory("romantic"),
    },
    {
      label: "Feedback",
      active: isContactModalOpen && contactModalTab === 'feedback',
      onClick: () => {
        setContactModalTab('feedback');
        setIsContactModalOpen(true);
      },
    },
    {
      label: "Support & Chat",
      active: isContactModalOpen && contactModalTab !== 'feedback',
      onClick: () => {
        setContactModalTab('support');
        setIsContactModalOpen(true);
      },
    },
  ], [activeTab, activeCategory, isPartyModalOpen, partyId, isContactModalOpen, contactModalTab, selectCategory]);

  const mainNavTabs = useMemo(() => [
    { id: 'home', label: 'Home', icon: <Home className="w-4 h-4 sm:w-5 sm:h-5" /> },
    { id: 'search', label: 'Search', icon: <Search className="w-4 h-4 sm:w-5 sm:h-5" /> },
    { id: 'library', label: 'Library', icon: <Library className="w-4 h-4 sm:w-5 sm:h-5" /> },
    { id: 'create', label: 'Create', icon: <PlusCircle className="w-4 h-4 sm:w-5 sm:h-5" /> },
  ], []);

  const getActiveTrackPool = useCallback(() => {
    if (currentSongObj?.isLocal && localTracks.length > 0) {
      return localTracks;
    }
    if (currentSongObj?.isExternal) {
      if (activeTab === 'home' && homeWorldTracks.length > 0) return homeWorldTracks;
      if (discoverTracks.length > 0) return discoverTracks;
      if (homeWorldTracks.length > 0) return homeWorldTracks;
    }
    if (activeTab === 'home') {
      if (activeCategory === 'sad' && sadSongs.length > 0) return sadSongs;
      if (activeCategory === 'flight' && flightSongs.length > 0) return flightSongs;
      if (activeCategory === 'romantic' && romanticSongs.length > 0) return romanticSongs;
    }
    if (activeTab === 'library' && libraryFilter === 'liked') {
      const liked = songs.filter((s) => likedSongs.includes(s.id || s._id || s.title));
      if (liked.length > 0) return liked;
    }
    return songs.length > 0 ? songs : localTracks;
  }, [currentSongObj, localTracks, discoverTracks, homeWorldTracks, activeTab, activeCategory, sadSongs, flightSongs, romanticSongs, libraryFilter, songs, likedSongs]);

  const togglePlayback = useCallback(async () => {
    if (!audioRef.current) return;
    if (!currentSongObjRef.current && !audioRef.current.getAttribute('src')) {
      const pool = getActiveTrackPool();
      if (pool.length > 0) {
        await playSongRef.current(pool[0]);
      }
      return;
    }
    setAudioError(null);

    try {
      if (!isInitializedRef.current) {
        await initializeAudioContext();
      }

      if (audioContextRef.current?.state === 'suspended') {
        await audioContextRef.current.resume();
      }

      if (audioRef.current.paused) {
        const playPromise = audioRef.current.play();
        if (playPromise !== undefined) {
          playPromise.catch((err) => {
            if (err?.name !== 'AbortError') {
              console.error('Error toggling playback:', err);
            }
          });
        }
      } else {
        if (fadeIntervalRef.current) {
          clearInterval(fadeIntervalRef.current);
          fadeIntervalRef.current = null;
        }
        if (audioRef.current) audioRef.current.volume = 1;
        audioRef.current.pause();
      }
    } catch (error) {
      console.error('Error toggling playback state:', error);
    }
  }, [getActiveTrackPool, initializeAudioContext]);

  const skipForward = useCallback(() => {
    if (playQueue.length > 0) {
      const [nextQueued, ...rest] = playQueue;
      setPlayQueue(rest);
      playSongRef.current(nextQueued);
      return;
    }

    const pool = getActiveTrackPool();
    if (pool.length === 0) return;

    if (isShuffle && pool.length > 1) {
      const currentKey = currentSongKeyRef.current;
      const candidates = pool.filter((s) => (s.id || s._id || s.title) !== currentKey);
      const pick = candidates[Math.floor(Math.random() * candidates.length)] || pool[0];
      playSongRef.current(pick);
      return;
    }

    const currentKey = currentSongKeyRef.current;
    const currentIndex = pool.findIndex((s) => (s.id || s._id || s.title) === currentKey);
    const nextIndex = currentIndex !== -1 ? (currentIndex + 1) % pool.length : 0;
    playSongRef.current(pool[nextIndex]);
  }, [playQueue, getActiveTrackPool, isShuffle]);

  const skipBackward = useCallback(() => {
    if (audioRef.current && audioRef.current.currentTime > 3) {
      audioRef.current.currentTime = 0;
      return;
    }

    const pool = getActiveTrackPool();
    if (pool.length === 0) {
      if (audioRef.current) audioRef.current.currentTime = 0;
      return;
    }

    if (isShuffle && pool.length > 1) {
      const pick = pool[Math.floor(Math.random() * pool.length)];
      playSongRef.current(pick);
      return;
    }

    const currentKey = currentSongKeyRef.current;
    const currentIndex = pool.findIndex((s) => (s.id || s._id || s.title) === currentKey);
    if (currentIndex > 0) {
      playSongRef.current(pool[currentIndex - 1]);
    } else if (pool.length > 1) {
      playSongRef.current(pool[pool.length - 1]);
    } else if (audioRef.current) {
      audioRef.current.currentTime = 0;
    }
  }, [getActiveTrackPool, isShuffle]);

  const skipForwardRef = useRef(skipForward);
  skipForwardRef.current = skipForward;
  const skipBackwardRef = useRef(skipBackward);
  skipBackwardRef.current = skipBackward;
  const togglePlaybackRef = useRef(togglePlayback);
  togglePlaybackRef.current = togglePlayback;

  // Hardware Media Controls (Earbuds, Bluetooth, Lockscreen)
  useEffect(() => {
    if (typeof navigator === 'undefined' || !('mediaSession' in navigator)) return;

    navigator.mediaSession.setActionHandler('previoustrack', () => skipBackwardRef.current());
    navigator.mediaSession.setActionHandler('nexttrack', () => skipForwardRef.current());
    navigator.mediaSession.setActionHandler('play', () => togglePlaybackRef.current());
    navigator.mediaSession.setActionHandler('pause', () => {
      if (audioRef.current && !audioRef.current.paused) togglePlaybackRef.current();
    });
    navigator.mediaSession.setActionHandler('seekbackward', (details) => {
      if (!audioRef.current) return;
      audioRef.current.currentTime = Math.max(0, audioRef.current.currentTime - (details.seekOffset || 10));
    });
    navigator.mediaSession.setActionHandler('seekforward', (details) => {
      if (!audioRef.current) return;
      const maxDur = Number.isFinite(audioRef.current.duration) ? audioRef.current.duration : Infinity;
      audioRef.current.currentTime = Math.min(maxDur, audioRef.current.currentTime + (details.seekOffset || 10));
    });
    navigator.mediaSession.setActionHandler('seekto', (details) => {
      if (!audioRef.current || typeof details.seekTime !== 'number') return;
      audioRef.current.currentTime = Math.max(0, details.seekTime);
    });
    try {
      navigator.mediaSession.setActionHandler('stop', () => {
        if (audioRef.current && !audioRef.current.paused) togglePlaybackRef.current();
      });
    } catch {}

    if (currentSongObj) {
      const origin = typeof window !== 'undefined' ? window.location.origin : '';
      const rawArt = albumArtUrl
        ? albumArtUrl
        : API_BASE
          ? `${API_BASE}/icon-512x512.png`
          : `${origin}/icon-512x512.png`;
      const resolvedArtwork = rawArt.startsWith('/') && origin ? `${origin}${rawArt}` : rawArt;
      const lowerArt = resolvedArtwork.toLowerCase();
      const artType = lowerArt.includes('.png')
        ? 'image/png'
        : lowerArt.includes('.webp')
          ? 'image/webp'
          : 'image/jpeg';
      navigator.mediaSession.metadata = new MediaMetadata({
        title: currentSongObj.title || 'Unknown Track',
        artist: resolveSongArtist(currentSongObj),
        album: currentSongObj.language ? `RhythmX • ${currentSongObj.language}` : 'RhythmX',
        artwork: [
          { src: resolvedArtwork, sizes: '96x96', type: artType },
          { src: resolvedArtwork, sizes: '256x256', type: artType },
          { src: resolvedArtwork, sizes: '512x512', type: artType },
        ],
      });
    }
  }, [currentSongObj, albumArtUrl, isShuffle]);

  useEffect(() => {
    if (typeof navigator === 'undefined' || !('mediaSession' in navigator)) return;
    navigator.mediaSession.playbackState = isPlaying ? 'playing' : 'paused';
    if (
      'setPositionState' in navigator.mediaSession &&
      Number.isFinite(duration) &&
      duration > 0 &&
      Number.isFinite(playbackRate) &&
      playbackRate > 0
    ) {
      try {
        navigator.mediaSession.setPositionState({
          duration,
          playbackRate,
          position: Math.min(Math.max(0, currentTime), duration),
        });
      } catch {}
    }
  }, [isPlaying, duration, currentTime, playbackRate]);

  // Sync lyrics with audio time + user fine-tune offset
  useEffect(() => {
    if (lyrics.length === 0) return;
    const effectiveTime = Math.max(0, currentTime + lyricOffsetSec + 0.2);
    let idx = -1;
    for (let i = 0; i < lyrics.length; i++) {
      if (effectiveTime >= lyrics[i].time) idx = i;
      else break;
    }
    if (idx !== currentLyricIndex) {
      setCurrentLyricIndex(idx);
    }
  }, [currentTime, lyrics, currentLyricIndex, lyricOffsetSec]);

  // Autoscroll inside lyrics containers only (prevents jumping entire expanded player)
  useEffect(() => {
    if (currentLyricIndex === -1) return;
    if (isLyricsExpanded) {
      const el = document.getElementById(`lyric-${currentLyricIndex}`);
      const container = el?.parentElement;
      if (el && container) {
        const targetTop = el.offsetTop - container.clientHeight / 2 + el.clientHeight / 2;
        container.scrollTo({ top: Math.max(0, targetTop), behavior: 'smooth' });
      }
    }
    if (isPlayerExpanded && playerViewMode === 'lyrics' && stageLyricsRef.current) {
      const stageEl = document.getElementById(`stage-lyric-${currentLyricIndex}`);
      const container = stageLyricsRef.current;
      if (stageEl && container) {
        const targetTop = stageEl.offsetTop - container.clientHeight / 2 + stageEl.clientHeight / 2;
        container.scrollTo({ top: Math.max(0, targetTop), behavior: 'smooth' });
      }
    }
  }, [currentLyricIndex, isLyricsExpanded, isPlayerExpanded, playerViewMode]);

  const isRepeatRef = useRef(isRepeat);
  isRepeatRef.current = isRepeat;

  // Handle audio events
  useEffect(() => {
    const audio = audioRef.current;
    if (!audio) return;

    const handleCanPlay = () => {
      setIsBuffering(false);
      setAudioError(null);
      if (!isInitializedRef.current) {
        void initializeAudioContext();
      }
    };

    const handleEnded = () => {
      if (isRepeatRef.current && audioRef.current) {
        audioRef.current.currentTime = 0;
        audioRef.current.play().catch(() => {});
        return;
      }
      setIsPlaying(false);
      skipForwardRef.current();
    };

    const handleError = (e: any) => {
      if (!e?.target?.getAttribute?.('src') && !currentSongObjRef.current) {
        return;
      }
      console.error('Audio error event:', e);
      setIsPlaying(false);
      setIsBuffering(false);
      let msg = 'Unable to play this track right now. Please try again.';
      const isOffline = typeof navigator !== 'undefined' && !navigator.onLine;
      const errCode = e?.target?.error?.code;
      if (isOffline) {
        msg = 'You appear to be offline. Please check your internet connection.';
      } else if (errCode) {
        switch (errCode) {
          case e.target.error.MEDIA_ERR_ABORTED:
            return;
          case e.target.error.MEDIA_ERR_NETWORK:
            msg = 'Please check your internet connection — network interrupted playback.';
            break;
          case e.target.error.MEDIA_ERR_DECODE:
            msg = 'This audio file appears corrupted or unsupported.';
            break;
          case e.target.error.MEDIA_ERR_SRC_NOT_SUPPORTED:
            msg = 'Unable to stream this track right now. Please try another song.';
            break;
        }
      }
      setAudioError(msg);
      toast.error(msg);
    };

    audio.addEventListener('canplaythrough', handleCanPlay);
    audio.addEventListener('ended', handleEnded);
    audio.addEventListener('error', handleError);

    return () => {
      audio.removeEventListener('canplaythrough', handleCanPlay);
      audio.removeEventListener('ended', handleEnded);
      audio.removeEventListener('error', handleError);
    };
  }, [initializeAudioContext]);

  // Close notifications popover when clicking outside
  useEffect(() => {
    if (!isNotificationsOpen) return;
    const handler = (e: MouseEvent | TouchEvent) => {
      if (notifContainerRef.current && !notifContainerRef.current.contains(e.target as Node)) {
        setIsNotificationsOpen(false);
      }
    };
    document.addEventListener('mousedown', handler);
    document.addEventListener('touchstart', handler);
    return () => {
      document.removeEventListener('mousedown', handler);
      document.removeEventListener('touchstart', handler);
    };
  }, [isNotificationsOpen]);

  // Global keyboard shortcuts (Escape, Space, Arrows, /, m)
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      const isTyping =
        target?.tagName === 'INPUT' ||
        target?.tagName === 'TEXTAREA' ||
        target?.tagName === 'SELECT' ||
        target?.isContentEditable;

      if (e.key === 'Escape') {
        if (editingTrack) { setEditingTrack(null); return; }
        if (deletingTrack) { setDeletingTrack(null); return; }
        if (isPartyModalOpen) { setIsPartyModalOpen(false); return; }
        if (isContactModalOpen) { setIsContactModalOpen(false); return; }
        if (isNotificationsOpen) { setIsNotificationsOpen(false); return; }
        if (isPlayerExpanded) { minimizePlayer(); return; }
        if (activeTab === 'search' && searchQuery) { setSearchQuery(''); return; }
      }

      if (isTyping || e.ctrlKey || e.metaKey || e.altKey) return;

      if (e.key === '/' && !isPlayerExpanded) {
        e.preventDefault();
        setActiveTab('search');
        requestAnimationFrame(() => searchInputRef.current?.focus());
        return;
      }

      if (e.code === 'Space' && !(target?.tagName === 'BUTTON' || target?.tagName === 'A')) {
        e.preventDefault();
        togglePlaybackRef.current();
        return;
      }

      if (e.key === 'm' || e.key === 'M') {
        toggleMute();
        return;
      }

      if (e.key === 'ArrowRight') {
        e.preventDefault();
        if (e.shiftKey) {
          skipForwardRef.current();
        } else if (audioRef.current) {
          const maxDur = Number.isFinite(audioRef.current.duration) ? audioRef.current.duration : Infinity;
          audioRef.current.currentTime = Math.min(maxDur, audioRef.current.currentTime + 5);
        }
        return;
      }

      if (e.key === 'ArrowLeft') {
        e.preventDefault();
        if (e.shiftKey) {
          skipBackwardRef.current();
        } else if (audioRef.current) {
          audioRef.current.currentTime = Math.max(0, audioRef.current.currentTime - 5);
        }
      }
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [
    editingTrack,
    deletingTrack,
    isPartyModalOpen,
    isContactModalOpen,
    isNotificationsOpen,
    isPlayerExpanded,
    activeTab,
    searchQuery,
    toggleMute,
  ]);

  const handleSaveTrackEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingTrack || !user || savingTrackEdit) return;
    setSavingTrackEdit(true);
    try {
      const token = await user.getIdToken(true);
      const res = await fetch(`${API_BASE}/api/songs`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          id: editingTrack.id,
          title: editTrackForm.title,
          artist: editTrackForm.artist,
          language: editTrackForm.language,
          mood: editTrackForm.mood,
        }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok || !data?.song) {
        throw new Error(data?.error || 'Failed to update track.');
      }
      setSongs((prev) => prev.map((s) => (s.id === editingTrack.id ? data.song : s)));
      if (currentSongObjRef.current?.id === editingTrack.id) {
        setCurrentSongObj(data.song);
        setCurrentTrack(`~/ ${data.song.title}`);
      }
      setEditingTrack(null);
      toast.success('Track details updated!');
    } catch (err: any) {
      toast.error(err?.message || 'Failed to update track.');
    } finally {
      setSavingTrackEdit(false);
    }
  };

  const handleConfirmDeleteTrack = async () => {
    if (!deletingTrack || !user || deletingTrackBusy) return;
    const target = deletingTrack;
    setDeletingTrackBusy(true);
    try {
      const token = await user.getIdToken(true);
      const res = await fetch(`${API_BASE}/api/songs?id=${target.id}`, {
        method: 'DELETE',
        headers: { Authorization: `Bearer ${token}` },
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) {
        throw new Error(data?.error || 'Failed to delete track.');
      }
      setSongs((prev) => prev.filter((s) => s.id !== target.id));
      setPlayQueue((prev) => prev.filter((s) => s.id !== target.id));
      if (currentSongObjRef.current?.id === target.id) {
        dismissMiniPlayer();
      }
      setDeletingTrack(null);
      toast.success(`Deleted "${target.title}".`);
    } catch (err: any) {
      toast.error(err?.message || 'Failed to delete track.');
    } finally {
      setDeletingTrackBusy(false);
    }
  };

  const activeSongKey = currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null;

  const renderTrackRow = (
    song: any,
    idx: number,
    keyPrefix: string,
    options?: { showLike?: boolean; showSave?: boolean; showOwnerActions?: boolean; onSelect?: (s: any) => void }
  ) => {
    const songKey = song.id || song._id || song.title;
    const isCurrent = Boolean(activeSongKey && songKey === activeSongKey);
    const isOwner = Boolean(options?.showOwnerActions && user && !song.isLocal && song.uploadedBy === user.uid);

    return (
      <ScrollScaleItem
        key={`${keyPrefix}-${song.id || song._id || idx}`}
        scrollContainerRef={mainScrollRef}
        onClick={() => (options?.onSelect ? options.onSelect(song) : handleSelectSong(song))}
        className={`flex items-center gap-3 sm:gap-4 p-2 backdrop-blur-2xl border shadow-[0_8px_24px_rgba(0,0,0,0.2)] rounded-[24px] cursor-pointer group transition-colors ${
          isCurrent
            ? 'bg-white/[0.15] border-red-500/45 shadow-[0_8px_28px_rgba(239,68,68,0.2)]'
            : 'bg-white/[0.08] border-white/10 hover:bg-white/[0.12]'
        }`}
      >
        <div className={`w-12 h-12 shrink-0 rounded-full overflow-hidden shadow-md border relative bg-white/5 ${isCurrent ? 'border-red-400/50' : 'border-white/5'}`}>
          <GridAlbumArt song={song} />
        </div>
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2 min-w-0">
            <h4 className={`font-bold text-sm truncate transition-colors ${isCurrent ? 'text-[#ff6b85]' : 'text-white group-hover:text-rose-200'}`}>
              {song.title}
            </h4>
            {isCurrent && (
              <PlayingIndicator isPlaying={isPlaying} color="#fb7185" bars={3} />
            )}
          </div>
          <p className="text-white/60 text-[10px] truncate mt-0.5">{getSongSubtitle(song)}</p>
          {song.matchedLyric && (
            <span className="inline-flex items-center gap-1 mt-1 px-2 py-0.5 rounded-full bg-rose-500/15 border border-rose-400/30 text-[10px] text-rose-200 max-w-full truncate">
              <Sparkles className="w-2.5 h-2.5 shrink-0 text-rose-300" />
              <span className="truncate">Matched lyrics · &ldquo;{song.matchedLyric}&rdquo;</span>
            </span>
          )}
        </div>

        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            addToQueue(song);
          }}
          title="Add to Up Next"
          aria-label={`Add ${song.title} to queue`}
          className="hidden sm:flex w-8 h-8 rounded-full bg-white/[0.05] hover:bg-white/[0.16] border border-white/10 items-center justify-center text-white/55 hover:text-white opacity-0 group-hover:opacity-100 transition-all shrink-0"
        >
          <ListMusic className="w-3.5 h-3.5" />
        </button>

        {song.isLocal && (
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              removeLocalTrack(song);
            }}
            title="Remove local file"
            aria-label={`Remove ${song.title}`}
            className="w-8 h-8 rounded-full bg-white/[0.05] hover:bg-red-500/25 border border-white/10 flex items-center justify-center text-white/60 hover:text-rose-200 transition-colors shrink-0"
          >
            <Trash2 className="w-3.5 h-3.5" />
          </button>
        )}

        {isOwner && (
          <div className="flex items-center gap-1 shrink-0" onClick={(e) => e.stopPropagation()}>
            <button
              type="button"
              onClick={() => {
                setEditingTrack(song);
                setEditTrackForm({
                  title: song.title || '',
                  artist: song.artist || '',
                  language: song.language || 'English',
                  mood: song.mood || 'Auto',
                });
              }}
              title="Edit track details"
              aria-label={`Edit ${song.title}`}
              className="w-8 h-8 rounded-full bg-white/[0.06] hover:bg-white/[0.16] border border-white/10 flex items-center justify-center text-white/70 hover:text-white transition-colors"
            >
              <Pencil className="w-3.5 h-3.5" />
            </button>
            <button
              type="button"
              onClick={() => setDeletingTrack(song)}
              title="Delete track"
              aria-label={`Delete ${song.title}`}
              className="w-8 h-8 rounded-full bg-red-500/10 hover:bg-red-500/25 border border-red-400/25 flex items-center justify-center text-rose-300 transition-colors"
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
          </div>
        )}

        {options?.showSave && song.isExternal && (() => {
          const saved = isTrackSavedInLibrary(song);
          const saving = Boolean(savingExternalKeys[songKey]);
          return (
            <button
              type="button"
              disabled={saving || saved}
              onClick={(e) => {
                e.stopPropagation();
                void handleSaveDiscoverTrack(song);
              }}
              title={saved ? 'Saved to Library' : 'Save track link to RhythmX Library'}
              className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full border text-[11px] font-semibold transition-all shrink-0 ${
                saved
                  ? 'bg-emerald-500/20 border-emerald-400/40 text-emerald-200'
                  : 'bg-white/[0.08] hover:bg-rose-500/25 border-white/15 hover:border-rose-400/40 text-white'
              } disabled:opacity-75`}
            >
              {saved ? (
                <>
                  <BookmarkCheck className="w-3.5 h-3.5 text-emerald-300" />
                  <span>Saved</span>
                </>
              ) : (
                <>
                  <BookmarkPlus className="w-3.5 h-3.5 text-rose-300" />
                  <span>{saving ? '...' : 'Save'}</span>
                </>
              )}
            </button>
          );
        })()}

        {options?.showLike && (
          <div onClick={(e) => e.stopPropagation()} className="shrink-0">
            <PulseHeart
              key={`${keyPrefix}-like-${songKey}`}
              liked={likedSongs.includes(songKey)}
              count={songLikeCounts[songKey] ?? song.likesCount ?? 0}
              onChange={(nextLiked, nextCount) => handleSongLike(song, nextLiked, nextCount)}
              showCount
              size={16}
              corner={22}
              likedColor="#ff4d6d"
              idleColor="rgba(255, 255, 255, 0.72)"
              pillColor="rgba(255, 255, 255, 0.08)"
              textColor="#ffffff"
              className="shrink-0"
            />
          </div>
        )}
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            if (isCurrent) {
              togglePlayback();
            } else if (options?.onSelect) {
              options.onSelect(song);
            } else {
              handleSelectSong(song);
            }
          }}
          aria-label={isCurrent && isPlaying ? `Pause ${song.title}` : `Play ${song.title}`}
          className={`w-8 h-8 mr-1.5 rounded-full backdrop-blur-xl border shadow-[0_4px_12px_rgba(0,0,0,0.2)] flex items-center justify-center text-white transition-all shrink-0 ${
            isCurrent
              ? 'bg-red-600/90 border-red-400/50 opacity-100'
              : 'bg-white/[0.1] border-white/[0.2] opacity-80 group-hover:opacity-100 group-hover:bg-white/[0.2]'
          }`}
        >
          {isCurrent && isPlaying ? (
            <svg width="11" height="11" viewBox="0 0 24 24" fill="white"><path d="M6 4h4v16H6V4zm8 0h4v16h-4V4z" /></svg>
          ) : (
            <svg width="12" height="12" viewBox="0 0 24 24" fill="white" stroke="white" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polygon points="5 3 19 12 5 21 5 3"></polygon></svg>
          )}
        </button>
      </ScrollScaleItem>
    );
  };
  
  useEffect(() => {
    if (!isLoadingSongs && typeof window !== 'undefined') {
      (window as unknown as { __rhythmxPlayerReady?: boolean }).__rhythmxPlayerReady = true;
      window.dispatchEvent(new CustomEvent('rhythmx:player-ready'));
    }
  }, [isLoadingSongs]);

  useEffect(() => {
    return () => {
      if (typeof window !== 'undefined') {
        (window as unknown as { __rhythmxPlayerReady?: boolean }).__rhythmxPlayerReady = false;
      }
    };
  }, []);

  useEffect(() => {
    const isMobileViewport = typeof window !== 'undefined' ? window.innerWidth < 768 : device === 'mobile';
    if (isMobileViewport) return;
    const isSongActivelyPlaying = Boolean(hasAudio && currentSongObj && isPlaying);
    if (isSongActivelyPlaying || !isDockCollapsed) return;

    // Immediate uncollapse when no track is loaded; brief grace period while buffering between tracks
    if (!hasAudio || !currentSongObj) {
      setIsDockCollapsed(false);
      return;
    }
    if (isBuffering) return;
    const t = window.setTimeout(() => setIsDockCollapsed(false), 450);
    return () => window.clearTimeout(t);
  }, [device, hasAudio, currentSongObj, isPlaying, isBuffering, isDockCollapsed]);

  const handleMainScroll = useCallback((e: React.UIEvent<HTMLDivElement>) => {
    const top = e.currentTarget.scrollTop;
    const delta = top - lastScrollTopRef.current;
    lastScrollTopRef.current = top;

    const isMobileViewport = typeof window !== 'undefined' ? window.innerWidth < 768 : device === 'mobile';
    const canShrink = isMobileViewport || (Boolean(hasAudio && currentSongObj) && isPlaying);
    if (!canShrink) {
      scrollDirAccumRef.current = 0;
      if (isDockCollapsed) setIsDockCollapsed(false);
      return;
    }

    if (top <= 24) {
      scrollDirAccumRef.current = 0;
      setIsDockCollapsed(false);
      return;
    }

    if (delta > 0) {
      scrollDirAccumRef.current = scrollDirAccumRef.current > 0 ? scrollDirAccumRef.current + delta : delta;
      if (scrollDirAccumRef.current > 24 && top > 54) {
        setIsDockCollapsed(true);
      }
    } else if (delta < 0) {
      scrollDirAccumRef.current = scrollDirAccumRef.current < 0 ? scrollDirAccumRef.current + delta : delta;
      if (scrollDirAccumRef.current < -18) {
        setIsDockCollapsed(false);
      }
    }
  }, [device, hasAudio, currentSongObj, isPlaying, isDockCollapsed]);

  const beginPullGesture = useCallback(
    (mode: 'touch' | 'mouse', x: number, y: number, target: EventTarget | null) => {
      if (isRefreshingRef.current || isPlayerExpanded) return;
      const scroller = mainScrollRef.current;
      if (!scroller || scroller.scrollTop > 2) return;
      const el = target as HTMLElement | null;
      if (el?.closest('input, textarea, select')) return;
      pullGestureRef.current = { active: true, mode, startX: x, startY: y, pulling: false };
    },
    [isPlayerExpanded]
  );

  const updatePullGesture = useCallback(
    (mode: 'touch' | 'mouse', x: number, y: number) => {
      const g = pullGestureRef.current;
      if (!g.active || g.mode !== mode) return;
      const scroller = mainScrollRef.current;
      if (!scroller || scroller.scrollTop > 2) {
        g.active = false;
        g.pulling = false;
        pullDistanceRef.current = 0;
        setPullDistance(0);
        return;
      }
      const dx = x - g.startX;
      const dy = y - g.startY;
      if (!g.pulling) {
        if (dy > 14 && dy > Math.abs(dx) * 1.45) {
          if (mode === 'mouse' && window.getSelection()?.toString()) {
            g.active = false;
            return;
          }
          g.pulling = true;
        } else if (dy < -10 || Math.abs(dx) > 16) {
          g.active = false;
        }
        return;
      }
      const damped = Math.max(0, Math.min(104, (dy - 14) * 0.48));
      pullDistanceRef.current = damped;
      setPullDistance(damped);
    },
    []
  );

  const endPullGesture = useCallback(
    (mode: 'touch' | 'mouse') => {
      const g = pullGestureRef.current;
      if (!g.active || g.mode !== mode) return;
      const wasPulling = g.pulling;
      g.active = false;
      g.pulling = false;
      if (wasPulling && pullDistanceRef.current >= PTR_THRESHOLD) {
        triggerPullRefresh();
      } else {
        pullDistanceRef.current = 0;
        setPullDistance(0);
      }
    },
    [PTR_THRESHOLD, triggerPullRefresh]
  );

  const handleMainWheel = useCallback(
    (e: React.WheelEvent<HTMLDivElement>) => {
      if (isRefreshingRef.current || isPlayerExpanded) return;
      const scroller = mainScrollRef.current;
      if (!scroller || scroller.scrollTop > 1 || e.deltaY >= -8) {
        wheelOverscrollRef.current.accum = 0;
        return;
      }
      const now = Date.now();
      if (now - wheelOverscrollRef.current.lastAt > 360) {
        wheelOverscrollRef.current.accum = 0;
      }
      wheelOverscrollRef.current.lastAt = now;
      wheelOverscrollRef.current.accum += Math.abs(e.deltaY);
      const previewPull = Math.min(PTR_THRESHOLD - 4, wheelOverscrollRef.current.accum * 0.35);
      pullDistanceRef.current = previewPull;
      setPullDistance(previewPull);
      if (wheelOverscrollRef.current.accum >= 150) {
        wheelOverscrollRef.current.accum = 0;
        triggerPullRefresh();
      }
    },
    [isPlayerExpanded, PTR_THRESHOLD, triggerPullRefresh]
  );

  useEffect(() => {
    if (isRefreshing || pullDistance <= 0 || pullGestureRef.current.pulling) return;
    const t = window.setTimeout(() => {
      pullDistanceRef.current = 0;
      setPullDistance(0);
    }, 320);
    return () => window.clearTimeout(t);
  }, [pullDistance, isRefreshing]);

  return (
    <div className="h-[100dvh] w-full bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white flex flex-col font-sans overflow-hidden relative">
      {/* Background Ambient Glows (GPU radial gradients, no filter blur passes) */}
      <div className="absolute inset-0 pointer-events-none z-0 overflow-hidden">
        <div
          className="absolute inset-x-0 top-0 h-[42vh]"
          style={{ background: 'radial-gradient(ellipse 85% 75% at 50% 0%, rgba(220, 38, 38, 0.24), transparent 72%)' }}
        />
        <div
          className="absolute inset-x-0 bottom-0 h-[38vh]"
          style={{ background: 'radial-gradient(ellipse 85% 75% at 50% 100%, rgba(220, 38, 38, 0.22), transparent 72%)' }}
        />
      </div>

      {/* Material 3 Expressive Pull-to-Refresh Scalloped Rosette Loader */}
      {!isPlayerExpanded && (
        <PullToRefreshBadge
          pullDistance={pullDistance}
          threshold={PTR_THRESHOLD}
          isRefreshing={isRefreshing}
        />
      )}
      
      {/* Top Floating Navbar Menu / Dynamic Notch Island & Up Next Tray */}
      <FloatingMenu
        items={floatingMenuItems}
        title={activeCategory === 'all' ? 'Menu' : activeCategory.charAt(0).toUpperCase() + activeCategory.slice(1)}
        hidden={isPlayerExpanded || isRefreshing || pullDistance > 12}
        nowPlaying={
          hasAudio && currentSongObj
            ? {
                title: currentSongObj.title || currentTrack.replace('~/', '').trim(),
                artist: resolvedArtistName,
                artUrl: albumArtUrl || currentSongObj.imageUrl || null,
                isPlaying,
                currentTime,
                duration,
                lyricLine:
                  currentLyricIndex >= 0 && lyrics[currentLyricIndex]
                    ? lyrics[currentLyricIndex].text
                    : null,
                accentColor: dynamicThemeColors.accentCss,
                queue: playQueue,
                onTogglePlay: togglePlayback,
                onNext: skipForward,
                onPrev: skipBackward,
                onSeek: (ratio) => {
                  if (duration && audioRef.current) {
                    const nextT = ratio * duration;
                    audioRef.current.currentTime = nextT;
                    setCurrentTime(nextT);
                  }
                },
                onPlayQueueItem: (idx) => {
                  const picked = playQueue[idx];
                  if (picked) {
                    setPlayQueue((prev) => prev.filter((_, i) => i !== idx));
                    playSong(picked);
                  }
                },
                onRemoveQueueItem: removeFromQueue,
                onExpand: () => setIsPlayerExpanded(true),
              }
            : null
        }
      />

      {/* Live Party Reactions Overlay */}
      {reactions.length > 0 && (
        <div className="fixed inset-0 pointer-events-none z-[110] overflow-hidden">
          {reactions.map((r) => (
            <motion.div
              key={r.id}
              initial={{ y: "90vh", opacity: 0, scale: 0.7 }}
              animate={{ y: "20vh", opacity: [0, 1, 1, 0], scale: [0.8, 1.3, 1] }}
              transition={{ duration: 2.3, ease: "easeOut" }}
              style={{ left: `${r.x}vw` }}
              className="absolute text-3xl sm:text-4xl drop-shadow-[0_4px_12px_rgba(0,0,0,0.5)]"
            >
              {r.emoji}
            </motion.div>
          ))}
        </div>
      )}

      {/* Home Screen (Only visible if not expanded) */}
      <div
        ref={mainScrollRef}
        onScroll={handleMainScroll}
        onTouchStart={(e) => {
          if (e.touches[0]) beginPullGesture('touch', e.touches[0].clientX, e.touches[0].clientY, e.target);
        }}
        onTouchMove={(e) => {
          if (e.touches[0]) updatePullGesture('touch', e.touches[0].clientX, e.touches[0].clientY);
        }}
        onTouchEnd={() => endPullGesture('touch')}
        onTouchCancel={() => endPullGesture('touch')}
        onPointerDown={(e) => {
          if (e.pointerType === 'mouse' && e.button === 0) {
            beginPullGesture('mouse', e.clientX, e.clientY, e.target);
          }
        }}
        onPointerMove={(e) => {
          if (e.pointerType === 'mouse') updatePullGesture('mouse', e.clientX, e.clientY);
        }}
        onPointerUp={(e) => {
          if (e.pointerType === 'mouse') endPullGesture('mouse');
        }}
        onPointerCancel={(e) => {
          if (e.pointerType === 'mouse') endPullGesture('mouse');
        }}
        onWheel={handleMainWheel}
        aria-hidden={isPlayerExpanded}
        className={`flex-1 overflow-y-auto overflow-x-hidden scroll-smooth relative z-10 transition-opacity duration-200 ${activeTab === 'search' ? 'pb-64' : 'pb-44'} ${isPlayerExpanded ? 'opacity-0 pointer-events-none' : 'opacity-100'} bg-transparent`}
      >
        
        <main
          style={{
            transform: isRefreshing
              ? 'translate3d(0, 74px, 0)'
              : pullDistance > 0
                ? `translate3d(0, ${Math.round(pullDistance * 0.45)}px, 0)`
                : undefined,
          }}
          className="py-2 space-y-6 max-w-7xl mx-auto w-full transition-transform duration-200 ease-out"
        >
            {activeTab === 'home' && (
              <div className="space-y-6">
              
        {/* Top Header (Glass UI) */}
        <div className="bg-transparent px-6 pt-20 sm:pt-8 pb-2 flex flex-col w-full relative z-30">
          {/* Welcome Row */}
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-3 min-w-0">
              {user ? (
                <ProfileDropdown align="start" />
              ) : (
                <Link
                  href="/signin"
                  aria-label="Sign in to RhythmX"
                  className="w-10 h-10 shrink-0 rounded-full bg-white/[0.08] hover:bg-white/[0.16] backdrop-blur-xl flex items-center justify-center text-white/85 border border-white/20 shadow-[0_4px_16px_rgba(0,0,0,0.3)] transition-colors"
                >
                  <User className="w-5 h-5" />
                </Link>
              )}
              <div className="flex flex-col min-w-0">
                <span className="text-white/60 text-[10px] uppercase tracking-wider">
                  {user ? 'Welcome Back' : 'RhythmX Studio'}
                </span>
                <div className="flex items-center gap-2 min-w-0">
                  <span className="text-white text-sm font-bold tracking-wide truncate">
                    {user ? (user.displayName || user.email?.split('@')[0] || 'RhythmX Listener') : 'Guest Listener'}
                  </span>
                  {!user && (
                    <Link
                      href="/signin"
                      className="text-[10px] font-semibold px-2.5 py-0.5 rounded-full bg-white/[0.1] hover:bg-red-600/80 border border-white/15 text-white/90 transition-colors shrink-0"
                    >
                      Sign In
                    </Link>
                  )}
                </div>
              </div>
            </div>
            <div ref={notifContainerRef} className="flex items-center gap-2.5 relative shrink-0">
              <button
                type="button"
                onClick={() => {
                  setIsNotificationsOpen(false);
                  setActiveTab('liked');
                }}
                aria-label="Open liked songs"
                className="w-10 h-10 rounded-full bg-white/[0.1] backdrop-blur-xl border border-white/[0.15] shadow-[0_4px_12px_rgba(0,0,0,0.2)] hover:bg-white/[0.18] flex items-center justify-center text-white transition-colors relative"
              >
                <Heart className={`w-[18px] h-[18px] ${likedSongs.length > 0 ? 'text-[#ff4d6d] fill-[#ff4d6d]' : 'text-white'}`} />
                {likedSongs.length > 0 && (
                  <span className="absolute -top-1 -right-1 min-w-[18px] h-[18px] px-1 rounded-full bg-red-600 text-[10px] font-bold text-white flex items-center justify-center border border-black/40 shadow">
                    {likedSongs.length}
                  </span>
                )}
              </button>
              <button
                type="button"
                onClick={() => {
                  setIsNotificationsOpen((prev) => !prev);
                  setNotificationsRead(true);
                }}
                aria-label="Toggle activity notifications"
                className="w-10 h-10 rounded-full bg-white/[0.1] backdrop-blur-xl border border-white/[0.15] shadow-[0_4px_12px_rgba(0,0,0,0.2)] hover:bg-white/[0.18] flex items-center justify-center text-white transition-colors relative"
              >
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"></path><path d="M13.73 21a2 2 0 0 1-3.46 0"></path></svg>
                {!notificationsRead && (partyId || songs.length > 0) && (
                  <span className="absolute top-2 right-2.5 w-2 h-2 rounded-full bg-red-500 ring-2 ring-[#290008]" />
                )}
              </button>

              {/* Notification Popover */}
              <AnimatePresence>
                {isNotificationsOpen && (
                  <motion.div
                    initial={{ opacity: 0, y: 8, scale: 0.95 }}
                    animate={{ opacity: 1, y: 0, scale: 1 }}
                    exit={{ opacity: 0, y: 8, scale: 0.95 }}
                    transition={{ duration: 0.18 }}
                    className="absolute right-0 top-12 w-72 sm:w-80 rounded-2xl bg-[#180207]/95 backdrop-blur-2xl border border-white/15 shadow-[0_16px_48px_rgba(0,0,0,0.65)] p-4 z-50 text-left space-y-3"
                  >
                    <div className="flex items-center justify-between border-b border-white/10 pb-2.5">
                      <span className="text-xs font-bold uppercase tracking-wider text-white/80">Activity</span>
                      <button
                        type="button"
                        onClick={() => setIsNotificationsOpen(false)}
                        className="text-white/50 hover:text-white transition-colors"
                      >
                        <X className="w-4 h-4" />
                      </button>
                    </div>
                    <div className="space-y-2 text-xs">
                      {partyId && (
                        <button
                          type="button"
                          onClick={() => {
                            setIsNotificationsOpen(false);
                            setIsPartyModalOpen(true);
                          }}
                          className="w-full p-2.5 rounded-xl bg-red-600/15 border border-red-500/30 text-left hover:bg-red-600/25 transition-colors"
                        >
                          <div className="font-semibold text-white">Live Party Active</div>
                          <div className="text-white/60 truncate">Tap to manage room & send reactions</div>
                        </button>
                      )}
                      {songs.length > 0 ? (
                        songs.slice(-3).reverse().map((s, idx) => (
                          <button
                            key={s.id || idx}
                            type="button"
                            onClick={() => {
                              setIsNotificationsOpen(false);
                              handleSelectSong(s);
                            }}
                            className="w-full flex items-center gap-2.5 p-2 rounded-xl bg-white/[0.04] hover:bg-white/[0.1] border border-white/[0.06] text-left transition-colors"
                          >
                            <div className="w-8 h-8 rounded-full overflow-hidden shrink-0 relative bg-white/10">
                              <GridAlbumArt song={s} />
                            </div>
                            <div className="min-w-0 flex-1">
                              <div className="font-semibold text-white truncate">{s.title}</div>
                              <div className="text-[10px] text-white/55 truncate">Available to stream • {getSongSubtitle(s)}</div>
                            </div>
                          </button>
                        ))
                      ) : (
                        <p className="text-white/50 text-center py-3">You&apos;re all caught up.</p>
                      )}
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </div>
        </div>

        {/* Echo-Style Mood Filter Strip + Centered 5s Auto-Sliding Hero Carousel */}
        <div className="space-y-4">
          <div className="px-6 flex items-center gap-2.5 overflow-x-auto hide-scrollbar pb-0.5">
            {[
              { id: 'all' as const, label: 'All Hits' },
              { id: 'flight' as const, label: 'Flight' },
              { id: 'sad' as const, label: 'Sad' },
              { id: 'romantic' as const, label: 'Romantic' },
            ].map((pill) => {
              const active = activeCategory === pill.id;
              return (
                <button
                  key={pill.id}
                  type="button"
                  onClick={() => selectCategory(pill.id)}
                  className={`shrink-0 px-4 py-2 rounded-xl text-xs sm:text-sm font-medium transition-all border ${
                    active
                      ? 'bg-gradient-to-r from-red-600/90 to-rose-500/85 text-white border-rose-400/50 shadow-[0_4px_16px_rgba(225,29,72,0.35)]'
                      : 'bg-white/[0.08] hover:bg-white/[0.14] text-white/80 hover:text-white border-white/10 backdrop-blur-xl'
                  }`}
                >
                  {pill.label}
                </button>
              );
            })}
            <button
              type="button"
              onClick={() => setIsPartyModalOpen(true)}
              className={`shrink-0 px-4 py-2 rounded-xl text-xs sm:text-sm font-medium transition-all border flex items-center gap-1.5 ${
                partyId
                  ? 'bg-emerald-500/20 text-emerald-200 border-emerald-400/40'
                  : 'bg-white/[0.08] hover:bg-white/[0.14] text-white/80 hover:text-white border-white/10 backdrop-blur-xl'
              }`}
            >
              <Radio className="w-3.5 h-3.5 text-rose-400" />
              <span>Party</span>
            </button>
            <button
              type="button"
              onClick={() => setHomeMixSeed((prev) => prev + 1)}
              className="shrink-0 px-4 py-2 rounded-xl text-xs sm:text-sm font-medium transition-all border bg-white/[0.08] hover:bg-white/[0.15] text-white/85 hover:text-white border-white/10 backdrop-blur-xl flex items-center gap-1.5"
            >
              <RotateCcw className="w-3.5 h-3.5 text-rose-300" />
              <span>Fresh Mix</span>
            </button>
          </div>

          {isLoadingSongs && (
            <div className="w-full h-[290px] sm:h-[360px] flex items-center justify-center gap-3 overflow-hidden px-3 animate-pulse">
              <div className="w-20 sm:w-44 h-full rounded-[24px] sm:rounded-[28px] bg-white/[0.06] shrink-0" />
              <div className="w-[240px] sm:w-[300px] h-full rounded-[24px] sm:rounded-[28px] bg-white/[0.1] border border-white/10 shrink-0" />
              <div className="w-20 sm:w-44 h-full rounded-[24px] sm:rounded-[28px] bg-white/[0.06] shrink-0" />
            </div>
          )}

          {!isLoadingSongs && !error && heroCarouselSongs.length > 0 && (
            <HomeHeroCarousel
              songs={heroCarouselSongs}
              onPlay={handleSelectSong}
              activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
              isPlaying={isPlaying}
              autoIntervalMs={5000}
            />
          )}
        </div>

          {/* Network Error / Retry State */}
            {!isLoadingSongs && error && (
              <div className="px-6">
                <div className="p-6 rounded-[24px] bg-white/[0.06] backdrop-blur-2xl border border-red-500/30 text-center space-y-3">
                  <AlertCircle className="w-8 h-8 text-red-400 mx-auto" />
                  <div className="space-y-1">
                    <h3 className="text-sm font-bold text-white">Unable to load tracks</h3>
                    <p className="text-xs text-white/60">{error}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => fetchSongs()}
                    className="inline-flex items-center gap-2 px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                  >
                    <RotateCcw className="w-3.5 h-3.5" />
                    Retry
                  </button>
                </div>
              </div>
            )}

          {/* Empty Library State */}
            {!isLoadingSongs && !error && songs.length === 0 && (
              <div className="px-6">
                <div className="p-8 rounded-[24px] bg-white/[0.06] backdrop-blur-2xl border border-white/10 text-center space-y-3">
                  <Database className="w-8 h-8 text-red-400 mx-auto opacity-75" />
                  <h3 className="text-sm font-bold text-white">No tracks in library yet</h3>
                  <p className="text-xs text-white/60">Upload your first audio track to unlock visualizers and party sync.</p>
                  <button
                    type="button"
                    onClick={openCreatePage}
                    className="inline-flex items-center gap-2 px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                  >
                    <PlusCircle className="w-3.5 h-3.5" />
                    Add Track
                  </button>
                </div>
              </div>
            )}

          {/* Skeleton Loading Rows */}
            {isLoadingSongs && (
              <>
                <section className="px-6 mt-4 animate-pulse">
                  <div className="flex items-center justify-between mb-4">
                    <div className="h-5 w-32 bg-white/10 rounded-full" />
                    <div className="h-3 w-12 bg-white/10 rounded-full" />
                  </div>
                  <div className="flex flex-col gap-3">
                    {[...Array(5)].map((_, i) => (
                      <div key={`hits-skel-${i}`} className="flex items-center gap-4 p-2 bg-white/[0.05] border border-white/5 rounded-[24px]">
                        <div className="w-12 h-12 shrink-0 rounded-full bg-white/10" />
                        <div className="flex-1 min-w-0">
                          <div className="h-3.5 bg-white/10 rounded-full w-2/3 mb-2" />
                          <div className="h-2.5 bg-white/10 rounded-full w-1/3" />
                        </div>
                        <div className="w-8 h-8 mr-2 rounded-full bg-white/10 shrink-0" />
                      </div>
                    ))}
                  </div>
                </section>
                <section className="px-6 mt-8 animate-pulse">
                  <div className="flex items-center justify-between mb-4">
                    <div className="h-5 w-32 bg-white/10 rounded-full" />
                    <div className="h-3 w-12 bg-white/10 rounded-full" />
                  </div>
                  <div className="flex flex-col gap-3">
                    {[...Array(5)].map((_, i) => (
                      <div key={`chill-skel-${i}`} className="flex items-center gap-4 p-2 bg-white/[0.05] border border-white/5 rounded-[24px]">
                        <div className="w-12 h-12 shrink-0 rounded-full bg-white/10" />
                        <div className="flex-1 min-w-0">
                          <div className="h-3.5 bg-white/10 rounded-full w-2/3 mb-2" />
                          <div className="h-2.5 bg-white/10 rounded-full w-1/3" />
                        </div>
                        <div className="w-8 h-8 mr-2 rounded-full bg-white/10 shrink-0" />
                      </div>
                    ))}
                  </div>
                </section>
              </>
            )}
            
                        {/* Home Screen Rows */}
            {songs.length > 0 && activeCategory === "all" && (
              <>
                <SongCarousel 
                  title="Today's biggest hits" 
                  songs={todaysHitsSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />
                
                <SongCarousel 
                  title="Recently Played" 
                  songs={recentlyPlayedSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />

                <SongCarousel 
                  title="Feel Good & Relax" 
                  songs={feelGoodRelaxSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />
                
                <SongCarousel 
                  title="Flight Mode" 
                  songs={flightSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />
                
                <SongCarousel 
                  title="Sad Songs" 
                  songs={sadSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />

                <SongCarousel 
                  title="Romance & Relief" 
                  songs={romanticSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />
                
                <SongCarousel 
                  title="India's Best" 
                  songs={indiasBestSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />

                <SongCarousel 
                  title="International Hits" 
                  songs={internationalHitsSongs} 
                  onPlay={handleSelectSong}
                  scrollContainerRef={mainScrollRef}
                  activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                  isPlaying={isPlaying}
                />

                {/* Worldwide Unlimited Mixes (Zero Storage Cost, Tap + Save to Library) */}
                <section className="px-6 mt-6 space-y-3.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h2 className="text-lg font-bold text-white flex items-center gap-2">
                      <Globe2 className="w-4 h-4 text-rose-300" />
                      Worldwide Unlimited Mixes
                    </h2>
                    <span className="text-[11px] text-white/50">320kbps AAC • Tap Save to keep in Library</span>
                  </div>

                  <div className="flex flex-wrap gap-2">
                    {WORLD_DISCOVER_CATEGORIES.map((cat) => {
                      const isSelected = homeWorldCategory === cat.id;
                      return (
                        <button
                          key={`home-cat-${cat.id}`}
                          type="button"
                          onClick={() => setHomeWorldCategory(cat.id)}
                          className={`px-3.5 py-1.5 rounded-full text-xs font-semibold border transition-all ${
                            isSelected
                              ? 'bg-gradient-to-r from-red-600 to-rose-500 border-rose-400/50 text-white shadow'
                              : 'bg-white/[0.06] hover:bg-white/[0.13] border-white/12 text-white/75'
                          }`}
                        >
                          {cat.label}
                        </button>
                      );
                    })}
                  </div>

                  {isHomeWorldLoading && homeWorldTracks.length === 0 ? (
                    <div className="flex flex-col gap-3">
                      {Array.from({ length: 4 }).map((_, i) => (
                        <div key={`hw-skel-${i}`} className="h-16 rounded-[24px] bg-white/[0.06] animate-pulse border border-white/10" />
                      ))}
                    </div>
                  ) : homeWorldTracks.length > 0 ? (
                    <div className="flex flex-col gap-3">
                      {homeWorldTracks.map((song, idx) =>
                        renderTrackRow(song, idx, 'home-world', { showLike: false, showSave: true })
                      )}
                    </div>
                  ) : null}
                </section>
              </>
            )}

            {songs.length > 0 && activeCategory === "flight" && (
              <SongCarousel
                title="Flight Mix"
                songs={flightSongs}
                onPlay={handleSelectSong}
                scrollContainerRef={mainScrollRef}
                activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                isPlaying={isPlaying}
                defaultExpanded
              />
            )}

            {songs.length > 0 && activeCategory === "sad" && (
              <SongCarousel
                title="Sad Songs"
                songs={sadSongs}
                onPlay={handleSelectSong}
                scrollContainerRef={mainScrollRef}
                activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                isPlaying={isPlaying}
                defaultExpanded
              />
            )}

            {songs.length > 0 && activeCategory === "romantic" && (
              <SongCarousel
                title="Romantic Vibes"
                songs={romanticSongs}
                onPlay={handleSelectSong}
                scrollContainerRef={mainScrollRef}
                activeSongId={currentSongObj ? (currentSongObj.id || currentSongObj._id || currentSongObj.title) : null}
                isPlaying={isPlaying}
                defaultExpanded
              />
            )}
          </div>
            )}

            {activeTab === 'liked' && (() => {
              const likedList = songs.filter(s => likedSongs.includes(getSongKey(s)));
              return (
                <div className="space-y-6 pt-20 sm:pt-20 px-6 max-w-5xl mx-auto w-full">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div className="flex items-center gap-3">
                      <button
                        type="button"
                        onClick={() => setActiveTab('home')}
                        className="w-9 h-9 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 flex items-center justify-center text-white transition-colors"
                        aria-label="Back to Home"
                      >
                        <ChevronLeft className="w-4 h-4" />
                      </button>
                      <h2 className="text-2xl sm:text-3xl font-bold text-white">Liked Songs</h2>
                    </div>
                    <div className="flex items-center gap-2.5">
                      {likedList.length > 0 && (
                        <button
                          type="button"
                          onClick={() => {
                            setIsShuffle(true);
                            const randomTrack = likedList[Math.floor(Math.random() * likedList.length)];
                            handleSelectSong(randomTrack);
                          }}
                          className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white text-xs font-bold shadow-lg transition-all"
                        >
                          <Shuffle className="w-3.5 h-3.5" />
                          Shuffle Play
                        </button>
                      )}
                      <span className="text-xs font-semibold px-3 py-1.5 rounded-full bg-red-600/20 border border-red-500/30 text-rose-300">
                        {likedList.length} {likedList.length === 1 ? 'track' : 'tracks'}
                      </span>
                    </div>
                  </div>
                  {isLoadingSongs ? (
                    <div className="flex flex-col gap-3">
                      {Array.from({ length: 4 }).map((_, i) => (
                        <div key={i} className="h-16 rounded-[24px] bg-white/[0.06] animate-pulse border border-white/10" />
                      ))}
                    </div>
                  ) : likedList.length > 0 ? (
                    <div className="flex flex-col gap-3">
                      {likedList.map((song, idx) => renderTrackRow(song, idx, 'liked', { showLike: true }))}
                    </div>
                  ) : (
                    <div className="text-center text-white/55 pt-16 pb-20 border border-white/10 rounded-[24px] bg-white/[0.05] backdrop-blur-xl">
                      <Heart className="w-10 h-10 mx-auto mb-3 text-red-400/60" />
                      <p className="font-medium mb-4">You haven&apos;t liked any songs yet.</p>
                      <button
                        type="button"
                        onClick={() => setActiveTab('home')}
                        className="px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                      >
                        Discover Music
                      </button>
                    </div>
                  )}
                </div>
              );
            })()}
            
            {activeTab === 'search' && (
              <div className="space-y-6 pt-20 sm:pt-20 px-6 max-w-4xl mx-auto w-full">
                {/* Search Header */}
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="text-2xl sm:text-3xl font-bold text-white tracking-tight">Discover &amp; Search</h2>
                    <p className="text-xs text-white/55 mt-0.5">Find tracks by title, artist, language, or mood</p>
                  </div>
                  {songs.length > 0 && (
                    <button
                      type="button"
                      onClick={() => {
                        const pool = filteredSearchSongs.length > 0 ? filteredSearchSongs : songs;
                        const randomSong = pool[Math.floor(Math.random() * pool.length)];
                        if (randomSong) handleSelectSong(randomSong);
                      }}
                      className="inline-flex items-center gap-1.5 px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 text-xs font-semibold text-white transition-colors"
                    >
                      <Shuffle className="w-3.5 h-3.5 text-rose-300" />
                      Play Surprise Mix
                    </button>
                  )}
                </div>

                {/* Quick Mood & Language Suggestion Chips */}
                {searchSuggestionChips.length > 0 && (
                  <div className="flex flex-wrap items-center gap-2">
                    {searchSuggestionChips.map((chip) => {
                      const isActiveChip = searchQuery.trim().toLowerCase() === chip.label.toLowerCase();
                      return (
                        <button
                          key={chip.label}
                          type="button"
                          onClick={() => {
                            if (isActiveChip) {
                              setSearchQuery('');
                            } else {
                              setSearchQuery(chip.label);
                              addRecentSearch(chip.label);
                            }
                          }}
                          className={`inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-xs font-semibold border transition-all ${
                            isActiveChip
                              ? 'bg-gradient-to-r from-red-600 to-rose-500 border-red-400/50 text-white shadow-[0_6px_18px_rgba(220,38,38,0.3)]'
                              : 'bg-white/[0.07] hover:bg-white/[0.14] border-white/12 text-white/80'
                          }`}
                        >
                          <span>{chip.label}</span>
                          <span className="text-[10px] opacity-70">{chip.count}</span>
                        </button>
                      );
                    })}
                  </div>
                )}

                {searchQuery.trim() === "" ? (
                  <div className="space-y-7">
                    {/* Recent Searches */}
                    {recentSearchTerms.length > 0 && (
                      <section className="space-y-3">
                        <div className="flex items-center justify-between">
                          <h3 className="text-sm font-bold text-white/80 uppercase tracking-wider flex items-center gap-2">
                            <Clock className="w-4 h-4 text-rose-300" />
                            Recent Searches
                          </h3>
                          <button
                            type="button"
                            onClick={clearRecentSearches}
                            className="text-xs text-white/50 hover:text-white transition-colors"
                          >
                            Clear all
                          </button>
                        </div>
                        <div className="flex flex-wrap gap-2">
                          {recentSearchTerms.map((term) => (
                            <div
                              key={term}
                              className="inline-flex items-center gap-1 pl-3.5 pr-1.5 py-1.5 rounded-full bg-white/[0.07] hover:bg-white/[0.13] border border-white/12 text-xs text-white/85 transition-colors"
                            >
                              <button
                                type="button"
                                onClick={() => setSearchQuery(term)}
                                className="font-medium hover:text-white"
                              >
                                {term}
                              </button>
                              <button
                                type="button"
                                aria-label={`Remove ${term}`}
                                onClick={() => removeRecentSearch(term)}
                                className="p-1 rounded-full text-white/45 hover:text-white hover:bg-white/10 transition-colors"
                              >
                                <X className="w-3 h-3" />
                              </button>
                            </div>
                          ))}
                        </div>
                      </section>
                    )}

                    {/* Popular Artists Suggestions */}
                    {topSearchArtists.length > 0 && (
                      <section className="space-y-3">
                        <h3 className="text-sm font-bold text-white/80 uppercase tracking-wider flex items-center gap-2">
                          <Sparkles className="w-4 h-4 text-rose-300" />
                          Suggested Artists
                        </h3>
                        <div className="flex flex-wrap gap-2">
                          {topSearchArtists.map((artist) => (
                            <button
                              key={artist.name}
                              type="button"
                              onClick={() => {
                                setSearchQuery(artist.name);
                                addRecentSearch(artist.name);
                              }}
                              className="inline-flex items-center gap-2 px-3.5 py-2 rounded-2xl bg-white/[0.06] hover:bg-white/[0.13] border border-white/10 text-xs text-white transition-colors"
                            >
                              <span className="font-semibold">{artist.name}</span>
                              <span className="text-[10px] text-white/50">{artist.count} {artist.count === 1 ? 'song' : 'songs'}</span>
                            </button>
                          ))}
                        </div>
                      </section>
                    )}

                    {/* Unlimited Worldwide Mixes (Odia, 90s Hindi, Punjabi, English, Instrumental) */}
                    <section className="space-y-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <h3 className="text-lg font-bold text-white flex items-center gap-2">
                          <Globe2 className="w-4 h-4 text-rose-300" />
                          Unlimited Worldwide Catalog
                        </h3>
                        <span className="text-[11px] text-white/50">Instant 320kbps AAC streaming</span>
                      </div>

                      <div className="flex flex-wrap gap-2">
                        {WORLD_DISCOVER_CATEGORIES.map((cat) => {
                          const isSelected = discoverCategory === cat.id;
                          return (
                            <button
                              key={cat.id}
                              type="button"
                              onClick={() => setDiscoverCategory(cat.id)}
                              className={`px-3.5 py-1.5 rounded-full text-xs font-semibold border transition-all ${
                                isSelected
                                  ? 'bg-gradient-to-r from-red-600 to-rose-500 border-rose-400/50 text-white shadow'
                                  : 'bg-white/[0.06] hover:bg-white/[0.13] border-white/12 text-white/75'
                              }`}
                            >
                              {cat.label}
                            </button>
                          );
                        })}
                      </div>

                      {isDiscovering && discoverTracks.length === 0 ? (
                        <div className="flex flex-col gap-3">
                          {Array.from({ length: 4 }).map((_, i) => (
                            <div key={i} className="h-16 rounded-[24px] bg-white/[0.06] animate-pulse border border-white/10" />
                          ))}
                        </div>
                      ) : discoverTracks.length > 0 ? (
                        <div className="flex flex-col gap-3">
                          {discoverTracks.map((song, idx) =>
                            renderTrackRow(song, idx, 'discover-mix', { showLike: false, showSave: true })
                          )}
                        </div>
                      ) : null}
                    </section>

                    {/* Suggested Tracks List */}
                    <section className="space-y-3">
                      <div className="flex items-center justify-between">
                        <h3 className="text-lg font-bold text-white">Suggested from Your Library</h3>
                        <span className="text-xs text-white/50">{suggestedSongs.length} picks</span>
                      </div>
                      {isLoadingSongs ? (
                        <div className="flex flex-col gap-3">
                          {Array.from({ length: 5 }).map((_, i) => (
                            <div key={i} className="h-16 rounded-[24px] bg-white/[0.06] animate-pulse border border-white/10" />
                          ))}
                        </div>
                      ) : suggestedSongs.length > 0 ? (
                        <div className="flex flex-col gap-3">
                          {suggestedSongs.map((song, idx) => renderTrackRow(song, idx, 'suggested', { showLike: true }))}
                        </div>
                      ) : error ? (
                        <div className="text-center text-white/70 py-12 px-6 border border-red-500/30 rounded-[24px] bg-white/[0.05] space-y-3">
                          <AlertCircle className="w-9 h-9 mx-auto text-red-400" />
                          <p className="font-semibold text-white text-sm">{error}</p>
                          <button
                            type="button"
                            onClick={() => fetchSongs()}
                            className="inline-flex items-center gap-2 px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                          >
                            <RotateCcw className="w-3.5 h-3.5" />
                            Retry
                          </button>
                        </div>
                      ) : (
                        <div className="text-center text-white/50 py-14 border border-white/10 rounded-[24px] bg-white/[0.05]">
                          <Search className="w-10 h-10 mx-auto mb-3 opacity-50" />
                          <p className="font-medium">No tracks available in the library yet.</p>
                        </div>
                      )}
                    </section>
                  </div>
                ) : (() => {
                  const localIds = new Set(
                    filteredSearchSongs.map((s) => String(s.id || s._id || '')).filter(Boolean)
                  );
                  const localUrls = new Set(
                    filteredSearchSongs.map((s) => String(s.url || '').trim().toLowerCase()).filter(Boolean)
                  );
                  const localKeys = new Set(
                    filteredSearchSongs.map((s) => {
                      const artist = resolveSongArtist(s);
                      return `${extractCanonicalBaseTitle(s.title || '', artist)}::${extractPrimaryArtistKey(s.title || '', artist)}`;
                    })
                  );
                  const worldMatches = discoverTracks.filter((s) => {
                    const id = String(s.id || s._id || '');
                    const url = String(s.url || '').trim().toLowerCase();
                    if ((id && localIds.has(id)) || (url && localUrls.has(url))) return false;
                    const artist = String(s.artist || '');
                    const key = `${extractCanonicalBaseTitle(s.title || '', artist)}::${extractPrimaryArtistKey(s.title || '', artist)}`;
                    return !localKeys.has(key);
                  });
                  const hasLyricWorldHits = worldMatches.some((s) => Boolean(s?.matchedLyric));
                  const librarySection = filteredSearchSongs.length > 0 ? (
                    <div className="space-y-2.5">
                      <p className="text-xs font-bold uppercase tracking-wider text-white/60">
                        In Your Cloud Library ({filteredSearchSongs.length})
                      </p>
                      <div className="flex flex-col gap-3">
                        {filteredSearchSongs.map((song, idx) =>
                          renderTrackRow(song, idx, 'search', {
                            showLike: true,
                            onSelect: (picked) => {
                              addRecentSearch(searchQuery);
                              handleSelectSong(picked);
                            },
                          })
                        )}
                      </div>
                    </div>
                  ) : null;
                  const worldwideSection = (
                    <div className="space-y-2.5">
                      <div className="flex items-center justify-between">
                        <p className="text-xs font-bold uppercase tracking-wider text-rose-300 flex items-center gap-1.5">
                          <Globe2 className="w-3.5 h-3.5" />
                          {hasLyricWorldHits
                            ? `Top Lyric & Worldwide Matches (${worldMatches.length})`
                            : `Unlimited Worldwide Results (${worldMatches.length})`}
                        </p>
                        {isDiscovering && (
                          <span className="text-[11px] text-white/55 animate-pulse">Searching songs &amp; lyrics...</span>
                        )}
                      </div>

                      {worldMatches.length > 0 ? (
                        <div className="flex flex-col gap-3">
                          {worldMatches.map((song, idx) =>
                            renderTrackRow(song, idx, 'world-search', {
                              showLike: false,
                              showSave: true,
                              onSelect: (picked) => {
                                addRecentSearch(searchQuery);
                                handleSelectSong(picked);
                              },
                            })
                          )}
                        </div>
                      ) : isDiscovering ? (
                        <div className="flex flex-col gap-3">
                          {Array.from({ length: 4 }).map((_, i) => (
                            <div key={i} className="h-16 rounded-[24px] bg-white/[0.06] animate-pulse border border-white/10" />
                          ))}
                        </div>
                      ) : filteredSearchSongs.length === 0 ? (
                        <div className="text-center text-white/60 py-14 px-6 border border-white/10 rounded-[24px] bg-white/[0.05] backdrop-blur-xl space-y-4">
                          <Search className="w-10 h-10 mx-auto opacity-45" />
                          <div>
                            <p className="font-semibold text-white">No tracks matched &ldquo;{searchQuery}&rdquo;</p>
                            <p className="text-xs text-white/55 mt-1">Try searching a song title, artist, or any middle line from the lyrics (Hindi, Odia, English, Punjabi).</p>
                          </div>
                          <button
                            type="button"
                            onClick={() => setSearchQuery('')}
                            className="px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                          >
                            Clear Search
                          </button>
                        </div>
                      ) : null}
                    </div>
                  );
                  return (
                    <div className="space-y-6">
                      <div className="flex items-center justify-between">
                        <h3 className="text-white font-bold text-lg">
                          Results for &ldquo;{searchQuery.trim()}&rdquo;
                        </h3>
                        <div className="flex items-center gap-2">
                          <span className="text-xs text-white/55">
                            {filteredSearchSongs.length + worldMatches.length} matches
                          </span>
                          <button
                            type="button"
                            onClick={() => setSearchQuery('')}
                            className="text-xs px-3 py-1 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 text-white transition-colors"
                          >
                            Reset
                          </button>
                        </div>
                      </div>

                      {hasLyricWorldHits ? (
                        <>
                          {worldwideSection}
                          {librarySection}
                        </>
                      ) : (
                        <>
                          {librarySection}
                          {worldwideSection}
                        </>
                      )}
                    </div>
                  );
                })()}
              </div>
            )}

            {activeTab === 'library' && (() => {
              const userUploads = user ? songs.filter(s => s.uploadedBy === user.uid) : [];
              const likedList = songs.filter(s => likedSongs.includes(getSongKey(s)));
              const recentHistorySet = new Set(recentHistoryKeys);
              const recentList = recentHistoryKeys.length > 0
                ? recentlyPlayedSongs.filter(s => recentHistorySet.has(s.id || s._id || s.title))
                : [];

              const seenKeys = new Set<string>();
              const allPersonalPool: any[] = [];
              [...localTracks, ...userUploads, ...likedList, ...recentList].forEach((s) => {
                const k = s.id || s._id || s.title;
                if (k && !seenKeys.has(k)) {
                  seenKeys.add(k);
                  allPersonalPool.push(s);
                }
              });

              const displayedLibrarySongs =
                libraryFilter === 'uploads'
                  ? userUploads
                  : libraryFilter === 'liked'
                  ? likedList
                  : libraryFilter === 'recent'
                  ? recentList
                  : libraryFilter === 'local'
                  ? localTracks
                  : allPersonalPool.length > 0
                  ? allPersonalPool
                  : songs.slice(0, 8);

              const totalDurationMin = Math.max(
                0,
                Math.round(
                  allPersonalPool.reduce((acc, s) => acc + (typeof s.duration === 'number' ? s.duration : 0), 0) / 60
                )
              );

              const libraryFilterTabs: { id: 'all' | 'uploads' | 'liked' | 'recent' | 'local'; label: string; count: number }[] = [
                { id: 'all', label: 'All Studio', count: allPersonalPool.length },
                { id: 'liked', label: 'Liked', count: likedList.length },
                { id: 'recent', label: 'Recent', count: recentList.length },
                { id: 'uploads', label: 'Uploads', count: userUploads.length },
                { id: 'local', label: 'Offline', count: localTracks.length },
              ];

              return (
                <div className="space-y-7 pt-20 sm:pt-20 px-6 max-w-5xl mx-auto w-full">
                  {/* Hidden Multi-File Input for Local Audio Studio */}
                  <input
                    ref={localFileRef}
                    type="file"
                    accept="audio/*"
                    multiple
                    onChange={handleFileUpload}
                    className="hidden"
                  />

                  {/* Hero Header */}
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div className="flex items-center gap-3.5">
                      <button
                        type="button"
                        onClick={() => setActiveTab('home')}
                        className="w-10 h-10 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 flex items-center justify-center text-white transition-colors shrink-0"
                        aria-label="Back to Home"
                      >
                        <ChevronLeft className="w-4 h-4" />
                      </button>
                      <div>
                        <div className="flex items-center gap-2.5">
                          <h2 className="text-2xl sm:text-3xl font-bold text-white tracking-tight">Your Library</h2>
                          {allPersonalPool.length > 0 && (
                            <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-white/[0.08] border border-white/15 text-white/75">
                              {allPersonalPool.length} tracks • {totalDurationMin}m
                            </span>
                          )}
                        </div>
                        <p className="text-xs text-white/55 mt-0.5">
                          Favorites, offline audio studio, uploads &amp; followed artists
                        </p>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-2">
                      {(allPersonalPool.length > 0 || songs.length > 0) && (
                        <button
                          type="button"
                          onClick={() => {
                            const pool = allPersonalPool.length > 0 ? allPersonalPool : songs;
                            setIsShuffle(true);
                            handleSelectSong(pool[Math.floor(Math.random() * pool.length)]);
                          }}
                          className="flex items-center gap-1.5 bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 text-white px-4 py-2 rounded-full text-xs font-semibold transition-colors"
                        >
                          <Shuffle className="w-3.5 h-3.5 text-rose-300" />
                          Shuffle Studio
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={openCreatePage}
                        className="flex items-center gap-1.5 bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white px-4 py-2 rounded-full text-xs sm:text-sm font-semibold shadow-[0_8px_24px_rgba(220,38,38,0.35)] transition-all"
                      >
                        <PlusCircle className="w-4 h-4" />
                        Add Song
                      </button>
                    </div>
                  </div>

                  {/* Interactive 4-Card Bento Collection Grid */}
                  <div className="grid grid-cols-2 lg:grid-cols-4 gap-3.5">
                    <div
                      onClick={() => setLibraryFilter('liked')}
                      className={`group relative overflow-hidden rounded-3xl p-4 sm:p-5 border cursor-pointer transition-all hover:scale-[1.02] ${
                        libraryFilter === 'liked'
                          ? 'bg-gradient-to-br from-rose-600/35 to-red-950/60 border-rose-400/50 shadow-[0_12px_32px_rgba(244,63,94,0.25)]'
                          : 'bg-gradient-to-br from-rose-600/20 to-white/[0.04] border-white/12 hover:border-rose-400/35'
                      }`}
                    >
                      <div className="flex items-center justify-between mb-3">
                        <div className="w-10 h-10 rounded-2xl bg-rose-500/20 border border-rose-400/30 flex items-center justify-center">
                          <Heart className="w-5 h-5 text-[#ff4d6d] fill-[#ff4d6d]" />
                        </div>
                        {likedList.length > 0 && (
                          <button
                            type="button"
                            aria-label="Play liked songs"
                            onClick={(e) => {
                              e.stopPropagation();
                              handleSelectSong(likedList[0]);
                            }}
                            className="w-8 h-8 rounded-full bg-white/15 hover:bg-rose-500 text-white flex items-center justify-center opacity-0 group-hover:opacity-100 transition-all shadow-md"
                          >
                            <svg width="11" height="11" viewBox="0 0 24 24" fill="currentColor" className="ml-0.5"><path d="M8 5v14l11-7z"/></svg>
                          </button>
                        )}
                      </div>
                      <h3 className="font-bold text-sm sm:text-base text-white">Liked Favorites</h3>
                      <p className="text-xs text-white/60 mt-0.5">{likedList.length} saved {likedList.length === 1 ? 'track' : 'tracks'}</p>
                    </div>

                    <div
                      onClick={() => setLibraryFilter('uploads')}
                      className={`group relative overflow-hidden rounded-3xl p-4 sm:p-5 border cursor-pointer transition-all hover:scale-[1.02] ${
                        libraryFilter === 'uploads'
                          ? 'bg-gradient-to-br from-red-600/35 to-red-950/60 border-red-400/50 shadow-[0_12px_32px_rgba(220,38,38,0.25)]'
                          : 'bg-white/[0.06] backdrop-blur-xl border-white/12 hover:bg-white/[0.1]'
                      }`}
                    >
                      <div className="flex items-center justify-between mb-3">
                        <div className="w-10 h-10 rounded-2xl bg-red-500/20 border border-red-400/30 flex items-center justify-center">
                          <Database className="w-5 h-5 text-red-300" />
                        </div>
                        <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-white/10 text-white/75">
                          {user ? 'Cloud' : 'Sign In'}
                        </span>
                      </div>
                      <h3 className="font-bold text-sm sm:text-base text-white">Cloud Uploads</h3>
                      <p className="text-xs text-white/60 mt-0.5">{userUploads.length} uploaded {userUploads.length === 1 ? 'track' : 'tracks'}</p>
                    </div>

                    <div
                      onClick={() => {
                        if (localTracks.length === 0) {
                          localFileRef.current?.click();
                        } else {
                          setLibraryFilter('local');
                        }
                      }}
                      className={`group relative overflow-hidden rounded-3xl p-4 sm:p-5 border cursor-pointer transition-all hover:scale-[1.02] ${
                        libraryFilter === 'local'
                          ? 'bg-gradient-to-br from-amber-500/25 to-red-950/60 border-amber-400/45 shadow-[0_12px_32px_rgba(245,158,11,0.2)]'
                          : 'bg-white/[0.06] backdrop-blur-xl border-white/12 hover:bg-white/[0.1]'
                      }`}
                    >
                      <div className="flex items-center justify-between mb-3">
                        <div className="w-10 h-10 rounded-2xl bg-amber-500/20 border border-amber-400/30 flex items-center justify-center">
                          <Disc3 className={`w-5 h-5 text-amber-300 ${isPlaying && currentSongObj?.isLocal ? 'animate-spin' : ''}`} />
                        </div>
                        <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-white/10 text-white/75">
                          Offline
                        </span>
                      </div>
                      <h3 className="font-bold text-sm sm:text-base text-white">Local Studio</h3>
                      <p className="text-xs text-white/60 mt-0.5">{localTracks.length} loaded files</p>
                    </div>

                    <div
                      onClick={() => setLibraryFilter('recent')}
                      className={`group relative overflow-hidden rounded-3xl p-4 sm:p-5 border cursor-pointer transition-all hover:scale-[1.02] ${
                        libraryFilter === 'recent'
                          ? 'bg-gradient-to-br from-rose-500/30 to-red-950/60 border-rose-400/50 shadow-[0_12px_32px_rgba(220,38,38,0.2)]'
                          : 'bg-white/[0.06] backdrop-blur-xl border-white/12 hover:bg-white/[0.1]'
                      }`}
                    >
                      <div className="flex items-center justify-between mb-3">
                        <div className="w-10 h-10 rounded-2xl bg-white/10 border border-white/20 flex items-center justify-center">
                          <ListMusic className="w-5 h-5 text-rose-200" />
                        </div>
                        <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-white/10 text-white/75">
                          History
                        </span>
                      </div>
                      <h3 className="font-bold text-sm sm:text-base text-white">Recent Queue</h3>
                      <p className="text-xs text-white/60 mt-0.5">{recentList.length} played {recentList.length === 1 ? 'track' : 'tracks'}</p>
                    </div>
                  </div>

                  {/* Interactive Offline Drag & Drop Audio Zone */}
                  <div
                    onDragEnter={handleDrag}
                    onDragOver={handleDrag}
                    onDragLeave={handleDrag}
                    onDrop={handleDrop}
                    className={`rounded-3xl p-4 sm:p-5 border border-dashed transition-all flex flex-col sm:flex-row items-center justify-between gap-4 ${
                      dragActive
                        ? 'bg-red-600/20 border-rose-400 shadow-[0_0_30px_rgba(244,63,94,0.3)] scale-[1.01]'
                        : 'bg-white/[0.05] backdrop-blur-xl border-white/20 hover:border-white/35'
                    }`}
                  >
                    <div className="flex items-center gap-3.5 text-center sm:text-left">
                      <div className="w-11 h-11 rounded-2xl bg-red-600/20 border border-red-500/30 flex items-center justify-center text-rose-300 shrink-0 mx-auto sm:mx-0">
                        <FolderOpen className="w-5 h-5" />
                      </div>
                      <div>
                        <h3 className="text-sm font-bold text-white">
                          {dragActive ? 'Drop your audio tracks to play now' : 'Instant Offline Audio Studio'}
                        </h3>
                        <p className="text-xs text-white/60 mt-0.5">
                          Drag &amp; drop MP3, WAV, or FLAC files here to test in the 8D visualizer right away
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-2 shrink-0">
                      <button
                        type="button"
                        onClick={() => localFileRef.current?.click()}
                        className="px-4 py-2 rounded-full bg-white/[0.1] hover:bg-white/[0.2] border border-white/15 text-xs font-semibold text-white transition-colors"
                      >
                        Browse Device
                      </button>
                      <button
                        type="button"
                        onClick={openCreatePage}
                        className="px-4 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-xs font-semibold text-white shadow-md transition-all"
                      >
                        Save to Cloud
                      </button>
                    </div>
                  </div>

                  {/* Followed / Suggested Artists Strip */}
                  {(followedArtists.length > 0 || topSearchArtists.length > 0) && (
                    <section className="space-y-3">
                      <div className="flex items-center justify-between">
                        <h3 className="text-xs font-bold text-white/75 uppercase tracking-wider flex items-center gap-2">
                          <Headphones className="w-4 h-4 text-rose-300" />
                          {followedArtists.length > 0 ? `Following (${followedArtists.length})` : 'Follow Artists from Library'}
                        </h3>
                      </div>

                      {followedArtists.length > 0 ? (
                        <div className="flex flex-wrap gap-2">
                          {followedArtists.map((artist) => (
                            <div
                              key={artist}
                              className="inline-flex items-center gap-2 pl-2 pr-1.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.14] border border-white/15 text-xs text-white transition-colors"
                            >
                              <button
                                type="button"
                                onClick={() => {
                                  setActiveTab('search');
                                  setSearchQuery(artist);
                                  mainScrollRef.current?.scrollTo({ top: 0, behavior: 'smooth' });
                                }}
                                className="inline-flex items-center gap-2 font-semibold"
                              >
                                <span className="w-6 h-6 rounded-full bg-gradient-to-br from-red-500 to-rose-600 text-[11px] font-bold flex items-center justify-center uppercase">
                                  {artist.charAt(0)}
                                </span>
                                <span>{artist}</span>
                              </button>
                              <button
                                type="button"
                                aria-label={`Unfollow ${artist}`}
                                onClick={() => toggleFollowArtist(artist)}
                                className="p-1 rounded-full text-white/45 hover:text-white hover:bg-white/10 transition-colors"
                              >
                                <X className="w-3 h-3" />
                              </button>
                            </div>
                          ))}
                        </div>
                      ) : (
                        <div className="flex flex-wrap gap-2">
                          {topSearchArtists.map((artist) => (
                            <button
                              key={artist.name}
                              type="button"
                              onClick={() => toggleFollowArtist(artist.name)}
                              className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-white/[0.06] hover:bg-white/[0.14] border border-white/12 text-xs text-white/85 transition-colors"
                            >
                              <span className="font-semibold">+ Follow {artist.name}</span>
                              <span className="text-[10px] text-white/45">{artist.count}</span>
                            </button>
                          ))}
                        </div>
                      )}
                    </section>
                  )}

                  {/* Filter Segmented Bar & Tracks List */}
                  <section className="space-y-4">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div className="inline-flex items-center gap-1 p-1 rounded-full bg-white/[0.06] border border-white/10 overflow-x-auto max-w-full hide-scrollbar">
                        {libraryFilterTabs.map((tab) => {
                          const isActive = libraryFilter === tab.id;
                          return (
                            <button
                              key={tab.id}
                              type="button"
                              onClick={() => setLibraryFilter(tab.id)}
                              className={`px-3.5 py-1.5 rounded-full text-xs font-semibold whitespace-nowrap transition-all ${
                                isActive
                                  ? 'bg-gradient-to-r from-red-600 to-rose-500 text-white shadow'
                                  : 'text-white/65 hover:text-white hover:bg-white/[0.06]'
                              }`}
                            >
                              {tab.label} ({tab.count})
                            </button>
                          );
                        })}
                      </div>

                      {libraryFilter === 'all' && allPersonalPool.length === 0 && songs.length > 0 && (
                        <span className="text-xs text-white/50">Showing studio highlights from community library</span>
                      )}
                    </div>

                    {isLoadingSongs ? (
                      <div className="flex flex-col gap-3">
                        {Array.from({ length: 4 }).map((_, i) => (
                          <div key={i} className="h-16 rounded-[24px] bg-white/[0.06] animate-pulse border border-white/10" />
                        ))}
                      </div>
                    ) : libraryFilter === 'uploads' && !user ? (
                      <div className="text-center text-white/55 py-12 px-6 border border-white/10 rounded-[24px] bg-white/[0.05] backdrop-blur-xl">
                        <Database className="w-10 h-10 mx-auto mb-3 text-red-400/70" />
                        <p className="font-medium mb-4">Sign in to view and manage your cloud-uploaded tracks</p>
                        <Link href="/signin" className="inline-block bg-gradient-to-r from-red-600 to-rose-500 text-white px-6 py-2.5 rounded-full font-semibold text-sm shadow-lg hover:brightness-110 transition-all">Sign In</Link>
                      </div>
                    ) : displayedLibrarySongs.length > 0 ? (
                      <div className="flex flex-col gap-3">
                        {displayedLibrarySongs.map((song, idx) =>
                          renderTrackRow(song, idx, `library-${libraryFilter}`, {
                            showLike: !song.isLocal,
                            showOwnerActions: libraryFilter === 'uploads' || libraryFilter === 'all',
                          })
                        )}
                      </div>
                    ) : error && libraryFilter !== 'local' ? (
                      <div className="text-center text-white/70 py-12 px-6 border border-red-500/30 rounded-[24px] bg-white/[0.05] space-y-3">
                        <AlertCircle className="w-9 h-9 mx-auto text-red-400" />
                        <p className="font-semibold text-white text-sm">{error}</p>
                        <button
                          type="button"
                          onClick={() => fetchSongs()}
                          className="inline-flex items-center gap-2 px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                        >
                          <RotateCcw className="w-3.5 h-3.5" />
                          Retry
                        </button>
                      </div>
                    ) : (
                      <div className="text-center text-white/55 py-12 px-6 border border-white/10 rounded-[24px] bg-white/[0.05] backdrop-blur-xl space-y-4">
                        <Disc3 className="w-10 h-10 mx-auto text-rose-400/60" />
                        <div>
                          <p className="font-semibold text-white">
                            {libraryFilter === 'uploads'
                              ? "You haven't uploaded any cloud tracks yet"
                              : libraryFilter === 'liked'
                              ? "You haven't liked any tracks yet"
                              : libraryFilter === 'recent'
                              ? "No tracks played in this session yet"
                              : "No local files loaded yet"}
                          </p>
                          <p className="text-xs text-white/55 mt-1">
                            {libraryFilter === 'local'
                              ? 'Drop an audio file above or browse from your device.'
                              : libraryFilter === 'uploads'
                              ? 'Upload a song to share and access it from anywhere.'
                              : 'Tap any song from Home or Search to build your collection.'}
                          </p>
                        </div>
                        <div className="flex items-center justify-center gap-3">
                          {libraryFilter === 'local' ? (
                            <button
                              type="button"
                              onClick={() => localFileRef.current?.click()}
                              className="px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                            >
                              Choose Audio File
                            </button>
                          ) : libraryFilter === 'uploads' ? (
                            <button
                              type="button"
                              onClick={openCreatePage}
                              className="px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white text-xs font-bold shadow-lg hover:brightness-110 transition-all"
                            >
                              Upload Track
                            </button>
                          ) : (
                            <button
                              type="button"
                              onClick={() => setActiveTab('search')}
                              className="px-5 py-2 rounded-full bg-white/[0.1] hover:bg-white/[0.2] text-white text-xs font-bold transition-colors"
                            >
                              Explore Music
                            </button>
                          )}
                        </div>
                      </div>
                    )}
                  </section>
                </div>
              );
            })()}

            {activeTab === 'create' && (() => {
              const createLanguages = ['English', 'Hindi', 'Punjabi', 'Spanish', 'Korean', 'Instrumental'];
              const createMoods = ['Auto', 'Romantic', 'Sad', 'Flight', 'Party', 'Chill'];
              const myUploads = user
                ? songs.filter(
                    (s) =>
                      s.uploadedBy === user.uid ||
                      (user.email && s.uploadedByEmail === user.email)
                  )
                : [];
              const fileSizeLabel = selectedFile
                ? `${(selectedFile.size / (1024 * 1024)).toFixed(1)} MB`
                : null;

              return (
                <div className="space-y-7 pt-20 sm:pt-20 pb-8 px-6 max-w-5xl mx-auto w-full">
                  {/* Studio Header */}
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div className="flex items-center gap-3.5">
                      <button
                        type="button"
                        onClick={() => setActiveTab('home')}
                        className="w-10 h-10 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 flex items-center justify-center text-white transition-colors shrink-0"
                        aria-label="Back to Home"
                      >
                        <ChevronLeft className="w-4 h-4" />
                      </button>
                      <div>
                        <div className="flex items-center gap-2.5">
                          <h2 className="text-2xl sm:text-3xl font-bold text-white tracking-tight">Create Studio</h2>
                          <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-rose-500/20 border border-rose-400/35 text-rose-200">
                            {user ? `${myUploads.length} Published` : 'Cloud Publisher'}
                          </span>
                        </div>
                        <p className="text-xs text-white/55 mt-0.5">
                          Drop audio masters, customize artwork &amp; mood tags, and publish to RhythmX
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setActiveTab('library')}
                        className="flex items-center gap-1.5 bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 text-white px-4 py-2 rounded-full text-xs sm:text-sm font-semibold transition-colors"
                      >
                        <Library className="w-4 h-4 text-rose-300" />
                        Your Library
                      </button>
                    </div>
                  </div>

                  {!user ? (
                    <div className="rounded-3xl bg-gradient-to-br from-rose-950/55 via-red-950/35 to-black/55 backdrop-blur-xl border border-white/15 p-8 sm:p-10 text-center space-y-6 shadow-2xl">
                      <div className="w-16 h-16 rounded-2xl bg-rose-500/20 border border-rose-400/35 flex items-center justify-center mx-auto shadow-[0_8px_28px_rgba(244,63,94,0.25)]">
                        <Database className="w-8 h-8 text-rose-300" />
                      </div>
                      <div className="max-w-md mx-auto space-y-2">
                        <h3 className="text-xl sm:text-2xl font-bold text-white">Sign in to Publish Tracks</h3>
                        <p className="text-sm text-white/65 leading-relaxed">
                          Upload MP3, WAV, or FLAC audio directly to RhythmX with automatic ID3 extraction, custom cover artwork, mood tags, and synced cloud streaming.
                        </p>
                      </div>

                      <div className="flex flex-wrap items-center justify-center gap-3">
                        <Link
                          href="/signin"
                          className="px-6 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white text-sm font-semibold shadow-[0_8px_24px_rgba(220,38,68,0.4)] transition-all"
                        >
                          Sign In
                        </Link>
                        <Link
                          href="/signup"
                          className="px-6 py-2.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 text-white text-sm font-semibold transition-colors"
                        >
                          Create Account
                        </Link>
                        <button
                          type="button"
                          onClick={() => {
                            setLibraryFilter('local');
                            setActiveTab('library');
                            requestAnimationFrame(() => localFileRef.current?.click());
                          }}
                          className="px-5 py-2.5 rounded-full bg-white/[0.04] hover:bg-white/[0.12] border border-white/10 text-white/80 text-sm font-medium transition-colors"
                        >
                          Play Offline in Library
                        </button>
                      </div>

                      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-4 max-w-2xl mx-auto text-left">
                        <div className="rounded-2xl bg-white/[0.04] border border-white/10 p-3.5">
                          <p className="text-xs font-bold text-white flex items-center gap-1.5">
                            <Sparkles className="w-3.5 h-3.5 text-rose-300" /> ID3 Auto-Tagging
                          </p>
                          <p className="text-[11px] text-white/55 mt-1">Reads title, artist &amp; embedded art on drop.</p>
                        </div>
                        <div className="rounded-2xl bg-white/[0.04] border border-white/10 p-3.5">
                          <p className="text-xs font-bold text-white flex items-center gap-1.5">
                            <ImagePlus className="w-3.5 h-3.5 text-rose-300" /> Custom Artwork
                          </p>
                          <p className="text-[11px] text-white/55 mt-1">Swap or upload crisp square cover art.</p>
                        </div>
                        <div className="rounded-2xl bg-white/[0.04] border border-white/10 p-3.5">
                          <p className="text-xs font-bold text-white flex items-center gap-1.5">
                            <Headphones className="w-3.5 h-3.5 text-rose-300" /> Instant 8D Visualizer
                          </p>
                          <p className="text-[11px] text-white/55 mt-1">Preview audio before publishing live.</p>
                        </div>
                      </div>
                    </div>
                  ) : (
                    <>
                      <input
                        ref={createAudioInputRef}
                        type="file"
                        accept="audio/*,.mp3,.wav,.flac,.m4a,.ogg,.aac"
                        onChange={(e) => {
                          handleCreateAudioSelect(e.target.files?.[0]);
                          e.target.value = '';
                        }}
                        className="hidden"
                      />
                      <input
                        ref={createCoverInputRef}
                        type="file"
                        accept="image/*"
                        onChange={(e) => {
                          handleCreateCoverSelect(e.target.files?.[0]);
                          e.target.value = '';
                        }}
                        className="hidden"
                      />

                      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
                        {/* Left Column: Live Cover & Audio Preview Card */}
                        <div className="lg:col-span-5 rounded-3xl bg-white/[0.04] backdrop-blur-xl border border-white/12 p-5 space-y-4">
                          <div className="relative aspect-square w-full rounded-2xl overflow-hidden bg-gradient-to-br from-rose-950/75 via-red-950/45 to-black/75 border border-white/15 shadow-2xl group">
                            {newSongMeta.imageUrl ? (
                              <img
                                src={newSongMeta.imageUrl}
                                alt="Release Cover Preview"
                                className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-[1.03]"
                              />
                            ) : (
                              <div className="w-full h-full flex flex-col items-center justify-center gap-3 p-6 text-center">
                                <div className="w-20 h-20 rounded-full bg-rose-500/15 border border-rose-400/25 flex items-center justify-center shadow-[0_0_32px_rgba(244,63,94,0.2)]">
                                  <Disc3 className={`w-10 h-10 text-rose-300/80 ${isCreatePreviewPlaying ? 'animate-spin' : ''}`} />
                                </div>
                                <div>
                                  <p className="text-xs font-semibold text-white/80">No Cover Artwork</p>
                                  <p className="text-[11px] text-white/45 mt-0.5">
                                    Auto-extracted from ID3 tags or upload custom art
                                  </p>
                                </div>
                              </div>
                            )}

                            <div className="absolute inset-x-3 bottom-3 flex items-center justify-between gap-2">
                              <button
                                type="button"
                                disabled={isUploadingTrack}
                                onClick={() => createCoverInputRef.current?.click()}
                                className="flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-black/70 hover:bg-black/85 backdrop-blur-md border border-white/20 text-xs font-semibold text-white transition-all disabled:opacity-50"
                              >
                                <ImagePlus className="w-3.5 h-3.5 text-rose-300" />
                                {newSongMeta.imageUrl ? 'Change Cover' : 'Add Cover Art'}
                              </button>
                              {newSongMeta.imageUrl && (
                                <button
                                  type="button"
                                  disabled={isUploadingTrack}
                                  onClick={() => setNewSongMeta((prev) => ({ ...prev, imageUrl: '' }))}
                                  aria-label="Remove cover art"
                                  className="p-2 rounded-full bg-black/70 hover:bg-red-600/80 backdrop-blur-md border border-white/20 text-white transition-colors disabled:opacity-50"
                                >
                                  <X className="w-3.5 h-3.5" />
                                </button>
                              )}
                            </div>
                          </div>

                          {/* Live Track Metadata Preview */}
                          <div className="space-y-1.5 px-1">
                            <h3 className="text-lg font-bold text-white truncate">
                              {newSongMeta.title.trim() || 'Untitled Track'}
                            </h3>
                            <p className="text-xs text-white/60 truncate">
                              {newSongMeta.artist.trim() || 'Unknown Artist'}
                            </p>
                            <div className="flex flex-wrap items-center gap-1.5 pt-1">
                              <span className="text-[10px] font-semibold px-2.5 py-0.5 rounded-full bg-white/[0.08] border border-white/12 text-white/80">
                                {newSongMeta.language}
                              </span>
                              {newSongMeta.mood && newSongMeta.mood !== 'Auto' && (
                                <span className="text-[10px] font-semibold px-2.5 py-0.5 rounded-full bg-rose-500/20 border border-rose-400/35 text-rose-200">
                                  {newSongMeta.mood}
                                </span>
                              )}
                              <span className="text-[10px] font-semibold px-2.5 py-0.5 rounded-full bg-white/[0.06] border border-white/10 text-white/65">
                                {createDetectedDuration > 0 ? formatTime(createDetectedDuration) : '--:--'}
                              </span>
                            </div>
                          </div>

                          {/* Inline Local Audio Preview Player */}
                          <div className="rounded-2xl bg-black/35 border border-white/10 p-3 flex items-center gap-3">
                            <button
                              type="button"
                              disabled={!createAudioPreviewUrl || isUploadingTrack}
                              onClick={toggleCreatePreview}
                              aria-label={isCreatePreviewPlaying ? 'Pause track preview' : 'Play track preview'}
                              className="w-10 h-10 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 flex items-center justify-center text-white shrink-0 shadow-[0_6px_18px_rgba(220,38,68,0.4)] transition-all disabled:opacity-35 disabled:shadow-none"
                            >
                              {isCreatePreviewPlaying ? (
                                <Pause className="w-4 h-4 fill-white" />
                              ) : (
                                <Play className="w-4 h-4 fill-white ml-0.5" />
                              )}
                            </button>
                            <div className="min-w-0 flex-1">
                              <p className="text-xs font-semibold text-white truncate">
                                {selectedFile
                                  ? isCreatePreviewPlaying
                                    ? 'Previewing master audio...'
                                    : 'Preview before publishing'
                                  : 'No audio selected'}
                              </p>
                              <p className="text-[11px] text-white/50 truncate">
                                {selectedFile
                                  ? `${selectedFile.name}${fileSizeLabel ? ` • ${fileSizeLabel}` : ''}`
                                  : 'Drop a track on the right to enable playback preview'}
                              </p>
                            </div>
                          </div>
                        </div>

                        {/* Right Column: Drag-Drop & Metadata Form */}
                        <form
                          onSubmit={handleCreateSubmit}
                          className="lg:col-span-7 rounded-3xl bg-white/[0.04] backdrop-blur-xl border border-white/12 p-5 sm:p-6 space-y-5"
                        >
                          {/* Audio Dropzone */}
                          <div
                            onClick={() => {
                              if (!isUploadingTrack) createAudioInputRef.current?.click();
                            }}
                            onDragEnter={(e) => {
                              e.preventDefault();
                              e.stopPropagation();
                              if (!isUploadingTrack) setCreateDragActive(true);
                            }}
                            onDragOver={(e) => {
                              e.preventDefault();
                              e.stopPropagation();
                              if (!isUploadingTrack) setCreateDragActive(true);
                            }}
                            onDragLeave={(e) => {
                              e.preventDefault();
                              e.stopPropagation();
                              setCreateDragActive(false);
                            }}
                            onDrop={(e) => {
                              e.preventDefault();
                              e.stopPropagation();
                              setCreateDragActive(false);
                              if (!isUploadingTrack) {
                                handleCreateAudioSelect(e.dataTransfer.files?.[0]);
                              }
                            }}
                            className={`rounded-2xl border-2 border-dashed p-5 transition-all ${
                              isUploadingTrack ? 'cursor-not-allowed opacity-70' : 'cursor-pointer'
                            } ${
                              createDragActive
                                ? 'border-rose-400 bg-rose-500/15 scale-[1.01] shadow-[0_0_28px_rgba(244,63,94,0.2)]'
                                : selectedFile
                                ? 'border-rose-400/45 bg-rose-950/35 hover:border-rose-400/70'
                                : 'border-white/20 bg-black/25 hover:border-rose-400/50 hover:bg-rose-950/20'
                            }`}
                          >
                            {selectedFile ? (
                              <div className="flex flex-wrap items-center justify-between gap-3">
                                <div className="flex items-center gap-3 min-w-0 flex-1">
                                  <div className="w-11 h-11 rounded-xl bg-rose-500/20 border border-rose-400/35 flex items-center justify-center shrink-0">
                                    <FileAudio className="w-5 h-5 text-rose-300" />
                                  </div>
                                  <div className="min-w-0">
                                    <p className="text-sm font-semibold text-white truncate">{selectedFile.name}</p>
                                    <p className="text-xs text-white/55 mt-0.5">
                                      {fileSizeLabel}
                                      {createDetectedDuration > 0 ? ` • ${formatTime(createDetectedDuration)}` : ''}
                                      {' • Ready to upload'}
                                    </p>
                                  </div>
                                </div>
                                <div className="flex items-center gap-2 shrink-0">
                                  <button
                                    type="button"
                                    disabled={isUploadingTrack}
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      createAudioInputRef.current?.click();
                                    }}
                                    className="px-3 py-1.5 rounded-full bg-white/[0.1] hover:bg-white/[0.2] text-xs font-semibold text-white transition-colors disabled:opacity-50"
                                  >
                                    Replace
                                  </button>
                                  <button
                                    type="button"
                                    disabled={isUploadingTrack}
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      resetCreateStudio();
                                    }}
                                    className="px-3 py-1.5 rounded-full bg-red-500/20 hover:bg-red-500/35 border border-red-400/30 text-xs font-semibold text-rose-200 transition-colors disabled:opacity-50"
                                  >
                                    Clear
                                  </button>
                                </div>
                              </div>
                            ) : (
                              <div className="flex flex-col items-center text-center gap-2.5 py-2">
                                <div className="w-12 h-12 rounded-2xl bg-rose-500/20 border border-rose-400/30 flex items-center justify-center">
                                  <Upload className="w-5 h-5 text-rose-300" />
                                </div>
                                <div>
                                  <p className="text-sm font-bold text-white">
                                    {createDragActive ? 'Release to load audio master' : 'Drop audio file here or click to browse'}
                                  </p>
                                  <p className="text-xs text-white/50 mt-0.5">
                                    Supports MP3, WAV, FLAC, M4A, OGG &amp; AAC
                                  </p>
                                </div>
                              </div>
                            )}
                          </div>

                          {/* Track Title & Artist */}
                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                            <div className="space-y-1.5">
                              <label htmlFor="create-track-title" className="text-xs font-semibold text-white/75 uppercase tracking-wider">
                                Track Title <span className="text-rose-400">*</span>
                              </label>
                              <input
                                id="create-track-title"
                                type="text"
                                placeholder="e.g. Midnight Echoes"
                                value={newSongMeta.title}
                                onChange={(e) => setNewSongMeta((prev) => ({ ...prev, title: e.target.value }))}
                                disabled={isUploadingTrack}
                                className="w-full bg-black/35 border border-white/15 focus:border-rose-400/60 rounded-xl px-4 py-2.5 text-sm text-white placeholder-white/35 focus:outline-none transition-colors disabled:opacity-60"
                                required
                              />
                            </div>
                            <div className="space-y-1.5">
                              <label htmlFor="create-track-artist" className="text-xs font-semibold text-white/75 uppercase tracking-wider">
                                Artist / Producer
                              </label>
                              <input
                                id="create-track-artist"
                                type="text"
                                placeholder="Optional artist name"
                                value={newSongMeta.artist}
                                onChange={(e) => setNewSongMeta((prev) => ({ ...prev, artist: e.target.value }))}
                                disabled={isUploadingTrack}
                                className="w-full bg-black/35 border border-white/15 focus:border-rose-400/60 rounded-xl px-4 py-2.5 text-sm text-white placeholder-white/35 focus:outline-none transition-colors disabled:opacity-60"
                              />
                            </div>
                          </div>

                          {/* Language Selection Pills */}
                          <div className="space-y-2">
                            <span className="text-xs font-semibold text-white/75 uppercase tracking-wider block">
                              Language
                            </span>
                            <div className="flex flex-wrap gap-2">
                              {createLanguages.map((lang) => {
                                const selected = newSongMeta.language === lang;
                                return (
                                  <button
                                    key={lang}
                                    type="button"
                                    disabled={isUploadingTrack}
                                    onClick={() => setNewSongMeta((prev) => ({ ...prev, language: lang }))}
                                    className={`px-3.5 py-1.5 rounded-full text-xs font-semibold border transition-all disabled:opacity-50 ${
                                      selected
                                        ? 'bg-gradient-to-r from-red-600 to-rose-500 border-rose-400/70 text-white shadow-[0_4px_14px_rgba(220,38,68,0.35)]'
                                        : 'bg-white/[0.05] hover:bg-white/[0.12] border-white/12 text-white/70 hover:text-white'
                                    }`}
                                  >
                                    {lang}
                                  </button>
                                );
                              })}
                            </div>
                          </div>

                          {/* Mood Selection Pills */}
                          <div className="space-y-2">
                            <div className="flex items-center justify-between">
                              <span className="text-xs font-semibold text-white/75 uppercase tracking-wider">
                                Mood &amp; Vibe
                              </span>
                              <span className="text-[11px] text-white/45">Tags track mood across RhythmX</span>
                            </div>
                            <div className="flex flex-wrap gap-2">
                              {createMoods.map((mood) => {
                                const selected = newSongMeta.mood === mood;
                                return (
                                  <button
                                    key={mood}
                                    type="button"
                                    disabled={isUploadingTrack}
                                    onClick={() => setNewSongMeta((prev) => ({ ...prev, mood }))}
                                    className={`px-3.5 py-1.5 rounded-full text-xs font-semibold border transition-all disabled:opacity-50 ${
                                      selected
                                        ? 'bg-rose-500/30 border-rose-400 text-rose-100 shadow-[0_4px_14px_rgba(244,63,94,0.25)]'
                                        : 'bg-white/[0.05] hover:bg-white/[0.12] border-white/12 text-white/70 hover:text-white'
                                    }`}
                                  >
                                    {mood}
                                  </button>
                                );
                              })}
                            </div>
                          </div>

                          {/* Error Banner */}
                          {uploadError && (
                            <div className="flex items-start gap-2.5 text-xs text-rose-200 bg-red-500/20 border border-red-400/35 rounded-xl px-3.5 py-2.5">
                              <AlertCircle className="w-4 h-4 text-rose-300 shrink-0 mt-0.5" />
                              <span>{uploadError}</span>
                            </div>
                          )}

                          {/* Stage & Upload Progress Bar */}
                          {(isUploadingTrack || uploadProgress > 0) && (
                            <div className="rounded-2xl bg-black/40 border border-white/12 p-3.5 space-y-2">
                              <div className="flex items-center justify-between text-xs">
                                <span className="font-semibold text-white/90">
                                  {uploadStage || 'Uploading track...'}
                                </span>
                                <span className="font-bold text-rose-300">{uploadProgress}%</span>
                              </div>
                              <div className="w-full h-2 rounded-full bg-white/10 overflow-hidden">
                                <div
                                  className="h-full rounded-full bg-gradient-to-r from-red-600 via-rose-500 to-pink-400 transition-all duration-300"
                                  style={{ width: `${Math.max(8, uploadProgress)}%` }}
                                />
                              </div>
                            </div>
                          )}

                          {/* Form Action Buttons */}
                          <div className="flex flex-wrap items-center justify-end gap-3 pt-1">
                            <button
                              type="button"
                              disabled={isUploadingTrack}
                              onClick={resetCreateStudio}
                              className="flex items-center gap-1.5 px-4 py-2.5 rounded-full bg-white/[0.06] hover:bg-white/[0.14] border border-white/12 text-xs sm:text-sm font-semibold text-white/80 transition-colors disabled:opacity-45"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                              Reset
                            </button>
                            <button
                              type="submit"
                              disabled={!selectedFile || !newSongMeta.title.trim() || isUploadingTrack}
                              className="flex items-center gap-2 px-6 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-xs sm:text-sm font-semibold text-white shadow-[0_8px_24px_rgba(220,38,68,0.4)] transition-all disabled:opacity-45 disabled:shadow-none"
                            >
                              <Upload className="w-4 h-4" />
                              {isUploadingTrack
                                ? uploadProgress > 0
                                  ? `Publishing (${uploadProgress}%)...`
                                  : 'Preparing...'
                                : 'Publish to RhythmX'}
                            </button>
                          </div>
                        </form>
                      </div>

                      {/* Published Cloud Uploads + Block Uploader */}
                      {user && (
                        <BatchUploadPanel
                          getAuthHeaders={async () => {
                            const token = await user.getIdToken(true);
                            return { Authorization: `Bearer ${token}` };
                          }}
                          defaultLanguage={newSongMeta.language}
                          onSongsPublished={(added) => {
                            if (added.length > 0) {
                              setSongs((prev) => [...prev, ...added]);
                            }
                          }}
                        />
                      )}

                      <section className="space-y-3 pt-2">
                        <div className="flex items-center justify-between">
                          <h3 className="text-base sm:text-lg font-bold text-white flex items-center gap-2">
                            <Database className="w-4 h-4 text-rose-300" />
                            Your Cloud Uploads
                            <span className="text-xs font-semibold text-white/50">({myUploads.length})</span>
                          </h3>
                          <span className="text-xs text-white/45 hidden sm:inline">
                            Stream instantly across devices
                          </span>
                        </div>

                        {myUploads.length > 0 ? (
                          <div className="bg-white/[0.03] backdrop-blur-md rounded-2xl border border-white/10 p-2 space-y-2">
                            {myUploads.map((song, idx) =>
                              renderTrackRow(song, idx, 'create-upload', { showLike: true, showOwnerActions: true })
                            )}
                          </div>
                        ) : (
                          <div className="rounded-2xl bg-white/[0.03] border border-white/10 p-6 text-center text-xs text-white/55">
                            No published cloud tracks yet — upload your first track above and it will appear right here.
                          </div>
                        )}
                      </section>
                    </>
                  )}
                </div>
              );
            })()}
    </main>
      </div>

      {/* UNIFIED FLOATING GLASS DOCK: Search Bar + Mini Player + Expand/Shrink Nav Pill */}
      {!isPlayerExpanded && (
        <div className="fixed bottom-4 sm:bottom-6 inset-x-0 z-[55] pointer-events-none flex justify-center px-3 sm:px-6">
          <div className="w-[min(calc(100vw-24px),540px)] flex flex-col gap-2.5">
            {/* Search Bar (Active on Search Tab) */}
            <AnimatePresence>
              {activeTab === 'search' && (
                <motion.form
                  key="bottom-search-bar"
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (searchQuery.trim()) addRecentSearch(searchQuery);
                    searchInputRef.current?.blur();
                  }}
                  layout
                  initial={{ y: 18, opacity: 0, scale: 0.96 }}
                  animate={{ y: 0, opacity: 1, scale: 1 }}
                  exit={{ y: 14, opacity: 0, scale: 0.96 }}
                  transition={{ duration: 0.26, ease: [0.22, 1, 0.36, 1] }}
                  className="pointer-events-auto w-full h-[54px]"
                >
                  <GlassSurface
                    width="100%"
                    height="100%"
                    borderRadius={28}
                    backgroundOpacity={0.26}
                    saturation={1.08}
                    blur={18}
                    style={{ colorScheme: "dark" }}
                    className="shadow-[0_14px_40px_rgba(0,0,0,0.48)] [&>div:last-child]:!p-0"
                  >
                    <div className="w-full h-full px-4 flex items-center gap-3 rounded-[28px] bg-[#160208]/35">
                      <Search className="w-5 h-5 text-white/65 shrink-0" />
                      <input
                        ref={searchInputRef}
                        type="text"
                        value={searchQuery}
                        onChange={(e) => setSearchQuery(e.target.value)}
                        placeholder="Search songs, artists, or any lyric line..."
                        className="w-full bg-transparent text-white placeholder-white/55 focus:outline-none font-medium text-sm sm:text-base"
                      />
                      {searchQuery.length > 0 ? (
                        <button
                          type="button"
                          aria-label="Clear search"
                          onClick={() => {
                            setSearchQuery('');
                            searchInputRef.current?.focus();
                          }}
                          className="w-7 h-7 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center text-white/80 hover:text-white transition-colors shrink-0"
                        >
                          <X className="w-3.5 h-3.5" />
                        </button>
                      ) : (
                        <span className="hidden sm:inline-flex items-center px-2 py-0.5 rounded-md bg-white/[0.08] border border-white/15 text-[10px] font-semibold text-white/55 shrink-0">
                          /
                        </span>
                      )}
                    </div>
                  </GlassSurface>
                </motion.form>
              )}
            </AnimatePresence>

            {/* Bottom Nav Pill (Shrinks to Circle Left) & Song Pill (Drops Down Alongside Right) */}
            <LayoutGroup id="player-bottom-dock">
              <div
                className={`w-full flex ${
                  isDockCollapsed
                    ? 'flex-row items-center gap-2.5 justify-start'
                    : 'flex-col-reverse items-center gap-2.5'
                }`}
              >
                <motion.div
                  layout="position"
                  transition={{ type: 'spring', stiffness: 265, damping: 27, mass: 0.88 }}
                  className={`pointer-events-auto flex shrink-0 ${isDockCollapsed ? 'justify-start' : 'justify-center w-full'}`}
                >
                  <SlideTabs
                    activeId={activeTab}
                    collapsed={isDockCollapsed}
                    onExpandClick={() => setIsDockCollapsed(false)}
                    onChange={(id) => {
                      setIsDockCollapsed(false);
                      setActiveTab(id);
                      mainScrollRef.current?.scrollTo({ top: 0, behavior: 'smooth' });
                    }}
                    tabs={mainNavTabs}
                  />
                </motion.div>

                <AnimatePresence initial={false}>
                  {hasAudio && currentSongObj && (() => {
                    const progressRatio = Math.min(1, Math.max(0, currentTime / (duration || 1)));
                    const ringCirc = 2 * Math.PI * 19;
                    return (
                      <motion.div
                        key="mini-player"
                        layout
                        initial={{ opacity: 0, scale: 0.96, y: 12 }}
                        animate={{ opacity: 1, scale: 1, y: 0 }}
                        exit={{ opacity: 0, scale: 0.94, y: 42 }}
                        transition={{ type: 'spring', stiffness: 265, damping: 27, mass: 0.88 }}
                        style={{ willChange: 'transform, width, height, opacity' }}
                      className={`pointer-events-auto cursor-pointer ${
                        isDockCollapsed ? 'flex-1 min-w-0 h-[56px]' : 'w-full h-[64px]'
                      }`}
                    >
                      <motion.div
                        animate={{
                          y: miniDragY,
                          opacity: isMiniDragging ? Math.max(0.25, 1 - miniDragY / 95) : 1,
                          scale: isMiniDragging ? Math.max(0.93, 1 - miniDragY / 720) : 1,
                        }}
                        transition={isMiniDragging ? { duration: 0 } : { type: 'spring', stiffness: 320, damping: 28 }}
                        style={{ touchAction: 'none', willChange: 'transform, opacity' }}
                        className="w-full h-full cursor-grab active:cursor-grabbing"
                        onPointerDown={(e) => {
                          if (e.button > 0) return;
                          miniDidDragRef.current = false;
                          miniDragRef.current = {
                            active: true,
                            pointerId: e.pointerId,
                            startX: e.clientX,
                            startY: e.clientY,
                            moved: false,
                          };
                        }}
                        onPointerMove={(e) => {
                          const st = miniDragRef.current;
                          if (!st.active || st.pointerId !== e.pointerId) return;
                          const dx = e.clientX - st.startX;
                          const dy = e.clientY - st.startY;
                          if (!st.moved) {
                            if (Math.abs(dy) < 7 && Math.abs(dx) < 7) return;
                            if (dy >= 7 && dy > Math.abs(dx) * 1.1) {
                              st.moved = true;
                              miniDidDragRef.current = true;
                              setIsMiniDragging(true);
                              try {
                                e.currentTarget.setPointerCapture(e.pointerId);
                              } catch {}
                            } else if (Math.abs(dx) > 10 || dy < -8) {
                              st.active = false;
                              return;
                            }
                          }
                          if (st.moved) {
                            const pullY = Math.max(0, Math.min(96, dy - 7));
                            miniDragYRef.current = pullY;
                            setMiniDragY(pullY);
                          }
                        }}
                        onPointerUp={(e) => {
                          const st = miniDragRef.current;
                          if (!st.active || st.pointerId !== e.pointerId) return;
                          const wasMoved = st.moved;
                          st.active = false;
                          st.moved = false;
                          setIsMiniDragging(false);
                          try {
                            if (e.currentTarget.hasPointerCapture(e.pointerId)) {
                              e.currentTarget.releasePointerCapture(e.pointerId);
                            }
                          } catch {}

                          if (wasMoved && miniDragYRef.current >= 34) {
                            dismissMiniPlayer();
                          } else {
                            miniDragYRef.current = 0;
                            setMiniDragY(0);
                          }
                        }}
                        onPointerCancel={() => {
                          miniDragRef.current.active = false;
                          miniDragRef.current.moved = false;
                          miniDragYRef.current = 0;
                          setMiniDragY(0);
                          setIsMiniDragging(false);
                        }}
                        onClick={() => {
                          if (miniDidDragRef.current) {
                            miniDidDragRef.current = false;
                            return;
                          }
                          setIsPlayerExpanded(true);
                        }}
                      >
                      <GlassSurface
                        width="100%"
                        height="100%"
                        borderRadius={isDockCollapsed ? 28 : 32}
                        backgroundOpacity={0.25}
                        saturation={1.08}
                        blur={18}
                        style={{ colorScheme: 'dark' }}
                        className="hover:brightness-110 transition-[filter,box-shadow] shadow-[0_14px_40px_rgba(0,0,0,0.48)] [&>div:last-child]:!p-0"
                      >
                        <div className="relative w-full h-full px-2.5 sm:px-3 flex items-center gap-2.5 sm:gap-3 overflow-hidden rounded-[inherit] bg-[#160208]/32">
                          <span aria-hidden="true" className="pointer-events-none absolute top-[3px] left-1/2 -translate-x-1/2 w-6 h-[2px] rounded-full bg-white/20" />
                          {/* Circular Album Art with Radial Playback Progress Ring */}
                          <div className={`relative shrink-0 flex items-center justify-center ${isDockCollapsed ? 'w-10 h-10' : 'w-11 h-11'}`}>
                            <svg className="absolute inset-0 w-full h-full -rotate-90 pointer-events-none" viewBox="0 0 44 44">
                              <circle
                                cx="22"
                                cy="22"
                                r="19"
                                fill="none"
                                stroke="rgba(255,255,255,0.16)"
                                strokeWidth="2.5"
                              />
                              <circle
                                cx="22"
                                cy="22"
                                r="19"
                                fill="none"
                                stroke="#ff4d6d"
                                strokeWidth="2.5"
                                strokeLinecap="round"
                                strokeDasharray={ringCirc}
                                strokeDashoffset={ringCirc * (1 - progressRatio)}
                                className="transition-[stroke-dashoffset] duration-150"
                              />
                            </svg>
                            <div className={`rounded-full overflow-hidden shadow-md relative bg-white/5 ${isDockCollapsed ? 'w-8 h-8' : 'w-9 h-9'}`}>
                              <GridAlbumArt song={currentSongObj} />
                            </div>
                          </div>

                          {/* Track Title & Subtitle */}
                          <div className="flex-1 min-w-0 flex flex-col justify-center">
                            <div className="text-[13px] font-bold text-white truncate leading-tight">{currentSongObj.title}</div>
                            <div className="text-[11px] text-white/65 truncate mt-0.5">
                              {audioError ? <span className="text-rose-300">Stream error — tap retry</span> : getSongSubtitle(currentSongObj)}
                            </div>
                          </div>

                          {/* Controls (Echo-style Prev / Bold White Play-Pause / Next + Like & Expand when expanded) */}
                          <div className="flex items-center gap-1 sm:gap-1.5 pr-0.5 shrink-0 text-white" onClick={(e) => e.stopPropagation()}>
                            {audioError ? (
                              <button
                                type="button"
                                onClick={() => playSong(currentSongObj)}
                                aria-label="Retry audio stream"
                                title="Retry track"
                                className="px-2.5 py-1 rounded-full bg-red-600/80 hover:bg-red-500 text-[10px] font-bold text-white flex items-center gap-1 shrink-0 transition-colors"
                              >
                                <RotateCcw className="w-3 h-3" />
                                Retry
                              </button>
                            ) : (
                              !isDockCollapsed && !currentSongObj.isLocal && (
                                <PulseHeart
                                  key={`mini-like-${getSongKey(currentSongObj)}`}
                                  liked={likedSongs.includes(getSongKey(currentSongObj))}
                                  count={songLikeCounts[getSongKey(currentSongObj)] ?? currentSongObj.likesCount ?? 0}
                                  onChange={(nextLiked, nextCount) => handleSongLike(currentSongObj, nextLiked, nextCount)}
                                  showCount
                                  size={16}
                                  corner={22}
                                  likedColor="#ff4d6d"
                                  idleColor="rgba(255, 255, 255, 0.72)"
                                  pillColor="rgba(255, 255, 255, 0.1)"
                                  textColor="#ffffff"
                                  className="shrink-0 backdrop-blur-md"
                                />
                              )
                            )}

                            <button
                              type="button"
                              onClick={skipBackward}
                              aria-label="Previous track"
                              className="w-7 h-7 sm:w-8 sm:h-8 rounded-full hover:bg-white/[0.12] flex items-center justify-center text-white/80 hover:text-white transition-colors"
                            >
                              <SkipBack className="w-3.5 h-3.5 sm:w-4 sm:h-4 fill-current" />
                            </button>

                            <button
                              type="button"
                              onClick={togglePlayback}
                              aria-label={isBuffering ? 'Loading audio' : isPlaying ? 'Pause' : 'Play'}
                              className={`relative hover:scale-105 active:scale-95 transition-transform flex items-center justify-center shrink-0 ${
                                isDockCollapsed ? 'w-9 h-9 sm:w-10 sm:h-10' : 'w-10 h-10'
                              }`}
                            >
                              <ScallopedRosetteSvg
                                size="100%"
                                className={`text-white drop-shadow-[0_2px_10px_rgba(255,255,255,0.28)] ${
                                  isPlaying ? 'animate-[spin_12s_linear_infinite]' : ''
                                }`}
                              />
                              <span className="absolute inset-0 flex items-center justify-center text-[#120105]">
                                {isBuffering ? (
                                  <RotateCcw className="w-4 h-4 animate-spin text-rose-600" />
                                ) : isPlaying ? (
                                  <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor"><path d="M6 4h4v16H6V4zm8 0h4v16h-4V4z"/></svg>
                                ) : (
                                  <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor" className="ml-0.5"><path d="M8 5v14l11-7z"/></svg>
                                )}
                              </span>
                            </button>

                            <button
                              type="button"
                              onClick={skipForward}
                              aria-label="Next track"
                              className="w-7 h-7 sm:w-8 sm:h-8 rounded-full hover:bg-white/[0.12] flex items-center justify-center text-white/80 hover:text-white transition-colors"
                            >
                              <SkipForward className="w-3.5 h-3.5 sm:w-4 sm:h-4 fill-current" />
                            </button>

                            {!isDockCollapsed && (
                              <button
                                type="button"
                                onClick={() => setIsPlayerExpanded(true)}
                                aria-label="Maximize player"
                                title="Expand player"
                                className="w-7 h-7 sm:w-8 sm:h-8 rounded-full hover:bg-white/[0.12] flex items-center justify-center text-white/70 hover:text-white transition-colors"
                              >
                                <ChevronUp className="w-4 h-4" />
                              </button>
                            )}
                          </div>
                        </div>
                      </GlassSurface>
                      </motion.div>
                    </motion.div>
                  );
                })()}
              </AnimatePresence>
            </div>
            </LayoutGroup>
          </div>
        </div>
      )}

      {/* EXPANDED PLAYER (GPU-Composited Transform/Opacity Sheet Transition) */}
      <AnimatePresence>
        {isPlayerExpanded && (
          <motion.div
            key="expanded-player"
            initial={{ opacity: 0, y: 42, scale: 0.985 }}
            animate={{
              opacity: 1,
              y: 0,
              scale: 1,
              transition: { duration: 0.28, ease: [0.22, 1, 0.36, 1] },
            }}
            exit={{
              opacity: 0,
              y: 36,
              scale: 0.985,
              transition: { duration: 0.22, ease: [0.4, 0, 1, 1] },
            }}
            className="fixed inset-0 z-[65] overflow-hidden"
            style={{
              willChange: "transform, opacity",
              backgroundColor: "#090306",
              backgroundImage: dynamicPalette === 'glow' ? undefined : dynamicThemeColors.bgGradient,
            }}
          >
            {dynamicPalette === 'glow' && (
              <LivingMeshBackground orbColors={dynamicThemeColors.orbColors} />
            )}
            <div className="h-full w-full overflow-y-auto overflow-x-hidden hide-scrollbar relative z-10">
              <div className="flex flex-col min-h-screen w-full relative">
                {/* Top Header: Minimize + Echo-Style Mode Switcher Pill */}
                <div className="sticky top-0 left-0 right-0 z-[60] flex items-center justify-between px-4 sm:px-6 pt-5 pb-3 bg-gradient-to-b from-black/15 to-transparent">
                  <button
                    type="button"
                    onClick={() => {
                      setIsPlayerMoreOpen(false);
                      minimizePlayer();
                    }}
                    aria-label="Minimize player"
                    title="Minimize to pill"
                    className="w-10 h-10 rounded-full bg-black/30 hover:bg-black/50 backdrop-blur-xl text-white transition-transform border border-white/15 flex items-center justify-center hover:scale-105 shrink-0"
                  >
                    <ChevronDown className="w-5 h-5" />
                  </button>

                  {/* Top Frosted Segmented Mode Switcher: Song | Visualizer | Lyrics */}
                  <div className="inline-flex items-center p-1 rounded-full bg-black/35 backdrop-blur-2xl border border-white/15 shadow-[0_8px_28px_rgba(0,0,0,0.35)]">
                    {[
                      { id: 'song' as const, label: 'Song', icon: Music2 },
                      { id: 'visualizer' as const, label: 'Visualizer', icon: Sparkles },
                      { id: 'lyrics' as const, label: 'Lyrics', icon: FileText },
                    ].map(({ id, label, icon: Icon }) => {
                      const active = playerViewMode === id;
                      return (
                        <button
                          key={id}
                          type="button"
                          onClick={() => {
                            setPlayerViewMode(id);
                          }}
                          className={`px-3 sm:px-4 py-1.5 rounded-full text-xs font-semibold flex items-center gap-1.5 transition-all cursor-pointer ${
                            active
                              ? 'bg-white/20 text-white shadow-sm'
                              : 'text-white/65 hover:text-white'
                          }`}
                        >
                          <Icon className="w-3.5 h-3.5" />
                          <span>{label}</span>
                        </button>
                      );
                    })}
                  </div>

                  <div className="w-10 shrink-0" />
                </div>

                {/* Main Stage: Visualizer Spectrum / 3D Tilted Album Art / Big Left-Aligned Synced Lyrics */}
                <div className="flex-1 relative flex flex-col items-center justify-center w-full min-h-[42vh] sm:min-h-[48vh] overflow-hidden max-w-full px-4">
                  {/* Soft adaptive artwork shadow glow */}
                  <div
                    aria-hidden="true"
                    className="absolute inset-0 pointer-events-none transition-opacity duration-300"
                    style={{
                      background: dynamicThemeColors.stageGlow,
                    }}
                  />

                  {!hasAudio && (
                    <div className="absolute inset-0 flex items-center justify-center flex-col pointer-events-none z-10 px-4">
                      <span className="text-2xl sm:text-4xl md:text-5xl font-black text-transparent bg-clip-text bg-gradient-to-r from-red-400 via-rose-300 to-white uppercase tracking-[0.2em] text-center">
                        RHYTHMX
                      </span>
                    </div>
                  )}

                  {/* Persistent Audio Spectrum Canvas (kept mounted so resizing & animation never drop) */}
                  <div
                    className={`w-full max-w-6xl mx-auto flex-1 flex items-end justify-center pt-2 pb-2 z-10 max-h-[460px] transition-opacity duration-300 ${
                      playerViewMode === 'visualizer'
                        ? 'opacity-100'
                        : playerViewMode === 'song'
                          ? 'opacity-25 pointer-events-none'
                          : 'opacity-10 pointer-events-none'
                    }`}
                  >
                    <div className="relative w-full h-[38vh] sm:h-[46vh] max-h-[440px]">
                      <canvas
                        ref={visualizerCanvasRef}
                        className="w-full h-full block pointer-events-none"
                      />
                    </div>
                  </div>

                  {/* Song Mode: Cursor-Reactive 3D Tilted Album Art with Specular Highlight */}
                  {playerViewMode === 'song' && (
                    <div className="absolute inset-0 z-20 flex items-center justify-center px-6 py-4 pointer-events-none">
                      <TiltedArtwork3D
                        src={albumArtUrl || currentSongObj?.imageUrl || null}
                        alt={currentTrack}
                        shadowRgba={dynamicThemeColors.shadowRgba}
                        is8DMode={is8DMode}
                        onNext={() => skipForwardRef.current()}
                        onPrev={() => skipBackwardRef.current()}
                        onTogglePlay={() => togglePlaybackRef.current()}
                      />
                    </div>
                  )}

                  {/* Lyrics Mode: Big Left-Aligned Synced Lyrics with Click-to-Seek Navigation */}
                  {playerViewMode === 'lyrics' && (
                    <div className="absolute inset-0 z-20 flex flex-col justify-center px-5 sm:px-10 py-4 max-w-3xl mx-auto w-full">
                      <div className="flex items-center justify-between gap-2 mb-3">
                        <span className="text-[11px] font-semibold uppercase tracking-widest text-white/55 truncate">
                          {isFetchingLyrics ? 'Syncing lyrics...' : lyrics.length > 0 ? 'Synced Lyrics • Tap line to seek' : 'Live Lyrics'}
                        </span>
                        {lyrics.length > 0 && (
                          <div className="flex items-center gap-1.5 shrink-0">
                            <button
                              type="button"
                              onClick={() => setLyricOffsetSec((prev) => Math.max(-15, +(prev - 0.5).toFixed(1)))}
                              className="px-2 py-1 rounded-full bg-white/10 hover:bg-white/20 border border-white/15 text-[11px] font-semibold text-white cursor-pointer"
                            >
                              -0.5s
                            </button>
                            <button
                              type="button"
                              onClick={() => {
                                setLyricOffsetSec(0);
                                if (currentLyricIndex >= 0 && stageLyricsRef.current) {
                                  const el = document.getElementById(`stage-lyric-${currentLyricIndex}`);
                                  const c = stageLyricsRef.current;
                                  if (el && c) {
                                    c.scrollTo({ top: Math.max(0, el.offsetTop - c.clientHeight / 2 + el.clientHeight / 2), behavior: 'smooth' });
                                  }
                                }
                              }}
                              className="px-3 py-1 rounded-full bg-white/15 hover:bg-white/25 backdrop-blur-xl border border-white/15 text-[11px] font-semibold text-white inline-flex items-center gap-1.5 transition-all cursor-pointer whitespace-nowrap"
                            >
                              <RotateCcw className="w-3 h-3" />
                              <span>{lyricOffsetSec !== 0 ? `Re-sync (${lyricOffsetSec > 0 ? '+' : ''}${lyricOffsetSec}s)` : 'Re-sync'}</span>
                            </button>
                            <button
                              type="button"
                              onClick={() => setLyricOffsetSec((prev) => Math.min(15, +(prev + 0.5).toFixed(1)))}
                              className="px-2 py-1 rounded-full bg-white/10 hover:bg-white/20 border border-white/15 text-[11px] font-semibold text-white cursor-pointer"
                            >
                              +0.5s
                            </button>
                          </div>
                        )}
                      </div>
                      {lyrics.length > 0 ? (
                        <div
                          ref={stageLyricsRef}
                          className="w-full max-h-[38vh] overflow-y-auto hide-scrollbar space-y-3.5 text-left pr-2"
                        >
                          {lyrics.map((line, i) => {
                            const isCurrentLine = i === currentLyricIndex;
                            const distance = currentLyricIndex >= 0 ? Math.abs(i - currentLyricIndex) : 0;
                            return (
                              <button
                                id={`stage-lyric-${i}`}
                                key={`stage-lyr-${i}`}
                                type="button"
                                onClick={() => {
                                  if (audioRef.current && typeof line.time === 'number') {
                                    const targetSec = Math.max(0, line.time - lyricOffsetSec);
                                    audioRef.current.currentTime = targetSec;
                                    setCurrentTime(targetSec);
                                    if (audioRef.current.paused) {
                                      audioRef.current.play().then(() => setIsPlaying(true)).catch(() => {});
                                    }
                                  }
                                }}
                                className={`block w-full text-left transition-all duration-300 cursor-pointer leading-snug ${
                                  isCurrentLine
                                    ? 'text-2xl sm:text-4xl md:text-[40px] font-extrabold tracking-tight text-white drop-shadow-[0_4px_18px_rgba(255,255,255,0.28)]'
                                    : distance <= 2
                                      ? 'text-lg sm:text-2xl md:text-[26px] font-bold text-white/45 hover:text-white/85'
                                      : 'text-base sm:text-xl font-semibold text-white/25 hover:text-white/75'
                                }`}
                              >
                                {line.text}
                              </button>
                            );
                          })}
                        </div>
                      ) : (
                        <p className="text-base text-white/55 text-left">
                          {isFetchingLyrics ? 'Loading synced lyrics for this track...' : 'No timed lyrics found for this song yet.'}
                        </p>
                      )}
                    </div>
                  )}
                </div>

                {/* Seamless Tinted Song Controls Deck */}
                <div className="w-full bg-gradient-to-t from-black/15 via-transparent to-transparent pt-3 pb-8 px-4 sm:px-8 lg:px-12 relative z-20 shrink-0">
                  <div className="max-w-3xl mx-auto flex flex-col gap-5">

                    {/* Row 1: Artwork Thumbnail + Title/Artist + White Action Pill Trio */}
                    <div className="flex items-center justify-between gap-3 sm:gap-4 min-w-0">
                      <div className="flex items-center gap-3.5 sm:gap-4 min-w-0 flex-1">
                        <div
                          className="w-14 h-14 sm:w-16 sm:h-16 rounded-xl sm:rounded-2xl overflow-hidden border border-white/15 shrink-0 bg-white/5 flex items-center justify-center relative transition-shadow duration-700"
                          style={{
                            boxShadow: `0 12px 32px -6px ${dynamicThemeColors.shadowRgba}`,
                          }}
                        >
                          {albumArtUrl ? (
                            <img
                              src={albumArtUrl}
                              alt="Album Art"
                              onError={() => setAlbumArtUrl(null)}
                              className="w-full h-full object-cover"
                            />
                          ) : (
                            <Headphones className="w-7 h-7 text-white/40" />
                          )}
                          {is8DMode && (
                            <div className="absolute top-1 right-1 bg-red-600/85 backdrop-blur text-[9px] px-1.5 py-0.5 rounded text-white font-bold tracking-wider">
                              8D
                            </div>
                          )}
                        </div>

                        <div className="min-w-0 flex-1">
                          <div className="text-base sm:text-xl font-bold tracking-tight text-white truncate drop-shadow-md">
                            {currentTrack.replace('~/', '').trim()}
                          </div>
                          <button
                            type="button"
                            onClick={() => detailsSectionRef.current?.scrollIntoView({ behavior: 'smooth' })}
                            className="text-left text-xs sm:text-sm text-white/75 hover:text-white font-medium truncate transition-colors flex items-center gap-1.5 max-w-full cursor-pointer mt-0.5"
                          >
                            <span className="truncate">{resolvedArtistName}</span>
                            {trackInsights?.albumName && (
                              <span className="text-white/45 truncate hidden sm:inline">• {trackInsights.albumName}</span>
                            )}
                          </button>
                        </div>
                      </div>

                      {/* Exact White Action Pills (Download Circle + Joined Share / Heart Like) */}
                      <div className="flex items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={handleDownloadCurrentTrack}
                          aria-label="Download track"
                          title="Download"
                          className="w-10 h-10 sm:w-11 sm:h-11 rounded-full bg-white text-[#120408] hover:scale-105 active:scale-95 transition-transform flex items-center justify-center shadow-[0_6px_18px_rgba(0,0,0,0.3)] cursor-pointer"
                        >
                          <Download className="w-[18px] h-[18px]" />
                        </button>

                        <div className="flex items-center gap-[3px]">
                          <button
                            type="button"
                            onClick={() => {
                              if (partyId) {
                                startParty();
                              } else if (typeof window !== 'undefined') {
                                navigator.clipboard?.writeText(window.location.href).catch(() => {});
                                toast.success('Track link copied to share!');
                              }
                            }}
                            aria-label="Share track"
                            title={partyId ? 'Invite party' : 'Share track'}
                            className="h-10 sm:h-11 px-3.5 rounded-l-full rounded-r-[6px] bg-white text-[#120408] hover:brightness-95 active:scale-95 transition-all flex items-center justify-center shadow-[0_6px_18px_rgba(0,0,0,0.3)] cursor-pointer"
                          >
                            <Share2 className="w-[17px] h-[17px]" />
                          </button>

                          {(() => {
                            const songKey = currentSongObj ? getSongKey(currentSongObj) : '';
                            const isLiked = Boolean(songKey && likedSongs.includes(songKey));
                            const curCount = songKey ? (songLikeCounts[songKey] ?? currentSongObj?.likesCount ?? 0) : 0;
                            return (
                              <button
                                type="button"
                                onClick={() => {
                                  if (!currentSongObj || currentSongObj.isLocal) {
                                    toast.info('Local studio tracks cannot be liked online.');
                                    return;
                                  }
                                  handleSongLike(
                                    currentSongObj,
                                    !isLiked,
                                    isLiked ? Math.max(0, curCount - 1) : curCount + 1
                                  );
                                }}
                                aria-label={isLiked ? 'Unlike song' : 'Like song'}
                                title={isLiked ? 'Liked' : 'Like song'}
                                className="h-10 sm:h-11 px-3.5 rounded-l-[6px] rounded-r-full bg-white text-[#120408] hover:brightness-95 active:scale-95 transition-all flex items-center justify-center gap-1 shadow-[0_6px_18px_rgba(0,0,0,0.3)] cursor-pointer"
                              >
                                <Heart
                                  className={`w-[18px] h-[18px] transition-transform ${
                                    isLiked ? 'text-rose-600 fill-rose-600 scale-110' : 'text-[#120408]'
                                  }`}
                                />
                              </button>
                            );
                          })()}
                        </div>
                      </div>
                    </div>

                    {/* Row 2: Android Material-3 Moving Wavy Slider + Vertical Bar Thumb */}
                    <div className="w-full py-0.5">
                      <WavyScrubber
                        currentTime={currentTime}
                        duration={duration}
                        isPlaying={isPlaying}
                        showTimes
                        accentColor="rgba(255, 255, 255, 0.94)"
                        onSeek={(ratio) => {
                          if (duration && audioRef.current) {
                            const newTime = ratio * duration;
                            audioRef.current.currentTime = newTime;
                            setCurrentTime(newTime);
                          }
                        }}
                      />
                    </div>

                    {/* Row 3: Exact Playback Trio (Dark Glass Squircle Prev | White Scalloped Rosette Play/Pause | Squircle Next) */}
                    <div className="flex items-center justify-center gap-4 sm:gap-6 py-1">
                      <button
                        type="button"
                        onClick={skipBackward}
                        aria-label="Previous track"
                        className="w-[78px] h-[58px] sm:w-[96px] sm:h-[68px] rounded-[20px] sm:rounded-[22px] bg-white/[0.12] hover:bg-white/[0.2] active:scale-95 backdrop-blur-xl border border-white/10 flex items-center justify-center text-white transition-all shadow-[0_8px_24px_rgba(0,0,0,0.28)] cursor-pointer"
                      >
                        <SkipBack className="w-6 h-6 sm:w-7 sm:h-7 fill-current" />
                      </button>

                      <button
                        type="button"
                        onClick={togglePlayback}
                        aria-label={isBuffering ? 'Loading track' : isPlaying ? 'Pause' : 'Play'}
                        className="relative w-[72px] h-[72px] sm:w-[82px] sm:h-[82px] hover:scale-105 active:scale-95 transition-transform flex items-center justify-center shrink-0 cursor-pointer"
                      >
                        <ScallopedRosetteSvg
                          size="100%"
                          className={`text-white drop-shadow-[0_10px_28px_rgba(255,255,255,0.22)] ${
                            isPlaying ? 'animate-[spin_14s_linear_infinite]' : ''
                          }`}
                        />
                        <span className="absolute inset-0 flex items-center justify-center text-[#120408]">
                          {isBuffering ? (
                            <RotateCcw className="w-7 h-7 animate-spin text-rose-600" />
                          ) : isPlaying ? (
                            <svg width="26" height="26" viewBox="0 0 24 24" fill="currentColor"><path d="M6 4h4v16H6V4zm8 0h4v16h-4V4z"/></svg>
                          ) : (
                            <svg width="26" height="26" viewBox="0 0 24 24" fill="currentColor" className="ml-1"><path d="M8 5v14l11-7z"/></svg>
                          )}
                        </span>
                      </button>

                      <button
                        type="button"
                        onClick={skipForward}
                        aria-label="Next track"
                        className="w-[78px] h-[58px] sm:w-[96px] sm:h-[68px] rounded-[20px] sm:rounded-[22px] bg-white/[0.12] hover:bg-white/[0.2] active:scale-95 backdrop-blur-xl border border-white/10 flex items-center justify-center text-white transition-all shadow-[0_8px_24px_rgba(0,0,0,0.28)] cursor-pointer"
                      >
                        <SkipForward className="w-6 h-6 sm:w-7 sm:h-7 fill-current" />
                      </button>
                    </div>

                    {audioError && currentSongObj && (
                      <div className="flex items-center justify-between gap-3 px-4 py-2.5 rounded-2xl bg-red-600/20 border border-red-500/35 text-xs text-rose-200">
                        <span className="truncate">{audioError}</span>
                        <button
                          type="button"
                          onClick={() => playSong(currentSongObj)}
                          className="px-3 py-1 rounded-full bg-red-600 hover:bg-red-500 text-white font-bold shrink-0 inline-flex items-center gap-1.5"
                        >
                          <RotateCcw className="w-3.5 h-3.5" />
                          Retry
                        </button>
                      </div>
                    )}

                    {/* Row 4: Exact Bottom Segmented Utility Toolbar + Detached White More Circle */}
                    <div className="flex items-center justify-between gap-3 pt-1 relative">
                      <div className="inline-flex items-center rounded-[14px] border border-white/25 bg-black/25 backdrop-blur-xl p-1 gap-1 shadow-lg">
                        <button
                          type="button"
                          onClick={() => {
                            setIsPlayerMoreOpen(false);
                            setIsPlayerQueueOpen((prev) => !prev);
                          }}
                          aria-label="Toggle queue"
                          title="Up Next Queue"
                          className={`w-10 h-10 sm:w-11 sm:h-10 rounded-[10px] flex items-center justify-center transition-all cursor-pointer ${
                            isPlayerQueueOpen
                              ? 'bg-white text-[#120408] shadow-sm'
                              : 'text-white/85 hover:bg-white/10 hover:text-white'
                          }`}
                        >
                          <ListMusic className="w-[18px] h-[18px]" />
                        </button>

                        <button
                          type="button"
                          onClick={cycleSleepTimer}
                          aria-label="Sleep timer"
                          title={sleepMinutes ? `Sleep timer: ${sleepMinutes} min` : 'Sleep timer'}
                          className={`relative w-10 h-10 sm:w-11 sm:h-10 rounded-[10px] flex items-center justify-center transition-all cursor-pointer ${
                            sleepMinutes
                              ? 'bg-white text-[#120408] shadow-sm'
                              : 'text-white/85 hover:bg-white/10 hover:text-white'
                          }`}
                        >
                          <Moon className="w-[18px] h-[18px]" />
                          {sleepMinutes && (
                            <span className="absolute -top-1 -right-1 px-1 rounded-full bg-rose-600 text-[9px] font-bold text-white leading-tight">
                              {sleepMinutes}
                            </span>
                          )}
                        </button>

                        <button
                          type="button"
                          onClick={() => {
                            setIsPlayerMoreOpen(false);
                            const nextMode = playerViewMode === 'lyrics' ? 'visualizer' : 'lyrics';
                            setPlayerViewMode(nextMode);
                          }}
                          aria-label="Toggle synced lyrics"
                          title="Synced Lyrics"
                          className={`w-10 h-10 sm:w-11 sm:h-10 rounded-[10px] flex items-center justify-center transition-all cursor-pointer ${
                            playerViewMode === 'lyrics'
                              ? 'bg-white text-[#120408] shadow-sm'
                              : 'text-white/85 hover:bg-white/10 hover:text-white'
                          }`}
                        >
                          <FileText className="w-[18px] h-[18px]" />
                        </button>

                        <button
                          type="button"
                          onClick={() => setIsShuffle(!isShuffle)}
                          aria-label="Toggle shuffle"
                          title="Shuffle"
                          className={`w-10 h-10 sm:w-11 sm:h-10 rounded-[10px] flex items-center justify-center transition-all cursor-pointer ${
                            isShuffle
                              ? 'bg-white text-[#120408] shadow-sm'
                              : 'text-white/85 hover:bg-white/10 hover:text-white'
                          }`}
                        >
                          <Shuffle className="w-[18px] h-[18px]" />
                        </button>

                        <button
                          type="button"
                          onClick={() => setIsRepeat(!isRepeat)}
                          aria-label="Toggle repeat"
                          title="Repeat"
                          className={`w-10 h-10 sm:w-11 sm:h-10 rounded-[10px] flex items-center justify-center transition-all cursor-pointer ${
                            isRepeat
                              ? 'bg-white text-[#120408] shadow-sm'
                              : 'text-white/85 hover:bg-white/10 hover:text-white'
                          }`}
                        >
                          <Repeat className="w-[18px] h-[18px]" />
                        </button>
                      </div>

                      <button
                        type="button"
                        onClick={() => setIsPlayerMoreOpen((prev) => !prev)}
                        aria-label="More studio options"
                        title="8D Audio, Themes & Speed"
                        className="w-11 h-11 rounded-full bg-white text-[#120408] hover:scale-105 active:scale-95 transition-transform flex items-center justify-center shadow-[0_8px_24px_rgba(0,0,0,0.35)] shrink-0 cursor-pointer"
                      >
                        <MoreVertical className="w-5 h-5" />
                      </button>

                      {/* Studio Controls Popover Menu (8D Audio / Theme / Speed / Sound / Details) */}
                      <AnimatePresence>
                        {isPlayerMoreOpen && (
                          <motion.div
                            initial={{ opacity: 0, y: 10, scale: 0.96 }}
                            animate={{ opacity: 1, y: 0, scale: 1 }}
                            exit={{ opacity: 0, y: 8, scale: 0.96 }}
                            transition={{ duration: 0.18 }}
                            className="absolute right-0 bottom-14 w-72 sm:w-80 rounded-3xl bg-[#150409]/95 backdrop-blur-2xl border border-white/15 shadow-[0_20px_56px_rgba(0,0,0,0.75)] p-4 z-50 space-y-3"
                          >
                            <div className="flex items-center justify-between border-b border-white/10 pb-2">
                              <span className="text-xs font-bold uppercase tracking-wider text-white/80">Studio Controls</span>
                              <button
                                type="button"
                                onClick={() => setIsPlayerMoreOpen(false)}
                                className="text-white/55 hover:text-white"
                              >
                                <X className="w-4 h-4" />
                              </button>
                            </div>

                            <div className="grid grid-cols-3 gap-2">
                              <button
                                type="button"
                                onClick={toggleMute}
                                className={`px-2.5 py-2 rounded-xl text-[11px] font-bold flex flex-col items-center gap-1 border transition-colors ${
                                  isMuted
                                    ? 'bg-red-600/80 border-red-400/50 text-white'
                                    : 'bg-white/[0.06] border-white/10 text-white/80 hover:bg-white/[0.12]'
                                }`}
                              >
                                {isMuted ? <VolumeX className="w-4 h-4" /> : <Volume2 className="w-4 h-4" />}
                                <span>{isMuted ? 'Muted' : 'Sound'}</span>
                              </button>

                              <button
                                type="button"
                                onClick={() => setIs8DMode(!is8DMode)}
                                className={`px-2.5 py-2 rounded-xl text-[11px] font-bold flex flex-col items-center gap-1 border transition-colors ${
                                  is8DMode
                                    ? 'bg-gradient-to-r from-red-600 to-rose-500 border-rose-400/50 text-white'
                                    : 'bg-white/[0.06] border-white/10 text-white/80 hover:bg-white/[0.12]'
                                }`}
                              >
                                <Headphones className="w-4 h-4" />
                                <span>8D {is8DMode ? 'ON' : 'OFF'}</span>
                              </button>

                              <button
                                type="button"
                                onClick={cyclePlaybackRate}
                                className="px-2.5 py-2 rounded-xl text-[11px] font-bold flex flex-col items-center gap-1 border bg-white/[0.06] border-white/10 text-white/80 hover:bg-white/[0.12] transition-colors"
                              >
                                <Gauge className="w-4 h-4" />
                                <span>{playbackRate}x</span>
                              </button>
                            </div>

                            <div className="space-y-1.5">
                              <span className="text-[10px] font-semibold uppercase tracking-wider text-white/50">Dynamic Palette</span>
                              <div className="grid grid-cols-6 gap-1 bg-white/[0.05] border border-white/10 p-1 rounded-xl">
                                {DYNAMIC_PALETTE_OPTIONS.map((opt) => (
                                  <button
                                    key={opt.id}
                                    type="button"
                                    onClick={() => {
                                      setDynamicPalette(opt.id);
                                      try {
                                        localStorage.setItem('rhythmx_dynamic_palette', opt.id);
                                      } catch {}
                                    }}
                                    className={`py-1.5 rounded-lg text-[9.5px] font-bold uppercase transition-all ${
                                      dynamicPalette === opt.id
                                        ? 'bg-white text-black shadow'
                                        : 'text-white/60 hover:text-white'
                                    }`}
                                  >
                                    {opt.label}
                                  </button>
                                ))}
                              </div>
                            </div>

                            <div className="space-y-1.5">
                              <span className="text-[10px] font-semibold uppercase tracking-wider text-white/50">Visualizer Theme</span>
                              <div className="grid grid-cols-4 gap-1 bg-white/[0.05] border border-white/10 p-1 rounded-xl">
                                {(['neon', 'synthwave', 'matrix', 'ocean'] as const).map((t) => (
                                  <button
                                    key={t}
                                    type="button"
                                    onClick={() => setTheme(t)}
                                    className={`py-1.5 rounded-lg text-[10px] font-bold uppercase transition-all ${
                                      theme === t ? 'bg-white text-black shadow' : 'text-white/60 hover:text-white'
                                    }`}
                                  >
                                    {t}
                                  </button>
                                ))}
                              </div>
                            </div>

                            <div className="flex items-center gap-2 pt-1">
                              {currentSongObj && (
                                <button
                                  type="button"
                                  onClick={() => {
                                    addToQueue(currentSongObj);
                                    setIsPlayerMoreOpen(false);
                                  }}
                                  className="flex-1 py-2 rounded-xl bg-white/[0.08] hover:bg-white/[0.15] border border-white/10 text-xs font-semibold text-white"
                                >
                                  + Add to Queue
                                </button>
                              )}
                              <button
                                type="button"
                                onClick={() => {
                                  setIsPlayerMoreOpen(false);
                                  detailsSectionRef.current?.scrollIntoView({ behavior: 'smooth' });
                                }}
                                className="flex-1 py-2 rounded-xl bg-white/[0.08] hover:bg-white/[0.15] border border-white/10 text-xs font-semibold text-rose-200 flex items-center justify-center gap-1"
                              >
                                <span>Song Info</span>
                                <ArrowDown className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          </motion.div>
                        )}
                      </AnimatePresence>
                    </div>

                    {/* Expandable Queue Drawer */}
                    {(isPlayerQueueOpen || playQueue.length > 0) && isPlayerQueueOpen && (
                      <div className="pt-3 border-t border-white/10 space-y-2">
                        <div className="flex items-center justify-between text-xs text-white/75">
                          <span className="font-semibold flex items-center gap-1.5">
                            <ListMusic className="w-3.5 h-3.5 text-rose-300" />
                            Up Next ({playQueue.length})
                          </span>
                          {playQueue.length > 0 && (
                            <button
                              type="button"
                              onClick={() => setPlayQueue([])}
                              className="text-[11px] text-white/55 hover:text-white transition-colors"
                            >
                              Clear Queue
                            </button>
                          )}
                        </div>
                        {playQueue.length > 0 ? (
                          <div className="flex gap-2 overflow-x-auto pb-1 hide-scrollbar">
                            {playQueue.map((queuedSong, qIdx) => (
                              <div
                                key={`q-${queuedSong.id || qIdx}-${qIdx}`}
                                onClick={() => {
                                  setPlayQueue((prev) => prev.filter((_, i) => i !== qIdx));
                                  playSong(queuedSong);
                                }}
                                className="shrink-0 flex items-center gap-2 px-3 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/10 cursor-pointer text-xs text-white max-w-[200px]"
                              >
                                <span className="truncate font-medium">{queuedSong.title}</span>
                                <button
                                  type="button"
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    removeFromQueue(qIdx);
                                  }}
                                  aria-label={`Remove ${queuedSong.title} from queue`}
                                  className="text-white/45 hover:text-rose-300 shrink-0"
                                >
                                  <X className="w-3 h-3" />
                                </button>
                              </div>
                            ))}
                          </div>
                        ) : (
                          <p className="text-xs text-white/50">Queue is empty. Tap + Add to Queue from the options menu to stack tracks.</p>
                        )}
                      </div>
                    )}
                  </div>
                </div>
              </div>

        {/* SCROLLABLE BELOW CARDS SECTION: MATTE-GLASS SONG & ARTIST BENTO */}
        {isPlayerExpanded && (
          <div
            ref={detailsSectionRef}
            className="w-full max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-8 flex flex-col gap-6 relative z-20 pb-32"
          >
            {/* 1. SONG SPECS & QUICK ACTIONS MATTE-GLASS STRIP */}
            {!isLyricsExpanded && (
              <div className="rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 p-5 sm:p-6 shadow-[0_20px_50px_rgba(0,0,0,0.45)] flex flex-col gap-4">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="flex items-center gap-2.5">
                    <span className="w-8 h-8 rounded-xl bg-rose-500/20 border border-rose-400/30 flex items-center justify-center text-rose-300">
                      <Music2 className="w-4 h-4" />
                    </span>
                    <div>
                      <h3 className="text-sm sm:text-base font-bold text-white leading-tight">Track Details &amp; Audio Profile</h3>
                      <p className="text-[11px] text-white/55">
                        {isFetchingInsights ? 'Fetching live discography & artist data...' : 'Synced live from RhythmX & global music metadata'}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    {currentSongObj && (
                      <button
                        type="button"
                        onClick={() => addToQueue(currentSongObj)}
                        className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 text-xs font-semibold text-white flex items-center gap-1.5 transition-colors"
                      >
                        <ListMusic className="w-3.5 h-3.5 text-rose-300" />
                        <span>+ Queue</span>
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => {
                        if (partyId) {
                          startParty();
                        } else if (typeof window !== 'undefined') {
                          navigator.clipboard?.writeText(window.location.href).catch(() => {});
                          toast.success('Player link copied to share!');
                        }
                      }}
                      className="px-3.5 py-1.5 rounded-full bg-gradient-to-r from-red-600/80 to-rose-500/80 hover:brightness-110 border border-rose-400/30 text-xs font-bold text-white flex items-center gap-1.5 transition-all"
                    >
                      <Share2 className="w-3.5 h-3.5" />
                      <span>{partyId ? 'Invite Room' : 'Share Track'}</span>
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2.5">
                  {[
                    {
                      icon: User,
                      label: 'Artist',
                      value: resolvedArtistName,
                    },
                    {
                      icon: Disc3,
                      label: 'Album / Release',
                      value: trackInsights?.albumName || currentSongObj?.album || 'RhythmX Single',
                    },
                    {
                      icon: Sparkles,
                      label: 'Genre / Mood',
                      value: trackInsights?.genre || currentSongObj?.mood || 'Featured Mix',
                    },
                    {
                      icon: Calendar,
                      label: 'Year • Length',
                      value: trackInsights?.releaseYear
                        ? `${trackInsights.releaseYear} • ${formatTime(duration)}`
                        : formatTime(duration) || 'Studio Master',
                    },
                    {
                      icon: Globe2,
                      label: 'Language',
                      value: currentSongObj?.language && currentSongObj.language !== 'Unknown' ? currentSongObj.language : 'Global',
                    },
                    {
                      icon: Radio,
                      label: 'Sound Engine',
                      value: is8DMode ? `8D Spatial • ${playbackRate}x` : `4096-FFT • ${playbackRate}x`,
                    },
                  ].map(({ icon: Icon, label, value }) => (
                    <div
                      key={label}
                      className="rounded-2xl bg-black/25 border border-white/10 px-3.5 py-2.5 flex flex-col gap-1 min-w-0"
                    >
                      <div className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-wider text-white/45">
                        <Icon className="w-3 h-3 text-rose-400 shrink-0" />
                        <span className="truncate">{label}</span>
                      </div>
                      <p className="text-xs sm:text-[13px] font-bold text-white truncate" title={value}>
                        {value}
                      </p>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* 2. BENTO GRID: LYRICS STUDIO & ABOUT THE ARTIST */}
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
              {/* SYNCED LYRICS CARD */}
              <div className={isLyricsExpanded ? 'lg:col-span-12' : 'lg:col-span-7 flex flex-col'}>
                {lyrics.length > 0 ? (
                  <div
                    className={`relative rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 shadow-[0_24px_60px_rgba(0,0,0,0.5)] overflow-hidden transition-all duration-500 flex-1 flex flex-col ${
                      isLyricsExpanded ? 'min-h-[80vh] p-6 sm:p-10 md:p-12' : 'p-6 max-h-[440px]'
                    }`}
                  >
                    <div
                      className="pointer-events-none absolute -top-24 -right-24 w-72 h-72 rounded-full blur-3xl opacity-35"
                      style={{ backgroundColor: dynamicThemeColors.accentCss }}
                    />
                    <div className="flex flex-wrap justify-between items-center gap-3 mb-5 relative z-10 shrink-0">
                      <div className="flex items-center gap-2.5">
                        <span className="w-2.5 h-2.5 rounded-full bg-rose-400 animate-pulse shadow-[0_0_10px_#fb7185]" />
                        <h3 className="text-white font-bold text-lg sm:text-xl">Synced Lyrics</h3>
                        <span className="px-2.5 py-0.5 rounded-full bg-white/10 text-[11px] font-semibold text-white/70 tabular-nums">
                          {lyrics.length} lines
                        </span>
                      </div>
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => {
                            const text = lyrics.map((l) => l.text).join('\n');
                            navigator.clipboard?.writeText(text).catch(() => {});
                            toast.success('Lyrics copied to clipboard!');
                          }}
                          className="text-white/80 hover:text-white px-3 py-1.5 rounded-full text-xs font-semibold bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 transition-colors flex items-center gap-1.5"
                        >
                          <Copy className="w-3.5 h-3.5" />
                          <span className="hidden sm:inline">Copy</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            const text = lyrics.map((l) => l.text).join('\n');
                            const blob = new Blob([text], { type: 'text/plain' });
                            const url = URL.createObjectURL(blob);
                            const a = document.createElement('a');
                            a.href = url;
                            a.download = `${currentTrack.replace('~/', '').trim()} - Lyrics.txt`;
                            a.click();
                            URL.revokeObjectURL(url);
                          }}
                          className="text-white/80 hover:text-white px-3 py-1.5 rounded-full text-xs font-semibold bg-white/[0.08] hover:bg-white/[0.15] border border-white/15 transition-colors flex items-center gap-1.5"
                        >
                          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path><polyline points="7 10 12 15 17 10"></polyline><line x1="12" y1="15" x2="12" y2="3"></line></svg>
                          <span className="hidden sm:inline">Save .txt</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => setIsLyricsExpanded(!isLyricsExpanded)}
                          className="bg-white text-black px-4 py-1.5 rounded-full text-xs font-bold hover:scale-105 transition-transform"
                        >
                          {isLyricsExpanded ? 'Close' : 'Show full'}
                        </button>
                      </div>
                    </div>

                    <div
                      className={`flex flex-col gap-3 relative z-10 overflow-y-auto pr-2 hide-scrollbar ${
                        isLyricsExpanded ? 'max-h-[64vh]' : 'max-h-[320px]'
                      }`}
                      id="lyrics-container"
                    >
                      {lyrics.map((line, i) => {
                        const isActive = i === currentLyricIndex;
                        const isPast = i < currentLyricIndex;
                        return (
                          <button
                            type="button"
                            key={i}
                            id={`lyric-${i}`}
                            onClick={() => {
                              if (audioRef.current) {
                                audioRef.current.currentTime = line.time;
                                setCurrentTime(line.time);
                              }
                            }}
                            className={`text-left font-bold transition-all duration-300 cursor-pointer flex items-baseline gap-3 group ${
                              isLyricsExpanded ? 'text-2xl sm:text-3xl md:text-4xl py-1.5' : 'text-base sm:text-lg py-0.5'
                            } ${
                              isActive
                                ? 'text-white scale-[1.02] origin-left drop-shadow-[0_0_16px_rgba(255,77,109,0.5)]'
                                : isPast
                                  ? 'text-white/55 hover:text-white/90'
                                  : 'text-white/40 hover:text-white/85'
                            }`}
                          >
                            <span className={`text-[10px] font-mono tabular-nums shrink-0 ${isActive ? 'text-rose-400' : 'text-white/25 group-hover:text-white/55'}`}>
                              {formatTime(line.time)}
                            </span>
                            <span>{line.text || '♪'}</span>
                          </button>
                        );
                      })}
                    </div>
                  </div>
                ) : (
                  <div className="rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 p-8 shadow-[0_24px_60px_rgba(0,0,0,0.45)] flex-1 flex flex-col items-center justify-center text-center min-h-[260px] relative overflow-hidden">
                    <div
                      className="pointer-events-none absolute -top-16 -right-16 w-56 h-56 rounded-full blur-3xl opacity-25"
                      style={{ backgroundColor: dynamicThemeColors.accentCss }}
                    />
                    <Sparkles className="w-8 h-8 text-rose-400/70 mb-3" />
                    <h3 className="text-white font-bold text-lg mb-1.5">Lyrics</h3>
                    <p className="text-white/55 text-sm max-w-xs">
                      {isFetchingLyrics
                        ? 'Searching live synced lyrics...'
                        : 'No timed lyrics found for this track yet — enjoy the real-time spectrum visualizer above.'}
                    </p>
                  </div>
                )}
              </div>

              {/* ABOUT THE ARTIST FROSTED CARD */}
              {!isLyricsExpanded && (
                <div className="lg:col-span-5 rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 overflow-hidden shadow-[0_24px_60px_rgba(0,0,0,0.5)] flex flex-col">
                  <div className="relative h-52 sm:h-56 overflow-hidden shrink-0">
                    <div className="absolute inset-0 bg-gradient-to-br from-rose-900/50 via-[#2a030d] to-black flex items-center justify-center">
                      <Headphones className="w-14 h-14 text-white/25" />
                    </div>
                    {(trackInsights?.artistThumbnail || albumArtUrl) && (
                      <>
                        <img
                          src={trackInsights?.artistThumbnail || albumArtUrl || ''}
                          alt=""
                          onError={(e) => { (e.currentTarget as HTMLImageElement).style.display = 'none'; }}
                          className="absolute inset-0 w-full h-full object-cover blur-lg scale-110 brightness-50"
                        />
                        <img
                          src={trackInsights?.artistThumbnail || albumArtUrl || ''}
                          alt={resolvedArtistName}
                          onError={(e) => { (e.currentTarget as HTMLImageElement).style.display = 'none'; }}
                          className="relative z-10 w-full h-full object-cover object-top"
                        />
                      </>
                    )}
                    <div className="absolute inset-0 bg-gradient-to-t from-[#120105] via-black/25 to-transparent z-10" />
                    <div className="absolute top-3.5 left-4 z-20 flex items-center gap-2">
                      <span className="px-3 py-1 rounded-full bg-black/50 backdrop-blur-md border border-white/15 text-[11px] font-bold text-white">
                        About the artist
                      </span>
                      {trackInsights?.country && (
                        <span className="px-2.5 py-1 rounded-full bg-rose-500/25 backdrop-blur-md border border-rose-400/30 text-[10px] font-bold text-rose-100">
                          {trackInsights.country}
                        </span>
                      )}
                    </div>
                  </div>

                  <div className="p-5 sm:p-6 flex-1 flex flex-col justify-between gap-4">
                    <div>
                      <div className="flex items-start justify-between gap-3 mb-3">
                        <div className="min-w-0">
                          <p className="text-rose-300/85 text-[11px] font-bold uppercase tracking-wider mb-1">
                            {trackInsights?.genre ? `${trackInsights.genre} Artist` : 'RhythmX Featured Artist'}
                          </p>
                          <h3 className="text-white font-black text-xl sm:text-2xl flex items-center gap-2 truncate">
                            <span className="truncate">{resolvedArtistName}</span>
                            <span className="bg-gradient-to-br from-rose-500 to-red-600 text-white w-5 h-5 flex items-center justify-center rounded-full text-[10px] shrink-0 shadow-[0_0_12px_rgba(244,63,94,0.6)]">
                              ✓
                            </span>
                          </h3>
                          <p className="text-white/60 text-xs mt-0.5">
                            {artistCatalogTracks.length + 1} {artistCatalogTracks.length === 0 ? 'track' : 'tracks'} in RhythmX library
                            {trackInsights?.albumName ? ` • ${trackInsights.albumName}` : ''}
                          </p>
                        </div>

                        {resolvedArtistName !== 'RhythmX' && (
                          <button
                            type="button"
                            onClick={() => toggleFollowArtist(resolvedArtistName)}
                            className={`rounded-full px-4 py-1.5 text-xs font-bold transition-all border shrink-0 cursor-pointer ${
                              followedArtists.includes(resolvedArtistName)
                                ? 'bg-red-600/25 border-red-400/60 text-rose-100 hover:bg-red-600/35'
                                : 'bg-white/10 border-white/25 text-white hover:bg-white hover:text-black'
                            }`}
                          >
                            {followedArtists.includes(resolvedArtistName) ? 'Following' : 'Follow'}
                          </button>
                        )}
                      </div>

                      <p className={`text-white/75 text-xs sm:text-[13px] leading-relaxed ${isArtistBioExpanded ? '' : 'line-clamp-4'}`}>
                        {trackInsights?.artistBio ||
                          (isFetchingInsights
                            ? 'Loading artist profile & discography highlights...'
                            : `${resolvedArtistName} brings expressive soundscapes to RhythmX${currentSongObj?.language ? ` in ${currentSongObj.language}` : ''}. Follow to keep track of their releases and play their catalog seamlessly.`)}
                      </p>
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-2 pt-3 border-t border-white/10">
                      <div className="flex items-center gap-2">
                        {trackInsights?.artistBio && trackInsights.artistBio.length > 180 && (
                          <button
                            type="button"
                            onClick={() => setIsArtistBioExpanded((prev) => !prev)}
                            className="text-xs font-bold text-rose-300 hover:text-rose-200 transition-colors cursor-pointer"
                          >
                            {isArtistBioExpanded ? 'Show less' : 'Read full bio'}
                          </button>
                        )}
                        {trackInsights?.wikiUrl && (
                          <a
                            href={trackInsights.wikiUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="text-xs font-semibold text-white/60 hover:text-white inline-flex items-center gap-1 transition-colors"
                          >
                            <span>Wikipedia</span>
                            <ExternalLink className="w-3 h-3" />
                          </a>
                        )}
                      </div>
                      <button
                        type="button"
                        onClick={() => {
                          setIsPlayerExpanded(false);
                          setActiveTab('search');
                          setSearchQuery(resolvedArtistName === 'RhythmX' ? '' : resolvedArtistName);
                          mainScrollRef.current?.scrollTo({ top: 0, behavior: 'smooth' });
                        }}
                        className="text-xs font-bold text-white/80 hover:text-white inline-flex items-center gap-1 cursor-pointer"
                      >
                        <span>Filter library</span>
                        <ChevronRight className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                </div>
              )}
            </div>

            {/* 3. MORE BY ARTIST & SIMILAR TRACKS INTERACTIVE DECK */}
            {!isLyricsExpanded && (
              <div className="rounded-3xl bg-white/[0.06] backdrop-blur-2xl border border-white/15 p-5 sm:p-6 shadow-[0_24px_60px_rgba(0,0,0,0.45)] flex flex-col gap-5">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h3 className="text-white font-bold text-base sm:text-lg">
                      {artistCatalogTracks.length > 0
                        ? `More by ${resolvedArtistName} & Similar Vibes`
                        : `Similar to ${currentTrack.replace('~/', '').trim()}`}
                    </h3>
                    <p className="text-xs text-white/55">
                      Tap any track to switch instantly or queue it into Up Next
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setIsPlayerExpanded(false);
                        setActiveTab('search');
                        setSearchQuery(resolvedArtistName === 'RhythmX' ? '' : resolvedArtistName);
                        mainScrollRef.current?.scrollTo({ top: 0, behavior: 'smooth' });
                      }}
                      className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] border border-white/15 text-xs font-semibold text-white transition-colors"
                    >
                      Search Artist
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setIsPlayerExpanded(false);
                        setActiveTab('search');
                        setSearchQuery(currentSongObj?.mood && currentSongObj.mood !== 'Auto' ? currentSongObj.mood : (currentSongObj?.language || ''));
                        mainScrollRef.current?.scrollTo({ top: 0, behavior: 'smooth' });
                      }}
                      className="px-3.5 py-1.5 rounded-full bg-rose-500/20 hover:bg-rose-500/35 border border-rose-400/35 text-xs font-bold text-rose-100 transition-colors"
                    >
                      Explore {currentSongObj?.mood && currentSongObj.mood !== 'Auto' ? currentSongObj.mood : (currentSongObj?.language || 'Mix')}
                    </button>
                  </div>
                </div>

                {(() => {
                  const combinedRecommendations = [...artistCatalogTracks, ...relatedMixTracks].slice(0, 6);
                  if (combinedRecommendations.length === 0) {
                    return (
                      <p className="text-xs text-white/45 py-2">
                        Explore the Home or Search tabs to queue more songs into your session.
                      </p>
                    );
                  }
                  return (
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                      {combinedRecommendations.map((item, idx) => (
                        <div
                          key={`rec-${item.id || item._id || idx}`}
                          onClick={() => playSong(item)}
                          className="group rounded-2xl bg-black/25 hover:bg-white/[0.1] border border-white/10 p-3 flex items-center gap-3 cursor-pointer transition-all"
                        >
                          <div className="w-12 h-12 rounded-xl overflow-hidden bg-white/5 border border-white/10 relative shrink-0">
                            <GridAlbumArt song={item} />
                          </div>
                          <div className="flex-1 min-w-0">
                            <p className="text-xs sm:text-sm font-bold text-white truncate group-hover:text-rose-200 transition-colors">
                              {item.title}
                            </p>
                            <p className="text-[11px] text-white/55 truncate">
                              {getSongSubtitle(item)}
                            </p>
                          </div>
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              addToQueue(item);
                            }}
                            title={`Queue ${item.title}`}
                            aria-label={`Queue ${item.title}`}
                            className="px-2.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-rose-500/35 border border-white/15 text-[10px] font-bold text-white/85 hover:text-white shrink-0 transition-colors"
                          >
                            + Queue
                          </button>
                        </div>
                      ))}
                    </div>
                  );
                })()}
              </div>
            )}

          </div>
        )}
            </div>
          </motion.div>
        )}
      </AnimatePresence>
      
      {/* Modals & Audio Element */}

      {/* Party Sync Modal */}
      <AnimatePresence>
        {isPartyModalOpen && (
          <div
            className="fixed inset-0 z-[100] flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
            onClick={() => setIsPartyModalOpen(false)}
          >
            <motion.div
              initial={{ opacity: 0, scale: 0.92, y: 12 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.92, y: 12 }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-md rounded-3xl bg-[#1a0207]/95 backdrop-blur-2xl border border-white/15 p-6 shadow-[0_20px_60px_rgba(0,0,0,0.6)] text-white space-y-5"
            >
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-full bg-red-600/20 border border-red-500/30 flex items-center justify-center text-red-400">
                    <Users className="w-5 h-5" />
                  </div>
                  <div>
                    <h3 className="text-lg font-bold">Party Sync</h3>
                    <p className="text-xs text-white/60">Listen in real-time sync with friends</p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setIsPartyModalOpen(false)}
                  className="p-2 rounded-full bg-white/5 hover:bg-white/15 text-white/70 hover:text-white transition-colors"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              {partyId ? (
                <div className="space-y-4">
                  <div className="flex items-center justify-between gap-2 p-1 rounded-full bg-black/40 border border-white/10">
                    {[
                      { id: 'controls' as const, label: 'Sync Controls' },
                      { id: 'chat' as const, label: `Room Chat (${partyChatMessages.length})` },
                    ].map((t) => {
                      const active = partyModalTab === t.id;
                      return (
                        <button
                          key={t.id}
                          type="button"
                          onClick={() => setPartyModalTab(t.id)}
                          className={`relative flex-1 py-1.5 rounded-full text-xs font-bold transition-colors cursor-pointer ${
                            active ? 'text-white' : 'text-white/55 hover:text-white'
                          }`}
                        >
                          {active && (
                            <motion.span
                              layoutId="party-modal-tab"
                              transition={{ type: 'spring', stiffness: 360, damping: 28 }}
                              className="absolute inset-0 rounded-full bg-gradient-to-r from-red-600 to-rose-500"
                            />
                          )}
                          <span className="relative z-10">{t.label}</span>
                        </button>
                      );
                    })}
                  </div>

                  {partyModalTab === 'chat' ? (
                    <LiveChatPanel
                      mode="party"
                      user={user}
                      partyMessages={partyChatMessages}
                      onSendPartyMessage={handleSendPartyChat}
                    />
                  ) : (
                    <>
                      <div className="p-4 rounded-2xl bg-white/[0.06] border border-white/10 space-y-2">
                        <div className="flex items-center justify-between text-xs text-white/60">
                          <span>Status</span>
                          <span className="text-emerald-400 font-semibold">{isHost ? 'Hosting Live' : 'Joined Party'}</span>
                        </div>
                        <div className="text-xs font-mono text-white/80 truncate">Room: {partyId}</div>
                      </div>

                      {!isHost && !hasJoinedMobile && (
                        <button
                          type="button"
                          onClick={() => setHasJoinedMobile(true)}
                          className="w-full py-3 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-white font-semibold text-sm shadow-lg"
                        >
                          Enable Live Audio Sync
                        </button>
                      )}

                      {!isHost && (
                        <div className="space-y-1.5">
                          <div className="flex justify-between text-xs text-white/60">
                            <span>Sync Offset Calibration</span>
                            <span>{syncOffset >= 0 ? `+${syncOffset.toFixed(2)}s` : `${syncOffset.toFixed(2)}s`}</span>
                          </div>
                          <input
                            type="range"
                            min="-1"
                            max="1"
                            step="0.05"
                            value={syncOffset}
                            onChange={(e) => setSyncOffset(parseFloat(e.target.value))}
                            className="w-full accent-red-500"
                          />
                        </div>
                      )}

                      <div>
                        <p className="text-xs text-white/60 mb-2">Send Live Reaction</p>
                        <div className="flex gap-2 justify-between">
                          {['🔥', '❤️', '🎉', '⚡', '🎧'].map((emoji) => (
                            <button
                              key={emoji}
                              type="button"
                              onClick={() => handleSendReaction(emoji)}
                              className="flex-1 py-2.5 rounded-xl bg-white/[0.07] hover:bg-white/[0.15] border border-white/10 text-xl transition-transform active:scale-90"
                            >
                              {emoji}
                            </button>
                          ))}
                        </div>
                      </div>

                      <div className="flex gap-2.5">
                        <button
                          type="button"
                          onClick={() => startParty()}
                          className="flex-1 py-3 rounded-full bg-white/10 hover:bg-white/20 border border-white/15 text-white font-semibold text-sm flex items-center justify-center gap-2 transition-colors"
                        >
                          <Share2 className="w-4 h-4" />
                          Copy Invite
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setPartyChatMessages([]);
                            setPartyModalTab('controls');
                            leaveOrEndParty(true);
                          }}
                          className="px-4 py-3 rounded-full bg-red-600/20 hover:bg-red-600/35 border border-red-500/35 text-rose-200 font-semibold text-sm transition-colors"
                        >
                          {isHost ? 'End Party' : 'Leave'}
                        </button>
                      </div>
                    </>
                  )}
                </div>
              ) : (
                <div className="space-y-4">
                  <button
                    type="button"
                    onClick={async () => {
                      await startParty();
                    }}
                    className="w-full py-3.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white font-bold text-sm shadow-[0_8px_24px_rgba(220,38,38,0.4)] transition-all"
                  >
                    Host a New Party
                  </button>

                  <div className="relative flex items-center justify-center py-1">
                    <div className="h-px w-full bg-white/10" />
                    <span className="px-3 text-[10px] uppercase tracking-widest text-white/40 bg-transparent">or</span>
                    <div className="h-px w-full bg-white/10" />
                  </div>

                  <form
                    onSubmit={async (e) => {
                      e.preventDefault();
                      await joinPartyRoom(joinPartyInput);
                    }}
                    className="flex gap-2"
                  >
                    <input
                      type="text"
                      value={joinPartyInput}
                      onChange={(e) => setJoinPartyInput(e.target.value)}
                      placeholder="Paste Party ID or Link"
                      className="flex-1 bg-white/[0.06] border border-white/15 rounded-full px-4 py-2.5 text-sm text-white placeholder-white/40 focus:outline-none focus:border-red-500/60"
                    />
                    <button
                      type="submit"
                      disabled={partyJoining || !joinPartyInput.trim()}
                      className="px-5 py-2.5 rounded-full bg-white/15 hover:bg-white/25 text-white font-semibold text-sm transition-colors disabled:opacity-50"
                    >
                      {partyJoining ? '...' : 'Join'}
                    </button>
                  </form>
                </div>
              )}
            </motion.div>
          </div>
        )}
      </AnimatePresence>

      {/* Owner Track Edit Modal */}
      <AnimatePresence>
        {editingTrack && (
          <div
            className="fixed inset-0 z-[105] flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
            onClick={() => !savingTrackEdit && setEditingTrack(null)}
          >
            <motion.form
              onSubmit={handleSaveTrackEdit}
              initial={{ opacity: 0, scale: 0.94, y: 10 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.94, y: 10 }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-md rounded-3xl bg-[#1a0207]/95 backdrop-blur-2xl border border-white/15 p-6 shadow-[0_20px_60px_rgba(0,0,0,0.65)] text-white space-y-4"
            >
              <div className="flex items-center justify-between">
                <h3 className="text-lg font-bold">Edit Your Track</h3>
                <button
                  type="button"
                  disabled={savingTrackEdit}
                  onClick={() => setEditingTrack(null)}
                  className="p-2 rounded-full bg-white/5 hover:bg-white/15 text-white/70 hover:text-white"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <div className="space-y-3">
                <input
                  type="text"
                  required
                  placeholder="Track Title"
                  value={editTrackForm.title}
                  onChange={(e) => setEditTrackForm((p) => ({ ...p, title: e.target.value }))}
                  className="w-full bg-black/35 border border-white/15 rounded-xl px-4 py-2.5 text-sm text-white focus:outline-none focus:border-rose-400/60"
                />
                <input
                  type="text"
                  placeholder="Artist Name"
                  value={editTrackForm.artist}
                  onChange={(e) => setEditTrackForm((p) => ({ ...p, artist: e.target.value }))}
                  className="w-full bg-black/35 border border-white/15 rounded-xl px-4 py-2.5 text-sm text-white focus:outline-none focus:border-rose-400/60"
                />
                <div className="grid grid-cols-2 gap-3">
                  <select
                    value={editTrackForm.language}
                    onChange={(e) => setEditTrackForm((p) => ({ ...p, language: e.target.value }))}
                    className="bg-[#120105] border border-white/15 rounded-xl px-3 py-2.5 text-sm text-white focus:outline-none"
                  >
                    {['English', 'Hindi', 'Punjabi', 'Spanish', 'Korean', 'Instrumental'].map((l) => (
                      <option key={l} value={l}>{l}</option>
                    ))}
                  </select>
                  <select
                    value={editTrackForm.mood}
                    onChange={(e) => setEditTrackForm((p) => ({ ...p, mood: e.target.value }))}
                    className="bg-[#120105] border border-white/15 rounded-xl px-3 py-2.5 text-sm text-white focus:outline-none"
                  >
                    {['Auto', 'Romantic', 'Sad', 'Flight', 'Party', 'Chill'].map((m) => (
                      <option key={m} value={m}>{m}</option>
                    ))}
                  </select>
                </div>
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  disabled={savingTrackEdit}
                  onClick={() => setEditingTrack(null)}
                  className="px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-sm font-medium"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingTrackEdit || !editTrackForm.title.trim()}
                  className="px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-sm font-bold text-white disabled:opacity-50"
                >
                  {savingTrackEdit ? 'Saving...' : 'Save Changes'}
                </button>
              </div>
            </motion.form>
          </div>
        )}
      </AnimatePresence>

      {/* Owner Delete Confirmation Modal */}
      <AnimatePresence>
        {deletingTrack && (
          <div
            className="fixed inset-0 z-[105] flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
            onClick={() => !deletingTrackBusy && setDeletingTrack(null)}
          >
            <motion.div
              initial={{ opacity: 0, scale: 0.94, y: 10 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.94, y: 10 }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-md rounded-3xl bg-[#1a0207]/95 backdrop-blur-2xl border border-white/15 p-6 shadow-[0_20px_60px_rgba(0,0,0,0.65)] text-white space-y-5"
            >
              <div className="flex items-center justify-between">
                <h3 className="text-lg font-bold">Delete Uploaded Track</h3>
                <button
                  type="button"
                  disabled={deletingTrackBusy}
                  onClick={() => setDeletingTrack(null)}
                  className="p-2 rounded-full bg-white/5 hover:bg-white/15 text-white/70 hover:text-white"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <p className="text-sm text-white/75">
                Permanently delete <span className="font-semibold text-white">&ldquo;{deletingTrack.title}&rdquo;</span> from your RhythmX cloud library?
              </p>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  disabled={deletingTrackBusy}
                  onClick={() => setDeletingTrack(null)}
                  className="px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-sm font-medium"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  disabled={deletingTrackBusy}
                  onClick={handleConfirmDeleteTrack}
                  className="px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 text-sm font-bold text-white disabled:opacity-50"
                >
                  {deletingTrackBusy ? 'Deleting...' : 'Delete Track'}
                </button>
              </div>
            </motion.div>
          </div>
        )}
      </AnimatePresence>

      {/* Feedback6, Support5 & Chat6 Engagement Hub Modal */}
      <AnimatePresence>
        {isContactModalOpen && (
          <div
            className="fixed inset-0 z-[100] flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
            onClick={() => setIsContactModalOpen(false)}
          >
            <motion.div
              initial={{ opacity: 0, scale: 0.92, y: 14 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.92, y: 14 }}
              transition={{ type: 'spring', stiffness: 320, damping: 28 }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-2xl max-h-[88vh] overflow-y-auto hide-scrollbar rounded-3xl bg-[#1a0207]/95 backdrop-blur-2xl border border-white/15 p-5 sm:p-6 shadow-[0_24px_70px_rgba(0,0,0,0.68)] text-white space-y-4"
            >
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-lg font-bold text-white">RhythmX Studio Hub</h3>
                  <p className="text-xs text-white/60">Support tickets, listener feedback &amp; live studio chat</p>
                </div>
                <button
                  type="button"
                  onClick={() => setIsContactModalOpen(false)}
                  aria-label="Close Support and Feedback modal"
                  className="p-2 rounded-full bg-white/5 hover:bg-white/15 text-white/70 hover:text-white transition-colors"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              <EngagementSuiteHub
                key={contactModalTab}
                user={user}
                initialTab={contactModalTab}
              />
            </motion.div>
          </div>
        )}
      </AnimatePresence>

      <audio
          ref={audioRef}
          crossOrigin="anonymous"
          onLoadedData={() => setIsBuffering(false)}
          onPlay={() => setIsPlaying(true)}
          onPause={() => setIsPlaying(false)}
          onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
          onDurationChange={(e) => {
            const d = e.currentTarget.duration;
            setDuration(Number.isFinite(d) && d > 0 ? d : 0);
          }}
          onWaiting={() => setIsBuffering(true)}
          onPlaying={() => setIsBuffering(false)}
        />
      
      <style dangerouslySetInnerHTML={{__html: `
        .hide-scrollbar::-webkit-scrollbar { display: none; }
        .hide-scrollbar { -ms-overflow-style: none; scrollbar-width: none; }
      `}} />
    </div>
  );
}














