package com.highfest.music.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.FontStyleOption
import com.highfest.music.design.PresetVault
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalDesignConfig = staticCompositionLocalOf { PresetVault.ORBITAL_SOLAR.config }

@Composable
fun HighFestDynamicTheme(
  config: DesignStudioConfig,
  content: @Composable () -> Unit
) {
  val fontFamily = when (config.fontStyle) {
    FontStyleOption.ORBITAL_SANS -> FontFamily.SansSerif
    FontStyleOption.TELEMETRY_MONO -> FontFamily.Monospace
    FontStyleOption.SOLAR_GEOMETRIC -> FontFamily.Default
    FontStyleOption.EDITORIAL_WIDE -> FontFamily.Serif
  }

  val trackingBoost = when (config.fontStyle) {
    FontStyleOption.EDITORIAL_WIDE -> 0.8.sp
    FontStyleOption.TELEMETRY_MONO -> 0.35.sp
    FontStyleOption.SOLAR_GEOMETRIC -> 0.25.sp
    FontStyleOption.ORBITAL_SANS -> 0.15.sp
  }

  val typography = Typography(
    displayLarge = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 34.sp,
      lineHeight = 40.sp,
      letterSpacing = trackingBoost
    ),
    headlineMedium = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 24.sp,
      lineHeight = 30.sp,
      letterSpacing = trackingBoost
    ),
    titleLarge = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 20.sp,
      lineHeight = 26.sp,
      letterSpacing = trackingBoost
    ),
    titleMedium = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 16.sp,
      lineHeight = 22.sp,
      letterSpacing = trackingBoost
    ),
    bodyLarge = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 15.sp,
      lineHeight = 22.sp,
      letterSpacing = 0.2.sp
    ),
    bodyMedium = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 13.sp,
      lineHeight = 18.sp,
      letterSpacing = 0.2.sp
    ),
    labelLarge = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 13.sp,
      lineHeight = 18.sp,
      letterSpacing = 0.7.sp
    ),
    labelSmall = TextStyle(
      fontFamily = fontFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 11.sp,
      lineHeight = 14.sp,
      letterSpacing = 0.9.sp
    )
  )

  val colorScheme = darkColorScheme(
    primary = config.primaryAccent,
    onPrimary = Color(0xFF04070D),
    primaryContainer = config.primaryAccent.copy(alpha = 0.18f),
    onPrimaryContainer = config.textPrimary,
    secondary = config.secondaryAccent,
    onSecondary = Color(0xFF090604),
    secondaryContainer = config.secondaryAccent.copy(alpha = 0.20f),
    onSecondaryContainer = config.textPrimary,
    tertiary = config.tertiaryAccent,
    onTertiary = Color(0xFF07050E),
    background = config.backgroundColor,
    onBackground = config.textPrimary,
    surface = config.surfaceColor,
    onSurface = config.textPrimary,
    surfaceVariant = config.surfaceColor.copy(alpha = 0.85f),
    onSurfaceVariant = config.textSecondary,
    outline = config.textSecondary.copy(alpha = 0.30f),
    outlineVariant = config.primaryAccent.copy(alpha = 0.22f)
  )

  CompositionLocalProvider(LocalDesignConfig provides config) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      content = content
    )
  }
}

@Composable
fun FuturisticBackdrop(
  config: DesignStudioConfig,
  isPlaying: Boolean,
  pulseLevel: Float,
  modifier: Modifier = Modifier
) {
  val clampedSpeed = config.backgroundMotionSpeed.coerceIn(0.0f, 2.5f)
  val cycleMs = if (clampedSpeed <= 0.05f) {
    60_000
  } else {
    (18_000f / clampedSpeed).toInt().coerceIn(4_500, 45_000)
  }

  val infiniteTransition = rememberInfiniteTransition(label = "backdropOrbit")
  val orbitalPhase by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = cycleMs, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "orbitalPhase"
  )

  val activePulse = if (isPlaying) pulseLevel.coerceIn(0f, 1.5f) else 0.12f
  val glowFactor = config.glowIntensity.coerceIn(0.15f, 1.8f)

  Canvas(
    modifier = modifier
      .fillMaxSize()
      .background(config.backgroundColor)
  ) {
    val w = size.width
    val h = size.height
    val phase = if (clampedSpeed <= 0.01f) 0.4f else orbitalPhase

    // Deep obsidian vignette base
    drawRect(
      brush = Brush.verticalGradient(
        colors = listOf(
          config.backgroundColor,
          config.surfaceColor.copy(alpha = 0.26f),
          config.backgroundColor
        )
      )
    )

    // Primary orbital radial halo
    val primaryCenter = Offset(
      x = w * (0.24f + 0.14f * cos(phase)),
      y = h * (0.20f + 0.09f * sin(phase))
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          config.primaryAccent.copy(
            alpha = (0.17f * glowFactor * (0.75f + activePulse * 0.45f)).coerceIn(0.04f, 0.45f)
          ),
          Color.Transparent
        ),
        center = primaryCenter,
        radius = maxOf(w, h) * 0.62f
      ),
      center = primaryCenter,
      radius = maxOf(w, h) * 0.62f
    )

    // Secondary solar-copper titanium radial halo
    val secondaryCenter = Offset(
      x = w * (0.78f + 0.12f * sin(phase * 0.8f + 1.1f)),
      y = h * (0.72f + 0.10f * cos(phase * 0.8f))
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          config.secondaryAccent.copy(
            alpha = (0.14f * glowFactor * (0.70f + activePulse * 0.40f)).coerceIn(0.03f, 0.40f)
          ),
          Color.Transparent
        ),
        center = secondaryCenter,
        radius = maxOf(w, h) * 0.56f
      ),
      center = secondaryCenter,
      radius = maxOf(w, h) * 0.56f
    )

    // Tertiary spatial depth bloom
    val tertiaryCenter = Offset(
      x = w * (0.50f + 0.18f * cos(phase * 0.5f + 2.4f)),
      y = h * (0.46f + 0.12f * sin(phase * 0.5f + 0.7f))
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          config.tertiaryAccent.copy(alpha = (0.09f * glowFactor).coerceIn(0.02f, 0.25f)),
          Color.Transparent
        ),
        center = tertiaryCenter,
        radius = maxOf(w, h) * 0.48f
      ),
      center = tertiaryCenter,
      radius = maxOf(w, h) * 0.48f
    )

    // Subtle HUD scanlines + precision tactical grid
    if (config.scanlineOverlay) {
      val scanStep = 6.dp.toPx()
      var y = 0f
      while (y < h) {
        drawLine(
          color = Color.White.copy(alpha = 0.022f),
          start = Offset(0f, y),
          end = Offset(w, y),
          strokeWidth = 1f
        )
        y += scanStep
      }

      val gridStep = 48.dp.toPx()
      var gx = gridStep
      while (gx < w) {
        drawLine(
          color = config.primaryAccent.copy(alpha = 0.028f),
          start = Offset(gx, 0f),
          end = Offset(gx, h),
          strokeWidth = 1f
        )
        gx += gridStep
      }
      var gy = gridStep
      while (gy < h) {
        drawLine(
          color = config.primaryAccent.copy(alpha = 0.024f),
          start = Offset(0f, gy),
          end = Offset(w, gy),
          strokeWidth = 1f
        )
        gy += gridStep
      }
    }
  }
}

@Composable
fun TitaniumGlassCard(
  config: DesignStudioConfig,
  accentOverride: Color? = null,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit
) {
  val shape = RoundedCornerShape(config.cornerRadiusDp.dp)
  val accent = accentOverride ?: config.primaryAccent
  val bezelStrength = config.titaniumBezelStrength.coerceIn(0f, 1f)
  val glassAlpha = config.glassOpacity.coerceIn(0.18f, 0.94f)

  val borderBrush = Brush.linearGradient(
    colors = listOf(
      Color(0xFFE6EDF7).copy(alpha = 0.14f + 0.34f * bezelStrength),
      accent.copy(alpha = 0.22f + 0.40f * bezelStrength),
      config.secondaryAccent.copy(alpha = 0.10f + 0.24f * bezelStrength),
      Color(0xFF8B99B0).copy(alpha = 0.12f + 0.22f * bezelStrength)
    )
  )

  val surfaceBrush = Brush.verticalGradient(
    colors = listOf(
      config.surfaceColor.copy(alpha = (glassAlpha + 0.08f).coerceAtMost(0.96f)),
      config.surfaceColor.copy(alpha = glassAlpha),
      config.backgroundColor.copy(alpha = (glassAlpha + 0.10f).coerceAtMost(0.96f))
    )
  )

  val borderWidth = (0.75f + 0.95f * bezelStrength).dp
  val baseModifier = modifier
    .clip(shape)
    .background(brush = surfaceBrush, shape = shape)
    .border(width = borderWidth, brush = borderBrush, shape = shape)
    .let { mod ->
      if (onClick != null) mod.clickable(onClick = onClick) else mod
    }

  Box(modifier = baseModifier) {
    Column(content = content)
  }
}

@Composable
fun HudSectionHeader(
  title: String,
  config: DesignStudioConfig,
  badge: String? = null,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .width(3.dp)
          .height(18.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(
            Brush.verticalGradient(
              colors = listOf(config.primaryAccent, config.secondaryAccent)
            )
          )
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = title.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelLarge,
        color = config.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      if (!badge.isNullOrBlank()) {
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = config.primaryAccent.copy(alpha = 0.14f),
          border = BorderStroke(0.75.dp, config.primaryAccent.copy(alpha = 0.42f))
        ) {
          Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall,
            color = config.primaryAccent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            maxLines = 1
          )
        }
      }
    }

    if (!actionLabel.isNullOrBlank() && onAction != null) {
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        onClick = onAction,
        shape = RoundedCornerShape(999.dp),
        color = config.surfaceColor.copy(alpha = 0.55f),
        border = BorderStroke(0.75.dp, config.secondaryAccent.copy(alpha = 0.45f))
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelSmall,
          color = config.secondaryAccent,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          maxLines = 1
        )
      }
    }
  }
}

fun formatDurationMs(ms: Long): String {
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
