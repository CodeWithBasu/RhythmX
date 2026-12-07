"use client";
import React, { useEffect, useState } from 'react';
import Link from 'next/link';
import ListenerShowcase3D from '@/components/ui/listener-showcase-3d';
import { Header } from '@/components/ui/header';
import { Footer } from '@/components/ui/footer';
import { Mail, Lock, ArrowRight, Eye, EyeOff } from 'lucide-react';
import { useAuth } from '@/contexts/AuthContext';
import { useRouter } from 'next/navigation';

import { auth } from '@/lib/firebase';
import { signInWithEmailAndPassword, sendPasswordResetEmail } from 'firebase/auth';

export default function SignInPage() {
  const { user, signInWithGoogle } = useAuth();
  const router = useRouter();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [isResetMode, setIsResetMode] = useState(false);
  const [resetSent, setResetSent] = useState(false);

  const handleResetPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    if (!email) {
      setError('Please enter your email address.');
      return;
    }

    try {
      setLoading(true);
      await sendPasswordResetEmail(auth, email.trim());
      setResetSent(true);
    } catch (err: any) {
      console.error(err);
      let friendlyMessage = err.message || 'Failed to send reset email.';
      if (err.code === 'auth/user-not-found') friendlyMessage = 'No account found with this email.';
      if (err.code === 'auth/invalid-email') friendlyMessage = 'Please enter a valid email address.';
      setError(friendlyMessage);
    } finally {
      setLoading(false);
    }
  };

  const handleSignIn = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    if (!email || !password) {
      setError('Please enter your email and password.');
      return;
    }

    try {
      setLoading(true);
      await signInWithEmailAndPassword(auth, email.trim(), password);
    } catch (err: any) {
      console.error(err);
      let friendlyMessage = err.message || 'Failed to sign in. Please check your credentials.';
      if (
        err.code === 'auth/invalid-credential' ||
        err.code === 'auth/user-not-found' ||
        err.code === 'auth/wrong-password'
      ) {
        friendlyMessage = 'Invalid email or password.';
      } else if (err.code === 'auth/too-many-requests') {
        friendlyMessage = 'Too many failed login attempts. Please try again later.';
      } else if (err.code === 'auth/operation-not-allowed') {
        friendlyMessage = 'Email/Password auth is disabled in Firebase. Please enable it in the Firebase Console.';
      }
      setError(friendlyMessage);
    } finally {
      setLoading(false);
    }
  };

  const handleGoogleSignIn = async () => {
    setError('');
    try {
      setLoading(true);
      await signInWithGoogle();
    } catch (err: any) {
      console.error(err);
      setError('Google sign-in was cancelled or failed. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (user) {
      router.push('/player');
    }
  }, [user, router]);

  return (
    <div className="min-h-screen flex flex-col bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white">
      <Header />

      <main className="flex-1 flex items-center justify-center pt-24 pb-12 px-4 relative overflow-hidden">
        {/* Background ambient light */}
        <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[720px] h-[720px] bg-red-600/15 rounded-full blur-[130px] pointer-events-none" />

        <div className="w-full max-w-[1000px] grid lg:grid-cols-2 gap-12 lg:gap-20 items-center z-10">
          {/* Left Column: Sign In Form */}
          <div className="flex flex-col gap-6 p-8 rounded-3xl bg-white/[0.07] backdrop-blur-2xl border border-white/15 shadow-[0_20px_60px_rgba(0,0,0,0.45)]">
            <div className="flex flex-col space-y-2">
              <h1 className="text-3xl font-bold tracking-tight text-white">
                {isResetMode ? 'Reset password' : 'Welcome back'}
              </h1>
              <p className="text-white/65 text-sm">
                {isResetMode
                  ? 'Enter your email address and we will send you a link to reset your password.'
                  : 'Enter your credentials to access your RhythmX library and visualizers.'}
              </p>
            </div>

            {resetSent ? (
              <div className="flex flex-col gap-4 mt-4">
                <div className="p-4 rounded-xl bg-emerald-500/15 border border-emerald-500/30 text-emerald-300 text-sm text-center">
                  Password reset email sent! Check your inbox.
                </div>
                <button
                  type="button"
                  onClick={() => {
                    setIsResetMode(false);
                    setResetSent(false);
                  }}
                  className="inline-flex items-center justify-center w-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white text-sm font-semibold py-3.5 rounded-xl transition-all mt-2"
                >
                  Back to Sign In
                </button>
              </div>
            ) : (
              <form className="flex flex-col gap-4 mt-2" onSubmit={isResetMode ? handleResetPassword : handleSignIn}>
                {error && (
                  <div className="p-3 rounded-xl bg-red-500/15 border border-red-500/30 text-red-200 text-sm">
                    {error}
                  </div>
                )}

                <div className="flex flex-col gap-2">
                  <label className="text-sm font-medium text-white/80">Email address</label>
                  <div className="relative">
                    <Mail className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-white/40" />
                    <input
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="name@example.com"
                      className="w-full bg-black/30 border border-white/15 rounded-xl pl-10 pr-4 py-2.5 text-white placeholder:text-white/35 focus:outline-none focus:ring-2 focus:ring-red-500/45 focus:border-red-500/50 transition-all"
                    />
                  </div>
                </div>

                {!isResetMode && (
                  <div className="flex flex-col gap-2">
                    <div className="flex items-center justify-between">
                      <label className="text-sm font-medium text-white/80">Password</label>
                      <button
                        type="button"
                        onClick={() => {
                          setIsResetMode(true);
                          setError('');
                        }}
                        className="text-xs font-medium text-rose-300 hover:text-white transition-colors"
                      >
                        Forgot password?
                      </button>
                    </div>
                    <div className="relative">
                      <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-white/40" />
                      <input
                        type={showPassword ? 'text' : 'password'}
                        required
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        placeholder="••••••••"
                        className="w-full bg-black/30 border border-white/15 rounded-xl pl-10 pr-11 py-2.5 text-white placeholder:text-white/35 focus:outline-none focus:ring-2 focus:ring-red-500/45 focus:border-red-500/50 transition-all"
                      />
                      <button
                        type="button"
                        onClick={() => setShowPassword((prev) => !prev)}
                        aria-label={showPassword ? 'Hide password' : 'Show password'}
                        className="absolute right-3 top-1/2 -translate-y-1/2 p-1 text-white/45 hover:text-white transition-colors"
                      >
                        {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                      </button>
                    </div>
                  </div>
                )}

                <button
                  disabled={loading}
                  type="submit"
                  className="inline-flex items-center justify-center gap-2 w-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white text-sm font-semibold mt-3 py-3.5 rounded-xl transition-all hover:scale-[1.01] shadow-[0_8px_24px_rgba(220,38,38,0.35)] disabled:pointer-events-none disabled:opacity-50 disabled:hover:scale-100"
                >
                  {loading ? (isResetMode ? 'Sending...' : 'Signing In...') : isResetMode ? 'Send Reset Link' : 'Sign In'}
                  <ArrowRight className="w-4 h-4" />
                </button>

                {isResetMode && (
                  <button
                    type="button"
                    onClick={() => {
                      setIsResetMode(false);
                      setError('');
                    }}
                    className="text-sm text-center mt-2 text-white/60 hover:text-white transition-colors"
                  >
                    Back to Sign In
                  </button>
                )}
              </form>
            )}

            {!isResetMode && !resetSent && (
              <>
                <div className="relative flex items-center py-1">
                  <div className="flex-grow border-t border-white/15" />
                  <span className="flex-shrink-0 mx-4 text-white/45 text-xs uppercase tracking-wider">Or continue with</span>
                  <div className="flex-grow border-t border-white/15" />
                </div>

                <button
                  type="button"
                  disabled={loading}
                  onClick={handleGoogleSignIn}
                  className="inline-flex items-center justify-center gap-2 w-full border bg-white/[0.05] border-white/15 text-white text-sm font-medium hover:bg-white/[0.12] h-12 rounded-xl transition-colors disabled:pointer-events-none disabled:opacity-50"
                >
                  <svg className="w-5 h-5" viewBox="0 0 24 24">
                    <path
                      fill="currentColor"
                      d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"
                    />
                    <path
                      fill="#34A853"
                      d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"
                    />
                    <path
                      fill="#FBBC05"
                      d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"
                    />
                    <path
                      fill="#EA4335"
                      d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"
                    />
                  </svg>
                  Continue with Google
                </button>

                <p className="text-center text-sm text-white/65 mt-2">
                  Don&apos;t have an account?{' '}
                  <Link href="/signup" className="text-rose-300 font-semibold hover:text-white transition-colors">
                    Sign up
                  </Link>
                </p>
              </>
            )}
          </div>

          {/* Right Column: Interactive 3D Headphone Listener Showcase */}
          <div className="hidden lg:flex flex-col items-start justify-center p-0 lg:pl-8">
            <div className="mb-8 text-left space-y-4 max-w-md">
              <h2 className="text-4xl font-bold text-white leading-tight">Join the next generation of audio</h2>
              <p className="text-white/65 text-base">
                Experience your music like never before with real-time visualizers, 8D spatial audio, and zero-latency party sync.
              </p>
            </div>

            <ListenerShowcase3D />
          </div>
        </div>
      </main>

      <Footer />
    </div>
  );
}











