package com.highfest.music.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.annotation.ColorInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.highfest.music.design.DesignStudioConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object WidgetThemeRenderer {
  private const val MAX_BG_WIDTH_PX = 440
  private const val MAX_BG_HEIGHT_PX = 240
  private const val MIN_BG_WIDTH_PX = 64
  private const val MIN_BG_HEIGHT_PX = 32
  private const val MAX_ARTWORK_SIZE_PX = 160
  private const val MIN_ARTWORK_SIZE_PX = 44
  private const val MAX_DIAL_SIZE_PX = 260
  private const val MIN_DIAL_SIZE_PX = 64
  private const val DIAL_TICK_COUNT = 54

  @ColorInt
  fun hexToColorInt(argbHex: Long): Int = argbHex.toInt()

  @ColorInt
  fun composeColorToInt(color: Color): Int = color.toArgb()

  @ColorInt
  fun withAlpha(@ColorInt color: Int, alphaFraction: Float): Int {
    val clamped = alphaFraction.coerceIn(0f, 1f)
    val baseAlpha = (color ushr 24) and 0xFF
    val scaledAlpha = (baseAlpha * clamped).toInt().coerceIn(0, 255)
    return (color and 0x00FFFFFF) or (scaledAlpha shl 24)
  }

  @ColorInt
  private fun lerpColor(@ColorInt startColor: Int, @ColorInt endColor: Int, fraction: Float): Int {
    val t = fraction.coerceIn(0f, 1f)
    val sa = AndroidColor.alpha(startColor)
    val sr = AndroidColor.red(startColor)
    val sg = AndroidColor.green(startColor)
    val sb = AndroidColor.blue(startColor)

    val ea = AndroidColor.alpha(endColor)
    val er = AndroidColor.red(endColor)
    val eg = AndroidColor.green(endColor)
    val eb = AndroidColor.blue(endColor)

    return AndroidColor.argb(
      (sa + (ea - sa) * t).toInt().coerceIn(0, 255),
      (sr + (er - sr) * t).toInt().coerceIn(0, 255),
      (sg + (eg - sg) * t).toInt().coerceIn(0, 255),
      (sb + (eb - sb) * t).toInt().coerceIn(0, 255)
    )
  }

  fun renderCardBackground(
    config: DesignStudioConfig,
    widthPx: Int,
    heightPx: Int,
    isPlaying: Boolean = false
  ): Bitmap {
    val w = widthPx.coerceIn(MIN_BG_WIDTH_PX, MAX_BG_WIDTH_PX)
    val h = heightPx.coerceIn(MIN_BG_HEIGHT_PX, MAX_BG_HEIGHT_PX)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Scale dp units proportionally to the clamped RemoteViews bitmap dimensions.
    val pxPerDp = (w / 320f).coerceIn(1.0f, 1.8f)
    val cornerRadiusPx = (config.cornerRadiusDp.coerceIn(8, 28) * pxPerDp)
      .coerceAtMost(min(w, h) * 0.48f)
    val borderStrokePx = (1.5f * pxPerDp).coerceIn(1.5f, 3.0f)
    val inset = borderStrokePx * 0.5f
    val cardRect = RectF(inset, inset, w - inset, h - inset)

    val bgColor = hexToColorInt(config.backgroundHex)
    val surfaceColor = hexToColorInt(config.surfaceHex)
    val primaryColor = hexToColorInt(config.primaryAccentHex)
    val secondaryColor = hexToColorInt(config.secondaryAccentHex)

    // Keep dark obsidian contrast strong so widget text remains readable on any wallpaper.
    val fillAlpha = (0.84f + config.glassOpacity.coerceIn(0f, 1f) * 0.14f).coerceIn(0.84f, 0.98f)
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      shader = LinearGradient(
        0f,
        0f,
        w.toFloat(),
        h.toFloat(),
        withAlpha(surfaceColor, fillAlpha),
        withAlpha(bgColor, (fillAlpha + 0.04f).coerceAtMost(0.99f)),
        Shader.TileMode.CLAMP
      )
    }

    val clipPath = Path().apply {
      addRoundRect(cardRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(clipPath)
    canvas.drawRoundRect(cardRect, cornerRadiusPx, cornerRadiusPx, fillPaint)

    // Subtle top titanium specular glass highlight matching TitaniumGlassCard.
    val topSpecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f,
        0f,
        0f,
        h * 0.36f,
        withAlpha(0xFFD5E0F2.toInt(), 0.08f * config.titaniumBezelStrength.coerceIn(0.2f, 1f)),
        0x00000000,
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawRect(cardRect, topSpecPaint)

    // Subtle primary & secondary radial aura when playback is active.
    val glowStrength = config.glowIntensity.coerceIn(0.4f, 1.5f)
    if (isPlaying) {
      val primaryGlowRadius = max(w, h) * 0.62f
      val primaryGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          w * 0.16f,
          h * 0.25f,
          primaryGlowRadius,
          withAlpha(primaryColor, 0.22f * glowStrength),
          0x00000000,
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawRect(cardRect, primaryGlowPaint)

      val secondaryGlowRadius = max(w, h) * 0.55f
      val secondaryGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          w * 0.88f,
          h * 0.82f,
          secondaryGlowRadius,
          withAlpha(secondaryColor, 0.16f * glowStrength),
          0x00000000,
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawRect(cardRect, secondaryGlowPaint)
    }

    // Subtle HUD scanlines when enabled in Design Studio.
    if (config.scanlineOverlay) {
      val scanlinePaint = Paint().apply {
        color = withAlpha(0xFFFFFFFF.toInt(), 0.035f)
        strokeWidth = 1f
      }
      val step = max(3, (3f * pxPerDp).toInt())
      var y = step
      while (y < h) {
        canvas.drawLine(0f, y.toFloat(), w.toFloat(), y.toFloat(), scanlinePaint)
        y += step
      }
    }
    canvas.restore()

    // Crisp titanium bevel border scaled by titaniumBezelStrength.
    val bezel = config.titaniumBezelStrength.coerceIn(0.15f, 1.0f)
    val primaryBorderAlpha = (0.34f + bezel * 0.50f).coerceIn(0.22f, 0.90f)
    val secondaryBorderAlpha = (0.22f + bezel * 0.40f).coerceIn(0.16f, 0.78f)
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = borderStrokePx
      shader = LinearGradient(
        0f,
        0f,
        w.toFloat(),
        h.toFloat(),
        withAlpha(primaryColor, primaryBorderAlpha),
        withAlpha(secondaryColor, secondaryBorderAlpha),
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawRoundRect(cardRect, cornerRadiusPx, cornerRadiusPx, borderPaint)

    return bitmap
  }

  fun renderArtworkBitmap(
    source: Bitmap?,
    seed: Long,
    config: DesignStudioConfig,
    sizePx: Int,
    circular: Boolean = false
  ): Bitmap {
    val size = sizePx.coerceIn(MIN_ARTWORK_SIZE_PX, MAX_ARTWORK_SIZE_PX)
    val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)

    val cornerRadius = if (circular) size * 0.5f else (size * 0.18f).coerceIn(6f, 24f)
    val borderWidth = (size * 0.026f).coerceIn(1.2f, 2.5f)
    val inset = borderWidth * 0.5f
    val rect = RectF(inset, inset, size - inset, size - inset)

    val bgColor = hexToColorInt(config.backgroundHex)
    val surfaceColor = hexToColorInt(config.surfaceHex)
    val primaryColor = hexToColorInt(config.primaryAccentHex)
    val secondaryColor = hexToColorInt(config.secondaryAccentHex)
    val tertiaryColor = hexToColorInt(config.tertiaryAccentHex)
    val textPrimaryColor = hexToColorInt(config.textPrimaryHex)

    if (source != null && !source.isRecycled && source.width > 0 && source.height > 0) {
      val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
      val scale = max(size.toFloat() / source.width, size.toFloat() / source.height)
      val dx = (size - source.width * scale) * 0.5f
      val dy = (size - source.height * scale) * 0.5f
      val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate(dx, dy)
      }
      shader.setLocalMatrix(matrix)

      val artPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        this.shader = shader
      }
      if (circular) {
        canvas.drawOval(rect, artPaint)
      } else {
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, artPaint)
      }
    } else {
      val clipPath = Path().apply {
        if (circular) {
          addOval(rect, Path.Direction.CW)
        } else {
          addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
      }
      canvas.save()
      canvas.clipPath(clipPath)

      val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
          0f,
          0f,
          size.toFloat(),
          size.toFloat(),
          surfaceColor,
          bgColor,
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawRect(rect, basePaint)

      val mix = (abs(seed) % 100L) / 100f
      val accentA = when {
        mix < 0.33f -> primaryColor
        mix < 0.66f -> secondaryColor
        else -> tertiaryColor
      }
      val accentB = if (mix < 0.5f) secondaryColor else primaryColor

      val cx = size * 0.5f
      val cy = size * 0.5f
      val radius = size * 0.44f
      val glowStrength = config.glowIntensity.coerceIn(0.5f, 1.4f)

      val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          cx,
          cy,
          radius * 1.4f,
          withAlpha(accentA, 0.30f * glowStrength),
          0x00000000,
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawCircle(cx, cy, radius * 1.4f, glowPaint)

      val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (size * 0.032f).coerceAtLeast(1.2f)
        color = withAlpha(accentA, 0.56f)
      }
      canvas.drawCircle(cx, cy, radius * 0.84f, outerRingPaint)

      val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (size * 0.025f).coerceAtLeast(1.0f)
        color = withAlpha(accentB, 0.48f)
      }
      canvas.drawCircle(cx, cy, radius * 0.52f, innerRingPaint)

      // Futuristic crystalline diamond core.
      val angleOffset = (abs(seed) % 6L) * (PI / 12.0)
      val prismRadius = radius * 0.38f
      val diamondPath = Path().apply {
        for (i in 0 until 4) {
          val theta = angleOffset + i * (PI / 2.0)
          val px = cx + (cos(theta) * prismRadius).toFloat()
          val py = cy + (sin(theta) * prismRadius).toFloat()
          if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
      }
      val diamondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = LinearGradient(
          cx - prismRadius,
          cy - prismRadius,
          cx + prismRadius,
          cy + prismRadius,
          withAlpha(accentA, 0.80f),
          withAlpha(accentB, 0.80f),
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawPath(diamondPath, diamondPaint)

      // Diagonal telemetry tick & core node.
      val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(textPrimaryColor, 0.48f)
        strokeWidth = (size * 0.02f).coerceAtLeast(1.0f)
        strokeCap = Paint.Cap.ROUND
      }
      canvas.drawLine(
        cx - radius * 0.72f,
        cy + radius * 0.72f,
        cx + radius * 0.72f,
        cy - radius * 0.72f,
        tickPaint
      )

      val coreBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
      val coreDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentA }
      canvas.drawCircle(cx, cy, radius * 0.14f, coreBgPaint)
      canvas.drawCircle(cx, cy, radius * 0.07f, coreDotPaint)

      canvas.restore()
    }

    val bezelAlpha = (0.30f + config.titaniumBezelStrength.coerceIn(0f, 1f) * 0.40f)
      .coerceIn(0.22f, 0.88f)
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = borderWidth
      shader = LinearGradient(
        0f,
        0f,
        size.toFloat(),
        size.toFloat(),
        withAlpha(primaryColor, bezelAlpha),
        withAlpha(secondaryColor, bezelAlpha * 0.65f),
        Shader.TileMode.CLAMP
      )
    }
    if (circular) {
      canvas.drawOval(rect, borderPaint)
    } else {
      canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
    }

    return output
  }

  fun renderSolarRotaryDial(
    config: DesignStudioConfig,
    progressFraction: Float,
    isPlaying: Boolean,
    sizePx: Int = 240,
    rotationPhaseDeg: Float = 0f
  ): Bitmap {
    val size = sizePx.coerceIn(MIN_DIAL_SIZE_PX, MAX_DIAL_SIZE_PX)
    val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)

    val cx = size * 0.5f
    val cy = size * 0.5f
    val radius = size * 0.42f
    val progress = if (progressFraction.isFinite()) progressFraction.coerceIn(0f, 1f) else 0f
    val glow = config.glowIntensity.coerceIn(0.45f, 1.5f)

    val bgColor = hexToColorInt(config.backgroundHex)
    val surfaceColor = hexToColorInt(config.surfaceHex)
    val primaryColor = hexToColorInt(config.primaryAccentHex)
    val secondaryColor = hexToColorInt(config.secondaryAccentHex)
    val tertiaryColor = hexToColorInt(config.tertiaryAccentHex)
    val textSecondaryColor = hexToColorInt(config.textSecondaryHex)

    // 1. Outer brushed titanium bezel ring matching Solar Rotary.
    val bezelStroke = (size * 0.048f).coerceIn(3f, 12f)
    val bezelColors = intArrayOf(
      0xFF181F2E.toInt(),
      0xFF7C8EA8.toInt(),
      0xFFD5E0F2.toInt(),
      withAlpha(secondaryColor, 0.55f),
      0xFF28334A.toInt(),
      0xFF7C8EA8.toInt(),
      0xFF181F2E.toInt()
    )
    val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = bezelStroke
      shader = SweepGradient(cx, cy, bezelColors, null)
    }
    canvas.drawCircle(cx, cy, radius, bezelPaint)

    // 2. Dark radial dial fill & inner hairline track.
    val plateRadius = radius * 0.87f
    val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      shader = RadialGradient(
        cx,
        cy,
        plateRadius,
        withAlpha(surfaceColor, 0.90f),
        withAlpha(bgColor, 0.97f),
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawCircle(cx, cy, plateRadius, platePaint)

    val hairlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = (size * 0.008f).coerceAtLeast(1f)
      color = withAlpha(primaryColor, 0.24f)
    }
    canvas.drawCircle(cx, cy, radius * 0.56f, hairlinePaint)

    // 3. 54 radial spectrum ticks spanning 270 deg from 135 deg.
    val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      strokeCap = Paint.Cap.ROUND
    }
    val phaseRad = Math.toRadians(rotationPhaseDeg.toDouble())
    val lastTickIdx = DIAL_TICK_COUNT - 1
    for (i in 0 until DIAL_TICK_COUNT) {
      val frac = i.toFloat() / lastTickIdx.toFloat()
      val angleDeg = SolarRotaryMath.START_ANGLE_DEG + frac * SolarRotaryMath.TOTAL_SWEEP_DEG
      val angleRad = Math.toRadians(angleDeg.toDouble())
      val harmonic = (0.5f + 0.5f * sin(frac * 6.0 * PI + phaseRad).toFloat()).coerceIn(0f, 1f)
      val active = frac <= progress

      val innerR = radius * 0.63f
      val pulseScale = if (isPlaying) 1f else 0.35f
      val extra = radius * 0.12f * harmonic * pulseScale
      val outerR = radius * 0.74f + extra

      val startX = cx + (innerR * cos(angleRad)).toFloat()
      val startY = cy + (innerR * sin(angleRad)).toFloat()
      val endX = cx + (outerR * cos(angleRad)).toFloat()
      val endY = cy + (outerR * sin(angleRad)).toFloat()

      tickPaint.color = if (active) {
        if (frac < 0.65f) {
          lerpColor(primaryColor, secondaryColor, frac / 0.65f)
        } else {
          lerpColor(secondaryColor, tertiaryColor, (frac - 0.65f) / 0.35f)
        }
      } else {
        withAlpha(textSecondaryColor, 0.32f)
      }
      tickPaint.strokeWidth = if (i % 6 == 0) {
        (size * 0.018f).coerceAtLeast(1.6f)
      } else {
        (size * 0.010f).coerceAtLeast(1.0f)
      }
      canvas.drawLine(startX, startY, endX, endY, tickPaint)
    }

    // 4. Track background arc + Active 270 deg progress arc (primaryAccent -> secondaryAccent).
    val arcR = radius * 0.90f
    val arcBounds = RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
    val arcStroke = (size * 0.032f).coerceIn(2.2f, 6.5f)

    val trackArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = arcStroke
      strokeCap = Paint.Cap.ROUND
      color = withAlpha(textSecondaryColor, 0.24f)
    }
    canvas.drawArc(
      arcBounds,
      SolarRotaryMath.START_ANGLE_DEG,
      SolarRotaryMath.TOTAL_SWEEP_DEG,
      false,
      trackArcPaint
    )

    val sweep = SolarRotaryMath.TOTAL_SWEEP_DEG * progress
    if (sweep > 0.5f) {
      val sweepMatrix = Matrix().apply {
        postRotate(SolarRotaryMath.START_ANGLE_DEG, cx, cy)
      }
      val activeShader = SweepGradient(
        cx,
        cy,
        intArrayOf(primaryColor, secondaryColor, tertiaryColor, primaryColor),
        floatArrayOf(0f, 0.45f, 0.78f, 1f)
      ).apply {
        setLocalMatrix(sweepMatrix)
      }

      val glowArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = arcStroke * 2.2f
        strokeCap = Paint.Cap.ROUND
        shader = activeShader
        alpha = ((if (isPlaying) 76f else 48f) * glow).toInt().coerceIn(24, 125)
      }
      canvas.drawArc(
        arcBounds,
        SolarRotaryMath.START_ANGLE_DEG,
        sweep,
        false,
        glowArcPaint
      )

      val activeArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = arcStroke
        strokeCap = Paint.Cap.ROUND
        shader = activeShader
      }
      canvas.drawArc(
        arcBounds,
        SolarRotaryMath.START_ANGLE_DEG,
        sweep,
        false,
        activeArcPaint
      )
    }

    // 5. Crisp rotary thumb dot (outer glow + crisp white core) at fractionToSweepDegrees(progress).
    val thumbAngleDeg = SolarRotaryMath.fractionToSweepDegrees(progress)
    val thumbAngleRad = Math.toRadians(thumbAngleDeg.toDouble())
    val thumbX = cx + (arcR * cos(thumbAngleRad)).toFloat()
    val thumbY = cy + (arcR * sin(thumbAngleRad)).toFloat()

    val thumbGlowRadius = (size * 0.062f).coerceIn(5f, 14f)
    val thumbGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        thumbX,
        thumbY,
        thumbGlowRadius,
        withAlpha(secondaryColor, (0.55f * glow).coerceIn(0.25f, 0.85f)),
        0x00000000,
        Shader.TileMode.CLAMP
      )
    }
    canvas.drawCircle(thumbX, thumbY, thumbGlowRadius, thumbGlowPaint)

    val thumbCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = 0xFFFFFFFF.toInt()
    }
    canvas.drawCircle(thumbX, thumbY, (size * 0.028f).coerceIn(2.4f, 6.5f), thumbCorePaint)

    return output
  }
}
