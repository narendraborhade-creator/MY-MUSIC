package com.highfest.music.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.highfest.music.data.AlbumArtLoader
import com.highfest.music.data.Track
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.NowPlayingModule
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.EqualizerState
import com.highfest.music.playback.PlaybackUiState
import com.highfest.music.playback.RepeatModeOption
import com.highfest.music.ui.components.AudioVisualizerStage
import com.highfest.music.ui.components.TrackArtworkBox
import com.highfest.music.ui.theme.FuturisticBackdrop
import com.highfest.music.ui.theme.HighFestDynamicTheme
import com.highfest.music.ui.theme.TitaniumGlassCard
import com.highfest.music.ui.theme.formatDurationMs
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
  playback: PlaybackUiState,
  equalizerState: EqualizerState,
  isFavorite: Boolean,
  config: DesignStudioConfig,
  onCollapse: () -> Unit,
  onOpenStudio: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekByFraction: (Float) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleAutoPlayNext: () -> Unit = {},
  onToggleFavorite: () -> Unit,
  onJumpToQueueIndex: (Int) -> Unit,
  onRemoveFromQueue: (Int) -> Unit,
  onSetEqEnabled: (Boolean) -> Unit,
  onSetEqBand: (Int, Int) -> Unit,
  onApplyEqPreset: (String) -> Unit,
  onSetBassBoost: (Int) -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetSleepTimer: (Int?) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val currentTrack = playback.currentTrack

  val albumBitmap by produceState<Bitmap?>(
    initialValue = null,
    key1 = currentTrack?.id,
    key2 = currentTrack?.albumId
  ) {
    value = if (currentTrack != null) {
      runCatching { AlbumArtLoader.loadAlbumArt(context, currentTrack, 640) }.getOrNull()
    } else {
      null
    }
  }

  var showQueueSheet by remember { mutableStateOf(false) }
  var showEqSheet by remember { mutableStateOf(false) }
  var showTimerSpeedSheet by remember { mutableStateOf(false) }
  var showTelemetryDialog by remember { mutableStateOf(false) }

  val scrollState = rememberScrollState()
  val pulseLevel = remember(playback.spectrumLevels) {
    if (playback.spectrumLevels.isEmpty()) 0.15f
    else playback.spectrumLevels.average().toFloat()
  }

  Box(modifier = modifier.fillMaxSize()) {
    FuturisticBackdrop(
      config = config,
      isPlaying = playback.isPlaying,
      pulseLevel = pulseLevel,
      modifier = Modifier.fillMaxSize()
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(scrollState)
        .padding(horizontal = 18.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(if (config.compactDensity) 10.dp else 14.dp)
    ) {
    // Dynamically render visible NowPlayingModules in user-configured order
    config.visibleModules.forEach { module ->
      when (module) {
        NowPlayingModule.HEADER_TELEMETRY -> {
          HeaderTelemetryModule(
            track = currentTrack,
            sleepTimerRemainingMs = playback.sleepTimerRemainingMs,
            config = config,
            onCollapse = onCollapse,
            onOpenStudio = onOpenStudio
          )
        }

        NowPlayingModule.HOLO_ARTWORK -> {
          HoloArtworkModule(
            track = currentTrack,
            isPlaying = playback.isPlaying,
            config = config
          )
        }

        NowPlayingModule.TRACK_IDENTITY -> {
          TrackIdentityModule(
            track = currentTrack,
            isFavorite = isFavorite,
            config = config,
            onToggleFavorite = onToggleFavorite
          )
        }

        NowPlayingModule.SPECTRUM_STAGE -> {
          SpectrumStageModule(
            playback = playback,
            albumBitmap = albumBitmap,
            config = config,
            onSeekTo = onSeekTo,
            onSeekByFraction = onSeekByFraction
          )
        }

        NowPlayingModule.TRANSPORT_CORE -> {
          TransportCoreModule(
            playback = playback,
            config = config,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat
          )
        }

        NowPlayingModule.QUICK_TELEMETRY_DECK -> {
          QuickTelemetryDeckModule(
            queueSize = playback.queue.size,
            equalizerEnabled = equalizerState.enabled,
            playbackSpeed = playback.playbackSpeed,
            sleepTimerRemainingMs = playback.sleepTimerRemainingMs,
            config = config,
            onOpenQueue = { showQueueSheet = true },
            onOpenEq = { showEqSheet = true },
            onOpenTimerSpeed = { showTimerSpeedSheet = true },
            onOpenTelemetry = { showTelemetryDialog = true }
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    }
  }

  // Queue BottomSheet
  if (showQueueSheet) {
    ModalBottomSheet(
      onDismissRequest = { showQueueSheet = false },
      containerColor = config.surfaceColor
    ) {
      QueueSheetContent(
        playback = playback,
        config = config,
        onToggleAutoPlayNext = onToggleAutoPlayNext,
        onJumpToIndex = { index ->
          onJumpToQueueIndex(index)
          showQueueSheet = false
        },
        onRemoveIndex = onRemoveFromQueue
      )
    }
  }

  // 5-Band Equalizer + BassBoost BottomSheet
  if (showEqSheet) {
    ModalBottomSheet(
      onDismissRequest = { showEqSheet = false },
      containerColor = config.surfaceColor
    ) {
      EqualizerSheetContent(
        equalizerState = equalizerState,
        config = config,
        onSetEnabled = onSetEqEnabled,
        onApplyPreset = onApplyEqPreset,
        onSetBandLevel = onSetEqBand,
        onSetBassBoost = onSetBassBoost
      )
    }
  }

  // Sleep Timer & Playback Speed BottomSheet
  if (showTimerSpeedSheet) {
    ModalBottomSheet(
      onDismissRequest = { showTimerSpeedSheet = false },
      containerColor = config.surfaceColor
    ) {
      TimerSpeedSheetContent(
        playbackSpeed = playback.playbackSpeed,
        sleepTimerRemainingMs = playback.sleepTimerRemainingMs,
        config = config,
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onSetSleepTimer = onSetSleepTimer
      )
    }
  }

  // Track Telemetry Inspector Dialog
  if (showTelemetryDialog) {
    TrackTelemetryDialog(
      track = currentTrack,
      audioSessionId = playback.audioSessionId,
      playbackSpeed = playback.playbackSpeed,
      config = config,
      onDismiss = { showTelemetryDialog = false }
    )
  }
}

@Composable
private fun HeaderTelemetryModule(
  track: Track?,
  sleepTimerRemainingMs: Long?,
  config: DesignStudioConfig,
  onCollapse: () -> Unit,
  onOpenStudio: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    IconButton(
      onClick = onCollapse,
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(config.surfaceColor.copy(alpha = 0.75f))
    ) {
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = "Collapse player",
        tint = config.textPrimary
      )
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = "${track?.formatBadge ?: "STANDBY"} · ${config.presetName.uppercase()}",
        style = MaterialTheme.typography.labelSmall.copy(
          letterSpacing = 1.2.sp,
          fontWeight = FontWeight.Bold
        ),
        color = config.primaryAccent,
        maxLines = 1
      )
      if (sleepTimerRemainingMs != null) {
        Text(
          text = "SLEEP IN ${formatDurationMs(sleepTimerRemainingMs)}",
          style = MaterialTheme.typography.labelSmall,
          color = config.secondaryAccent
        )
      } else {
        Text(
          text = track?.folderName ?: "Local Audio Engine",
          style = MaterialTheme.typography.labelSmall,
          color = config.textSecondary,
          maxLines = 1
        )
      }
    }

    IconButton(
      onClick = onOpenStudio,
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(config.secondaryAccent.copy(alpha = 0.16f))
    ) {
      Icon(
        imageVector = Icons.Rounded.AutoAwesome,
        contentDescription = "Open Design Studio",
        tint = config.secondaryAccent,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}

@Composable
private fun HoloArtworkModule(
  track: Track?,
  isPlaying: Boolean,
  config: DesignStudioConfig
) {
  val infiniteTransition = rememberInfiniteTransition(label = "holo_aura")
  val auraPulse by infiniteTransition.animateFloat(
    initialValue = 0.72f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1900, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "holo_aura_val"
  )

  val glowStrength = if (config.adaptiveAlbumGlow) {
    (if (isPlaying) auraPulse else 0.65f) * config.glowIntensity.coerceIn(0.4f, 1.5f)
  } else {
    0.45f
  }

  val artworkSize = if (config.compactDensity) 208.dp else 248.dp

  Box(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center
  ) {
    Box(
      modifier = Modifier
        .size(artworkSize + 24.dp)
        .clip(RoundedCornerShape((config.cornerRadiusDp + 10).coerceIn(14, 38).dp))
        .background(
          Brush.radialGradient(
            colors = listOf(
              config.primaryAccent.copy(alpha = (0.24f * glowStrength).coerceIn(0.05f, 0.45f)),
              config.secondaryAccent.copy(alpha = (0.14f * glowStrength).coerceIn(0.03f, 0.35f)),
              Color.Transparent
            )
          )
        ),
      contentAlignment = Alignment.Center
    ) {
      TitaniumGlassCard(
        config = config,
        accentOverride = config.primaryAccent.copy(alpha = 0.55f)
      ) {
        Box(modifier = Modifier.padding(10.dp)) {
          TrackArtworkBox(
            track = track,
            config = config,
            size = artworkSize
          )
        }
      }
    }
  }
}

@Composable
private fun TrackIdentityModule(
  track: Track?,
  isFavorite: Boolean,
  config: DesignStudioConfig,
  onToggleFavorite: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = track?.title ?: "No Track Selected",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = config.textPrimary,
        maxLines = 1,
        modifier = Modifier.basicMarquee()
      )
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = if (track != null) "${track.artist} · ${track.album}" else "Select a track from Home or Library",
        style = MaterialTheme.typography.bodyMedium,
        color = config.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Spacer(modifier = Modifier.width(8.dp))

    IconButton(
      onClick = onToggleFavorite,
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(
          if (isFavorite) config.secondaryAccent.copy(alpha = 0.18f)
          else config.surfaceColor.copy(alpha = 0.6f)
        )
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = if (isFavorite) "Unfavorite" else "Favorite",
        tint = if (isFavorite) config.secondaryAccent else config.textSecondary
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpectrumStageModule(
  playback: PlaybackUiState,
  albumBitmap: Bitmap?,
  config: DesignStudioConfig,
  onSeekTo: (Long) -> Unit,
  onSeekByFraction: (Float) -> Unit
) {
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }

  val effectiveFraction = if (isDragging) dragFraction else playback.progressFraction
  val displayedPositionMs = if (isDragging && playback.durationMs > 0L) {
    (dragFraction * playback.durationMs).toLong()
  } else {
    playback.positionMs
  }

  TitaniumGlassCard(config = config) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      AudioVisualizerStage(
        style = config.visualizerStyle,
        config = config,
        isPlaying = playback.isPlaying,
        spectrumLevels = playback.spectrumLevels,
        progressFraction = effectiveFraction,
        albumBitmap = albumBitmap,
        onSeekFraction = onSeekByFraction,
        modifier = Modifier
          .fillMaxWidth()
          .height(if (config.compactDensity) 128.dp else 156.dp)
      )

      Slider(
        value = effectiveFraction.coerceIn(0f, 1f),
        onValueChange = { fraction ->
          isDragging = true
          dragFraction = fraction
        },
        onValueChangeFinished = {
          val targetMs = (dragFraction * playback.durationMs).toLong().coerceAtLeast(0L)
          isDragging = false
          onSeekTo(targetMs)
        },
        thumb = {
          Box(
            modifier = Modifier
              .size(16.dp)
              .clip(CircleShape)
              .background(config.primaryAccent)
          )
        },
        track = { sliderState ->
          SliderDefaults.Track(
            sliderState = sliderState,
            modifier = Modifier.height(5.dp),
            colors = SliderDefaults.colors(
              activeTrackColor = config.primaryAccent,
              inactiveTrackColor = config.textSecondary.copy(alpha = 0.25f)
            ),
            drawStopIndicator = null
          )
        },
        modifier = Modifier.fillMaxWidth()
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = formatDurationMs(displayedPositionMs),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = config.primaryAccent
        )
        Text(
          text = config.visualizerStyle.displayName,
          style = MaterialTheme.typography.labelSmall,
          color = config.textSecondary
        )
        Text(
          text = formatDurationMs(playback.durationMs),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = config.textSecondary
        )
      }
    }
  }
}

@Composable
private fun TransportCoreModule(
  playback: PlaybackUiState,
  config: DesignStudioConfig,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceEvenly
  ) {
    IconButton(onClick = onToggleShuffle) {
      Icon(
        imageVector = Icons.Rounded.Shuffle,
        contentDescription = "Shuffle",
        tint = if (playback.shuffleEnabled) config.primaryAccent else config.textSecondary,
        modifier = Modifier.size(24.dp)
      )
    }

    IconButton(
      onClick = onSkipPrevious,
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .background(config.surfaceColor.copy(alpha = 0.65f))
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipPrevious,
        contentDescription = "Previous",
        tint = config.textPrimary,
        modifier = Modifier.size(30.dp)
      )
    }

    Box(
      modifier = Modifier
        .size(72.dp)
        .shadow(
          elevation = (14 * config.glowIntensity.coerceIn(0.4f, 1.5f)).dp,
          shape = CircleShape,
          ambientColor = config.primaryAccent,
          spotColor = config.primaryAccent
        )
        .clip(CircleShape)
        .background(
          Brush.linearGradient(
            colors = listOf(config.primaryAccent, config.secondaryAccent)
          )
        )
        .clickable(onClick = onTogglePlayPause),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (playback.isPlaying) "Pause" else "Play",
        tint = config.backgroundColor,
        modifier = Modifier.size(38.dp)
      )
    }

    IconButton(
      onClick = onSkipNext,
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .background(config.surfaceColor.copy(alpha = 0.65f))
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipNext,
        contentDescription = "Next",
        tint = config.textPrimary,
        modifier = Modifier.size(30.dp)
      )
    }

    IconButton(onClick = onCycleRepeat) {
      val repeatIcon = when (playback.repeatMode) {
        RepeatModeOption.ONE -> Icons.Rounded.RepeatOne
        else -> Icons.Rounded.Repeat
      }
      Icon(
        imageVector = repeatIcon,
        contentDescription = "Repeat mode",
        tint = if (playback.repeatMode != RepeatModeOption.OFF) config.secondaryAccent else config.textSecondary,
        modifier = Modifier.size(24.dp)
      )
    }
  }
}

@Composable
private fun QuickTelemetryDeckModule(
  queueSize: Int,
  equalizerEnabled: Boolean,
  playbackSpeed: Float,
  sleepTimerRemainingMs: Long?,
  config: DesignStudioConfig,
  onOpenQueue: () -> Unit,
  onOpenEq: () -> Unit,
  onOpenTimerSpeed: () -> Unit,
  onOpenTelemetry: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    DeckButton(
      icon = Icons.AutoMirrored.Rounded.QueueMusic,
      label = "Queue ($queueSize)",
      highlighted = false,
      config = config,
      onClick = onOpenQueue,
      modifier = Modifier.weight(1f)
    )
    DeckButton(
      icon = Icons.Rounded.Equalizer,
      label = if (equalizerEnabled) "EQ ON" else "5-Band EQ",
      highlighted = equalizerEnabled,
      config = config,
      onClick = onOpenEq,
      modifier = Modifier.weight(1f)
    )
    DeckButton(
      icon = if (sleepTimerRemainingMs != null) Icons.Rounded.Bedtime else Icons.Rounded.Speed,
      label = if (sleepTimerRemainingMs != null) {
        formatDurationMs(sleepTimerRemainingMs)
      } else {
        "${String.format(Locale.US, "%.2g", playbackSpeed)}x"
      },
      highlighted = sleepTimerRemainingMs != null || playbackSpeed != 1.0f,
      config = config,
      onClick = onOpenTimerSpeed,
      modifier = Modifier.weight(1f)
    )
    DeckButton(
      icon = Icons.Rounded.Info,
      label = "Telemetry",
      highlighted = false,
      config = config,
      onClick = onOpenTelemetry,
      modifier = Modifier.weight(1f)
    )
  }
}

@Composable
private fun DeckButton(
  icon: ImageVector,
  label: String,
  highlighted: Boolean,
  config: DesignStudioConfig,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val shape = RoundedCornerShape((config.cornerRadiusDp * 0.65f).coerceIn(8f, 18f).dp)
  Surface(
    shape = shape,
    color = if (highlighted) {
      config.primaryAccent.copy(alpha = 0.2f)
    } else {
      config.surfaceColor.copy(alpha = config.glassOpacity)
    },
    modifier = modifier
      .border(
        width = 1.dp,
        color = if (highlighted) config.primaryAccent.copy(alpha = 0.7f) else config.textSecondary.copy(alpha = 0.2f),
        shape = shape
      )
      .clip(shape)
      .clickable(onClick = onClick)
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (highlighted) config.primaryAccent else config.textPrimary,
        modifier = Modifier.size(19.dp)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
        color = if (highlighted) config.primaryAccent else config.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun QueueSheetContent(
  playback: PlaybackUiState,
  config: DesignStudioConfig,
  onToggleAutoPlayNext: () -> Unit,
  onJumpToIndex: (Int) -> Unit,
  onRemoveIndex: (Int) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = "Playback Queue (${playback.queue.size})",
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = config.textPrimary
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(config.backgroundColor.copy(alpha = 0.45f))
        .clickable(onClick = onToggleAutoPlayNext)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Auto-Play Next",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = config.textPrimary
        )
        Text(
          text = if (playback.autoPlayNext) {
            "Automatically plays next track after one finishes"
          } else {
            "Stops after the current track finishes"
          },
          style = MaterialTheme.typography.labelSmall,
          color = config.textSecondary
        )
      }
      Switch(
        checked = playback.autoPlayNext,
        onCheckedChange = { onToggleAutoPlayNext() },
        colors = SwitchDefaults.colors(
          checkedThumbColor = config.backgroundColor,
          checkedTrackColor = config.primaryAccent
        )
      )
    }
    if (playback.queue.isEmpty()) {
      Text(
        text = "Queue is currently empty.",
        style = MaterialTheme.typography.bodyMedium,
        color = config.textSecondary,
        modifier = Modifier.padding(vertical = 20.dp)
      )
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .height(340.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        itemsIndexed(playback.queue, key = { idx, t -> "q_${idx}_${t.id}" }) { index, track ->
          val isCurrent = index == playback.currentIndex
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(
                if (isCurrent) config.primaryAccent.copy(alpha = 0.18f)
                else config.backgroundColor.copy(alpha = 0.45f)
              )
              .clickable { onJumpToIndex(index) }
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            TrackArtworkBox(track = track, config = config, size = 40.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                  fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isCurrent) config.primaryAccent else config.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${track.artist} · ${formatDurationMs(track.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = config.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            IconButton(onClick = { onRemoveIndex(index) }) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove from queue",
                tint = config.textSecondary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EqualizerSheetContent(
  equalizerState: EqualizerState,
  config: DesignStudioConfig,
  onSetEnabled: (Boolean) -> Unit,
  onApplyPreset: (String) -> Unit,
  onSetBandLevel: (Int, Int) -> Unit,
  onSetBassBoost: (Int) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 8.dp)
      .navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column {
        Text(
          text = "5-Band Quantum Equalizer",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = config.textPrimary
        )
        Text(
          text = "Active Preset: ${equalizerState.presetName}",
          style = MaterialTheme.typography.labelSmall,
          color = config.primaryAccent
        )
      }
      Switch(
        checked = equalizerState.enabled,
        onCheckedChange = onSetEnabled,
        colors = SwitchDefaults.colors(
          checkedThumbColor = config.backgroundColor,
          checkedTrackColor = config.primaryAccent
        )
      )
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(EqualizerState.presetNames, key = { it }) { preset ->
        val selected = equalizerState.presetName == preset
        FilterChip(
          selected = selected,
          onClick = { onApplyPreset(preset) },
          label = { Text(preset) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = config.backgroundColor.copy(alpha = 0.5f),
            labelColor = config.textSecondary,
            selectedContainerColor = config.primaryAccent.copy(alpha = 0.22f),
            selectedLabelColor = config.primaryAccent
          )
        )
      }
    }

    equalizerState.bands.forEach { band ->
      val dbValue = band.levelMb / 100f
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = band.label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = config.textPrimary
          )
          Text(
            text = String.format(Locale.US, "%+.1f dB", dbValue),
            style = MaterialTheme.typography.labelSmall,
            color = config.primaryAccent
          )
        }
        Slider(
          value = band.levelMb.toFloat(),
          onValueChange = { onSetBandLevel(band.index, it.roundToInt()) },
          valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
          enabled = equalizerState.enabled,
          colors = SliderDefaults.colors(
            thumbColor = config.primaryAccent,
            activeTrackColor = config.primaryAccent
          )
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Sub-Bass Boost",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = config.secondaryAccent
        )
        Text(
          text = "${(equalizerState.bassBoostStrength / 10)}%",
          style = MaterialTheme.typography.labelSmall,
          color = config.secondaryAccent
        )
      }
      Slider(
        value = equalizerState.bassBoostStrength.toFloat(),
        onValueChange = { onSetBassBoost(it.roundToInt()) },
        valueRange = 0f..1000f,
        enabled = equalizerState.enabled,
        colors = SliderDefaults.colors(
          thumbColor = config.secondaryAccent,
          activeTrackColor = config.secondaryAccent
        )
      )
    }
    Spacer(modifier = Modifier.height(10.dp))
  }
}

@Composable
private fun TimerSpeedSheetContent(
  playbackSpeed: Float,
  sleepTimerRemainingMs: Long?,
  config: DesignStudioConfig,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetSleepTimer: (Int?) -> Unit
) {
  val speedPresets = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
  val timerOptions = listOf<Int?>(null, 15, 30, 45, 60)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 10.dp)
      .navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Text(
      text = "Playback Speed & Sleep Timer",
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = config.textPrimary
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text("Playback Speed", color = config.textPrimary, style = MaterialTheme.typography.labelLarge)
        Text(
          text = String.format(Locale.US, "%.2fx", playbackSpeed),
          color = config.primaryAccent,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
      }
      Slider(
        value = playbackSpeed.coerceIn(0.5f, 2.0f),
        onValueChange = { raw ->
          val snapped = ((raw * 20f).roundToInt() / 20f)
          onSetPlaybackSpeed(snapped)
        },
        valueRange = 0.5f..2.0f,
        colors = SliderDefaults.colors(
          thumbColor = config.primaryAccent,
          activeTrackColor = config.primaryAccent
        )
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        speedPresets.forEach { preset ->
          val selected = kotlin.math.abs(playbackSpeed - preset) < 0.02f
          FilterChip(
            selected = selected,
            onClick = { onSetPlaybackSpeed(preset) },
            label = { Text("${preset}x") },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = config.backgroundColor.copy(alpha = 0.5f),
              labelColor = config.textSecondary,
              selectedContainerColor = config.primaryAccent.copy(alpha = 0.22f),
              selectedLabelColor = config.primaryAccent
            )
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text("Sleep Timer", color = config.textPrimary, style = MaterialTheme.typography.labelLarge)
        Text(
          text = sleepTimerRemainingMs?.let { "Remaining ${formatDurationMs(it)}" } ?: "Off",
          color = config.secondaryAccent,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
      }
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(timerOptions) { minutes ->
          val isOffSelected = minutes == null && sleepTimerRemainingMs == null
          FilterChip(
            selected = isOffSelected,
            onClick = { onSetSleepTimer(minutes) },
            label = { Text(minutes?.let { "${it}m" } ?: "Off") },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = config.backgroundColor.copy(alpha = 0.5f),
              labelColor = config.textSecondary,
              selectedContainerColor = config.secondaryAccent.copy(alpha = 0.22f),
              selectedLabelColor = config.secondaryAccent
            )
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(12.dp))
  }
}

@Composable
private fun TrackTelemetryDialog(
  track: Track?,
  audioSessionId: Int,
  playbackSpeed: Float,
  config: DesignStudioConfig,
  onDismiss: () -> Unit
) {
  val sizeLabel = if (track != null) {
    val mb = track.sizeBytes / (1024.0 * 1024.0)
    if (mb >= 1.0) String.format(Locale.US, "%.2f MB", mb)
    else "${(track.sizeBytes / 1024L).coerceAtLeast(1L)} KB"
  } else {
    "—"
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = config.surfaceColor,
    title = {
      Text(
        text = "Track Telemetry Inspector",
        color = config.textPrimary,
        fontWeight = FontWeight.Bold
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TelemetryRow("Title", track?.title ?: "None", config)
        TelemetryRow("Artist", track?.artist ?: "—", config)
        TelemetryRow("Album", track?.album ?: "—", config)
        TelemetryRow("Codec", "${track?.formatBadge ?: "—"} (${track?.mimeType ?: "—"})", config)
        TelemetryRow("Duration", track?.let { formatDurationMs(it.durationMs) } ?: "—", config)
        TelemetryRow("Size", sizeLabel, config)
        TelemetryRow("Folder", track?.folderPath ?: "—", config)
        TelemetryRow("Session ID", if (audioSessionId > 0) "#$audioSessionId" else "Standby", config)
        TelemetryRow("Playback Rate", "${String.format(Locale.US, "%.2fx", playbackSpeed)}", config)
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = config.primaryAccent, fontWeight = FontWeight.Bold)
      }
    }
  )
}

@Composable
private fun TelemetryRow(
  label: String,
  value: String,
  config: DesignStudioConfig
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = config.textSecondary,
      modifier = Modifier.width(96.dp)
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
      color = config.textPrimary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF07090F)
@Composable
private fun NowPlayingScreenPreview() {
  val config = PresetVault.ORBITAL_SOLAR.config
  val track = Track(
    id = 1L,
    title = "Solaris Titanium Drift",
    artist = "High FEST Synthworks",
    album = "Orbital 2090",
    albumId = 55L,
    durationMs = 242_000L,
    contentUri = "",
    folderName = "MasterFLAC",
    folderPath = "/Music/MasterFLAC",
    mimeType = "audio/flac",
    dateAddedSec = 1700000000L,
    sizeBytes = 31_500_000L,
    trackNumber = 3
  )
  HighFestDynamicTheme(config = config) {
    NowPlayingScreen(
      playback = PlaybackUiState(
        currentTrack = track,
        queue = listOf(track),
        currentIndex = 0,
        isPlaying = true,
        positionMs = 88_000L,
        durationMs = 242_000L
      ),
      equalizerState = EqualizerState(enabled = true, presetName = "2090 Sub-Bass"),
      isFavorite = true,
      config = config,
      onCollapse = {},
      onOpenStudio = {},
      onTogglePlayPause = {},
      onSkipNext = {},
      onSkipPrevious = {},
      onSeekTo = {},
      onSeekByFraction = {},
      onToggleShuffle = {},
      onCycleRepeat = {},
      onToggleFavorite = {},
      onJumpToQueueIndex = {},
      onRemoveFromQueue = {},
      onSetEqEnabled = {},
      onSetEqBand = { _, _ -> },
      onApplyEqPreset = {},
      onSetBassBoost = {},
      onSetPlaybackSpeed = {},
      onSetSleepTimer = {}
    )
  }
}
