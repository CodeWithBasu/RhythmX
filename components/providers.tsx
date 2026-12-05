"use client"

import { useEffect } from "react"
import { Capacitor } from "@capacitor/core"
import { Toaster } from "sonner"
import { ReloadSplashController } from "@/components/ui/rhythmx-loader"

/**
 * Providers Wrapper
 */
export default function Providers({ children }: { children: React.ReactNode }) {
  useEffect(() => {
    if (
      typeof window !== "undefined" &&
      "serviceWorker" in navigator &&
      !Capacitor.isNativePlatform() &&
      window.location.hostname !== "localhost"
    ) {
      navigator.serviceWorker.register("/sw.js").catch(() => {})
    }
  }, [])

  return (
    <ReloadSplashController>
      {children}
      <Toaster
        theme="dark"
        position="top-center"
        richColors
        closeButton
        toastOptions={{
          style: {
            background: "rgba(24, 2, 7, 0.92)",
            backdropFilter: "blur(20px)",
            border: "1px solid rgba(255, 255, 255, 0.14)",
            color: "#ffffff",
            borderRadius: "18px",
          },
        }}
      />
    </ReloadSplashController>
  )
}
