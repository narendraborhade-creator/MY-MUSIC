package com.highfest.music.playback

import com.highfest.music.data.Track
import kotlin.random.Random

data class AutoPlayNextResolution(
  val tracks: List<Track>,
  val startIndex: Int
)

/**
 * Resolves the next queue and track index to start automatically once a track finishes.
 */
object AutoPlayNextResolver {

  fun resolveNext(
    currentTrack: Track?,
    currentQueue: List<Track>,
    libraryTracks: List<Track>,
    currentIndex: Int,
    shuffleEnabled: Boolean,
    randomIndexProvider: (Int) -> Int = { bound -> Random.nextInt(bound) }
  ): AutoPlayNextResolution? {
    if (!shuffleEnabled && currentIndex in 0 until currentQueue.lastIndex) {
      return AutoPlayNextResolution(
        tracks = currentQueue,
        startIndex = currentIndex + 1
      )
    }

    val pool = if (libraryTracks.isNotEmpty()) libraryTracks else currentQueue
    if (pool.isEmpty()) return null

    if (pool.size == 1) {
      val single = pool.first()
      return if (currentTrack == null || single.id != currentTrack.id) {
        AutoPlayNextResolution(tracks = pool, startIndex = 0)
      } else {
        null
      }
    }

    if (shuffleEnabled) {
      val candidateIndices = pool.indices.filter { idx -> pool[idx].id != currentTrack?.id }
      val targetIndex = if (candidateIndices.isNotEmpty()) {
        val pick = randomIndexProvider(candidateIndices.size).coerceIn(0, candidateIndices.lastIndex)
        candidateIndices[pick]
      } else {
        randomIndexProvider(pool.size).coerceIn(0, pool.lastIndex)
      }
      return AutoPlayNextResolution(tracks = pool, startIndex = targetIndex)
    }

    val currentPos = currentTrack?.let { active ->
      pool.indexOfFirst { it.id == active.id }
    } ?: -1
    val nextIndex = if (currentPos >= 0) (currentPos + 1) % pool.size else 0
    return AutoPlayNextResolution(tracks = pool, startIndex = nextIndex)
  }
}
