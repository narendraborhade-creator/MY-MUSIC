package com.highfest.music.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AudioEffectsManager {

  private val _equalizerState = MutableStateFlow(EqualizerState())
  val equalizerState: StateFlow<EqualizerState> = _equalizerState.asStateFlow()

  private var equalizer: Equalizer? = null
  private var bassBoost: BassBoost? = null
  private var attachedSessionId: Int = 0

  fun attachToSession(audioSessionId: Int) {
    if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return

    releaseEffectsOnly()
    attachedSessionId = audioSessionId

    var hardwareBands: List<EqBandState>? = null
    try {
      val eq = Equalizer(0, audioSessionId)
      val numBands = eq.numberOfBands.toInt().coerceAtLeast(0)
      val range = eq.bandLevelRange
      val minMb = range.getOrNull(0)?.toInt() ?: -1500
      val maxMb = range.getOrNull(1)?.toInt() ?: 1500
      val currentBands = _equalizerState.value.bands

      val bands = (0 until numBands).map { index ->
        val centerHz = (eq.getCenterFreq(index.toShort()) / 1000).coerceAtLeast(20)
        val preservedLevel = currentBands.getOrNull(index)?.levelMb ?: 0
        val clamped = preservedLevel.coerceIn(minMb, maxMb)
        EqBandState(
          index = index,
          centerFreqHz = centerHz,
          levelMb = clamped,
          minMb = minMb,
          maxMb = maxMb
        )
      }
      if (bands.isNotEmpty()) {
        hardwareBands = bands
        bands.forEach { band ->
          runCatching {
            eq.setBandLevel(band.index.toShort(), band.levelMb.toShort())
          }
        }
      }
      eq.enabled = _equalizerState.value.enabled
      equalizer = eq
    } catch (_: Exception) {
      equalizer = null
    }

    try {
      val bb = BassBoost(0, audioSessionId)
      val strength = _equalizerState.value.bassBoostStrength.coerceIn(0, 1000)
      if (bb.strengthSupported) {
        bb.setStrength(strength.toShort())
      }
      bb.enabled = _equalizerState.value.enabled && strength > 0
      bassBoost = bb
    } catch (_: Exception) {
      bassBoost = null
    }

    if (hardwareBands != null) {
      _equalizerState.value = _equalizerState.value.copy(bands = hardwareBands)
    }
  }

  fun setEnabled(enabled: Boolean) {
    val current = _equalizerState.value
    _equalizerState.value = current.copy(enabled = enabled)

    try {
      equalizer?.enabled = enabled
    } catch (_: Exception) {
    }
    try {
      bassBoost?.enabled = enabled && current.bassBoostStrength > 0
    } catch (_: Exception) {
    }
  }

  fun setBandLevel(bandIndex: Int, levelMb: Int) {
    val current = _equalizerState.value
    if (bandIndex !in current.bands.indices) return

    val updatedBands = current.bands.map { band ->
      if (band.index == bandIndex) {
        val clamped = levelMb.coerceIn(band.minMb, band.maxMb)
        try {
          equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        } catch (_: Exception) {
        }
        band.copy(levelMb = clamped)
      } else {
        band
      }
    }

    _equalizerState.value = current.copy(
      presetName = "Custom",
      bands = updatedBands
    )
  }

  fun applyPreset(presetName: String) {
    val current = _equalizerState.value
    val targetCurve = PRESET_CURVES[presetName] ?: PRESET_CURVES["Flat"].orEmpty()
    val updatedBands = current.bands.mapIndexed { idx, band ->
      val curveValue = targetCurve.getOrElse(idx) {
        // Interpolate gracefully if device exposes more or fewer than 5 bands
        val mappedIdx = ((idx.toFloat() / current.bands.size.coerceAtLeast(1)) * targetCurve.size)
          .toInt()
          .coerceIn(0, targetCurve.lastIndex.coerceAtLeast(0))
        targetCurve.getOrElse(mappedIdx) { 0 }
      }
      val clamped = curveValue.coerceIn(band.minMb, band.maxMb)
      try {
        equalizer?.setBandLevel(band.index.toShort(), clamped.toShort())
      } catch (_: Exception) {
      }
      band.copy(levelMb = clamped)
    }

    _equalizerState.value = current.copy(
      presetName = presetName,
      bands = updatedBands
    )
  }

  fun setBassBoost(strength: Int) {
    val clamped = strength.coerceIn(0, 1000)
    val current = _equalizerState.value
    _equalizerState.value = current.copy(bassBoostStrength = clamped)

    try {
      bassBoost?.let { bb ->
        if (bb.strengthSupported) {
          bb.setStrength(clamped.toShort())
        }
        bb.enabled = current.enabled && clamped > 0
      }
    } catch (_: Exception) {
    }
  }

  fun release() {
    releaseEffectsOnly()
    attachedSessionId = 0
  }

  private fun releaseEffectsOnly() {
    try {
      equalizer?.release()
    } catch (_: Exception) {
    } finally {
      equalizer = null
    }
    try {
      bassBoost?.release()
    } catch (_: Exception) {
    } finally {
      bassBoost = null
    }
  }

  companion object {
    private val PRESET_CURVES: Map<String, List<Int>> = mapOf(
      "Flat" to listOf(0, 0, 0, 0, 0),
      "2090 Sub-Bass" to listOf(650, 420, 40, 180, 360),
      "Solar Warmth" to listOf(340, 460, 200, -100, -180),
      "Vocal Holo" to listOf(-220, 120, 520, 460, 200),
      "Cyber Clarity" to listOf(140, -120, 180, 540, 680)
    )
  }
}
