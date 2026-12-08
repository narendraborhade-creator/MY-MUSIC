package com.highfest.music.playback

import com.highfest.music.data.Track

enum class RepeatModeOption {
  OFF,
  ALL,
  ONE
}

data class EqBandState(
  val index: Int,
  val centerFreqHz: Int,
  val levelMb: Int,
  val minMb: Int,
  val maxMb: Int
) {
  val label: String
    get() = if (centerFreqHz >= 1000) "${centerFreqHz / 1000}kHz" else "${centerFreqHz}Hz"
}

data class EqualizerState(
  val enabled: Boolean = false,
  val presetName: String = "Flat",
  val bands: List<EqBandState> = defaultFallbackBands(),
  val bassBoostStrength: Int = 0
) {
  companion object {
    val presetNames = listOf("Flat", "2090 Sub-Bass", "Solar Warmth", "Vocal Holo", "Cyber Clarity")

    fun defaultFallbackBands(): List<EqBandState> = listOf(
      EqBandState(0, 60, 0, -1500, 1500),
      EqBandState(1, 230, 0, -1500, 1500),
      EqBandState(2, 910, 0, -1500, 1500),
      EqBandState(3, 3600, 0, -1500, 1500),
      EqBandState(4, 14000, 0, -1500, 1500)
    )
  }
}

data class PlaybackUiState(
  val currentTrack: Track? = null,
  val queue: List<Track> = emptyList(),
  val currentIndex: Int = -1,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
  val autoPlayNext: Boolean = true,
  val playbackSpeed: Float = 1.0f,
  val sleepTimerRemainingMs: Long? = null,
  val audioSessionId: Int = 0,
  val spectrumLevels: List<Float> = List(24) { 0.12f }
) {
  val progressFraction: Float
    get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}
