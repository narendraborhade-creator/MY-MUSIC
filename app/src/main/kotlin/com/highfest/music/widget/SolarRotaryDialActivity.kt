package com.highfest.music.widget

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.highfest.music.MainActivity
import com.highfest.music.data.AlbumArtLoader
import com.highfest.music.data.LibraryPreferencesRepository
import com.highfest.music.data.LocalMusicScanner
import com.highfest.music.data.Track
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.AudioEffectsManager
import com.highfest.music.playback.AutoPlayNextResolver
import com.highfest.music.playback.PlaybackController
import com.highfest.music.ui.theme.HighFestDynamicTheme
import com.highfest.music.ui.theme.TitaniumGlassCard
import com.highfest.music.ui.theme.formatDurationMs
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SolarRotaryDialActivity : ComponentActivity() {

  private lateinit var prefsRepo: LibraryPreferencesRepository
  private lateinit var playbackController: PlaybackController

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runCatching {
        window.setBackgroundBlurRadius(36)
      }
    }

    prefsRepo = LibraryPreferencesRepository(applicationContext)
    playbackController = PlaybackController(
      context = applicationContext,
      scope = lifecycleScope,
      audioEffectsManager = AudioEffectsManager()
    )
    playbackController.onTrackStarted = { track ->
      lifecycleScope.launch(Dispatchers.IO) {
        prefsRepo.recordTrackPlayed(track.id)
      }
    }

    setContent {
      val config by prefsRepo.designConfig.collectAsState(initial = PresetVault.ORBITAL_SOLAR.config)
      val favoriteIds by prefsRepo.favoriteTrackIds.collectAsState(initial = emptySet())
      val playback by playbackController.playbackState.collectAsState()

      var fallbackTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
      var fallbackIndex by remember { mutableIntStateOf(0) }

      LaunchedEffect(Unit) {
        if (HighFestWidgetUpdater.hasAudioReadPermission(applicationContext)) {
          val (scanned, recentIds) = withContext(Dispatchers.IO) {
            val tracks = LocalMusicScanner(applicationContext).scanLocalAudio()
            val recents = prefsRepo.getCurrentRecentTrackIds()
            tracks to recents
          }
          val resolvedIdx = recentIds.firstNotNullOfOrNull { recentId ->
            scanned.indexOfFirst { it.id == recentId }.takeIf { it >= 0 }
          } ?: 0
          fallbackTracks = scanned
          fallbackIndex = resolvedIdx.coerceIn(0, (scanned.size - 1).coerceAtLeast(0))
          playbackController.fallbackTracksProvider = { scanned }
        }
      }

      val activeTrack = playback.currentTrack ?: fallbackTracks.getOrNull(fallbackIndex)
      val displayPositionMs = if (playback.currentTrack != null) playback.positionMs else 0L
      val displayDurationMs = playback.durationMs.takeIf { it > 0L }
        ?: activeTrack?.durationMs?.coerceAtLeast(0L)
        ?: 0L
      val isFavorite = activeTrack != null && activeTrack.id in favoriteIds

      val albumBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = activeTrack?.id,
        key2 = activeTrack?.albumId
      ) {
        value = activeTrack?.let { track ->
          runCatching { AlbumArtLoader.loadAlbumArt(applicationContext, track, 256) }.getOrNull()
        }
      }

      val startColdTrackWithSeek: (Long) -> Unit = { deltaMs ->
        val tracks = fallbackTracks
        if (tracks.isNotEmpty()) {
          val safeIdx = fallbackIndex.coerceIn(0, tracks.lastIndex)
          val selected = tracks[safeIdx]
          val targetMs = SolarRotaryMath.computeStepSeekPosition(0L, selected.durationMs, deltaMs)
          playbackController.playTracks(tracks, safeIdx)
          if (targetMs > 0L) {
            playbackController.seekTo(targetMs)
          }
        }
      }

      SolarRotaryDialSheet(
        config = config,
        track = activeTrack,
        isPlaying = playback.isPlaying,
        positionMs = displayPositionMs,
        durationMs = displayDurationMs,
        isFavorite = isFavorite,
        albumBitmap = albumBitmap,
        onTogglePlayPause = {
          if (playback.queue.isEmpty() && fallbackTracks.isNotEmpty()) {
            playbackController.playTracks(fallbackTracks, fallbackIndex.coerceIn(0, fallbackTracks.lastIndex))
          } else {
            playbackController.togglePlayPause()
          }
          HighFestWidgetUpdater.requestUpdate(applicationContext)
        },
        onStepRotateBack = {
          if (playback.queue.isEmpty() && fallbackTracks.isNotEmpty()) {
            startColdTrackWithSeek(-SolarRotaryMath.STEP_SEEK_MS)
          } else {
            playbackController.seekByMs(-SolarRotaryMath.STEP_SEEK_MS)
          }
        },
        onStepRotateForward = {
          if (playback.queue.isEmpty() && fallbackTracks.isNotEmpty()) {
            startColdTrackWithSeek(SolarRotaryMath.STEP_SEEK_MS)
          } else {
            playbackController.seekByMs(SolarRotaryMath.STEP_SEEK_MS)
          }
        },
        onSeekToPosition = { targetMs ->
          if (playback.queue.isEmpty() && fallbackTracks.isNotEmpty()) {
            val safeIdx = fallbackIndex.coerceIn(0, fallbackTracks.lastIndex)
            playbackController.playTracks(fallbackTracks, safeIdx)
          }
          playbackController.seekTo(targetMs)
        },
        onSeekByFraction = { fraction ->
          if (playback.queue.isEmpty() && fallbackTracks.isNotEmpty()) {
            val safeIdx = fallbackIndex.coerceIn(0, fallbackTracks.lastIndex)
            val selected = fallbackTracks[safeIdx]
            val targetMs = (selected.durationMs.coerceAtLeast(0L) * fraction.coerceIn(0f, 1f)).toLong()
            playbackController.playTracks(fallbackTracks, safeIdx)
            playbackController.seekTo(targetMs)
          } else {
            playbackController.seekByFraction(fraction)
          }
        },
        onPrevious = {
          if (playback.queue.isEmpty() && fallbackTracks.isNotEmpty()) {
            val prevIdx = if (fallbackIndex > 0) fallbackIndex - 1 else fallbackTracks.lastIndex
            fallbackIndex = prevIdx
            playbackController.playTracks(fallbackTracks, prevIdx)
          } else {
            playbackController.skipPrevious()
          }
          HighFestWidgetUpdater.requestUpdate(applicationContext)
        },
        onNext = {
          if (playback.queue.isEmpty() && fallbackTracks.isNotEmpty()) {
            val resolution = AutoPlayNextResolver.resolveNext(
              currentTrack = activeTrack,
              currentQueue = emptyList(),
              libraryTracks = fallbackTracks,
              currentIndex = -1,
              shuffleEnabled = playback.shuffleEnabled
            )
            if (resolution != null) {
              fallbackIndex = resolution.startIndex
              playbackController.playTracks(resolution.tracks, resolution.startIndex)
            }
          } else {
            playbackController.skipNext()
          }
          HighFestWidgetUpdater.requestUpdate(applicationContext)
        },
        onToggleFavorite = {
          val trackId = activeTrack?.id
          if (trackId != null) {
            lifecycleScope.launch(Dispatchers.IO) {
              prefsRepo.toggleFavorite(trackId)
            }
          }
        },
        onOpenFullPlayer = {
          val intent = Intent(this@SolarRotaryDialActivity, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
              Intent.FLAG_ACTIVITY_SINGLE_TOP or
              Intent.FLAG_ACTIVITY_CLEAR_TOP
          }
          startActivity(intent)
          finish()
        },
        onDismiss = {
          HighFestWidgetUpdater.requestUpdate(applicationContext)
          finish()
        }
      )
    }
  }

  override fun onStart() {
    super.onStart()
    playbackController.connect()
  }

  override fun onDestroy() {
    HighFestWidgetUpdater.requestUpdate(applicationContext)
    playbackController.release()
    super.onDestroy()
  }
}

@Composable
fun SolarRotaryDialSheet(
  config: DesignStudioConfig,
  track: Track?,
  isPlaying: Boolean,
  positionMs: Long,
  durationMs: Long,
  isFavorite: Boolean,
  albumBitmap: Bitmap? = null,
  onTogglePlayPause: () -> Unit,
  onStepRotateBack: () -> Unit,
  onStepRotateForward: () -> Unit,
  onSeekToPosition: (Long) -> Unit,
  onSeekByFraction: (Float) -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onToggleFavorite: () -> Unit,
  onOpenFullPlayer: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val effectiveDurationMs = durationMs.coerceAtLeast(track?.durationMs ?: 0L).coerceAtLeast(0L)
  val albumImageBitmap = remember(albumBitmap) { albumBitmap?.asImageBitmap() }

  val infiniteTransition = rememberInfiniteTransition(label = "solar_rotor")
  val liveSpinState = if (isPlaying) {
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 10_000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "rotor_deg"
    )
  } else {
    remember { mutableFloatStateOf(0f) }
  }

  var isDragging by remember { mutableStateOf(false) }
  var scrubPosMs by remember { mutableLongStateOf(positionMs.coerceAtLeast(0L)) }
  var dragDeltaAccumMs by remember { mutableLongStateOf(0L) }
  var dragRotationDeg by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(positionMs, isDragging) {
    if (!isDragging) {
      scrubPosMs = positionMs.coerceAtLeast(0L)
    }
  }

  val displayPosMs = if (isDragging) scrubPosMs else positionMs.coerceAtLeast(0L)
  val progressFraction = if (effectiveDurationMs > 0L) {
    (displayPosMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }

  val latestDurationMs by rememberUpdatedState(effectiveDurationMs)
  val latestPositionMs by rememberUpdatedState(positionMs.coerceAtLeast(0L))
  val latestOnSeekToPosition by rememberUpdatedState(onSeekToPosition)
  val latestOnSeekByFraction by rememberUpdatedState(onSeekByFraction)

  HighFestDynamicTheme(config = config) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.34f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
        .padding(horizontal = 20.dp, vertical = 24.dp),
      contentAlignment = Alignment.Center
    ) {
      TitaniumGlassCard(
        config = config,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 400.dp)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {}
          )
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = config.primaryAccent.copy(alpha = 0.14f),
              border = BorderStroke(0.75.dp, config.primaryAccent.copy(alpha = 0.42f))
            ) {
              val badgeText = if (track != null) {
                "${track.formatBadge} · ${config.presetName.uppercase(Locale.US)}"
              } else {
                "SOLAR ROTARY · ${config.presetName.uppercase(Locale.US)}"
              }
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = config.primaryAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
              )
            }

            IconButton(
              onClick = onDismiss,
              modifier = Modifier.size(34.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close Dial",
                tint = config.textSecondary
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = track?.title?.ifBlank { "Untitled Track" } ?: "High FEST Solar Dial",
            style = MaterialTheme.typography.titleMedium,
            color = config.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.basicMarquee()
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = track?.artist?.ifBlank { "Unknown Artist" } ?: "Tap Play to launch library",
            style = MaterialTheme.typography.bodyMedium,
            color = config.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )

          Spacer(modifier = Modifier.height(14.dp))

          Box(
            modifier = Modifier.size(260.dp),
            contentAlignment = Alignment.Center
          ) {
            Canvas(
              modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Solar Rotary Dial" }
                .pointerInput(Unit) {
                  detectTapGestures { offset ->
                    val fraction = SolarRotaryMath.computeArcTapFraction(
                      x = offset.x,
                      y = offset.y,
                      width = size.width.toFloat(),
                      height = size.height.toFloat()
                    )
                    latestOnSeekByFraction(fraction)
                  }
                }
                .pointerInput(Unit) {
                  var prevPointerAngle = 0f
                  var lastSeekDispatchMs = 0L
                  detectDragGestures(
                    onDragStart = { startOffset ->
                      val cx = size.width * 0.5f
                      val cy = size.height * 0.5f
                      prevPointerAngle = Math.toDegrees(
                        atan2((startOffset.y - cy).toDouble(), (startOffset.x - cx).toDouble())
                      ).toFloat()
                      isDragging = true
                      scrubPosMs = latestPositionMs
                      dragDeltaAccumMs = 0L
                      dragRotationDeg = 0f
                      lastSeekDispatchMs = 0L
                    },
                    onDrag = { change, _ ->
                      change.consume()
                      val cx = size.width * 0.5f
                      val cy = size.height * 0.5f
                      val newAngle = Math.toDegrees(
                        atan2((change.position.y - cy).toDouble(), (change.position.x - cx).toDouble())
                      ).toFloat()
                      val deltaDeg = SolarRotaryMath.computeAngularDeltaDegrees(prevPointerAngle, newAngle)
                      prevPointerAngle = newAngle
                      dragRotationDeg += deltaDeg
                      val nextPos = SolarRotaryMath.computeRotaryDragPosition(
                        currentPositionMs = scrubPosMs,
                        durationMs = latestDurationMs,
                        deltaDegrees = deltaDeg
                      )
                      dragDeltaAccumMs += (nextPos - scrubPosMs)
                      scrubPosMs = nextPos
                      val nowMs = System.nanoTime() / 1_000_000L
                      if (nowMs - lastSeekDispatchMs >= 60L) {
                        lastSeekDispatchMs = nowMs
                        latestOnSeekToPosition(scrubPosMs)
                      }
                    },
                    onDragEnd = {
                      latestOnSeekToPosition(scrubPosMs)
                      isDragging = false
                    },
                    onDragCancel = {
                      isDragging = false
                    }
                  )
                }
            ) {
              val cx = size.width * 0.5f
              val cy = size.height * 0.5f
              val radius = size.minDimension * 0.44f
              val glow = config.glowIntensity.coerceIn(0.3f, 1.6f)
              val activeRotorDeg = (liveSpinState.value + dragRotationDeg) % 360f

              // Outer titanium bezel ring
              drawCircle(
                brush = Brush.sweepGradient(
                  colors = listOf(
                    Color(0xFF181F2E),
                    Color(0xFF7C8EA8),
                    Color(0xFFD5E0F2),
                    config.secondaryAccent.copy(alpha = 0.55f),
                    Color(0xFF28334A),
                    Color(0xFF181F2E)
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
                    config.surfaceColor.copy(alpha = 0.92f),
                    config.backgroundColor.copy(alpha = 0.96f)
                  ),
                  center = Offset(cx, cy),
                  radius = radius * 0.88f
                ),
                radius = radius * 0.88f,
                center = Offset(cx, cy)
              )

              // Spinning inner turbine dashed ring
              val turbineRadius = radius * 0.58f
              drawCircle(
                color = config.primaryAccent.copy(alpha = if (isPlaying || isDragging) 0.55f else 0.25f),
                radius = turbineRadius,
                center = Offset(cx, cy),
                style = Stroke(
                  width = 2.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(
                    intervals = floatArrayOf(18f, 12f),
                    phase = -activeRotorDeg * 0.9f
                  )
                )
              )

              // Radial orbital spokes rotating with rotorPhaseDeg + dragRotationDeg
              val spokeCount = 8
              for (s in 0 until spokeCount) {
                val spokeAngleRad = Math.toRadians((activeRotorDeg + s * (360f / spokeCount)).toDouble())
                val innerR = radius * 0.44f
                val outerR = radius * 0.54f
                drawLine(
                  color = if (s % 2 == 0) config.primaryAccent.copy(alpha = 0.45f) else config.secondaryAccent.copy(alpha = 0.40f),
                  start = Offset(cx + (innerR * cos(spokeAngleRad)).toFloat(), cy + (innerR * sin(spokeAngleRad)).toFloat()),
                  end = Offset(cx + (outerR * cos(spokeAngleRad)).toFloat(), cy + (outerR * sin(spokeAngleRad)).toFloat()),
                  strokeWidth = 1.6.dp.toPx(),
                  cap = StrokeCap.Round
                )
              }

              // 54 radial spectrum ticks spanning 270° from 135°
              val tickCount = 54
              for (i in 0..tickCount) {
                val frac = i / tickCount.toFloat()
                val angleDeg = SolarRotaryMath.START_ANGLE_DEG + frac * SolarRotaryMath.TOTAL_SWEEP_DEG
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val active = frac <= progressFraction
                val wave = if (isPlaying) {
                  0.5f + 0.5f * sin(Math.toRadians((activeRotorDeg * 2f + i * 16f).toDouble())).toFloat()
                } else {
                  0.2f
                }
                val innerR = radius * 0.65f
                val outerR = radius * (0.74f + 0.08f * wave)
                val tickColor = if (active) {
                  lerp(config.primaryAccent, config.secondaryAccent, frac)
                } else {
                  config.textSecondary.copy(alpha = 0.28f)
                }
                drawLine(
                  color = tickColor,
                  start = Offset(cx + (innerR * cos(angleRad)).toFloat(), cy + (innerR * sin(angleRad)).toFloat()),
                  end = Offset(cx + (outerR * cos(angleRad)).toFloat(), cy + (outerR * sin(angleRad)).toFloat()),
                  strokeWidth = if (i % 6 == 0) 2.4.dp.toPx() else 1.4.dp.toPx(),
                  cap = StrokeCap.Round
                )
              }

              // Background arc + active 270° progress arc
              val arcR = radius * 0.90f
              drawArc(
                color = config.textSecondary.copy(alpha = 0.22f),
                startAngle = SolarRotaryMath.START_ANGLE_DEG,
                sweepAngle = SolarRotaryMath.TOTAL_SWEEP_DEG,
                useCenter = false,
                topLeft = Offset(cx - arcR, cy - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
              )
              val sweep = SolarRotaryMath.TOTAL_SWEEP_DEG * progressFraction
              if (sweep > 0.5f) {
                drawArc(
                  brush = Brush.sweepGradient(
                    colors = listOf(config.primaryAccent, config.secondaryAccent, config.primaryAccent),
                    center = Offset(cx, cy)
                  ),
                  startAngle = SolarRotaryMath.START_ANGLE_DEG,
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
                  startAngle = SolarRotaryMath.START_ANGLE_DEG,
                  sweepAngle = sweep,
                  useCenter = false,
                  topLeft = Offset(cx - arcR, cy - arcR),
                  size = Size(arcR * 2f, arcR * 2f),
                  style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                )
              }

              // Crisp rotary thumb dot
              val thumbAngleRad = Math.toRadians(SolarRotaryMath.fractionToSweepDegrees(progressFraction).toDouble())
              val thumbPos = Offset(
                x = cx + (arcR * cos(thumbAngleRad)).toFloat(),
                y = cy + (arcR * sin(thumbAngleRad)).toFloat()
              )
              drawCircle(
                color = config.secondaryAccent.copy(alpha = (0.42f * glow).coerceAtMost(0.70f)),
                radius = 10.dp.toPx(),
                center = thumbPos
              )
              drawCircle(
                color = config.textPrimary,
                radius = 4.8.dp.toPx(),
                center = thumbPos
              )

              // Center medallion (circular album art or harmonic orbital core)
              val medallionR = radius * 0.39f
              val ovalPath = Path().apply {
                addOval(
                  Rect(
                    left = cx - medallionR,
                    top = cy - medallionR,
                    right = cx + medallionR,
                    bottom = cy + medallionR
                  )
                )
              }
              clipPath(ovalPath) {
                if (albumImageBitmap != null) {
                  val side = (medallionR * 2f).roundToInt().coerceAtLeast(1)
                  drawImage(
                    image = albumImageBitmap,
                    dstOffset = IntOffset((cx - medallionR).roundToInt(), (cy - medallionR).roundToInt()),
                    dstSize = IntSize(side, side)
                  )
                } else {
                  drawCircle(
                    brush = Brush.radialGradient(
                      colors = listOf(
                        config.primaryAccent.copy(alpha = 0.35f),
                        config.surfaceColor,
                        config.backgroundColor
                      ),
                      center = Offset(cx, cy),
                      radius = medallionR
                    ),
                    radius = medallionR,
                    center = Offset(cx, cy)
                  )
                  val coreOrbAngle = Math.toRadians(activeRotorDeg.toDouble())
                  val orbCenter = Offset(
                    x = cx + (medallionR * 0.45f * cos(coreOrbAngle)).toFloat(),
                    y = cy + (medallionR * 0.45f * sin(coreOrbAngle)).toFloat()
                  )
                  drawCircle(
                    color = config.secondaryAccent.copy(alpha = 0.85f),
                    radius = medallionR * 0.16f,
                    center = orbCenter
                  )
                  drawCircle(
                    color = config.primaryAccent,
                    radius = medallionR * 0.14f,
                    center = Offset(cx, cy)
                  )
                }
              }
              drawCircle(
                color = config.primaryAccent.copy(alpha = 0.65f),
                radius = medallionR,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
              )
            }

            if (isDragging) {
              val deltaSec = (dragDeltaAccumMs / 1000L)
              val dirLabel = if (dragRotationDeg >= 0f) "CW" else "CCW"
              val signedSec = if (deltaSec >= 0L) "+${deltaSec}s" else "${deltaSec}s"
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = config.backgroundColor.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, config.primaryAccent.copy(alpha = 0.72f)),
                modifier = Modifier.align(Alignment.BottomCenter)
              ) {
                Text(
                  text = "$signedSec $dirLabel",
                  style = MaterialTheme.typography.labelLarge,
                  color = config.primaryAccent,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = formatDurationMs(displayPosMs),
              style = MaterialTheme.typography.labelSmall,
              color = config.primaryAccent
            )
            Text(
              text = if (isDragging) "ROTARY SCRUBBING" else "DRAG 360° TO SEEK",
              style = MaterialTheme.typography.labelSmall,
              color = config.textSecondary
            )
            Text(
              text = formatDurationMs(effectiveDurationMs),
              style = MaterialTheme.typography.labelSmall,
              color = config.textSecondary
            )
          }

          Spacer(modifier = Modifier.height(14.dp))

          // Primary transport & +/-10s step-rotate row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(onClick = onStepRotateBack) {
              Icon(
                imageVector = Icons.Rounded.Replay10,
                contentDescription = "Rotate Back 10s",
                tint = config.primaryAccent
              )
            }

            IconButton(onClick = onPrevious) {
              Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = config.textPrimary
              )
            }

            Surface(
              onClick = onTogglePlayPause,
              shape = CircleShape,
              color = config.primaryAccent,
              modifier = Modifier.size(54.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  tint = Color(0xFF07090F),
                  modifier = Modifier.size(28.dp)
                )
              }
            }

            IconButton(onClick = onNext) {
              Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = config.textPrimary
              )
            }

            IconButton(onClick = onStepRotateForward) {
              Icon(
                imageVector = Icons.Rounded.Forward10,
                contentDescription = "Rotate Forward 10s",
                tint = config.primaryAccent
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Secondary row: Favorite + Open Full Player
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(onClick = onToggleFavorite) {
              Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) config.secondaryAccent else config.textSecondary
              )
            }

            Surface(
              onClick = onOpenFullPlayer,
              shape = RoundedCornerShape(999.dp),
              color = config.surfaceColor.copy(alpha = 0.72f),
              border = BorderStroke(0.75.dp, config.primaryAccent.copy(alpha = 0.45f)),
              modifier = Modifier.semantics { contentDescription = "Open Full Player" }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Rounded.OpenInFull,
                  contentDescription = null,
                  tint = config.primaryAccent,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Open Full Player",
                  style = MaterialTheme.typography.labelLarge,
                  color = config.textPrimary
                )
              }
            }
          }
        }
      }
    }
  }
}
