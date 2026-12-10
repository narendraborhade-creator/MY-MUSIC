package com.highfest.music.widget

import com.highfest.music.data.Track
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.playback.RepeatModeOption
import java.util.Locale

enum class WidgetSizeTier {
  COMPACT_4X1,
  EXPANDED_4X2
}

object WidgetSizeResolver {
  private const val EXPANDED_MIN_HEIGHT_DP = 110

  fun resolveTier(minWidthDp: Int, minHeightDp: Int): WidgetSizeTier {
    return if (minHeightDp >= EXPANDED_MIN_HEIGHT_DP) {
      WidgetSizeTier.EXPANDED_4X2
    } else {
      WidgetSizeTier.COMPACT_4X1
    }
  }
}

data class HighFestWidgetSnapshot(
  val track: Track?,
  val isPlaying: Boolean,
  val isFavorite: Boolean,
  val shuffleEnabled: Boolean,
  val repeatMode: RepeatModeOption,
  val positionMs: Long,
  val durationMs: Long,
  val queueSize: Int,
  val hasPermission: Boolean,
  val designConfig: DesignStudioConfig
) {
  private val effectiveDurationMs: Long
    get() = if (durationMs > 0L) durationMs else (track?.durationMs ?: 0L).coerceAtLeast(0L)

  val progressFraction: Float
    get() {
      val total = effectiveDurationMs
      if (total <= 0L) return 0f
      val clampedPos = positionMs.coerceIn(0L, total)
      return (clampedPos.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

  val progressPercent: Int
    get() {
      val total = effectiveDurationMs
      if (total <= 0L) return 0
      val clampedPos = positionMs.coerceIn(0L, total)
      return ((clampedPos.toDouble() / total.toDouble()) * 100.0)
        .toInt()
        .coerceIn(0, 100)
    }

  val titleText: String
    get() = when {
      !hasPermission -> "Audio Permission Needed"
      track != null -> track.title.ifBlank { "Untitled Track" }
      else -> "High FEST"
    }

  val subtitleText: String
    get() = when {
      !hasPermission -> "Tap to open High FEST & grant access"
      track != null -> {
        val artist = track.artist.ifBlank { "Unknown Artist" }
        val album = track.album.trim()
        if (album.isNotEmpty() && !album.equals(artist, ignoreCase = true)) {
          "$artist · $album"
        } else {
          artist
        }
      }
      queueSize > 0 -> "$queueSize tracks ready · Tap to play"
      else -> "Tap to launch futuristic audio"
    }

  val currentTimeText: String
    get() = formatWidgetDuration(positionMs)

  val totalTimeText: String
    get() = formatWidgetDuration(effectiveDurationMs)

  val timeReadoutText: String
    get() = "$currentTimeText / $totalTimeText"

  val badgeText: String
    get() = if (track != null) {
      "${track.formatBadge} · ${designConfig.presetName.uppercase(Locale.US)}"
    } else {
      "HIGH FEST · ${designConfig.presetName.uppercase(Locale.US)}"
    }
}

fun formatWidgetDuration(ms: Long): String {
  if (ms <= 0L) return "00:00"
  val totalSeconds = ms / 1000L
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0L) {
    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}
