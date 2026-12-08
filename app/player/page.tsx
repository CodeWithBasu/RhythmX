import type { Metadata } from "next"
import MusicVisualizer from "@/components/music-visualizer"
import { AndroidAppHandoff } from "@/components/android-app-handoff"

export const metadata: Metadata = {
  title: "RhythmX Player — 8D Audio & Real-Time Visualizer",
  description: "Stream music with real-time visualizers, synced lyrics, offline audio studio, and Party Sync.",
}

export default function PlayerPage() {
  return (
    <main>
      <AndroidAppHandoff />
      <MusicVisualizer />
    </main>
  )
}
