import type { Metadata, Viewport } from 'next'
import Script from 'next/script'
import './globals.css'
import Providers from '@/components/providers'
import { AuthProvider } from '@/contexts/AuthContext'

const baseUrl = process.env.NEXT_PUBLIC_BASE_URL || 'https://rhythm-x.vercel.app'

export const metadata: Metadata = {
  metadataBase: new URL(baseUrl),
  title: 'RhythmX — Perfect Zero-Latency Music Sync & Visualizer',
  description: 'Experience stunning real-time neon visualizers and perfect multi-device synchronization. Host a party, listen together, and interact with live social reactions. The ultimate way to share your music!',
  generator: 'Next.js',
  manifest: '/manifest.json',
  openGraph: {
    type: 'website',
    url: baseUrl,
    title: 'RhythmX — Synchronized Music Visualizer Party',
    description: 'Zero-latency multi-device audio alignment with interactive social reactions and high-velocity neon visuals.',
    siteName: 'RhythmX',
    images: [{
      url: '/hero-banner.png',
      width: 1200,
      height: 630,
      alt: 'RhythmX Music Visualizer Preview',
    }],
  },
  twitter: {
    card: 'summary_large_image',
    title: 'RhythmX — Feel the Beat Together',
    description: 'Listen to music in perfect sync with friends across any device.',
    images: ['/hero-banner.png'],
  },
  appleWebApp: {
    capable: true,
    statusBarStyle: 'black-translucent',
    title: 'RhythmX',
  },
  icons: {
    icon: [
      { url: '/icon.svg', type: 'image/svg+xml' },
      { url: '/icon-light-32x32.png', sizes: '32x32', type: 'image/png', media: '(prefers-color-scheme: light)' },
      { url: '/icon-dark-32x32.png', sizes: '32x32', type: 'image/png', media: '(prefers-color-scheme: dark)' },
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
        <Script
          src="https://www.googletagmanager.com/gtag/js?id=G-WZCBC7DNZ3"
          strategy="afterInteractive"
        />
        <Script id="google-analytics" strategy="afterInteractive">
          {`
            window.dataLayer = window.dataLayer || [];
            function gtag(){dataLayer.push(arguments);}
            gtag('js', new Date());
            gtag('config', 'G-WZCBC7DNZ3');
          `}
        </Script>
        <AuthProvider>
          <Providers>{children}</Providers>
        </AuthProvider>
      </body>
    </html>
  )
}


