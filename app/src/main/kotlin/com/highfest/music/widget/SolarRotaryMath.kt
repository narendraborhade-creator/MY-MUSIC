package com.highfest.music.widget

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToLong

object SolarRotaryMath {
  const val STEP_SEEK_MS = 10_000L
  const val START_ANGLE_DEG = 135f
  const val TOTAL_SWEEP_DEG = 270f

  fun computeStepSeekPosition(positionMs: Long, durationMs: Long, deltaMs: Long): Long {
    if (durationMs <= 0L) return 0L
    return (positionMs + deltaMs).coerceIn(0L, durationMs)
  }

  fun computeAngularDeltaDegrees(prevAngleDeg: Float, newAngleDeg: Float): Float {
    if (!prevAngleDeg.isFinite() || !newAngleDeg.isFinite()) return 0f
    val shifted = (newAngleDeg - prevAngleDeg + 540f) % 360f
    val wrapped = if (shifted < 0f) shifted + 360f else shifted
    return wrapped - 180f
  }

  fun computeRotaryDragPosition(
    currentPositionMs: Long,
    durationMs: Long,
    deltaDegrees: Float,
    fullSweepDegrees: Float = TOTAL_SWEEP_DEG
  ): Long {
    if (durationMs <= 0L) return 0L
    val clampedCurrent = currentPositionMs.coerceIn(0L, durationMs)
    if (!deltaDegrees.isFinite() || !fullSweepDegrees.isFinite() || fullSweepDegrees <= 0f) {
      return clampedCurrent
    }
    val deltaMs = ((deltaDegrees.toDouble() / fullSweepDegrees.toDouble()) * durationMs.toDouble())
      .roundToLong()
    return (clampedCurrent + deltaMs).coerceIn(0L, durationMs)
  }

  fun computeArcTapFraction(x: Float, y: Float, width: Float, height: Float): Float {
    if (!x.isFinite() || !y.isFinite() || width <= 0f || height <= 0f) return 0f
    val cx = width * 0.5f
    val cy = height * 0.5f
    val radius = min(width, height) * 0.42f
    val dist = hypot(x - cx, y - cy)

    // Fall back to horizontal scrub if user taps near the dead-center core.
    if (dist < radius * 0.18f) {
      return (x / width).coerceIn(0f, 1f)
    }

    // Dial sweep: starts at 135 deg (bottom-left), spans 270 deg clockwise to 45 deg (bottom-right).
    val rawDeg = Math.toDegrees(atan2((y - cy).toDouble(), (x - cx).toDouble())).toFloat()
    val normalizedDeg = ((rawDeg % 360f) + 360f) % 360f
    val relative = (normalizedDeg - START_ANGLE_DEG + 360f) % 360f
    return when {
      relative <= TOTAL_SWEEP_DEG -> (relative / TOTAL_SWEEP_DEG).coerceIn(0f, 1f)
      relative >= 315f -> 0f
      else -> 1f
    }
  }

  fun fractionToSweepDegrees(fraction: Float): Float {
    val safeFraction = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    return START_ANGLE_DEG + safeFraction * TOTAL_SWEEP_DEG
  }
}
