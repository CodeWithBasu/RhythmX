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
  apkSha256?: string;
  apkUrl: string;
  downloadPageUrl: string;
  summary: string;
  sections: AppReleaseSection[];
}

const BASE_PUBLIC_URL = (process.env.NEXT_PUBLIC_BASE_URL || 'https://rhythm-x.vercel.app')
  .trim()
  .replace(/\/+$/, '');

export const LATEST_ANDROID_RELEASE: AppReleaseMetadata = {
  latestVersionCode: 32,
  latestVersionName: '3.5.0',
  minRequiredVersionCode: 1,
  releasedAt: '2026-12-22',
  apkSizeLabel: '4.6 MB',
  apkSha256: '3354ac2f44e61c3c3f8df4d908384602c9c84bd08ee4b48cd0230d075527454a',
  apkUrl: `${BASE_PUBLIC_URL}/downloads/RhythmX.apk`,
  downloadPageUrl: `${BASE_PUBLIC_URL}/listen`,
  summary:
    'RhythmX Echo Polish & Instant Playback (`v3.5.0`, 4.6 MB): Enlarged Echo-style floating pill nav bar, removed Hero Carousel dots, sleek Home tiles (`Flow`, `Voice DJ`, `Find`, `Fresh Mix`), full Search Explore + Charts + clean **`Top result`** with strict **original-only filtering** across Hindi, English, Punjabi & Odia, Echo-style Library pill grid + `+` FAB, full-screen **immersive animated Login/Sign-In**, and **faster song start & search response**.',
  sections: [
    {
      title: 'What\'s New in v3.5.0',
      items: [
        'Bigger Floating Pill Nav Bar & Dot-Free Hero Carousel: Removed the row of dots under the Home Hero Carousel and enlarged the floating bottom navigation pill (`50dp` active pill, `23dp` icons, `14sp` bold labels, roomier spacing) to match the sleek Echo aesthetic.',
        'Sleek Home Quick Tiles: Redesigned `Flow`, `Voice DJ`, `Find`, `Fresh Mix`, and mood chips into calmer translucent `38dp` rounded pills with subtle hairline borders and crisp icon accents.',
        'Exact Search Explore, Charts & Original-Only `Top result`: Added the Echo-style Search Landing (`Charts` crimson banner opening an in-app ranked `Charts` view with region dropdown, `Top Songs` 4-row grid, `Languages`, and `Top artists`, plus `Moods & moments` 2-column grid). Active searches now display clean `✓ All | Songs | Artists` chips, a crisp `Top result` row, and borderless `Songs` rows strictly filtered to **original studio releases** across English, Hindi, Punjabi, and Odia (dropping unsolicited remixes, covers, slowed/reverb, lofi, DJ, unplugged, live, and filler unless requested).',
        'Echo-Style Library & `+` Action Sheet: Replaced heavy Library bento boxes with a sleek `2×3` quick-access pill grid (`Liked`, `Downloaded`, `Uploads`, `Recent`, `Local`, `Fresh Mix`), sort toggle (`Date added` / `Title` + direction arrow), clean borderless track rows, and a floating rounded-square `+` FAB.',
        'Immersive Animated Login & Sign-In Experience: Upgraded Auth to a full-screen animated aurora glass card with acoustic concentric rings, glowing RhythmX emblem, Google Sign-In pill, segmented `Sign In | Create Account` toggle, icon inputs with password visibility eye toggle, inline error banner, and a luxury signed-in member card.',
        'Faster Song Start & Instant Cached Search: Reduced ExoPlayer AudioTrack `minPcmBufferDurationUs` from `750ms` to `220ms` (`100ms` fast-start buffer), switched `playSong` to start the selected track immediately before filling the rest of the queue asynchronously, added an in-memory LRU `discoverSearchCache`, and tightened search debounce to `90ms`.',
      ],
    },
    {
      title: 'What\'s New in v3.4.0',
      items: [
        'Sing / Karaoke Studio Removed for Now: Cleanly removed the Sing quick-action pills (Home, Expanded Player, Song Finder), Karaoke Studio dialog, track matcher, STFT vocal-cut DSP, and skip-silence override so we can bring back a much better version later.',
        'Ultra-Lean 4.6 MB APK (84.5% Smaller): Removed `onnxruntime-android` (`1.32.0`), ABI filters, legacy jniLibs packaging, and the R8 keep rule — bringing the signed release APK down from `29.7 MB` to `4.6 MB` (`4,833,470` bytes).',
        'Everything Else Intact: Keeps the new Material 3 GPU-masked `HorizontalCenteredHeroCarousel` (`v3.3.0`), unbiased synced lyric timing, RhythmX Find, Voice DJ, Liquid Glass, Nothing Minimal theme, and all audio DSP effects.',
      ],
    },
    {
      title: 'What\'s New in v3.3.0',
      items: [
        'GPU-Masked 120Hz Home Hero Carousel: Replaced the manual per-frame width-relayout loop with AndroidX Material 3’s native `HorizontalCenteredHeroCarousel` (`maskClip` + `maskBorder`, `screenWidth - 32dp` max item width, `8dp` peek spacing, `360dp` height, `28dp` corners / `22dp` on Nothing Minimal).',
        'Smoother Interactions & Visual Polish: 5-second auto-advance that pauses automatically while dragging or flinging, tap-side-card-to-center & tap-active-card-to-play, crisp bottom gradient scrim, active pulsing EQ / Nothing `PLAYING` badge, quick mute toggle, and slim pill dot indicators.',
      ],
    },
    {
      title: 'What\'s New in v3.2.0',
      items: [
        'Real On-Device AI Vocal Remover (ONNX Runtime + UVR MDX-Net): Replaces filter approximations with true 2-stem neural vocal separation (`UVR_MDXNET_9482.onnx`, downloaded once and SHA-256 verified). Decodes any audio codec via `MediaCodec`, subtracts the neural vocal stem (`mix - vocals`), and caches a crisp 44.1 kHz stereo instrumental WAV offline for instant replays.',
        'Exact Lyric Sync Fix (No More Rushed Lyrics): Disabled `skipSilenceEnabled` automatically while Sing Studio is open so intros never fast-forward ahead of timestamps, removed the hardcoded `+250 ms` early lyric jump bias in `computeActiveLyricIndex`, and paused playback cleanly while AI prepares your track so zero vocals ever leak.',
        'Live Progress & Switchable Sources: Borderless AI progress card (`Downloading AI Engine` / `Removing vocals %`), retry option on errors, manual Tune Search, and instant `mc.prepare()` reload when switching streams.',
      ],
    },
    {
      title: 'What\'s New in v3.1.0',
      items: [
        'Stronger 10.5 kHz Vocal Eradication + Instant Buffer Flush: Extended STFT coherence suppression across vocal sibilance (`"s/sh/t/ch"` up to `10.5 kHz`), added residual Mid cancellation inside the full vocal band, fixed Hermitian mirror symmetry, added a cascaded 3-band mono vocal notch (`900 Hz / 2.6 kHz / 6.2 kHz`), kept the `95 Hz` sub-bass kick/808 anchor intact, and flushed ExoPlayer’s AudioTrack PCM buffer immediately on entry so zero buffered singing leaks.',
        'Exact Song-Playing Controls & Song Bar: Sing Studio now reuses the exact `WavyScrubber`, rotating `ScallopedRosettePlayButton`, `78×56dp` squircle Skip buttons, and rounded-14dp utility dock (`Best Part`, `-0.5s`, `Reset Sync`, `+0.5s`, and detached `Tune` button).',
        'Borderless Dynamic Blend-Banner Theme: Removed every border on the Sing Studio screen and fused the seamless `DstIn` blended album-art banner with each song’s extracted palette layered over Obsidian Noir, Royal Ruby, Imperial Plum, and Champagne Gold.',
      ],
    },
    {
      title: 'What\'s New in v3.0.0',
      items: [
        'Pure TUNE Only (Zero Extra Capsules): Removed both the `Original` and `Silent` pills completely — tapping Sing opens straight into pure tuning mode and holds audio silent during the ~0.4s lookup so zero vocals ever leak on entry or track skip.',
        '1024-pt Stereo STFT Coherence Vocal Eliminator + Language Guard: Upgraded the real-time fallback DSP to a zero-allocation frequency-domain inter-channel coherence eliminator that suppresses dead-center (>20 dB) and off-center (>14 dB) vocals while preserving `<95 Hz` kick/bass and wide stereo instruments. Also added a strict language-mismatch guard so homonyms (like Portuguese "Excuses (Instrumental)") never hijack Punjabi/Hindi tracks.',
        'Bold Jewel Shadow-Depth Redesign & Custom Tune Search: Deep Obsidian (`#050307`), Jewel Crimson (`#C81442`), Imperial Violet (`#3F1254`), and Burnished Gold (`#F2C96B`) atmosphere with colossal white watermark banner text, drop-shadow title & 3D floating lyrics (`DstIn` fade), reactive FFT harmonic ribbon, sculpted shadow-layered footer dock, and a manual Tune Search box inside Studio Controls.',
      ],
    },
    {
      title: 'What\'s New in v2.9.0',
      items: [
        'Real Studio Instrumental / Karaoke Auto-Resolver: Entering Sing Studio (`Tune` mode) now searches and seamlessly swaps in the verified studio instrumental or karaoke track (strictly rejecting unrelated/negated titles like "No Excuses" or "Tum Hi Ho Bandhu"), so you hear pure music with zero singing while your original song banner and synced lyrics stay locked. Closing Sing Studio restores the original song automatically.',
        'Minimalist Clean-Banner Luxury Redesign: Full-bleed album-art banner dissolving seamlessly into Velvet Obsidian (`#08080A`), quiet Warm Ivory & matte Champagne Gold typography, calm `Tune | Original | Silent` hairline selector, `DstIn` alpha-masked floating lyrics (zero harsh black gradient boxes!), and an open-air transport footer.',
        'Studio Controls & Tuning Switcher Sheet + Stronger Fallback DSP: Tap the eyebrow badge or sliders icon to switch between matched studio instrumentals, nudge lyric timing (`-0.5s / Reset Sync / +0.5s`), adjust speed & stage echo, or use the upgraded Vocal Filter fallback (now with a `1.5 kHz` side-channel vocal-reverb notch and mono vocal-band suppression).',
      ],
    },
    {
      title: 'What\'s New in v2.8.0',
      items: [
        'Stronger Vocal Suppression & 3-Way Sing Mode: Replaced the old toggle with instant `Tune Only` (100% center-channel Mid cut + tight 95 Hz Bass Lock so lead vocals no longer bleed through the bass anchor), `Guide` (soft vocal guide), and `No Audio` (mutes the song completely so you can sing freely to synced lyrics). Opening Sing Studio also never auto-plays a random track.',
        'Couture Obsidian & 24K Champagne Gold Redesign: Rebuilt Sing Studio with Imperial Obsidian (`#050208`), Deep Wine Glass console deck, 24K Champagne Gold & Ivory Gold accents, Velvet Rose highlights, top/bottom teleprompter vignette fades, 31sp Gold-to-Rose lyric fill wipe, 4-dot count-in bar, and a slim GPU harmonic waveform ribbon.',
        'Cleaner Expanded Player Layout: Moved the `Sing` pill out of the crowded top `[Download | Share | Like]` row down into the bottom quick-actions bar beside `Song & Artist` and `Song DNA`.',
      ],
    },
    {
      title: 'What\'s New in v2.7.0',
      items: [
        'RhythmX Find (Song Finder Radar): Tap the cyan `Find` pill on Home to capture nearby lyrics with a live RMS sonar ring (or type any remembered line) and jump straight into Play, Sing Studio, or Queue.',
        'RhythmX Brain (Smart Auto-Queue): Pure on-device queue engine scoring listening momentum (language + mood continuity), liked/followed artist affinity, time-of-day vibe curve, and anti-repetition spacing.',
        'Multi-Provider Synced Lyrics Boost: Added clean-room Kugou and Netease synced LRC fallbacks to the parallel lyrics stack for broader Hindi, Punjabi, English, and regional coverage — while staying lean at 4.6 MB.',
      ],
    },
    {
      title: 'What\'s New in v2.6.0',
      items: [
        'Luxury Sing Studio (Karaoke Mode): Tap the new gold-rose `Sing` pill on Home or inside the Expanded Player to enter a full-screen Obsidian, Champagne Gold & Royal Rose singing studio.',
        'Real-Time Bass-Preserving Vocal Reducer DSP: Subtracts center-panned vocals live via Mid-Side processing while locking kick drum & bass punch (`Bass Lock ON`), with an instant `TUNE` ↔ `GUIDE` vocal toggle and smooth `0–100%` Vocal Cut slider.',
        'Live Teleprompter Lyrics & Stage Console: Oversized lyrics with an animated gold-to-rose fill wipe, beat count-in dots, `-0.5s / Sync / +0.5s` timing nudges, `Best Part` chorus jump, tempo pills (`0.85× / 1× / 1.1×`), and Stage Echo reverb (`Dry / Studio / Hall / Arena`).',
      ],
    },
    {
      title: 'What\'s New in v2.5.0',
      items: [
        'Liquid Glass & Pinned Live Previews: Tunable `Blur`, `Opacity` & `Vibrancy` sliders with API 31+ optical blur, edge rim highlights, and a pinned Appearance preview card where tapping Theme, Glass, or Visualizer scrolls straight to that setting.',
        'Nothing OS Component Suite: Selecting `Nothing Minimal` switches the seekbar to a dotted hardware track with `#D71921` thumb, wraps mini-player artwork in a circular progress ring with red tip dot, and disables Liquid Glass automatically.',
        '9:16 Song Share Card (PNG & Animated GIF): Tap Share in the Expanded Player (or Share in Music Flow) to preview a live cover-tinted 9:16 card and export either a sharp PNG or looping GIF where only the glow & equalizer bars animate.',
        'Interactive RhythmX Wrapped Story: Launch the 7-slide full-screen recap from Settings search (`Wrapped`) with a flippable Artist Trading Card, Listening Age guess-before-reveal, monospace Listening Receipt, and 9:16 PNG poster export.',
        'Resso-Style Music Flow & Cleaner Settings: Full-bleed 80dp blurred artwork, lyrics-first animated pair, outlined `View artist` pill, icon-only 48dp actions, Account-first Settings root, search-only duplicates, and Automatic Download Limit (`10/25/50/100/Unlimited`).',
      ],
    },
    {
      title: 'What\'s New in v2.4.0',
      items: [
        'Adaptive White Mode & 8 Luxury Multi-Themes: Automatically switches between Pure White light mode and untouched Crimson Noir Dark with system Dark Mode, plus Sapphire Royal, Emerald Velour, Amethyst Imperial, Champagne Gold, Arctic Cyan, Rose Couture, Nothing Minimal, AMOLED Black, Glassmorphism, and Live Theme Preview in Settings > Appearance.',
        'Echo-Music Studio Experience & 120Hz Smoothness: Added `Best Part` chorus jump pills, shareable Synced Lyric Cards with inline translation, Playlist Importer, `Transitions & Crossmix`, `Audio Lab` reverb sliders, `Service uptime` diagnostics, and strong Compose stability configuration for zero-jank scrolling.',
        'Realtime Non-Repeating Trending Notifications: Fresh Trending Hits & Mood-Boost alerts across Hindi, English, Punjabi, and Odia with history deduplication so notifications always spotlight new artists and tracks.',
      ],
    },
    {
      title: 'What\'s New in v2.3.6',
      items: [
        'Middle-Lyric & Partial-Line Song Search (Hindi, Odia, English, Punjabi): Type or speak any remembered verse line (for example `"dil mera dekho na meri haisiyat pucho"`, `"jismon ke peeche bhage ho"`, `"tume mora nayanara tara"`, `"karda ae gussa meri nikki nikki"`, or `"blinded by the lights"`) and RhythmX resolves the exact studio track at the top of Search and Voice AI DJ.',
        'Matched Lyrics Badges & Priority Ranking: Added translucent `Matched lyrics` pills across Web and Android search rows, promoted verified lyric hits above partial title-word noise, added a background MongoDB `lyrics_index` cache fed by `/api/lyrics`, and included an Android direct lyric fallback.',
      ],
    },
    {
      title: 'What\'s New in v2.3.5',
      items: [
        'AI Assistant & Voice Search Sync: Upgraded playback engine to Media3 `MediaLibraryService`, exported `MEDIA_PLAY_FROM_SEARCH` voice intents + `shortcuts.xml` App Actions, and enabled hands-free voice queries (`Play <song> on RhythmX`) across Google Assistant, Gemini, and Android Auto.',
        'RhythmX Voice AI DJ Modal & Bixby Setup: Added glowing live-decibel Voice AI Mic launcher on Home and Search (`Play Alfaaz`, `Turn on 8D Audio`, `Play Relax Mix`, `Open Visualizer`) plus a 1-tap Samsung Bixby Quick Command setup guide inside Settings > AI & Smart Alerts.',
      ],
    },
    {
      title: 'What\'s New in v2.3.4',
      items: [
        'Butter-Smooth Track Switch Visualizer: Implemented ExoPlayer `onFlush()` cleanup + expanded 192-slot hop interpolation in the 4096-FFT DSP engine, kept the Visualizer animation loop uninterrupted across track buffering, eliminated root-level `MaterialTheme` 450ms recomposition storms, and eliminated duplicate `onActiveSongUpdated` triggers.',
      ],
    },
    {
      title: 'What\'s New in v2.3.3',
      items: [
        'Release Build Startup Fix: Added explicit R8/ProGuard keep rules for WorkManager Room (`WorkDatabase_Impl`) and `AndroidViewModel` constructors, verified crash-free on live Android emulator.',
      ],
    },
    {
      title: 'What\'s New in v2.3.2',
      items: [
        'Release-Signed & R8 Shrunk Binary (4.4 MB): Built with persistent production release keystore (`isDebuggable=false`, resource shrinking, and App Links fingerprint verification) ready for Uptodown & Direct install.',
      ],
    },
    {
      title: 'What\'s New in v2.3.1',
      items: [
        'Feb 11 Maa Saraswati Puja Play Store Countdown: Automated milestone notifications starting Jan 1, 2027 (Jan 1 kickoff, 30d/20d/15d/10d milestones, final-week daily countdown, Kal/Tomorrow alert, and Feb 11 Launch Day notification opening Google Play), with a "Preview Feb 11 Launch Countdown" tester in Settings > AI & Smart Alerts.',
      ],
    },
    {
      title: 'v2.3.0 Security, Legal & 120Hz Smoothness',
      items: [
        '120Hz Silky Smoothness & Battery Win: Offloaded startup catalog/preferences JSON reads and equalizer tuning to background IO dispatchers, gated the 4096-pt FFT audio processor behind active Visualizer display, stabilized lazy scroll keys, and switched pulsing visualizers to GPU transform layers.',
        'Production Security & SHA-256 Verified Updates: Added Google Play compliant app/build hardening (`AndroidKeyStore` AES-256-GCM token encryption, restricted third-party MediaSession controls, OAuth nonces, unexported internal alarm triggers, and cryptographic SHA-256 update verification).',
        'Play Store Ready Backend, Legal & Scale: Distributed rate limiting across APIs, hardened Pusher sync room authorization without exposing host keys, SSRF/CORS protection, and dedicated Privacy Policy, Terms of Service, and DMCA Copyright Takedown portal.',
      ],
    },
    {
      title: 'v2.2.0 Highlights',
      items: [
        'Luxury Artist Edition: Bold jewel-toned obsidian palettes, colossal layered white watermark typography behind every faded artist portrait, and razor-sharp glow-free solid white artist names.',
        'Minimalist Listen Together Share Cards & Install Popup: Short /party/<roomId> links with bespoke dark luxury preview cards featuring RhythmX\'s Aura Fold mark + live track info, plus an effortless "Install RhythmX App First" popup when RhythmX isn\'t installed yet.',
        'Reliable Background Alerts on Samsung & Android 14+: Fixed resume-time countdown resets, switched WorkManager to non-resetting KEEP cadence, and added direct AlarmManager goAsync() wake-up delivery with live schedule diagnostics in AI & Smart Alerts.',
      ],
    },
    {
      title: 'Highlights',
      items: [
        'Clean Swipe-Down Animated Logo Refresh: Pull down from the top (no pill bar!) with status text above our RhythmX headphone buddy, then release to watch the animated mascot blink and groove cleanly in place while Home mixes, catalog, likes, and update checks refresh.',
        'New Signature Identity ("Aura Fold"): Brand-new minimalist Crimson Obsidian interlocking app icon across Home Screen, Adaptive & Themed Icons, iPhone PWA, plus matching crisp hollow-outline notification & status-bar pill icon.',
        'Smart Notifications & Mood Boosts: Pre-permission consent popup, background WorkManager "Update available" alerts, and time-to-time Hindi + English Trending Hits & Mood-Boost notifications.',
        'Listen Together Cloud Recovery: Hosting with offline/downloaded/local tracks like Alfaaz or Dil Na Diya automatically resolves live cloud streams + artwork so friends never hit false offline errors.',
        'Playback & Cross-Device Pills: Hardened ExoPlayer HTTP cross-protocol redirects + browser headers and upgraded Safari/iOS Web MediaSession metadata for iPhone Dynamic Island & Samsung S25 Ultra Now Bar.',
      ],
    },
    {
      title: 'v2.1.9 Artist Shadow Blend, Song Search & Home Priority',
      items: [
        'Seamless Portrait Shadow Blend & Glowing Theme Name: Artist photos melt seamlessly into their extracted shadow palette with zero horizontal seam, crowned by bold theme-tinted glowing title typography.',
        'In-Artist Song Search & Full Action Buttons: Filter all songs inside any artist page live, plus working Radio, Shuffle, Follow, Share, Like, Offline Download, and Queue buttons with clear notification toasts.',
        'Saved Artist Home Lead & Multi-Artist Fix: Saving/following any artist puts their tracks at the very top of your Home Carousel & Mixes (rotating time by time), and tapping duet/multi-artist credits always opens a verified portrait profile.',
      ],
    },
    {
      title: 'v2.1.8 Performance & Smoothness',
      items: [
        'Instant Artist Search & Speculative Prefetch: Decoupled artist matching from track discovery, added 110ms search debounce, edge CDN caching, RAM caches & silent top-artist preloading so Artist profiles open in 0ms.',
        '120Hz Silky-Smooth Scrolling: Switched artwork thumbnails from SubcomposeAsyncImage to hardware-cached AsyncImage with 128 MB Coil disk cache, isolated MiniPlayer progress redraws, and preferred highest display refresh rate.',
      ],
    },
    {
      title: 'v2.1.7 Highlights',
      items: [
        'Dynamic Artist Profiles: Search any artist (e.g. Armaan Malik, Jennie, Arijit Singh) for a full-bleed portrait theme with extracted shadows, bio, Latest Releases, Popular, Albums & All Songs.',
        'Echo-Music Listen Together & Full Settings: Expressive room cards, connected user avatars, full searchable Settings with working hardware 10-band EQ, Dolby/Dirac presets, Progenitor Reverb & Stereo Widener.',
        'Reliable Background Alerts & Zero-Jitter Pull Loader: Theme-adaptive GPU swipe-to-refresh animation + resilient periodic WorkManager + AlarmManager notifications on Samsung One UI.',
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
