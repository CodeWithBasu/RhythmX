"use client"

import { useState } from "react"
import { Trash2, Link as LinkIcon, Clock, Home, RefreshCw, Database, AlertTriangle, X } from "lucide-react"
import Link from "next/link"
import { toast } from "sonner"

interface Song {
  id: string
  title: string
  artist?: string
  language: string
  duration: number
  createdAt: string
}

export default function AdminPage() {
  const [isAuthenticated, setIsAuthenticated] = useState(false)
  const [password, setPassword] = useState("")
  const [authError, setAuthError] = useState("")
  const [isAuthenticating, setIsAuthenticating] = useState(false)

  const [songs, setSongs] = useState<Song[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [deletingId, setDeletingId] = useState<string | null>(null)
  const [pendingDelete, setPendingDelete] = useState<Song | null>(null)

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault()
    setIsAuthenticating(true)
    setAuthError("")

    try {
      const res = await fetch('/api/admin/auth', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ password })
      })

      if (res.ok) {
        setIsAuthenticated(true)
        toast.success("Admin session unlocked.")
        fetchSongs()
      } else {
        setAuthError("Invalid password. Please try again.")
        setPassword("")
      }
    } catch {
      setAuthError("Network error. Please try again.")
    } finally {
      setIsAuthenticating(false)
    }
  }

  const fetchSongs = async () => {
    setLoading(true)
    try {
      const res = await fetch('/api/songs')
      if (!res.ok) throw new Error("Failed to fetch")
      const data = await res.json()
      setSongs(data)
      setError(null)
    } catch {
      setError("Failed to load songs from database.")
      toast.error("Failed to load songs from database.")
    } finally {
      setLoading(false)
    }
  }

  const confirmDelete = async () => {
    if (!pendingDelete) return
    const target = pendingDelete
    setDeletingId(target.id)

    try {
      const res = await fetch(`/api/songs?id=${target.id}`, {
        method: 'DELETE',
        headers: { 'x-admin-key': password }
      })
      if (res.ok) {
        setSongs((prev) => prev.filter((s) => s.id !== target.id))
        toast.success(`Deleted "${target.title}".`)
        setPendingDelete(null)
      } else {
        const data = await res.json().catch(() => ({}))
        toast.error(`Failed to delete: ${data.error || 'Unknown error'}`)
      }
    } catch {
      toast.error("Network error while deleting track.")
    } finally {
      setDeletingId(null)
    }
  }

  const formatDuration = (seconds: number) => {
    if (isNaN(seconds) || seconds === null) return "0:00"
    const m = Math.floor(seconds / 60)
    const s = Math.floor(seconds % 60)
    return `${m}:${s.toString().padStart(2, '0')}`
  }

  if (!isAuthenticated) {
    return (
      <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white flex flex-col items-center justify-center p-6 font-sans">
        <div className="max-w-md w-full bg-white/[0.07] backdrop-blur-2xl border border-white/15 rounded-3xl p-8 shadow-[0_24px_64px_rgba(0,0,0,0.5)] relative overflow-hidden">
          <div className="absolute top-0 left-0 w-full h-1 bg-gradient-to-r from-red-600 to-rose-500" />

          <div className="flex flex-col items-center text-center mb-8">
            <div className="p-4 bg-red-600/20 border border-red-500/30 rounded-2xl mb-4">
              <Database className="text-rose-300" size={30} />
            </div>
            <h1 className="text-2xl font-bold tracking-tight">Admin Access</h1>
            <p className="text-white/60 text-sm mt-2">Enter the master password to manage your RhythmX library</p>
          </div>

          <form onSubmit={handleLogin} className="space-y-5">
            <div>
              <input
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter admin password..."
                className="w-full bg-black/35 border border-white/15 rounded-xl px-4 py-3 text-white placeholder:text-white/35 focus:outline-none focus:border-red-500/60 transition-colors"
                autoFocus
              />
            </div>

            {authError && (
              <div className="text-red-200 text-sm text-center bg-red-500/15 border border-red-500/30 py-2.5 rounded-xl">
                {authError}
              </div>
            )}

            <button
              type="submit"
              disabled={isAuthenticating || !password}
              className="w-full py-3.5 bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white font-bold rounded-xl disabled:opacity-50 transition-all flex justify-center items-center gap-2 shadow-[0_8px_24px_rgba(220,38,38,0.35)]"
            >
              {isAuthenticating ? <RefreshCw size={18} className="animate-spin" /> : "Unlock Admin Dashboard"}
            </button>
          </form>

          <div className="mt-8 pt-6 border-t border-white/10 text-center">
            <Link href="/player" className="text-white/55 hover:text-white text-sm transition-colors flex items-center justify-center gap-2">
              <Home size={14} />
              Return to RhythmX Player
            </Link>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white p-6 sm:p-8 font-sans">
      <div className="max-w-5xl mx-auto">
        <header className="flex flex-col sm:flex-row items-start sm:items-center justify-between mb-10 gap-6">
          <div className="flex items-center gap-4">
            <div className="p-3 bg-white/[0.08] backdrop-blur-xl border border-white/15 rounded-2xl">
              <Database className="text-rose-300" size={28} />
            </div>
            <div>
              <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-white">
                Cloud Library Admin
              </h1>
              <p className="text-white/55 text-sm">Manage uploaded tracks in your MongoDB Atlas library</p>
            </div>
          </div>

          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={fetchSongs}
              className="flex items-center gap-2 px-4 py-2.5 bg-white/[0.08] hover:bg-white/[0.15] text-white rounded-full transition-colors border border-white/15 text-sm font-medium"
            >
              <RefreshCw size={15} className={loading && !songs.length ? "animate-spin" : ""} />
              Refresh
            </button>
            <Link
              href="/player"
              className="flex items-center gap-2 px-5 py-2.5 bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white rounded-full transition-all font-semibold text-sm shadow-[0_6px_20px_rgba(220,38,38,0.35)]"
            >
              <Home size={15} />
              Back to Player
            </Link>
          </div>
        </header>

        {error && (
          <div className="bg-red-500/15 border border-red-500/30 text-red-200 p-4 rounded-2xl mb-8 flex items-center gap-3">
            <div className="w-2 h-2 rounded-full bg-red-400" />
            {error}
          </div>
        )}

        <div className="bg-white/[0.06] backdrop-blur-2xl border border-white/15 rounded-3xl flex flex-col shadow-[0_20px_60px_rgba(0,0,0,0.45)] overflow-hidden">
          <div className="p-5 border-b border-white/10 flex justify-between items-center bg-white/[0.03]">
            <h2 className="font-semibold text-white">All Songs ({songs.length})</h2>
            <div className="text-xs text-white/45 uppercase tracking-widest">MongoDB Live</div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-white/[0.04] border-b border-white/10 text-white/50 text-xs tracking-wider uppercase">
                  <th className="p-4 font-semibold">Track Information</th>
                  <th className="p-4 font-semibold hidden sm:table-cell">Category</th>
                  <th className="p-4 font-semibold w-24">Length</th>
                  <th className="p-4 font-semibold w-32 hidden md:table-cell">Added On</th>
                  <th className="p-4 font-semibold w-24 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/10">
                {loading && songs.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="p-12 text-center text-white/55">
                      <div className="flex flex-col items-center gap-3">
                        <RefreshCw size={24} className="animate-spin text-rose-300" />
                        <span>Loading database records...</span>
                      </div>
                    </td>
                  </tr>
                ) : songs.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="p-12 text-center text-white/50">
                      No songs found in the database. Add tracks from the main player!
                    </td>
                  </tr>
                ) : (
                  songs.map((song) => (
                    <tr key={song.id} className="hover:bg-white/[0.04] transition-colors group">
                      <td className="p-4">
                        <div className="font-semibold text-white truncate max-w-[200px] sm:max-w-xs">{song.title}</div>
                        <div className="text-xs text-white/55 truncate max-w-[200px] sm:max-w-xs mt-0.5">
                          {song.artist || "Unknown Artist"}
                        </div>
                        <div className="text-[10px] text-white/35 font-mono truncate max-w-[200px] sm:max-w-xs mt-1 flex items-center gap-1.5">
                          <LinkIcon size={10} />
                          {song.id}
                        </div>
                      </td>
                      <td className="p-4 hidden sm:table-cell">
                        <span className="text-xs px-2.5 py-1 rounded-full bg-white/[0.07] text-white/80 border border-white/10">
                          {song.language}
                        </span>
                      </td>
                      <td className="p-4 text-white/65 text-sm">
                        <div className="flex items-center gap-2">
                          <Clock size={14} className="opacity-50" />
                          {formatDuration(song.duration)}
                        </div>
                      </td>
                      <td className="p-4 text-sm text-white/50 hidden md:table-cell">
                        {song.createdAt
                          ? new Date(song.createdAt).toLocaleDateString(undefined, {
                              year: 'numeric',
                              month: 'short',
                              day: 'numeric',
                            })
                          : 'Unknown'}
                      </td>
                      <td className="p-4 text-right">
                        <button
                          type="button"
                          onClick={() => setPendingDelete(song)}
                          disabled={deletingId === song.id}
                          className="p-2.5 inline-flex items-center justify-center text-red-400/70 hover:text-red-300 hover:bg-red-500/15 rounded-xl transition-all disabled:opacity-50 border border-transparent hover:border-red-500/25"
                          title={`Delete "${song.title}"`}
                        >
                          {deletingId === song.id ? <RefreshCw size={16} className="animate-spin" /> : <Trash2 size={16} />}
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>

      {/* Delete Confirmation Modal */}
      {pendingDelete && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
          onClick={() => !deletingId && setPendingDelete(null)}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-3xl bg-[#1a0207]/95 backdrop-blur-2xl border border-white/15 p-6 shadow-[0_24px_64px_rgba(0,0,0,0.65)] space-y-5"
          >
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-full bg-red-600/20 border border-red-500/35 flex items-center justify-center text-red-400 shrink-0">
                  <AlertTriangle size={20} />
                </div>
                <div>
                  <h3 className="text-lg font-bold text-white">Delete Track</h3>
                  <p className="text-xs text-white/55">This action cannot be undone.</p>
                </div>
              </div>
              <button
                type="button"
                disabled={Boolean(deletingId)}
                onClick={() => setPendingDelete(null)}
                className="p-2 rounded-full bg-white/5 hover:bg-white/15 text-white/60 hover:text-white transition-colors"
              >
                <X size={16} />
              </button>
            </div>

            <p className="text-sm text-white/75 leading-relaxed">
              Are you sure you want to permanently remove <span className="font-semibold text-white">&ldquo;{pendingDelete.title}&rdquo;</span> from MongoDB?
            </p>

            <div className="flex items-center justify-end gap-3 pt-2">
              <button
                type="button"
                disabled={Boolean(deletingId)}
                onClick={() => setPendingDelete(null)}
                className="px-4 py-2.5 rounded-full bg-white/[0.07] hover:bg-white/[0.14] text-sm font-medium text-white/85 transition-colors"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={Boolean(deletingId)}
                onClick={confirmDelete}
                className="px-5 py-2.5 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-sm font-bold text-white shadow-[0_8px_24px_rgba(220,38,38,0.35)] disabled:opacity-50 inline-flex items-center gap-2"
              >
                {deletingId ? <RefreshCw size={15} className="animate-spin" /> : <Trash2 size={15} />}
                Delete Permanently
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
