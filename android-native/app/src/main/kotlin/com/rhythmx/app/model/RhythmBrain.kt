package com.rhythmx.app.model

import kotlin.math.abs

/**
 * Clean-room on-device smart auto-queue engine ("RhythmX Brain").
 * Ranks candidate songs using listening momentum (language + mood continuity),
 * liked/followed artist affinity, time-of-day vibe curve, and anti-repetition spacing.
 */
object RhythmBrain {

  fun buildSmartQueue(
    seedSong: SongDto?,
    recentSongs: List<SongDto>,
    pool: List<SongDto>,
    likedIds: Set<String>,
    followedArtists: Set<String>,
    alreadyQueuedKeys: Set<String> = emptySet(),
    hourOfDay: Int = 18,
    limit: Int = 15,
    seed: Long = System.currentTimeMillis() / 60_000L,
  ): List<SongDto> {
    if (pool.isEmpty() || limit <= 0) return emptyList()

    val normalizedFollowed = followedArtists.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
    val recentKeys = recentSongs.take(12).map { it.songKey }.toSet()
    val excludeKeys = buildSet {
      addAll(alreadyQueuedKeys)
      seedSong?.songKey?.let { add(it) }
    }

    // Derive momentum signals from seed + last 3 played tracks
    val momentumBasis = buildList {
      if (seedSong != null) add(seedSong)
      addAll(recentSongs.take(3))
    }
    val preferredLangs = momentumBasis
      .map { it.language.trim().lowercase() }
      .filter { it.isNotBlank() }
      .groupingBy { it }
      .eachCount()
    val preferredMoods = momentumBasis
      .mapNotNull { it.mood?.trim()?.lowercase()?.takeIf { m -> m.isNotBlank() } }
      .groupingBy { it }
      .eachCount()
    val likedArtists = pool
      .asSequence()
      .filter { it.songKey in likedIds }
      .map { it.resolvedArtist.trim().lowercase() }
      .filter { it.isNotBlank() }
      .toSet()

    val timeBoostMoods = when (hourOfDay) {
      in 5..10 -> setOf("feel good", "fresh", "relax", "focus", "morning")
      in 11..16 -> setOf("trending", "hits", "workout", "energized", "commute")
      in 17..21 -> setOf("party", "romantic", "love", "feel good", "trending")
      else -> setOf("chill", "relax", "sad", "sleep", "focus", "romance")
    }

    val candidates = pool
      .distinctBy { it.songKey }
      .filter { it.songKey !in excludeKeys }
    if (candidates.isEmpty()) return emptyList()

    val scored = candidates.map { song ->
      val lang = song.language.trim().lowercase()
      val mood = song.mood?.trim()?.lowercase().orEmpty()
      val artist = song.resolvedArtist.trim().lowercase()

      var score = 10
      // Momentum continuity
      score += (preferredLangs[lang] ?: 0) * 14
      if (mood.isNotBlank()) {
        score += (preferredMoods[mood] ?: 0) * 18
        if (timeBoostMoods.any { mood.contains(it) }) score += 10
      }
      // User affinity
      if (artist.isNotBlank() && artist in normalizedFollowed) score += 22
      if (artist.isNotBlank() && artist in likedArtists) score += 12
      if (song.songKey in likedIds) score += 8
      // Popularity / verified artwork soft signal
      if (!song.imageUrl.isNullOrBlank()) score += 3
      // Novelty penalty so recently played songs rotate back gracefully
      if (song.songKey in recentKeys) score -= 24
      // Deterministic tiny jitter so sessions feel alive without erratic jumps
      val hash = abs((song.songKey.hashCode().toLong() xor seed) * 2654435761L) % 9L
      score += hash.toInt()
      song to score
    }.sortedByDescending { it.second }

    // Spread consecutive artists so the queue never stacks the same artist back-to-back
    val picked = mutableListOf<SongDto>()
    val remaining = scored.map { it.first }.toMutableList()
    var lastArtist = seedSong?.resolvedArtist?.trim()?.lowercase().orEmpty()

    while (picked.size < limit && remaining.isNotEmpty()) {
      val nextIdx = remaining.indexOfFirst {
        val a = it.resolvedArtist.trim().lowercase()
        a.isBlank() || a != lastArtist
      }.takeIf { it >= 0 } ?: 0
      val next = remaining.removeAt(nextIdx)
      picked.add(next)
      lastArtist = next.resolvedArtist.trim().lowercase()
    }
    return picked
  }
}
