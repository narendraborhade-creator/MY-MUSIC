package com.highfest.music.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.PresetVault
import com.highfest.music.design.VisualizerStyle
import com.highfest.music.ui.theme.HighFestDynamicTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun AudioVisualizerStage(
  style: VisualizerStyle,
  config: DesignStudioConfig,
  isPlaying: Boolean,
  spectrumLevels: List<Float>,
  progressFraction: Float,
  albumBitmap: Bitmap?,
  onSeekFraction: ((Float) -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val clampedProgress = progressFraction.coerceIn(0f, 1f)
  val glow = config.glowIntensity.coerceIn(0.2f, 1.8f)
  val albumImageBitmap = remember(albumBitmap) { albumBitmap?.asImageBitmap() }

  val infiniteTransition = rememberInfiniteTransition(label = "visualizerMotion")
  val phase by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(
        durationMillis = if (isPlaying) 3200 else 7800,
        easing = LinearEasing
      ),
      repeatMode = RepeatMode.Restart
    ),
    label = "visualizerPhase"
  )

  val normalizedBands = remember(spectrumLevels, isPlaying, phase) {
    resampleBands(spectrumLevels, bandCount = 24, isPlaying = isPlaying, phase = phase)
  }

  // Peak hold tracker for TACTICAL_BARS
  val currentBands by rememberUpdatedState(normalizedBands)
  var peakCaps by remember { mutableStateOf(List(24) { 0.08f }) }
  LaunchedEffect(style) {
    if (style == VisualizerStyle.TACTICAL_BARS) {
      while (true) {
        val latest = currentBands
        peakCaps = List(24) { idx ->
          val incoming = latest.getOrElse(idx) { 0f }
          val decayed = (peakCaps.getOrElse(idx) { 0f } - 0.022f).coerceAtLeast(0.05f)
          max(incoming, decayed)
        }
        delay(45L)
      }
    }
  }

  val currentSeekCallback by rememberUpdatedState(onSeekFraction)
  val gestureModifier = if (onSeekFraction != null) {
    Modifier
      .pointerInput(style) {
        detectTapGestures { offset ->
          val fraction = computeSeekFraction(
            style = style,
            offset = offset,
            width = size.width.toFloat(),
            height = size.height.toFloat()
          )
          currentSeekCallback?.invoke(fraction)
        }
      }
      .pointerInput(style) {
        detectDragGestures { change, _ ->
          change.consume()
          val fraction = computeSeekFraction(
            style = style,
            offset = change.position,
            width = size.width.toFloat(),
            height = size.height.toFloat()
          )
          currentSeekCallback?.invoke(fraction)
        }
      }
  } else {
    Modifier
  }

  Canvas(
    modifier = modifier
      .fillMaxSize()
      .then(gestureModifier)
  ) {
    when (style) {
      VisualizerStyle.PLASMA_WAVE -> drawPlasmaWave(
        config = config,
        bands = normalizedBands,
        progress = clampedProgress,
        phase = phase,
        isPlaying = isPlaying,
        glow = glow
      )

      VisualizerStyle.QUANTUM_ORB -> drawQuantumOrb(
        config = config,
        bands = normalizedBands,
        progress = clampedProgress,
        phase = phase,
        isPlaying = isPlaying,
        glow = glow,
        albumImage = albumImageBitmap
      )

      VisualizerStyle.SOLAR_ROTARY -> drawSolarRotary(
        config = config,
        bands = normalizedBands,
        progress = clampedProgress,
        phase = phase,
        isPlaying = isPlaying,
        glow = glow
      )

      VisualizerStyle.TACTICAL_BARS -> drawTacticalBars(
        config = config,
        bands = normalizedBands,
        peaks = peakCaps,
        progress = clampedProgress,
        glow = glow
      )
    }
  }
}

@Composable
fun MiniWaveformBar(
  isPlaying: Boolean,
  config: DesignStudioConfig,
  spectrumLevels: List<Float>,
  modifier: Modifier = Modifier
) {
  val infiniteTransition = rememberInfiniteTransition(label = "miniWave")
  val phase by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = if (isPlaying) 1400 else 3600, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "miniPhase"
  )

  val bands = remember(spectrumLevels, isPlaying, phase) {
    resampleBands(spectrumLevels, bandCount = 12, isPlaying = isPlaying, phase = phase)
  }

  Canvas(modifier = modifier) {
    val count = bands.size
    if (count == 0 || size.width <= 0f || size.height <= 0f) return@Canvas
    val slotWidth = size.width / count
    val barWidth = (slotWidth * 0.54f).coerceAtLeast(2.dp.toPx())
    val minHeight = (size.height * 0.16f).coerceAtLeast(3.dp.toPx())
    val maxHeight = size.height * 0.92f

    for (i in 0 until count) {
      val fraction = i / (count - 1).coerceAtLeast(1).toFloat()
      val level = if (isPlaying) bands[i] else 0.16f + 0.08f * sin(phase + i * 0.5f)
      val barH = (minHeight + (maxHeight - minHeight) * level.coerceIn(0.05f, 1f))
      val x = i * slotWidth + (slotWidth - barWidth) * 0.5f
      val y = (size.height - barH) * 0.5f
      val barColor = lerp(config.primaryAccent, config.secondaryAccent, fraction)

      drawRoundRect(
        color = barColor.copy(alpha = if (isPlaying) 0.92f else 0.45f),
        topLeft = Offset(x, y),
        size = Size(barWidth, barH),
        cornerRadius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
      )
    }
  }
}

private fun computeSeekFraction(
  style: VisualizerStyle,
  offset: Offset,
  width: Float,
  height: Float
): Float {
  if (width <= 0f || height <= 0f) return 0f
  if (style != VisualizerStyle.SOLAR_ROTARY) {
    return (offset.x / width).coerceIn(0f, 1f)
  }

  val cx = width * 0.5f
  val cy = height * 0.5f
  val radius = min(width, height) * 0.42f
  val dist = hypot(offset.x - cx, offset.y - cy)

  // Fall back to horizontal scrub if user taps near the dead-center core
  if (dist < radius * 0.18f) {
    return (offset.x / width).coerceIn(0f, 1f)
  }

  // Dial sweep: starts at 135 deg (bottom-left), spans 270 deg clockwise to 45 deg (bottom-right)
  val rawDeg = Math.toDegrees(atan2((offset.y - cy).toDouble(), (offset.x - cx).toDouble())).toFloat()
  val normalizedDeg = (rawDeg + 360f) % 360f
  val relative = (normalizedDeg - 135f + 360f) % 360f
  return when {
    relative <= 270f -> (relative / 270f).coerceIn(0f, 1f)
    relative >= 315f -> 0f
    else -> 1f
  }
}

private fun resampleBands(
  source: List<Float>,
  bandCount: Int,
  isPlaying: Boolean,
  phase: Float
): List<Float> {
  if (bandCount <= 0) return emptyList()
  val hasLiveEnergy = source.isNotEmpty() && source.any { it > 0.02f }
  return List(bandCount) { i ->
    val t = i.toFloat() / (bandCount - 1).coerceAtLeast(1).toFloat()
    val raw = if (source.isNotEmpty()) {
      val mapped = t * (source.size - 1)
      val low = mapped.toInt().coerceIn(0, source.lastIndex)
      val high = (low + 1).coerceIn(0, source.lastIndex)
      val frac = mapped - low
      source[low] * (1f - frac) + source[high] * frac
    } else {
      0f
    }

    val ambient = if (isPlaying) {
      val wave1 = 0.30f + 0.22f * sin(phase * 1.6f + i * 0.48f)
      val wave2 = 0.18f * cos(phase * 2.3f - i * 0.31f)
      (wave1 + wave2).coerceIn(0.10f, 0.88f)
    } else {
      (0.10f + 0.04f * sin(phase + i * 0.4f)).coerceIn(0.05f, 0.22f)
    }

    val combined = if (hasLiveEnergy) {
      (raw * 0.85f + ambient * 0.25f)
    } else {
      ambient
    }
    combined.coerceIn(0.04f, 1f)
  }
}

private fun DrawScope.drawPlasmaWave(
  config: DesignStudioConfig,
  bands: List<Float>,
  progress: Float,
  phase: Float,
  isPlaying: Boolean,
  glow: Float
) {
  val w = size.width
  val h = size.height
  val centerY = h * 0.52f
  val maxAmp = h * 0.34f
  val activeBoost = if (isPlaying) 1f else 0.34f

  // Subtle horizontal baseline + telemetry rails
  drawLine(
    color = config.textSecondary.copy(alpha = 0.16f),
    start = Offset(0f, centerY),
    end = Offset(w, centerY),
    strokeWidth = 1.dp.toPx()
  )

  val layerColors = listOf(
    config.tertiaryAccent,
    config.secondaryAccent,
    config.primaryAccent
  )
  val layerSpeeds = listOf(0.85f, -1.15f, 1.45f)
  val layerScales = listOf(0.55f, 0.78f, 1.0f)

  layerColors.forEachIndexed { layerIdx, color ->
    val path = Path()
    val fillPath = Path()
    val samples = 44
    var prevX = 0f
    var prevY = centerY

    for (s in 0..samples) {
      val frac = s / samples.toFloat()
      val x = frac * w
      val bandIndex = (frac * (bands.size - 1)).roundToInt().coerceIn(0, bands.lastIndex)
      val energy = bands[bandIndex]
      val env = sin(frac * PI).toFloat()
      val harmonic = sin(frac * 9.5f + phase * layerSpeeds[layerIdx] + layerIdx * 1.4f) *
        cos(frac * 4.2f - phase * 0.7f)
      val y = centerY + harmonic * maxAmp * energy * env * layerScales[layerIdx] * activeBoost

      if (s == 0) {
        path.moveTo(x, y)
        fillPath.moveTo(x, centerY)
        fillPath.lineTo(x, y)
      } else {
        val midX = (prevX + x) * 0.5f
        val midY = (prevY + y) * 0.5f
        path.quadraticTo(prevX, prevY, midX, midY)
        fillPath.quadraticTo(prevX, prevY, midX, midY)
      }
      prevX = x
      prevY = y
    }

    path.lineTo(w, centerY)
    fillPath.lineTo(w, centerY)
    fillPath.close()

    if (layerIdx == 2) {
      drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
          colors = listOf(
            color.copy(alpha = (0.22f * glow).coerceIn(0.06f, 0.38f)),
            Color.Transparent
          ),
          startY = centerY - maxAmp,
          endY = centerY + maxAmp * 0.8f
        )
      )
    }

    // Outer plasma glow stroke
    drawPath(
      path = path,
      color = color.copy(alpha = (0.20f * glow).coerceIn(0.06f, 0.42f)),
      style = Stroke(width = (7f + layerIdx * 2f).dp.toPx(), cap = StrokeCap.Round)
    )
    // Sharp core filament
    drawPath(
      path = path,
      color = color.copy(alpha = 0.72f + layerIdx * 0.09f),
      style = Stroke(width = (1.6f + layerIdx * 0.55f).dp.toPx(), cap = StrokeCap.Round)
    )
  }

  // Progress rail + glowing cursor
  val cursorX = w * progress
  val railY = h * 0.90f
  drawLine(
    color = config.textSecondary.copy(alpha = 0.22f),
    start = Offset(0f, railY),
    end = Offset(w, railY),
    strokeWidth = 2.5.dp.toPx(),
    cap = StrokeCap.Round
  )
  drawLine(
    brush = Brush.horizontalGradient(
      colors = listOf(config.primaryAccent, config.secondaryAccent)
    ),
    start = Offset(0f, railY),
    end = Offset(cursorX, railY),
    strokeWidth = 3.dp.toPx(),
    cap = StrokeCap.Round
  )
  drawLine(
    brush = Brush.verticalGradient(
      colors = listOf(
        Color.Transparent,
        config.primaryAccent.copy(alpha = 0.75f),
        config.secondaryAccent.copy(alpha = 0.85f)
      )
    ),
    start = Offset(cursorX, h * 0.14f),
    end = Offset(cursorX, railY),
    strokeWidth = 1.5.dp.toPx()
  )
  drawCircle(
    color = config.primaryAccent.copy(alpha = (0.30f * glow).coerceAtMost(0.55f)),
    radius = 9.dp.toPx(),
    center = Offset(cursorX, railY)
  )
  drawCircle(
    color = config.textPrimary,
    radius = 4.dp.toPx(),
    center = Offset(cursorX, railY)
  )
}

private fun DrawScope.drawQuantumOrb(
  config: DesignStudioConfig,
  bands: List<Float>,
  progress: Float,
  phase: Float,
  isPlaying: Boolean,
  glow: Float,
  albumImage: ImageBitmap?
) {
  val cx = size.width * 0.5f
  val cy = size.height * 0.5f
  val maxRadius = min(size.width, size.height) * 0.44f
  val avgEnergy = bands.average().toFloat().coerceIn(0.05f, 1f)
  val pulseScale = if (isPlaying) 1f + avgEnergy * 0.08f else 1f

  // Gravitational aura
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        config.primaryAccent.copy(alpha = (0.24f * glow).coerceIn(0.06f, 0.45f)),
        config.tertiaryAccent.copy(alpha = (0.10f * glow).coerceIn(0.03f, 0.25f)),
        Color.Transparent
      ),
      center = Offset(cx, cy),
      radius = maxRadius * 1.18f
    ),
    radius = maxRadius * 1.18f,
    center = Offset(cx, cy)
  )

  // Outer dashed gravitational ring
  val outerR = maxRadius * 0.96f * pulseScale
  val outerDash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), phase * 24f)
  drawCircle(
    color = config.primaryAccent.copy(alpha = 0.45f),
    radius = outerR,
    center = Offset(cx, cy),
    style = Stroke(width = 1.6.dp.toPx(), pathEffect = outerDash)
  )

  // Counter-rotating secondary orbital ring
  val midR = maxRadius * 0.80f
  val midDash = PathEffect.dashPathEffect(floatArrayOf(22f, 14f), -phase * 32f)
  drawCircle(
    color = config.secondaryAccent.copy(alpha = 0.48f),
    radius = midR,
    center = Offset(cx, cy),
    style = Stroke(width = 1.4.dp.toPx(), pathEffect = midDash)
  )

  // Orbital frequency ticks
  val tickCount = 48
  val tickInnerBase = maxRadius * 0.62f
  for (i in 0 until tickCount) {
    val angleRad = (i.toFloat() / tickCount) * 2.0 * PI + phase * 0.18
    val bandIdx = (i * bands.size) / tickCount
    val energy = bands[bandIdx.coerceIn(0, bands.lastIndex)]
    val tickLen = maxRadius * (0.04f + 0.16f * energy * if (isPlaying) 1f else 0.35f)
    val start = Offset(
      x = cx + (tickInnerBase * cos(angleRad)).toFloat(),
      y = cy + (tickInnerBase * sin(angleRad)).toFloat()
    )
    val end = Offset(
      x = cx + ((tickInnerBase + tickLen) * cos(angleRad)).toFloat(),
      y = cy + ((tickInnerBase + tickLen) * sin(angleRad)).toFloat()
    )
    val tickColor = lerp(config.primaryAccent, config.tertiaryAccent, i / tickCount.toFloat())
    drawLine(
      color = tickColor.copy(alpha = 0.72f),
      start = start,
      end = end,
      strokeWidth = 2.dp.toPx(),
      cap = StrokeCap.Round
    )
  }

  // Progress arc around medallion
  val progressR = maxRadius * 0.56f
  drawArc(
    color = config.textSecondary.copy(alpha = 0.22f),
    startAngle = -90f,
    sweepAngle = 360f,
    useCenter = false,
    topLeft = Offset(cx - progressR, cy - progressR),
    size = Size(progressR * 2f, progressR * 2f),
    style = Stroke(width = 3.dp.toPx())
  )
  drawArc(
    brush = Brush.sweepGradient(
      colors = listOf(config.primaryAccent, config.secondaryAccent, config.tertiaryAccent, config.primaryAccent),
      center = Offset(cx, cy)
    ),
    startAngle = -90f,
    sweepAngle = 360f * progress,
    useCenter = false,
    topLeft = Offset(cx - progressR, cy - progressR),
    size = Size(progressR * 2f, progressR * 2f),
    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
  )

  // Center medallion (album art or core quantum glyph)
  val medallionR = maxRadius * 0.47f
  val ovalPath = Path().apply {
    addOval(
      androidx.compose.ui.geometry.Rect(
        left = cx - medallionR,
        top = cy - medallionR,
        right = cx + medallionR,
        bottom = cy + medallionR
      )
    )
  }

  clipPath(ovalPath) {
    if (albumImage != null) {
      val side = (medallionR * 2f).roundToInt().coerceAtLeast(1)
      drawImage(
        image = albumImage,
        dstOffset = IntOffset((cx - medallionR).roundToInt(), (cy - medallionR).roundToInt()),
        dstSize = IntSize(side, side)
      )
    } else {
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            config.primaryAccent.copy(alpha = 0.42f),
            config.surfaceColor,
            config.backgroundColor
          ),
          center = Offset(cx, cy),
          radius = medallionR
        ),
        radius = medallionR,
        center = Offset(cx, cy)
      )
      drawCircle(
        color = config.secondaryAccent.copy(alpha = 0.72f),
        radius = medallionR * 0.42f,
        center = Offset(cx, cy),
        style = Stroke(width = 2.dp.toPx())
      )
      drawCircle(
        color = config.primaryAccent,
        radius = medallionR * 0.14f,
        center = Offset(cx, cy)
      )
    }
  }

  // Brushed titanium medallion rim
  drawCircle(
    brush = Brush.linearGradient(
      colors = listOf(
        Color(0xFFE6EDF7).copy(alpha = 0.65f),
        config.primaryAccent.copy(alpha = 0.70f),
        config.secondaryAccent.copy(alpha = 0.55f)
      ),
      start = Offset(cx - medallionR, cy - medallionR),
      end = Offset(cx + medallionR, cy + medallionR)
    ),
    radius = medallionR,
    center = Offset(cx, cy),
    style = Stroke(width = 2.2.dp.toPx())
  )
}

private fun DrawScope.drawSolarRotary(
  config: DesignStudioConfig,
  bands: List<Float>,
  progress: Float,
  phase: Float,
  isPlaying: Boolean,
  glow: Float
) {
  val cx = size.width * 0.5f
  val cy = size.height * 0.52f
  val radius = min(size.width, size.height) * 0.41f
  val startAngle = 135f
  val totalSweep = 270f

  // Outer brushed titanium bezel ring
  drawCircle(
    brush = Brush.sweepGradient(
      colors = listOf(
        Color(0xFF475569).copy(alpha = 0.65f),
        Color(0xFFE2E8F0).copy(alpha = 0.75f),
        config.secondaryAccent.copy(alpha = 0.45f),
        Color(0xFF334155).copy(alpha = 0.70f),
        Color(0xFFCBD5E1).copy(alpha = 0.65f),
        Color(0xFF475569).copy(alpha = 0.65f)
      ),
      center = Offset(cx, cy)
    ),
    radius = radius,
    center = Offset(cx, cy),
    style = Stroke(width = 6.dp.toPx())
  )

  // Inner dark metallic dial plate
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        config.surfaceColor.copy(alpha = 0.85f),
        config.backgroundColor.copy(alpha = 0.94f)
      ),
      center = Offset(cx, cy),
      radius = radius * 0.86f
    ),
    radius = radius * 0.86f,
    center = Offset(cx, cy)
  )

  // Radial spectrum ticks around the 270-degree dial arc
  val tickCount = 54
  for (i in 0..tickCount) {
    val frac = i / tickCount.toFloat()
    val angleDeg = startAngle + frac * totalSweep
    val angleRad = Math.toRadians(angleDeg.toDouble())
    val bandIdx = (frac * (bands.size - 1)).roundToInt().coerceIn(0, bands.lastIndex)
    val energy = bands[bandIdx]
    val active = frac <= progress
    val innerR = radius * 0.64f
    val extra = radius * 0.14f * energy * if (isPlaying) 1f else 0.35f
    val outerR = radius * 0.74f + extra

    val start = Offset(
      x = cx + (innerR * cos(angleRad)).toFloat(),
      y = cy + (innerR * sin(angleRad)).toFloat()
    )
    val end = Offset(
      x = cx + (outerR * cos(angleRad)).toFloat(),
      y = cy + (outerR * sin(angleRad)).toFloat()
    )
    val tickColor = if (active) {
      lerp(config.primaryAccent, config.secondaryAccent, frac)
    } else {
      config.textSecondary.copy(alpha = 0.32f)
    }
    drawLine(
      color = tickColor,
      start = start,
      end = end,
      strokeWidth = if (i % 6 == 0) 2.6.dp.toPx() else 1.5.dp.toPx(),
      cap = StrokeCap.Round
    )
  }

  // Track background arc
  val arcR = radius * 0.90f
  drawArc(
    color = config.textSecondary.copy(alpha = 0.22f),
    startAngle = startAngle,
    sweepAngle = totalSweep,
    useCenter = false,
    topLeft = Offset(cx - arcR, cy - arcR),
    size = Size(arcR * 2f, arcR * 2f),
    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
  )

  // Glowing copper/cyan filament progress arc
  val sweep = totalSweep * progress
  if (sweep > 0.5f) {
    drawArc(
      brush = Brush.sweepGradient(
        colors = listOf(config.primaryAccent, config.secondaryAccent, config.primaryAccent),
        center = Offset(cx, cy)
      ),
      startAngle = startAngle,
      sweepAngle = sweep,
      useCenter = false,
      topLeft = Offset(cx - arcR, cy - arcR),
      size = Size(arcR * 2f, arcR * 2f),
      style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round),
      alpha = (0.24f * glow).coerceAtMost(0.45f)
    )
    drawArc(
      brush = Brush.sweepGradient(
        colors = listOf(config.primaryAccent, config.secondaryAccent, config.primaryAccent),
        center = Offset(cx, cy)
      ),
      startAngle = startAngle,
      sweepAngle = sweep,
      useCenter = false,
      topLeft = Offset(cx - arcR, cy - arcR),
      size = Size(arcR * 2f, arcR * 2f),
      style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round)
    )
  }

  // Rotary thumb filament indicator
  val thumbAngleRad = Math.toRadians((startAngle + sweep).toDouble())
  val thumbPos = Offset(
    x = cx + (arcR * cos(thumbAngleRad)).toFloat(),
    y = cy + (arcR * sin(thumbAngleRad)).toFloat()
  )
  drawCircle(
    color = config.secondaryAccent.copy(alpha = (0.35f * glow).coerceAtMost(0.65f)),
    radius = 10.dp.toPx(),
    center = thumbPos
  )
  drawCircle(
    color = config.textPrimary,
    radius = 4.5.dp.toPx(),
    center = thumbPos
  )

  // Center filament core ring
  val coreR = radius * (0.28f + 0.04f * sin(phase) * if (isPlaying) 1f else 0f)
  drawCircle(
    color = config.primaryAccent.copy(alpha = 0.55f),
    radius = coreR,
    center = Offset(cx, cy),
    style = Stroke(width = 1.6.dp.toPx())
  )
  drawCircle(
    color = config.secondaryAccent.copy(alpha = 0.80f),
    radius = coreR * 0.36f,
    center = Offset(cx, cy)
  )
}

private fun DrawScope.drawTacticalBars(
  config: DesignStudioConfig,
  bands: List<Float>,
  peaks: List<Float>,
  progress: Float,
  glow: Float
) {
  val w = size.width
  val h = size.height
  val count = bands.size
  if (count == 0) return

  val railY = h * 0.90f
  val topPad = h * 0.08f
  val usableH = (railY - topPad - 8.dp.toPx()).coerceAtLeast(16f)
  val slotW = w / count
  val barW = (slotW * 0.64f).coerceAtLeast(3.dp.toPx())
  val segments = 12
  val segGap = 2.dp.toPx()
  val segH = ((usableH - segGap * (segments - 1)) / segments).coerceAtLeast(2.dp.toPx())

  // Tactical background grid lines
  for (g in 0..4) {
    val gy = topPad + (usableH * g / 4f)
    drawLine(
      color = config.textSecondary.copy(alpha = 0.12f),
      start = Offset(0f, gy),
      end = Offset(w, gy),
      strokeWidth = 1f
    )
  }

  for (i in 0 until count) {
    val frac = i / (count - 1).coerceAtLeast(1).toFloat()
    val x = i * slotW + (slotW - barW) * 0.5f
    val energy = bands[i].coerceIn(0.03f, 1f)
    val litSegments = (energy * segments).roundToInt().coerceIn(1, segments)
    val played = frac <= progress

    for (s in 0 until segments) {
      val segY = railY - 8.dp.toPx() - (s + 1) * segH - s * segGap
      val isLit = s < litSegments
      val segColor = when {
        !isLit -> config.surfaceColor.copy(alpha = 0.45f)
        s >= segments - 2 -> config.secondaryAccent
        played -> config.primaryAccent
        else -> config.tertiaryAccent.copy(alpha = 0.85f)
      }

      if (isLit) {
        drawRoundRect(
          color = segColor.copy(alpha = (0.20f * glow).coerceAtMost(0.38f)),
          topLeft = Offset(x - 1.dp.toPx(), segY - 1.dp.toPx()),
          size = Size(barW + 2.dp.toPx(), segH + 2.dp.toPx()),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
      }
      drawRoundRect(
        color = segColor,
        topLeft = Offset(x, segY),
        size = Size(barW, segH),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
      )
    }

    // Peak hold cap
    val peakLevel = peaks.getOrElse(i) { energy }.coerceIn(0.05f, 1f)
    val peakY = (railY - 8.dp.toPx() - peakLevel * usableH).coerceIn(topPad, railY - 10.dp.toPx())
    drawRoundRect(
      color = config.textPrimary.copy(alpha = 0.90f),
      topLeft = Offset(x, peakY),
      size = Size(barW, 2.5.dp.toPx()),
      cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
    )
  }

  // Bottom progress bar
  val cursorX = w * progress
  drawLine(
    color = config.textSecondary.copy(alpha = 0.25f),
    start = Offset(0f, railY + 2.dp.toPx()),
    end = Offset(w, railY + 2.dp.toPx()),
    strokeWidth = 3.dp.toPx(),
    cap = StrokeCap.Round
  )
  drawLine(
    brush = Brush.horizontalGradient(listOf(config.primaryAccent, config.secondaryAccent)),
    start = Offset(0f, railY + 2.dp.toPx()),
    end = Offset(cursorX, railY + 2.dp.toPx()),
    strokeWidth = 3.dp.toPx(),
    cap = StrokeCap.Round
  )
}

@Preview(showBackground = true, backgroundColor = 0xFF07090F)
@Composable
private fun VisualizersPreview() {
  val config = PresetVault.ORBITAL_SOLAR.config
  val sampleLevels = List(24) { idx -> 0.25f + 0.65f * ((idx * 7) % 11) / 10f }
  HighFestDynamicTheme(config) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      VisualizerStyle.entries.forEach { style ->
        AudioVisualizerStage(
          style = style,
          config = config,
          isPlaying = true,
          spectrumLevels = sampleLevels,
          progressFraction = 0.48f,
          albumBitmap = null,
          onSeekFraction = {},
          modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
        )
      }
      MiniWaveformBar(
        isPlaying = true,
        config = config,
        spectrumLevels = sampleLevels,
        modifier = Modifier
          .fillMaxWidth()
          .height(24.dp)
      )
    }
  }
}
