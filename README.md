<div align="center">

<a href="https://rhythm-x.vercel.app">
  <img src="./.github/assets/hero-banner.svg" alt="RhythmX Hero Banner — 64-Band 4096-FFT Visualizer, 8D Spatial Audio, Listen Together & Middle-Lyric Search" width="100%" />
</a>

<br /><br />

<a href="https://rhythm-x.vercel.app/downloads/RhythmX.apk">
  <img src="https://img.shields.io/badge/Android_APK-v2.3.6_(4.5_MB)-FF2E55?style=for-the-badge&logo=android&logoColor=white&labelColor=14060D" alt="Download RhythmX APK v2.3.6" />
</a>
<a href="https://rhythm-x.vercel.app">
  <img src="https://img.shields.io/badge/Live_Web_PWA-rhythm--x.vercel.app-10B981?style=for-the-badge&logo=vercel&logoColor=white&labelColor=14060D" alt="Launch RhythmX Web Studio" />
</a>
<img src="https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=14060D" alt="Kotlin 2.3.20" />
<img src="https://img.shields.io/badge/Next.js-16-FFFFFF?style=for-the-badge&logo=nextdotjs&logoColor=white&labelColor=14060D" alt="Next.js 16" />
<img src="https://img.shields.io/badge/Media3-1.6.1-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=14060D" alt="Media3 1.6.1" />
<img src="https://img.shields.io/badge/MongoDB-Atlas-47A248?style=for-the-badge&logo=mongodb&logoColor=white&labelColor=14060D" alt="MongoDB Atlas" />
<img src="https://img.shields.io/badge/License-MIT-FB7185?style=for-the-badge&labelColor=14060D" alt="MIT License" />

<br /><br />

**A studio-grade Android Native (`Jetpack Compose` + `Media3`) & `Next.js 16` music visualizer, 8D spatial DSP engine, real-time Listen Together party room platform, and multilingual middle-lyric search engine.**

<p>
  <a href="#-live-experience--feature-showcase">Showcase</a> &nbsp;·&nbsp;
  <a href="#-system-architecture">Architecture</a> &nbsp;·&nbsp;
  <a href="#-engineering-flowcharts">Flowcharts</a> &nbsp;·&nbsp;
  <a href="#-android-native-studio--voice-ai">Android & DSP</a> &nbsp;·&nbsp;
  <a href="#-api--app-routes">API Map</a> &nbsp;·&nbsp;
  <a href="#-project-explorer">Codebase</a> &nbsp;·&nbsp;
  <a href="#-getting-started">Setup</a>
</p>

</div>

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## ✨ Live Experience & Feature Showcase

RhythmX pairs an **obsidian-crimson liquid glass interface** with real-time PCM digital signal processing, voice-controlled playback (`MEDIA_PLAY_FROM_SEARCH`, Samsung Bixby Quick Commands, Voice AI DJ), and lossless real-time social listening across Android, Desktop, and Mobile Web PWA.

### 1. Real-Time Audio DSP, 64-Band FFT & 8D Spatial Engine

<div align="center">
  <img src="./.github/assets/visual-dsp-motion.svg" alt="RhythmX Animated Audio DSP Showcase: 64-Band 4096-FFT Spectrum, 8D Binaural Spatial Orbit, 10-Band EQ and Progenitor Reverb" width="100%" />
</div>

- **Latency-Compensated `4096-pt` Spectrum (`SpectrumAnd8DAudioProcessor`)**: Lock-free `BaseAudioProcessor` tapping ExoPlayer decoded PCM frames (`512`-sample hop) through a **`192`-slot circular timestamp ring (`~95 ms` speaker offset)** so every neon waveform bar hits on the acoustic beat—even after rapid track skipping.
- **8D Spatial Orbit & `1.35x` Stereo Widener**: Equal-power sinusoidal left/right azimuth panner (`EqualPowerCurve`) preserving constant acoustic power (`L² + R² = 1`) around the listener's head.
- **10-Band Hardware Equalizer & Progenitor Reverb (`RhythmAudioEffects`)**: Full `31 Hz – 16 kHz` precision EQ with curated presets (`Flat`, `RhythmX Signature`, `Bass Boost`, `Soft Bass`, `Pure Clarity`, `Acoustic`, `Electronic`, `Rock`) alongside **`6` Progenitor Reverb acoustics** (`Off`, `Intimate`, `Studio`, `Hall`, `Arena`, `Warm Plate`), Bass Boost, and Loudness Enhancer.

---

### 2. Multilingual Middle-Lyric Search Engine (`v2.3.6`)

<div align="center">
  <img src="./.github/assets/visual-lyric-search.svg" alt="RhythmX Multilingual Middle-Lyric Search Pipeline" width="100%" />
</div>

Forget scrolling when you only remember two words from the chorus. RhythmX resolves **middle lines and phonetic clues in Hindi, Odia, English, and Punjabi** directly into playable studio streams:

<details>
<summary><strong>🔍 Interactive Example Breakdown — How RhythmX Resolves Verses Across 4 Languages</strong></summary>

| Language | Middle-Lyric Query Typed or Spoken | Consensus Candidate → Playable Track | UI Treatment |
| :--- | :--- | :--- | :--- |
| **Hindi** | `"dil mera dekho na meri haisiyat pucho"` | **Khairiyat** — *Pritam, Arijit Singh* | Placed at `#1` with `Matched lyrics` pill |
| **Hindi** | `"jismon ke peeche bhage ho"` | **Aasan Nahin Yahan** — *Arijit Singh* | Placed at `#1` with `Matched lyrics` pill |
| **Hindi (2-word)** | `"haisiyat pucho"` | **Khairiyat** — *Pritam, Arijit Singh* | Auto-triggers lyric resolution when title match is weak |
| **Odia** | `"tume mora nayanara tara"` | **Tume Mo Nayana Tara** — *Kabita Krishnamurti, Udit Narayan* | Script & transliteration title extractor |
| **English** | `"and i said ooh im blinded by the lights"` | **Blinding Lights** — *The Weeknd* | Artist-consensus `+620` boost + MongoDB tokenized fallback |
| **Punjabi** | `"karda ae gussa meri nikki nikki"` | **Narazgi** — *Aarsh Benipal* | Strips noisy SEO/karaoke uploads before ranking |

> Anytime `/api/lyrics` fetches synced/plain LRC lines (from LRCLIB, BetterLyrics, YouLyPlus, or Unison), RhythmX asynchronously indexes clean lines into MongoDB's `$text` `lyrics_index` collection via `indexTrackLyrics()` for sub-10ms future matches.

</details>

---

### 3. Sub-50ms Real-Time Listen Together Party Sync

<div align="center">
  <img src="./.github/assets/visual-party-sync.svg" alt="RhythmX Listen Together Zero-Latency Pusher Party Sync" width="100%" />
</div>

- **NTP-Calibrated Server Clock & Smooth Warp (`PartySyncEngine`)**: Samples round-trip network latency to calibrate clock offset, clamping small drift smoothly with pitch-safe micro speed nudges (`±0.025x .. ±0.07x`) when drift is `42 ms – 850 ms`, staying locked (`±0 ms`) under `42 ms`, and executing a `+35 ms` compensated hard seek when jumping tracks or exceeding `850 ms`.
- **Deep Links & Dynamic OG Cards**: Rich link previews rendered on the edge via `/api/og/party` paired with Android App Links (`/.well-known/assetlinks.json`), live room chat, and floating emoji reactions over Pusher Presence Channels.

<br />

<details>
<summary><strong>📊 Full Platform Capability Matrix (Web PWA + Native Android v2.3.6)</strong></summary>

| Feature Domain | Web Studio PWA (`Next.js 16`) | Android Native (`direct` APK) | Android (`play` Bundle) |
| :--- | :---: | :---: | :---: |
| **64-Band Real-Time Visualizer** | Web Audio API Canvas + Framer Motion | `4096-pt` Lock-Free PCM FFT | `4096-pt` Lock-Free PCM FFT |
| **8D Spatial Orbit & 10-Band EQ** | Stereo Panning + Web Audio Chain | Equal-Power Azimuth + Progenitor DSP | Equal-Power Azimuth + Progenitor DSP |
| **Middle-Lyric Search (`4` Languages)** | `/api/discover` Multi-Provider Engine | `/api/discover` + Client YTM Fallback | `/api/discover` Multi-Provider Engine |
| **Voice AI DJ & Assistant Routing** | Web Search + Shortcuts | `MEDIA_PLAY_FROM_SEARCH` + Bixby Guide | `MEDIA_PLAY_FROM_SEARCH` + Bixby Guide |
| **Listen Together (`<50 ms` Sync)** | Pusher Client Events + Party Modal | `PusherSyncClient` + `PartySyncEngine` | `PusherSyncClient` + `PartySyncEngine` |
| **Synced Lyrics Pipeline** | LRCLIB / BetterLyrics / YouLyPlus / Unison | Interactive Tap-to-Seek Lyrics Overlay | Interactive Tap-to-Seek Lyrics Overlay |
| **Artist Pages & Dynamic Palette** | Dynamic Color Extraction + Artist Hub | Blend-Shadow Artist Hero + Fast Cache | Blend-Shadow Artist Hero + Fast Cache |
| **Audio Storage & Uploads** | Presigned Cloudflare R2 + Cloudinary | Multipart R2 / Cloud Studio Uploads | Multipart R2 / Cloud Studio Uploads |
| **In-App OTA Updater & Offline Cache** | Service Worker (`sw.js`) PWA | Self-Update APK Checker + `DownloadManager` | Google Play Update Track |

</details>

<details>
<summary><strong>🎨 Brand & Store Key Art Preview</strong></summary>

<br />
<div align="center">
  <img src="./android-native/store-assets/uptodown-feature-1024x500.png" alt="RhythmX Store Feature Graphic" width="49%" />
  <img src="./public/hero-banner.png" alt="RhythmX Classic Neon Waveform Art" width="38%" />
</div>

</details>

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## 🏗️ System Architecture

RhythmX unifies a **serverless Vercel edge API**, **MongoDB Atlas distributed persistence & rate limiting**, **Pusher Channels WebSockets**, **R2/Cloudinary direct media delivery**, and **two frontends** (a responsive `Next.js 16` Web PWA + a native Kotlin / Jetpack Compose / Media3 Android application):

```mermaid
flowchart TB
    subgraph Clients["Client Surfaces"]
        AndroidApp["Android Native App (Kotlin 2.3.20 / Compose / Media3)"]
        WebPWA["Next.js 16 Web Studio PWA (React 19 / Web Audio / Capacitor 8)"]
        Assistant["Google Assistant · Bixby · Android Auto"]
    end

    subgraph Edge["Vercel Serverless Backend (Next.js App Router)"]
        SecGuard["Rate Limiter (L1 LRU + MongoDB TTL) & CORS / SSRF Guard"]
        DiscoverAPI["/api/discover · lib/lyric-search.ts · lib/track-ranking.ts"]
        LyricsAPI["/api/lyrics (Synced LRC + Async MongoDB Indexing)"]
        PartyAPI["/api/party & /api/pusher/auth & /api/og/party"]
        SongsAPI["/api/songs · /api/songs/like · /api/artist · /api/upload/presign"]
        OpsAPI["/api/app-update · /api/account · /api/report · /api/cron-handler"]
    end

    subgraph CloudInfra["Cloud Data, Auth & Real-Time Layer"]
        MongoDB[("MongoDB Atlas\nsongs · lyrics_index · parties\nsong_likes · rate_limits")]
        Pusher(("Pusher Channels\nPresence & Client-Sync WS"))
        MediaCDN[("Cloudflare R2 & Cloudinary\nDirect Audio & Art CDN")]
        Firebase["Firebase Auth & Admin Verify\nGoogle Credential Manager"]
    end

    subgraph ExternalProviders["Catalog & Lyric Providers"]
        Saavn["JioSaavn DES Engine"]
        LyricNets["YTMusic WEB_REMIX · YT WEB · iTunes IN"]
        LyricsFeed["LRCLIB · BetterLyrics · YouLyPlus · Unison"]
        Audius["Audius Open Discovery"]
    end

    Assistant -->|"MEDIA_PLAY_FROM_SEARCH"| AndroidApp
    AndroidApp --> SecGuard
    WebPWA --> SecGuard

    SecGuard --> DiscoverAPI
    SecGuard --> LyricsAPI
    SecGuard --> PartyAPI
    SecGuard --> SongsAPI
    SecGuard --> OpsAPI

    DiscoverAPI --> MongoDB
    DiscoverAPI --> LyricNets
    DiscoverAPI --> Saavn
    DiscoverAPI --> Audius

    LyricsAPI --> LyricsFeed
    LyricsAPI -->|"Async Upsert"| MongoDB

    PartyAPI --> MongoDB
    PartyAPI --> Pusher
    AndroidApp <-->|"Sub-50ms WebSocket"| Pusher
    WebPWA <-->|"Sub-50ms WebSocket"| Pusher

    SongsAPI --> MongoDB
    SongsAPI --> Firebase
    SongsAPI -->|"Presigned Put"| MediaCDN
    AndroidApp -->|"Direct Media Stream"| MediaCDN
    WebPWA -->|"Direct Media Stream"| MediaCDN
```

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## 🔁 Engineering Flowcharts

### 1. Multilingual Middle-Lyric Search & Ranking Flow (`lib/lyric-search.ts`)

```mermaid
flowchart LR
    Q["User Searches Verse or Title\n(Typed or Voice AI DJ)"] --> Check{"Words >= 4 or\nLyric Hint?"}

    Check -->|"Yes (Parallel 0ms Wait)"| LyricFan["Parallel Lyric Consensus"]
    Check -->|"No (2-3 Words)"| DirectFirst["Fast JioSaavn + MongoDB Title Lookup"]

    DirectFirst --> Overlap{"Title Tokens Match\n>= 78%–99%?"}
    Overlap -->|"Yes"| MergeRank["Standard Original-First Ranking"]
    Overlap -->|"No (e.g. 'haisiyat pucho')"| LyricFan

    subgraph Resolvers["Multi-Provider Resolvers"]
        MongoIdx["MongoDB lyrics_index\n($text Score + Line Matcher)"]
        YTM["YouTube Music WEB_REMIX\n(gl: IN Priority Order)"]
        iTunes["iTunes IN Search\n(Track + Artist Consensus)"]
        YTFall["YouTube WEB Lyrics\n(Fallback Only if Empty)"]
    end

    LyricFan --> MongoIdx
    LyricFan --> YTM
    LyricFan --> iTunes
    LyricFan -.->|"If Fast Yield == 0"| YTFall

    Resolvers --> Sanitize["sanitizeYouTubeCandidate()\nStrip Junk, SEO & Query Echo Noise"]
    Sanitize --> ResolveAudio["Parallel Playable Resolution\nJioSaavn DES + Tokenized MongoDB + Audius"]
    ResolveAudio --> Verify["doesTrackMatchCandidate()\n+ Artist Consensus Bonus (+620)"]
    Verify --> MergeRank
    MergeRank --> UI["Top #1 Track + Glowing\n'Matched lyrics' Pill"]
```

---

### 2. Listen Together Drift-Lock Sequence (`PartySyncEngine` + Pusher)

```mermaid
sequenceDiagram
    autonumber
    actor Host as Host App
    participant API as /api/party (MongoDB)
    participant WS as Pusher Presence Channel
    actor Guest as Listener App (PartySyncEngine)

    Host->>API: POST /api/party (Create Room + Initial Song)
    API-->>Host: roomId + hostKey + serverTimeMs
    Host-->>Guest: Share Deep Link (rhythm-x.vercel.app/party/id + OG Card)
    Guest->>API: GET /api/party?id=... (Clock Calibrator t0/t1 RTT)
    API-->>Guest: song + basePosMs + anchorServerMs + joinToken
    Guest->>WS: Subscribe presence-party-{id} via /api/pusher/auth

    Host->>WS: Trigger client-sync (action, posMs, syncSeq, rate)
    WS-->>Guest: Deliver Event (< 50ms)
    Guest->>Guest: Compute drift = targetPosMs - actualPosMs

    alt |drift| <= 42 ms
        Guest->>Guest: Locked (speed = 1.0x, zero interruption)
    else 42 ms < |drift| <= 850 ms
        Guest->>Guest: Pitch-Safe MicroNudge (±0.025x .. ±0.07x)
    else |drift| > 850 ms or New Track
        Guest->>Guest: HardSeek(targetPosMs + 35ms lead)
    end
```

---

### 3. Android Native Media3 Audio DSP & Voice Intent Flow

```mermaid
flowchart LR
    Intent["Assistant / Bixby Intent\nMEDIA_PLAY_FROM_SEARCH"] --> Planner["VoiceCommandPlanner.parse()\n8D / Mood / PlaySearch / Control"]
    MicModal["In-App Voice AI DJ Modal\nLive Decibel Orb"] --> Planner
    Planner --> VM["RhythmXViewModel\nQueue & Discovery Orchestrator"]

    VM --> Session["MediaLibraryService\nMedia3 Browser & Notification Pill"]
    Session --> Decoder["ExoPlayer PCM Decoder"]
    Decoder --> Proc["SpectrumAnd8DAudioProcessor\n64-Band 4096-FFT + 8D Azimuth Panner"]
    Proc --> Ring["192-Slot Latency Ring\n(~95ms Speaker Synchronization)"]
    Proc --> Effects["RhythmAudioEffects\n10-Band EQ + Progenitor Reverb"]
    Ring --> ComposeUI["120Hz Compose UI\nHero Visualizer & Synced Lyrics"]
    Effects --> Speaker["Hardware Audio Sink"]
```

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## 📱 Android Native Studio & Voice AI

The `android-native` app is written **100% in Kotlin + Jetpack Compose + Material 3**, engineered without WebView wrappers for true low-latency audio DSP:

- **`PlaybackService.kt` (`MediaLibraryService`)**: Exports Android Auto / Google Assistant media browsing, notification media pill controls (`Live Media3 Session`), hardware volume/headset hooks, and lossless gapless/crossfade progression (`EqualPowerCurve`).
- **`SpectrumAnd8DAudioProcessor.kt` & `RhythmAudioEffects.kt`**: Inline PCM FFT + 8D spatial azimuth rotation + stereo widener + 10-band equalizer + 6 Progenitor reverb rooms + loudness/bass boost.
- **`VoiceCommandPlanner` (`Models.kt`) + Bixby Quick Commands**: Intercepts `MEDIA_PLAY_FROM_SEARCH`, `"com.google.android.gms.actions.SEARCH_ACTION"`, and Hinglish voice prompts (`"Chala do Alfaaz song"`, `"Turn on 8D audio"`, `"Play dil mera dekho na meri haisiyat pucho"`).
- **Dynamic Artwork Adaptive Chrome (`ColorUtils.kt` & `Haze`)**: Extracts rich dominant/accent palettes from current track artwork via `androidx.palette` and renders frosted glass player chrome, artist blend-shadow hero banners (`ArtistScreen.kt`), and custom eye-blinking pull-to-refresh mascot (`PullToRefreshMascot.kt`).
- **Smart Alerts & OTA Updater (`RhythmNotifications.kt`)**: WorkManager background notifications for trending drops, mood mixes, interactive play controls, Feb 11 launch milestones (`PlayLaunchCountdownPlanner`), and automatic APK update prompts for `direct` flavor builds.

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## 🌐 API & App Routes

<details>
<summary><strong>🔌 Explore All 17 Serverless API Endpoints & 12 Web App Routes</strong></summary>

### Next.js Serverless API Endpoints (`app/api/*`)

| Route | Methods | Responsibility |
| :--- | :---: | :--- |
| `/api/discover` | `GET` | Multilingual track & **middle-lyric search engine**, mood curation, JioSaavn DES + Audius + MongoDB merge |
| `/api/lyrics` | `GET` | Multi-provider synced LRC + plain lyrics (`LRCLIB`, `BetterLyrics`, `YouLyPlus`, `Unison`) + async `lyrics_index` indexing |
| `/api/artist` | `GET` | Fast artist discography, verified artwork, full song catalog & bio aggregation |
| `/api/songs` | `GET`, `POST`, `PATCH`, `DELETE` | Cloud catalog CRUD, moderation filtering, owner edits, cursor/projection queries |
| `/api/songs/[id]/stream` | `GET` | Verified audio stream proxy/redirect for uploaded tracks |
| `/api/songs/like` | `GET`, `POST` | Atomic song like state & counts backed by `song_likes` unique index (authenticated + guest token) |
| `/api/party` | `GET`, `POST`, `PATCH`, `DELETE` | Create, hydrate, sync (`hostKey`/`joinToken`), chat & react in Listen Together rooms |
| `/api/pusher/auth` | `POST` | Authenticated Pusher Presence & Private channel signer with host/guest verification |
| `/api/og/party` | `GET` | Dynamic edge-rendered OpenGraph social preview card (`@vercel/og` / `ImageResponse`) for shared party links |
| `/api/upload/presign` | `POST` | Authenticated direct-to-Cloudflare R2 (`S3`) / Cloudinary presigned upload generator |
| `/api/account` | `GET`, `DELETE` | Account overview & full authenticated account deletion flow |
| `/api/admin/auth` | `GET`, `POST`, `DELETE` | Constant-time (`SHA-256` + `timingSafeEqual`) HMAC cookie admin authentication |
| `/api/app-update` | `GET` | Serves live `LATEST_ANDROID_RELEASE` metadata (`v2.3.6`, SHA-256 checksum, APK size & changelog) |
| `/api/contact` | `POST` | Rate-limited support ticket & feedback submission persisted to MongoDB `contacts` |
| `/api/report` | `POST` | Track / DMCA abuse reporting persisted to MongoDB `reports` |
| `/api/cron-handler` | `GET` | Scheduled cleanup/maintenance protected by `CRON_SECRET` timing-safe bearer validation |
| `/api/health` | `GET` | Production readiness check (MongoDB connectivity & latency telemetry) |

### Web Studio Pages (`app/*`)

| Path | Screen | Path | Screen |
| :--- | :--- | :--- | :--- |
| `/` | Obsidian-Crimson Marketing Landing Stage | `/player` | Full Interactive Web Audio Visualizer & Studio |
| `/listen` | Smart Android App Handoff, Direct APK Download & Room Join | `/party/[...id]` | Live Listen Together Deep-Link Party Room |
| `/signin` & `/signup` | Firebase Auth Onboarding Flows | `/settings` | Audio Engine, Palette & Account Preferences |
| `/support` & `/admin` | Help Center & Protected Moderation Dashboard | `/privacy`, `/terms`, `/dmca`, `/account-deletion` | Production Compliance & Play Policy Pages |

</details>

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## 📂 Project Explorer

<details>
<summary><strong>🗂️ Browse Exact Repository Architecture (Web App + Android Native)</strong></summary>

```text
RhythmX/
├── .github/
│   └── assets/                      # Motion-graphic animated SVGs & banners for README
├── app/
│   ├── api/                         # 17 Vercel serverless Next.js App Router handlers
│   ├── player/ & listen/ & party/   # Core Web Studio, Deep-Link Handoff & Party Room pages
│   └── support/ admin/ legal...     # Support hub, moderation dashboard, Privacy/Terms/DMCA
├── components/
│   ├── music-visualizer.tsx         # Web player engine, visualizer, search & queue studio
│   ├── landing-stage.tsx            # Hero showcase & interactive motion stage
│   ├── android-app-handoff.tsx      # Smart APK install & deep-link bridge
│   └── ui/                          # Liquid glass cards, 3D artwork tilt, wavy scrubber, tabs
├── lib/
│   ├── lyric-search.ts              # Multi-provider middle-lyric resolver + MongoDB lyrics_index
│   ├── track-ranking.ts             # Original-first relevance scorer, deduplicator & seeded mix
│   ├── metadata-cleaner.ts          # Title/artist sanitizer & version classifier
│   ├── des-ecb.ts                   # Pure TypeScript DES-ECB stream URL decryptor
│   ├── rate-limit.ts                # Distributed 2-tier L1 LRU + MongoDB TTL rate limiter
│   ├── security.ts                  # SSRF private IPv4/IPv6 guard, HMAC cookies & single-flight
│   ├── mongodb.ts                   # IPv4-first connection pool + automatic collection indexing
│   └── app-release.ts               # Android OTA release source of truth (v2.3.6)
├── public/
│   ├── .well-known/assetlinks.json  # Android App Links Digital Asset Links verification
│   ├── downloads/RhythmX.apk        # Signed v2.3.6 DirectRelease Android APK (4.5 MB)
│   └── sw.js & manifest.json        # Installable PWA worker & adaptive icons
└── android-native/
    └── app/src/
        ├── main/kotlin/com/rhythmx/app/
        │   ├── MainActivity.kt               # Single-activity Compose host + deep links / shortcuts
        │   ├── RhythmXApplication.kt         # Startup WorkManager & notification channels
        │   ├── audio/
        │   │   ├── PlaybackService.kt        # Media3 MediaLibraryService + notification session
        │   │   ├── SpectrumAnd8DAudioProcessor.kt  # Lock-free 4096-FFT + 8D panner PCM DSP
        │   │   └── RhythmAudioEffects.kt     # 10-band EQ presets + Progenitor Reverb engine
        │   ├── data/
        │   │   ├── RhythmXApi.kt             # OkHttp client + /api/discover + offline lyric fallback
        │   │   ├── PusherSyncClient.kt       # WebSocket client for Listen Together rooms
        │   │   ├── AuthManager.kt            # Firebase Auth + Google Credential Manager
        │   │   └── PreferencesStore.kt       # Persistent user settings, likes, cached catalog
        │   ├── model/Models.kt               # SongDto, TrackRanking, LyricSearchUtils, PartySyncEngine, VoiceCommandPlanner
        │   ├── notifications/RhythmNotifications.kt # Smart music alerts, launch countdown & channels
        │   └── ui/
        │       ├── RhythmXViewModel.kt       # Reactive UDF StateFlow hub & Voice AI DJ executor
        │       ├── screens/                  # Home/Search, ArtistScreen, ExpandedPlayerOverlay, ListenTogether, Settings
        │       └── components/ & theme/      # Haze glass UI kit, Hero canvas, PullToRefreshMascot, ColorUtils
        └── test/kotlin/com/rhythmx/app/
            └── CoreUtilsTest.kt              # 25 JUnit tests covering FFT DSP, sync engine, lyric parser & ranking
```

</details>

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## 🛠️ Tech Stack & Security Architecture

### Complete Technology Stack

| Layer | Web / Cloud Stack (`package.json`) | Android Native Stack (`libs.versions.toml`) |
| :--- | :--- | :--- |
| **Core Runtime** | Next.js `16` (Turbopack) · React `19` · TypeScript `5` | Kotlin `2.3.20` · Android SDK `24 → 36` · AGP `9.0.1` |
| **UI & Animation** | Tailwind CSS `3.4` · Framer Motion · Lucide Icons · Sonner | Jetpack Compose BOM `2026.03.01` · Material 3 · Chris Banes `Haze 1.6.10` |
| **Audio & Media** | Web Audio API Canvas · `jsmediatags` | Jetpack Media3 `1.6.1` (`ExoPlayer` · `MediaSession`) · Coil `2.7.0` · Palette |
| **Data & Networking** | MongoDB Node Driver `7.1` · `lru-cache 11.2` | OkHttp `4.12.0` · `kotlinx-serialization 1.8.1` · Coroutines `1.10.2` · WorkManager `2.10.5` |
| **Real-Time & Auth** | Pusher Server & JS `8.4` · Firebase `12` · `jose` JWT | Firebase Auth (`BOM 33.12`) · Android Credentials `1.5.0` · Google Identity `1.1.1` |
| **Storage & Mobile Shell** | Cloudflare R2 (`S3`) · Cloudinary · Capacitor `8.3.4` | Signed ProGuard/R8 Shrunk Release (`direct` & `play` flavors) |

### Production Hardening (`v2.3+`)

- **Two-Tier Distributed Rate Limiting (`lib/rate-limit.ts`)**: Instant pod-local fixed-window LRU guard (`8,000` slots) backed by atomic MongoDB TTL `rate_limits` counters across all `17` API scopes (`DISCOVER`, `LYRICS`, `PARTY_SYNC`, `SONGS_WRITE`, `AUTH_STRICT`, etc.), emitting standard `X-RateLimit-*` and `Retry-After` headers.
- **SSRF & Transport Hardening (`lib/security.ts`, `next.config.mjs`)**: Explicit IPv4 & IPv6 private/CGNAT/loopback/metadata DNS resolution blocker (`assertSafeExternalHttpsUrl`), `SHA-256` + `timingSafeEqual` secret comparison, strict `Content-Security-Policy`, `HSTS`, and scoped CORS origin allow-listing.
- **Play-Ready Build Hygiene**: Explicit Gradle release keystore validation (`keystore.properties`), R8 full mode shrinking + resource shrinking (`isDebuggable = false`), and separated `direct` vs `play` flavor flags (`ALLOW_SELF_UPDATE_APK`, `ENABLE_DIRECT_SCRAPER`).

<img src="./.github/assets/section-divider.svg" alt="Section Divider" width="100%" />

## 🚀 Getting Started

### Option 1 — Run the Full-Stack Next.js Web Studio Locally

```bash
# 1. Clone the repository
git clone https://github.com/CodeWithBasu/RhythmX.git
cd RhythmX

# 2. Install dependencies
npm install

# 3. Create .env.local (see Environment Keys Reference below)

# 4. Start development server (or run typecheck + production build)
npm run dev
npm run lint && npm run build
```

<details>
<summary><strong>🔑 Environment Keys Reference (<code>.env.local</code> — Key Names Only)</strong></summary>

```env
# Database & Security
DATABASE_URL=
ADMIN_PASSWORD=
CRON_SECRET=

# Pusher Channels (Real-Time Listen Together)
PUSHER_APP_ID=
NEXT_PUBLIC_PUSHER_KEY=
PUSHER_SECRET=
NEXT_PUBLIC_PUSHER_CLUSTER=

# Media Storage (Cloudflare R2 & Cloudinary)
R2_ACCOUNT_ID=
R2_ACCESS_KEY_ID=
R2_SECRET_ACCESS_KEY=
R2_BUCKET_NAME=
NEXT_PUBLIC_R2_PUBLIC_URL=
NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME=
NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET=
CLOUDINARY_API_KEY=
CLOUDINARY_API_SECRET=

# Firebase Authentication
NEXT_PUBLIC_FIREBASE_API_KEY=
NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN=
NEXT_PUBLIC_FIREBASE_PROJECT_ID=
NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET=
NEXT_PUBLIC_FIREBASE_MESSAGING_SENDER_ID=
NEXT_PUBLIC_FIREBASE_APP_ID=
NEXT_PUBLIC_FIREBASE_MEASUREMENT_ID=
```

</details>

---

### Option 2 — Build & Test the Android Native Studio (`Kotlin / Compose`)

<details>
<summary><strong>📱 Android Flavor Matrix, Unit Tests & Signed Release Commands</strong></summary>

| Build Flavor | `ALLOW_SELF_UPDATE_APK` | `ENABLE_DIRECT_SCRAPER` | Target Distribution |
| :--- | :---: | :---: | :--- |
| **`direct`** | `true` | `true` | Direct APK (`v2.3.6` — `public/downloads/RhythmX.apk`) & Alternative Stores |
| **`play`** | `false` | `false` | Policy-clean bundle build without self-updater or direct fallback scrapers |

Run on Windows PowerShell with Android Studio JBR:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
Set-Location android-native

# Run all 25 JUnit tests across both direct & play flavors
.\gradlew.bat :app:testDirectDebugUnitTest :app:testPlayDebugUnitTest --no-daemon

# Build R8-shrunk signed Direct Release APK
.\gradlew.bat :app:assembleDirectRelease --no-daemon
```

> Release builds intentionally enforce keystore signing credentials via `android-native/keystore.properties` or `ANDROID_KEYSTORE_*` environment variables so unsigned release binaries can never ship accidentally.

</details>

---

## 📄 License & Credits

Distributed under the **MIT License** — built with passion for open, fluid, distortion-free music listening across every device.

<div align="center">

<br />

<img src="./.github/assets/footer-wave.svg" alt="RhythmX Footer Motion Wave" width="100%" />

</div>
