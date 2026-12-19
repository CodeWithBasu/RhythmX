import Link from 'next/link';
import { LATEST_ANDROID_RELEASE } from '@/lib/app-release';

export default function AppDownloadPage() {
  return (
    <main className="min-h-screen bg-[#060508] text-white flex items-center justify-center p-6">
      <div className="w-full max-w-sm rounded-[28px] bg-white/[0.04] border border-white/10 p-7 text-center space-y-5">
        <img
          src="/icon.svg"
          alt="RhythmX"
          className="w-16 h-16 mx-auto rounded-2xl ring-1 ring-white/15"
        />
        <div className="space-y-1.5">
          <h1 className="text-2xl font-bold tracking-tight">RhythmX</h1>
          <p className="text-xs text-white/60">
            Android Music App · v{LATEST_ANDROID_RELEASE.latestVersionName} ({LATEST_ANDROID_RELEASE.apkSizeLabel})
          </p>
        </div>
        <a
          href="/downloads/RhythmX.apk"
          download="RhythmX.apk"
          className="block w-full py-3 px-5 rounded-full bg-white text-[#0A090D] text-sm font-bold hover:bg-neutral-100 transition-colors"
        >
          Download RhythmX APK
        </a>
        <div className="flex flex-wrap items-center justify-center gap-x-4 gap-y-2 pt-2 text-[11px] text-white/50">
          <Link href="/privacy" className="hover:text-white transition-colors">
            Privacy Policy
          </Link>
          <Link href="/terms" className="hover:text-white transition-colors">
            Terms
          </Link>
          <Link href="/dmca" className="hover:text-white transition-colors">
            DMCA
          </Link>
          <Link href="/account-deletion" className="hover:text-white transition-colors">
            Delete Account
          </Link>
        </div>
      </div>
    </main>
  );
}
