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
  latestVersionCode: 6,
  latestVersionName: '2.1.3',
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
        'Smart Notifications & Mood Boosts: Added friendly pre-permission consent popup, background WorkManager "Update available" shade alerts, and time-to-time Hindi + English Trending Hits & Mood-Boost notifications.',
        'Listen Together Cloud Recovery: Hosting with offline/downloaded/local tracks like Alfaaz or Dil Na Diya now automatically resolves live cloud streams + artwork so friends never hit false offline errors.',
        'Playback & Cross-Device Pills: Hardened ExoPlayer HTTP cross-protocol redirects + browser headers and upgraded Safari/iOS Web MediaSession metadata for iPhone Dynamic Island & Samsung S25 Ultra Now Bar.',
        'One UI Now Bar & Status Bar Pill: Upgraded PlaybackService with setSessionActivity, public IMPORTANCE_DEFAULT playback channel (silent), monochrome notification icon, and live artwork metadata sync.',
        'Smart Offline Messages: Clean human-readable offline messages and automatic fallback to Offline Downloads when disconnected.',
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
