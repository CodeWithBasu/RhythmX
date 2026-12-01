"use client"

import { ThemeProvider } from "./theme-provider"
import { Toaster } from "@/components/ui/sonner"

/**
 * Providers Wrapper
 */
export default function Providers({ children }: { children: React.ReactNode }) {
  return (
    <ThemeProvider attribute="class" defaultTheme="dark" enableSystem>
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
    </ThemeProvider>
  )
}
