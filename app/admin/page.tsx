"use client"

import { useState, useEffect, useRef, useMemo } from "react"
import { Trash2, Link as LinkIcon, Clock, Home, RefreshCw, Database, AlertTriangle, X, Search, Pencil, Play, Pause, LogOut } from "lucide-react"
import Link from "next/link"
import { API_BASE } from "@/lib/api-base"
import { BatchUploadPanel } from "@/components/ui/batch-upload-panel"
import { toast } from "sonner"

interface Song {
  id: string
  title: string
  artist?: string
  language: string
  mood?: string | null
  url?: string
  duration: number
  createdAt: string
}

export default function AdminPage() {
  const [checkingSession, setCheckingSession] = useState(true)
  const [isAuthenticated, setIsAuthenticated] = useState(false)
  const [password, setPassword] = useState("")
  const [authError, setAuthError] = useState("")
  const [isAuthenticating, setIsAuthenticating] = useState(false)

  const [songs, setSongs] = useState<Song[]>([])
  const [searchQuery, setSearchQuery] = useState("")
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [deletingId, setDeletingId] = useState<string | null>(null)
  const [pendingDelete, setPendingDelete] = useState<Song | null>(null)

  const [editingSong, setEditingSong] = useState<Song | null>(null)
  const [editForm, setEditForm] = useState({ title: "", artist: "", language: "English", mood: "Auto" })
  const [savingEdit, setSavingEdit] = useState(false)

  const [previewId, setPreviewId] = useState<string | null>(null)
  const previewAudioRef = useRef<HTMLAudioElement | null>(null)

  const fetchSongs = async () => {
    setLoading(true)
    try {
      const res = await fetch(`${API_BASE}/api/songs`)
      if (!res.ok) throw new Error("Failed to fetch")
      const data = await res.json()
      setSongs(Array.isArray(data) ? data : [])
      setError(null)
    } catch {
      setError("Failed to load songs from database.")
      toast.error("Failed to load songs from database.")
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    let active = true
    fetch(`${API_BASE}/api/admin/auth`, { credentials: 'include' })
      .then((res) => res.json())
      .then((data) => {
        if (active && data?.authenticated) {
          setIsAuthenticated(true)
          fetchSongs()
        }
      })
      .catch(() => {})
      .finally(() => {
        if (active) setCheckingSession(false)
      })
    return () => {
      active = false
      previewAudioRef.current?.pause()
    }
  }, [])

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault()
    setIsAuthenticating(true)
    setAuthError("")

    try {
      const res = await fetch(`${API_BASE}/api/admin/auth`, {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ password })
      })

      if (res.ok) {
        setIsAuthenticated(true)
        setPassword("")
        toast.success("Admin session unlocked.")
        fetchSongs()
      } else {
        const payload = await res.json().catch(() => ({}))
        setAuthError(payload?.error || "Invalid password. Please try again.")
        setPassword("")
      }
    } catch {
      setAuthError("Network error. Please try again.")
    } finally {
      setIsAuthenticating(false)
    }
  }

  const handleAdminLogout = async () => {
    previewAudioRef.current?.pause()
    setPreviewId(null)
    await fetch(`${API_BASE}/api/admin/auth`, { method: 'DELETE', credentials: 'include' }).catch(() => {})
    setIsAuthenticated(false)
    setSongs([])
    toast.success("Admin dashboard locked.")
  }

  const togglePreview = (song: Song) => {
    const audio = previewAudioRef.current
    if (!audio) return
    if (previewId === song.id && !audio.paused) {
      audio.pause()
      setPreviewId(null)
      return
    }
    const src = song.url || `${API_BASE}/api/songs/${song.id}/stream`
    audio.src = src
    audio.play().then(() => setPreviewId(song.id)).catch(() => {
      setPreviewId(null)
      toast.error("Unable to preview this track.")
    })
  }

  const handleSaveEdit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!editingSong) return
    setSavingEdit(true)
    try {
      const res = await fetch(`${API_BASE}/api/songs`, {
        method: 'PATCH',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          id: editingSong.id,
          title: editForm.title,
          artist: editForm.artist,
          language: editForm.language,
          mood: editForm.mood,
        }),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok && data?.song) {
        setSongs((prev) => prev.map((s) => (s.id === editingSong.id ? data.song : s)))
        setEditingSong(null)
        toast.success("Track metadata updated.")
      } else {
        toast.error(data?.error || "Failed to update track.")
      }
    } catch {
      toast.error("Network error while updating track.")
    } finally {
      setSavingEdit(false)
    }
  }

  const confirmDelete = async () => {
    if (!pendingDelete) return
    const target = pendingDelete
    setDeletingId(target.id)

    try {
      const res = await fetch(`${API_BASE}/api/songs?id=${target.id}`, {
        method: 'DELETE',
        credentials: 'include',
      })
      if (res.ok) {
        if (previewId === target.id) {
          previewAudioRef.current?.pause()
          setPreviewId(null)
        }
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

  const filteredSongs = useMemo(() => {
    const q = searchQuery.trim().toLowerCase()
    if (!q) return songs
    return songs.filter(
      (s) =>
        s.title?.toLowerCase().includes(q) ||
        s.artist?.toLowerCase().includes(q) ||
        s.language?.toLowerCase().includes(q) ||
        s.id.toLowerCase().includes(q)
    )
  }, [songs, searchQuery])

  if (checkingSession) {
    return (
      <div className="min-h-screen bg-[#290008] bg-[radial-gradient(circle_at_20%_20%,_#9e0b23_0%,_#420210_50%,_#0a0002_100%)] text-white flex items-center justify-center">
        <RefreshCw size={24} className="animate-spin text-rose-300" />
      </div>
    )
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
      <audio ref={previewAudioRef} onEnded={() => setPreviewId(null)} className="hidden" />
      <div className="max-w-5xl mx-auto">
        <header className="flex flex-col sm:flex-row items-start sm:items-center justify-between mb-8 gap-6">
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

          <div className="flex flex-wrap gap-2.5">
            <button
              type="button"
              onClick={fetchSongs}
              className="flex items-center gap-2 px-4 py-2.5 bg-white/[0.08] hover:bg-white/[0.15] text-white rounded-full transition-colors border border-white/15 text-sm font-medium"
            >
              <RefreshCw size={15} className={loading && !songs.length ? "animate-spin" : ""} />
              Refresh
            </button>
            <button
              type="button"
              onClick={handleAdminLogout}
              className="flex items-center gap-2 px-4 py-2.5 bg-white/[0.06] hover:bg-red-500/20 text-white/80 hover:text-rose-200 rounded-full transition-colors border border-white/12 text-sm font-medium"
            >
              <LogOut size={15} />
              Lock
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

        <div className="mb-8">
          <BatchUploadPanel
            useCredentials
            getAuthHeaders={async () => ({})}
            onSongsPublished={(added) => {
              if (added.length > 0) {
                setSongs((prev) => [...added, ...prev]);
              }
            }}
          />
        </div>

        <div className="bg-white/[0.06] backdrop-blur-2xl border border-white/15 rounded-3xl flex flex-col shadow-[0_20px_60px_rgba(0,0,0,0.45)] overflow-hidden">
          <div className="p-5 border-b border-white/10 flex flex-col sm:flex-row justify-between items-stretch sm:items-center gap-3 bg-white/[0.03]">
            <h2 className="font-semibold text-white">
              {searchQuery ? `Matching (${filteredSongs.length} / ${songs.length})` : `All Songs (${songs.length})`}
            </h2>
            <div className="relative w-full sm:w-72">
              <Search size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-white/45" />
              <input
                type="search"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search title, artist, or language..."
                className="w-full bg-black/35 border border-white/15 rounded-full pl-9 pr-4 py-1.5 text-sm text-white placeholder:text-white/40 focus:outline-none focus:border-rose-400/50"
              />
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-white/[0.04] border-b border-white/10 text-white/50 text-xs tracking-wider uppercase">
                  <th className="p-4 font-semibold">Track Information</th>
                  <th className="p-4 font-semibold hidden sm:table-cell">Category</th>
                  <th className="p-4 font-semibold w-24">Length</th>
                  <th className="p-4 font-semibold w-32 hidden md:table-cell">Added On</th>
                  <th className="p-4 font-semibold w-36 text-right">Actions</th>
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
                ) : filteredSongs.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="p-12 text-center text-white/50">
                      {searchQuery ? `No tracks matching "${searchQuery}".` : 'No songs found in the database. Add tracks from the main player!'}
                    </td>
                  </tr>
                ) : (
                  filteredSongs.map((song) => (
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
                        <div className="flex flex-wrap gap-1.5">
                          <span className="text-xs px-2.5 py-1 rounded-full bg-white/[0.07] text-white/80 border border-white/10">
                            {song.language}
                          </span>
                          {song.mood && (
                            <span className="text-xs px-2.5 py-1 rounded-full bg-rose-500/20 text-rose-200 border border-rose-400/30">
                              {song.mood}
                            </span>
                          )}
                        </div>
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
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            onClick={() => togglePreview(song)}
                            className={`p-2 rounded-xl transition-all ${
                              previewId === song.id
                                ? 'bg-rose-500/25 text-rose-200 border border-rose-400/40'
                                : 'text-white/65 hover:text-white hover:bg-white/10'
                            }`}
                            title={previewId === song.id ? 'Pause preview' : 'Preview track'}
                          >
                            {previewId === song.id ? <Pause size={15} /> : <Play size={15} />}
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setEditingSong(song)
                              setEditForm({
                                title: song.title,
                                artist: song.artist || "",
                                language: song.language || "English",
                                mood: song.mood || "Auto",
                              })
                            }}
                            className="p-2 text-white/65 hover:text-white hover:bg-white/10 rounded-xl transition-all"
                            title={`Edit "${song.title}"`}
                          >
                            <Pencil size={15} />
                          </button>
                          <button
                            type="button"
                            onClick={() => setPendingDelete(song)}
                            disabled={deletingId === song.id}
                            className="p-2 text-red-400/70 hover:text-red-300 hover:bg-red-500/15 rounded-xl transition-all disabled:opacity-50"
                            title={`Delete "${song.title}"`}
                          >
                            {deletingId === song.id ? <RefreshCw size={15} className="animate-spin" /> : <Trash2 size={15} />}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>

      {/* Edit Metadata Modal */}
      {editingSong && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
          onClick={() => !savingEdit && setEditingSong(null)}
        >
          <form
            onSubmit={handleSaveEdit}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-3xl bg-[#1a0207]/95 backdrop-blur-2xl border border-white/15 p-6 shadow-[0_24px_64px_rgba(0,0,0,0.65)] space-y-4"
          >
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold text-white">Edit Track Metadata</h3>
              <button
                type="button"
                disabled={savingEdit}
                onClick={() => setEditingSong(null)}
                className="p-2 rounded-full bg-white/5 hover:bg-white/15 text-white/60 hover:text-white"
              >
                <X size={16} />
              </button>
            </div>
            <div className="space-y-3">
              <div>
                <label className="text-xs text-white/60 uppercase tracking-wider font-semibold">Title</label>
                <input
                  type="text"
                  required
                  value={editForm.title}
                  onChange={(e) => setEditForm((prev) => ({ ...prev, title: e.target.value }))}
                  className="mt-1 w-full bg-black/40 border border-white/15 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-rose-400/60"
                />
              </div>
              <div>
                <label className="text-xs text-white/60 uppercase tracking-wider font-semibold">Artist</label>
                <input
                  type="text"
                  value={editForm.artist}
                  onChange={(e) => setEditForm((prev) => ({ ...prev, artist: e.target.value }))}
                  className="mt-1 w-full bg-black/40 border border-white/15 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-rose-400/60"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="text-xs text-white/60 uppercase tracking-wider font-semibold">Language</label>
                  <select
                    value={editForm.language}
                    onChange={(e) => setEditForm((prev) => ({ ...prev, language: e.target.value }))}
                    className="mt-1 w-full bg-[#120105] border border-white/15 rounded-xl px-3 py-2.5 text-sm text-white focus:outline-none focus:border-rose-400/60"
                  >
                    {['English', 'Hindi', 'Punjabi', 'Spanish', 'Korean', 'Instrumental'].map((l) => (
                      <option key={l} value={l}>{l}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="text-xs text-white/60 uppercase tracking-wider font-semibold">Mood</label>
                  <select
                    value={editForm.mood}
                    onChange={(e) => setEditForm((prev) => ({ ...prev, mood: e.target.value }))}
                    className="mt-1 w-full bg-[#120105] border border-white/15 rounded-xl px-3 py-2.5 text-sm text-white focus:outline-none focus:border-rose-400/60"
                  >
                    {['Auto', 'Romantic', 'Sad', 'Flight', 'Party', 'Chill'].map((m) => (
                      <option key={m} value={m}>{m}</option>
                    ))}
                  </select>
                </div>
              </div>
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                disabled={savingEdit}
                onClick={() => setEditingSong(null)}
                className="px-4 py-2 rounded-full bg-white/[0.07] hover:bg-white/[0.15] text-sm font-medium text-white/85"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={savingEdit || !editForm.title.trim()}
                className="px-5 py-2 rounded-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-sm font-bold text-white disabled:opacity-50"
              >
                {savingEdit ? 'Saving...' : 'Save Changes'}
              </button>
            </div>
          </form>
        </div>
      )}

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
