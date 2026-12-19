import type { Metadata, Viewport } from 'next'
import './globals.css'

const baseUrl = process.env.NEXT_PUBLIC_BASE_URL || 'https://rhythm-x.vercel.app'

export const metadata: Metadata = {
  metadataBase: new URL(baseUrl),
  title: 'RhythmX — Android Music App & Sync Backend',
  description: 'Official download, Listen Together party handoff, Play Store compliance pages, and backend API for the RhythmX Android app.',
  icons: {
    icon: [
      { url: '/icon.svg', type: 'image/svg+xml' },
      { url: '/icon-192x192.png', sizes: '192x192', type: 'image/png' },
      { url: '/icon-512x512.png', sizes: '512x512', type: 'image/png' },
    ],
    shortcut: '/favicon.ico',
    apple: [
      { url: '/apple-icon.png', sizes: '180x180', type: 'image/png' },
    ],
  },
}

export const viewport: Viewport = {
  themeColor: '#07080d',
}

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode
}>) {
  return (
    <html lang="en" className="dark" suppressHydrationWarning>
      <body className="font-sans antialiased text-white bg-[#0a0002]">
        {children}
      </body>
    </html>
  )
}


