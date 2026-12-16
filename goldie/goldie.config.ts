import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const appRoot = resolve(here, "..");

export default {
  appRoot,
  appPath: "",
  bundleId: "com.rhythmx.app",
  android: {
    appPath: "../android-native/app/build/outputs/apk/direct/release/app-direct-release.apk",
    applicationId: "com.rhythmx.app",
  },
  devices: ["pixel-10-pro"] as const,
  locales: ["en-US"],
  appearance: "dark" as const,
  frame: { variant: "17-pro-blue" as const },
  theme: {
    background: "linear-gradient(160deg, #2A0614 0%, #120409 48%, #060609 100%)",
    headlineColor: "#FFFFFF",
    subheadColor: "#FDA4AF",
    fontFamily: "dm-sans",
    copyHeightRatio: 0.24,
    deviceWidthRatio: 0.84,
    template: "editorial" as const,
    layout: "classic" as const,
  },
  store: {
    name: "RhythmX",
    subtitle: {
      "en-US": "8D Audio, Visualizers & Live Sync",
    },
    developer: "CodeWithBasu",
    category: "Music & Audio",
    accentColor: "#FB7185",
    description: {
      "en-US":
        "Stream your music with real-time 4096-FFT neon spectrum visualizers, studio 8D spatial panning audio, multilingual middle-lyric search, dynamic blended artist profiles, and Listen Together live party rooms.",
    },
  },
  scenes: [
    {
      kind: "screenshot" as const,
      id: "discover-home",
      flow: "store-01-home",
      headline: {
        "en-US": "Your soundtrack, reimagined",
      },
      subhead: {
        "en-US": "Curated hits and Flow mixes in liquid glass.",
      },
    },
    {
      kind: "screenshot" as const,
      id: "visualizer-8d",
      flow: "store-02-visualizer-8d",
      headline: {
        "en-US": "Feel every frequency live",
      },
      subhead: {
        "en-US": "Real-time 4096-band FFT visualizers tuned for bass.",
      },
    },
    {
      kind: "screenshot" as const,
      id: "search-lyrics",
      flow: "store-03-search-lyrics",
      headline: {
        "en-US": "Search by any lyric line",
      },
      subhead: {
        "en-US": "Find tracks fast across Hindi, English, Punjabi, and Odia.",
      },
    },
    {
      kind: "screenshot" as const,
      id: "artist-blend",
      flow: "store-04-artist-blend",
      headline: {
        "en-US": "Editorial artist worlds",
      },
      subhead: {
        "en-US": "Dynamic palettes blended into every artist profile.",
      },
    },
    {
      kind: "screenshot" as const,
      id: "listen-together",
      flow: "store-05-listen-together",
      headline: {
        "en-US": "Listen in lockstep sync",
      },
      subhead: {
        "en-US": "Host live party rooms with drift-proof playback sync.",
      },
    },
    {
      kind: "preview" as const,
      id: "store-preview",
      segments: [
        {
          id: "01-visualizer",
          flow: "store-preview-01-visualizer",
          holdSeconds: 2.0,
        },
        {
          id: "02-lyrics-artist",
          flow: "store-preview-02-lyrics-artist",
          holdSeconds: 2.0,
        },
        {
          id: "03-party-sync",
          flow: "store-preview-03-party-sync",
          holdSeconds: 2.0,
        },
      ],
    },
  ],
};
