package com.highfest.music

import com.highfest.music.widget.SolarRotaryMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SolarRotaryMathTest {

  @Test
  fun computeStepSeekPosition_clampsAndHandlesZeroDuration() {
    assertEquals(0L, SolarRotaryMath.computeStepSeekPosition(15_000L, 0L, 10_000L))
    assertEquals(0L, SolarRotaryMath.computeStepSeekPosition(15_000L, -500L, -10_000L))

    assertEquals(
      35_000L,
      SolarRotaryMath.computeStepSeekPosition(25_000L, 120_000L, SolarRotaryMath.STEP_SEEK_MS)
    )
    assertEquals(
      120_000L,
      SolarRotaryMath.computeStepSeekPosition(115_000L, 120_000L, SolarRotaryMath.STEP_SEEK_MS)
    )
    assertEquals(
      0L,
      SolarRotaryMath.computeStepSeekPosition(4_000L, 120_000L, -SolarRotaryMath.STEP_SEEK_MS)
    )
  }

  @Test
  fun computeAngularDeltaDegrees_wrapsAcrossZero360Boundary() {
    assertEquals(20f, SolarRotaryMath.computeAngularDeltaDegrees(350f, 10f), 0.001f)
    assertEquals(-20f, SolarRotaryMath.computeAngularDeltaDegrees(10f, 350f), 0.001f)
    assertEquals(45f, SolarRotaryMath.computeAngularDeltaDegrees(90f, 135f), 0.001f)
    assertEquals(-45f, SolarRotaryMath.computeAngularDeltaDegrees(135f, 90f), 0.001f)
    assertEquals(0f, SolarRotaryMath.computeAngularDeltaDegrees(Float.NaN, 90f), 0.001f)

    val delta = SolarRotaryMath.computeAngularDeltaDegrees(-710f, 740f)
    assertTrue(delta in -180f..180f)
    assertEquals(10f, delta, 0.001f)
  }

  @Test
  fun computeRotaryDragPosition_mapsSweepAndClampsBounds() {
    val duration = 270_000L
    assertEquals(
      110_000L,
      SolarRotaryMath.computeRotaryDragPosition(100_000L, duration, 10f)
    )
    assertEquals(
      90_000L,
      SolarRotaryMath.computeRotaryDragPosition(100_000L, duration, -10f)
    )
    assertEquals(
      duration,
      SolarRotaryMath.computeRotaryDragPosition(265_000L, duration, 30f)
    )
    assertEquals(
      0L,
      SolarRotaryMath.computeRotaryDragPosition(5_000L, duration, -30f)
    )
    assertEquals(0L, SolarRotaryMath.computeRotaryDragPosition(10_000L, 0L, 45f))
  }

  @Test
  fun computeArcTapFraction_matchesSolarRotaryGeometry() {
    val size = 200f
    // Bottom-left (135 deg) -> start 0.0
    assertEquals(0f, SolarRotaryMath.computeArcTapFraction(40f, 160f, size, size), 0.01f)
    // Top-center (270 deg) -> midpoint 0.5
    assertEquals(0.5f, SolarRotaryMath.computeArcTapFraction(100f, 20f, size, size), 0.01f)
    // Bottom-right (45 deg) -> end 1.0
    assertEquals(1f, SolarRotaryMath.computeArcTapFraction(160f, 160f, size, size), 0.01f)
    // Left (180 deg) -> 45 / 270 = 1/6
    assertEquals(1f / 6f, SolarRotaryMath.computeArcTapFraction(20f, 100f, size, size), 0.01f)
    // Right (0 deg) -> 225 / 270 = 5/6
    assertEquals(5f / 6f, SolarRotaryMath.computeArcTapFraction(180f, 100f, size, size), 0.01f)
  }

  @Test
  fun fractionToSweepDegrees_mapsClampedRange() {
    assertEquals(135f, SolarRotaryMath.fractionToSweepDegrees(-0.2f), 0.001f)
    assertEquals(135f, SolarRotaryMath.fractionToSweepDegrees(0f), 0.001f)
    assertEquals(270f, SolarRotaryMath.fractionToSweepDegrees(0.5f), 0.001f)
    assertEquals(405f, SolarRotaryMath.fractionToSweepDegrees(1f), 0.001f)
    assertEquals(405f, SolarRotaryMath.fractionToSweepDegrees(1.5f), 0.001f)
    assertEquals(135f, SolarRotaryMath.fractionToSweepDegrees(Float.NaN), 0.001f)
  }
}
