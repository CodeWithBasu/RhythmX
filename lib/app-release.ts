export interface AppReleaseSection {
  title: string;
  items: string[];
}

export interface AppReleaseMetadata {
  latestVersionCode: number;
  latestVersionName: string;
  minRequiredVersionCode: number;
  releasedAt: string;
  apkSizeLabel: string;
  apkUrl: string;
  downloadPageUrl: string;
  summary: string;
  sections: AppReleaseSection[];
}

const BASE_PUBLIC_URL = (process.env.NEXT_PUBLIC_BASE_URL || 'https://rhythm-x.vercel.app')
  .trim()
  .replace(/\/+$/, '');

export const LATEST_ANDROID_RELEASE: AppReleaseMetadata = {
  latestVersionCode: 5,
  latestVersionName: '2.1.2',
  minRequiredVersionCode: 1,
  releasedAt: '2026-12-09',
  apkSizeLabel: '~27 MB',
  apkUrl: `${BASE_PUBLIC_URL}/downloads/RhythmX.apk`,
  downloadPageUrl: `${BASE_PUBLIC_URL}/listen`,
  summary:
    'Every update makes RhythmX smoother and faster across your phone and speakers. Here is what changed in this pre-Play Store release.',
  sections: [
    {
      title: 'Highlights',
      items: [
        'One UI Now Bar & Status Bar Pill: Upgraded PlaybackService with setSessionActivity, public IMPORTANCE_DEFAULT playback channel (silent), monochrome notification icon, MediaBrowserService/MediaButtonReceiver hooks, and live artwork metadata sync for Samsung S25 Ultra status bar pill and lock-screen controls.',
        'Smart Offline Messages: Replaced raw technical ExoPlayer network codes with clean human-readable messages ("Please check your internet connection") and automatic playback fallback to Offline Downloads when disconnected.',
        'In-App Updater: Automatically notifies older APK versions when a fresh release ships and downloads + installs directly inside RhythmX until Play Store launch.',
        'Trending Carousel: Expanded to 18 curated rotating tracks that refresh over time across Today’s biggest hits, Feel Good & Relax, and Romance & Relief.',
        'Authentic Originals: Search now ranks genuine studio releases like Alfaaz (Hamza Malik & Zain Zohaib), Jhol, Pal Pal, Maand, Wishes & Tu Hai Kahan first while stripping cover clutter.',
      ],
    },
    {
      title: 'Synced Lyrics & Player',
      items: [
        'Lyrics Stage Redesign: Fixed vertical Re-sync wrapping, hid background visualizer bars in Lyrics view, and centered active lyric lines cleanly.',
        'Timing Nudges: Added -0.5s, Re-sync, and +0.5s controls plus instant lyric highlight jumps when scrubbing while paused.',
      ],
    },
    {
      title: 'Playback & Listen Together',
      items: [
        'Atomic Party Sync: Host song changes switch guest audio cleanly with zero stale-track playback.',
        'Music Flow: Shuffled seamless playback with crisp artwork thumbnails across the entire catalog.',
      ],
    },
  ],
};
