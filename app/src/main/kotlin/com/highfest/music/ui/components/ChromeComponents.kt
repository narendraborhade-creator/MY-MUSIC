package com.highfest.music.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.highfest.music.data.AlbumArtLoader
import com.highfest.music.data.Track
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.DockStyle
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.PlaybackUiState
import com.highfest.music.ui.theme.HighFestDynamicTheme
import com.highfest.music.ui.theme.TitaniumGlassCard
import com.highfest.music.ui.theme.formatDurationMs
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class MainDestination(val label: String) {
  HOME("Home"),
  LIBRARY("Library"),
  SEARCH("Search"),
  STUDIO("Studio")
}

private fun MainDestination.icon(): ImageVector = when (this) {
  MainDestination.HOME -> Icons.Rounded.Home
  MainDestination.LIBRARY -> Icons.Rounded.LibraryMusic
  MainDestination.SEARCH -> Icons.Rounded.Search
  MainDestination.STUDIO -> Icons.Rounded.AutoAwesome
}

@Composable
fun TrackArtworkBox(
  track: Track?,
  config: DesignStudioConfig,
  size: Dp = 48.dp,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val pxSize = with(density) { size.roundToPx().coerceIn(96, 512) }

  val bitmap by produceState<Bitmap?>(
    initialValue = null,
    key1 = track?.id,
    key2 = track?.albumId
  ) {
    value = if (track != null) {
      runCatching { AlbumArtLoader.loadAlbumArt(context, track, pxSize) }.getOrNull()
    } else {
      null
    }
  }

  val cornerRadius = (config.cornerRadiusDp * 0.55f).coerceIn(6f, 20f).dp
  val shape = RoundedCornerShape(cornerRadius)
  val borderAlpha = (0.28f + config.titaniumBezelStrength * 0.35f).coerceIn(0.15f, 0.85f)

  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .background(
        Brush.linearGradient(
          colors = listOf(
            config.surfaceColor,
            config.backgroundColor
          )
        )
      )
      .border(
        width = 1.dp,
        brush = Brush.linearGradient(
          colors = listOf(
            config.primaryAccent.copy(alpha = borderAlpha),
            config.secondaryAccent.copy(alpha = borderAlpha * 0.65f)
          )
        ),
        shape = shape
      ),
    contentAlignment = Alignment.Center
  ) {
    val loadedBitmap = bitmap
    if (loadedBitmap != null) {
      Image(
        bitmap = loadedBitmap.asImageBitmap(),
        contentDescription = track?.album ?: "Track artwork",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      GenerativeEmblemCanvas(
        seed = track?.albumId?.takeIf { it > 0 } ?: track?.id ?: 0L,
        config = config,
        modifier = Modifier.fillMaxSize()
      )
    }
  }
}

@Composable
private fun GenerativeEmblemCanvas(
  seed: Long,
  config: DesignStudioConfig,
  modifier: Modifier = Modifier
) {
  val mix = ((abs(seed) % 100) / 100f)
  val accentA = if (mix < 0.33f) config.primaryAccent else if (mix < 0.66f) config.secondaryAccent else config.tertiaryAccent
  val accentB = if (mix < 0.5f) config.secondaryAccent else config.primaryAccent

  Canvas(modifier = modifier) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = size.minDimension * 0.44f

    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          accentA.copy(alpha = 0.28f * config.glowIntensity.coerceIn(0.5f, 1.4f)),
          Color.Transparent
        ),
        center = center,
        radius = radius * 1.4f
      ),
      radius = radius * 1.4f,
      center = center
    )

    // Outer orbital ring
    drawCircle(
      color = accentA.copy(alpha = 0.52f),
      radius = radius * 0.84f,
      center = center,
      style = Stroke(width = (size.minDimension * 0.032f).coerceAtLeast(1.2f))
    )

    // Inner titanium dial
    drawCircle(
      color = accentB.copy(alpha = 0.45f),
      radius = radius * 0.52f,
      center = center,
      style = Stroke(width = (size.minDimension * 0.025f).coerceAtLeast(1f))
    )

    // Crystalline diamond core
    val angleOffset = (abs(seed) % 6) * (PI / 12.0)
    val prismRadius = radius * 0.36f
    val path = Path().apply {
      for (i in 0 until 4) {
        val theta = angleOffset + i * (PI / 2.0)
        val x = center.x + (cos(theta) * prismRadius).toFloat()
        val y = center.y + (sin(theta) * prismRadius).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
      }
      close()
    }
    drawPath(
      path = path,
      brush = Brush.linearGradient(listOf(accentA.copy(alpha = 0.7f), accentB.copy(alpha = 0.7f)))
    )

    // Diagonal telemetry tick
    drawLine(
      color = config.textPrimary.copy(alpha = 0.45f),
      start = Offset(center.x - radius * 0.75f, center.y + radius * 0.75f),
      end = Offset(center.x + radius * 0.75f, center.y - radius * 0.75f),
      strokeWidth = (size.minDimension * 0.02f).coerceAtLeast(1f),
      cap = StrokeCap.Round
    )

    drawCircle(
      color = config.backgroundColor,
      radius = radius * 0.14f,
      center = center
    )
    drawCircle(
      color = accentA,
      radius = radius * 0.07f,
      center = center
    )
  }
}

@Composable
fun TrackListRow(
  track: Track,
  isCurrentTrack: Boolean,
  isPlaying: Boolean,
  isFavorite: Boolean,
  config: DesignStudioConfig,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onPlayNext: () -> Unit,
  onAddToQueue: () -> Unit,
  onAddToPlaylist: () -> Unit,
  modifier: Modifier = Modifier
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val verticalPadding = if (config.compactDensity) 6.dp else 9.dp
  val artSize = if (config.compactDensity) 44.dp else 52.dp
  val rowShape = RoundedCornerShape((config.cornerRadiusDp * 0.72f).coerceIn(8f, 22f).dp)

  val containerModifier = if (isCurrentTrack) {
    modifier
      .fillMaxWidth()
      .clip(rowShape)
      .background(
        Brush.horizontalGradient(
          colors = listOf(
            config.primaryAccent.copy(alpha = 0.16f),
            config.surfaceColor.copy(alpha = (config.glassOpacity * 0.85f).coerceIn(0.25f, 0.9f))
          )
        )
      )
      .border(
        width = 1.dp,
        color = config.primaryAccent.copy(alpha = 0.55f),
        shape = rowShape
      )
  } else {
    modifier
      .fillMaxWidth()
      .clip(rowShape)
      .background(config.surfaceColor.copy(alpha = (config.glassOpacity * 0.42f).coerceIn(0.15f, 0.65f)))
  }

  Row(
    modifier = containerModifier
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = verticalPadding),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(contentAlignment = Alignment.Center) {
      TrackArtworkBox(track = track, config = config, size = artSize)
      if (isCurrentTrack) {
        Box(
          modifier = Modifier
            .size(artSize)
            .clip(RoundedCornerShape((config.cornerRadiusDp * 0.55f).coerceIn(6f, 20f).dp))
            .background(config.backgroundColor.copy(alpha = 0.56f)),
          contentAlignment = Alignment.Center
        ) {
          if (isPlaying) {
            MiniWaveformBar(
              isPlaying = true,
              config = config,
              spectrumLevels = listOf(0.55f, 0.9f, 0.45f, 0.8f, 0.6f),
              modifier = Modifier
                .width(artSize * 0.65f)
                .height(18.dp)
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = "Selected track",
              tint = config.primaryAccent,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = track.title,
        style = MaterialTheme.typography.bodyLarge.copy(
          fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
          fontSize = if (config.compactDensity) 14.sp else 15.sp
        ),
        color = if (isCurrentTrack) config.primaryAccent else config.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(2.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Surface(
          color = if (isCurrentTrack) {
            config.primaryAccent.copy(alpha = 0.2f)
          } else {
            config.secondaryAccent.copy(alpha = 0.16f)
          },
          shape = RoundedCornerShape(4.dp)
        ) {
          Text(
            text = track.formatBadge,
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold
            ),
            color = if (isCurrentTrack) config.primaryAccent else config.secondaryAccent,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
          )
        }
        Text(
          text = "${track.artist} · ${formatDurationMs(track.durationMs)}",
          style = MaterialTheme.typography.bodySmall,
          color = config.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    IconButton(
      onClick = onToggleFavorite,
      modifier = Modifier.size(36.dp)
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
        tint = if (isFavorite) config.secondaryAccent else config.textSecondary,
        modifier = Modifier.size(19.dp)
      )
    }

    Box {
      IconButton(
        onClick = { menuExpanded = true },
        modifier = Modifier.size(36.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.MoreVert,
          contentDescription = "Track actions",
          tint = config.textSecondary,
          modifier = Modifier.size(20.dp)
        )
      }

      DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false },
        containerColor = config.surfaceColor
      ) {
        DropdownMenuItem(
          text = { Text("Play Next", color = config.textPrimary) },
          leadingIcon = {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = config.primaryAccent)
          },
          onClick = {
            menuExpanded = false
            onPlayNext()
          }
        )
        DropdownMenuItem(
          text = { Text("Add to Queue", color = config.textPrimary) },
          leadingIcon = {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = config.primaryAccent)
          },
          onClick = {
            menuExpanded = false
            onAddToQueue()
          }
        )
        DropdownMenuItem(
          text = { Text("Add to Playlist", color = config.textPrimary) },
          leadingIcon = {
            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = config.secondaryAccent)
          },
          onClick = {
            menuExpanded = false
            onAddToPlaylist()
          }
        )
        DropdownMenuItem(
          text = {
            Text(
              if (isFavorite) "Remove Favorite" else "Mark Favorite",
              color = config.textPrimary
            )
          },
          leadingIcon = {
            Icon(
              if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              contentDescription = null,
              tint = config.secondaryAccent
            )
          },
          onClick = {
            menuExpanded = false
            onToggleFavorite()
          }
        )
      }
    }
  }
}

@Composable
fun FloatingMiniPlayer(
  playback: PlaybackUiState,
  config: DesignStudioConfig,
  onExpand: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  modifier: Modifier = Modifier
) {
  val track = playback.currentTrack ?: return
  val infiniteTransition = rememberInfiniteTransition(label = "mini_player_pulse")
  val pulse by infiniteTransition.animateFloat(
    initialValue = 0.65f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1500, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "mini_player_pulse_val"
  )

  TitaniumGlassCard(
    config = config,
    accentOverride = if (playback.isPlaying) {
      config.primaryAccent.copy(alpha = 0.65f * pulse)
    } else {
      null
    },
    onClick = onExpand,
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      TrackArtworkBox(track = track, config = config, size = 44.dp)

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
          color = config.textPrimary,
          maxLines = 1,
          modifier = Modifier.basicMarquee()
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = track.artist,
            style = MaterialTheme.typography.labelMedium,
            color = config.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
          )
          Text(
            text = "• ${formatDurationMs(playback.positionMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = config.primaryAccent
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      MiniWaveformBar(
        isPlaying = playback.isPlaying,
        config = config,
        spectrumLevels = playback.spectrumLevels,
        modifier = Modifier
          .width(34.dp)
          .height(22.dp)
      )

      Spacer(modifier = Modifier.width(4.dp))

      IconButton(
        onClick = onTogglePlayPause,
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(config.primaryAccent.copy(alpha = 0.18f))
      ) {
        Icon(
          imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (playback.isPlaying) "Pause" else "Play",
          tint = config.primaryAccent,
          modifier = Modifier.size(22.dp)
        )
      }

      IconButton(
        onClick = onSkipNext,
        modifier = Modifier.size(36.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.SkipNext,
          contentDescription = "Next track",
          tint = config.textPrimary,
          modifier = Modifier.size(22.dp)
        )
      }
    }

    // Bottom neon telemetry progress bar
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(2.5.dp)
        .background(config.textSecondary.copy(alpha = 0.18f))
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(playback.progressFraction.coerceIn(0f, 1f))
          .height(2.5.dp)
          .background(
            Brush.horizontalGradient(
              colors = listOf(config.primaryAccent, config.secondaryAccent)
            )
          )
      )
    }
  }
}

@Composable
fun QuantumNavigationDock(
  selected: MainDestination,
  onSelect: (MainDestination) -> Unit,
  config: DesignStudioConfig,
  modifier: Modifier = Modifier
) {
  val horizontalPadding = when (config.dockStyle) {
    DockStyle.FLOATING_CAPSULE -> 14.dp
    DockStyle.ORBITAL_BAR -> 0.dp
    DockStyle.MINIMAL_PILL -> 30.dp
  }
  val bottomPadding = when (config.dockStyle) {
    DockStyle.FLOATING_CAPSULE -> 10.dp
    DockStyle.ORBITAL_BAR -> 0.dp
    DockStyle.MINIMAL_PILL -> 12.dp
  }
  val shape = when (config.dockStyle) {
    DockStyle.FLOATING_CAPSULE -> RoundedCornerShape((config.cornerRadiusDp + 6).coerceIn(18, 34).dp)
    DockStyle.ORBITAL_BAR -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    DockStyle.MINIMAL_PILL -> CircleShape
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = horizontalPadding, vertical = bottomPadding),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      shape = shape,
      color = config.surfaceColor.copy(alpha = (config.glassOpacity + 0.24f).coerceIn(0.62f, 0.94f)),
      border = BorderStroke(
        width = 1.dp,
        brush = Brush.horizontalGradient(
          colors = listOf(
            config.primaryAccent.copy(alpha = 0.35f + config.titaniumBezelStrength * 0.25f),
            config.secondaryAccent.copy(alpha = 0.28f + config.titaniumBezelStrength * 0.2f),
            config.tertiaryAccent.copy(alpha = 0.32f)
          )
        )
      ),
      shadowElevation = 14.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(
            horizontal = if (config.dockStyle == DockStyle.MINIMAL_PILL) 10.dp else 8.dp,
            vertical = if (config.dockStyle == DockStyle.MINIMAL_PILL) 6.dp else 8.dp
          ),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        MainDestination.entries.forEach { destination ->
          val isSelected = destination == selected
          val activeColor = if (destination == MainDestination.STUDIO) {
            config.secondaryAccent
          } else {
            config.primaryAccent
          }
          val itemShape = if (config.dockStyle == DockStyle.ORBITAL_BAR) {
            RoundedCornerShape(12.dp)
          } else {
            CircleShape
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .clip(itemShape)
              .background(
                if (isSelected) {
                  activeColor.copy(alpha = 0.17f)
                } else {
                  Color.Transparent
                }
              )
              .clickable { onSelect(destination) }
              .padding(vertical = 8.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
          ) {
            if (config.dockStyle == DockStyle.MINIMAL_PILL) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                Icon(
                  imageVector = destination.icon(),
                  contentDescription = destination.label,
                  tint = if (isSelected) activeColor else config.textSecondary,
                  modifier = Modifier.size(22.dp)
                )
                Box(
                  modifier = Modifier
                    .size(width = if (isSelected) 16.dp else 4.dp, height = 3.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) activeColor else Color.Transparent)
                )
              }
            } else {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Icon(
                  imageVector = destination.icon(),
                  contentDescription = destination.label,
                  tint = if (isSelected) activeColor else config.textSecondary,
                  modifier = Modifier.size(21.dp)
                )
                Text(
                  text = destination.label,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (isSelected) activeColor else config.textSecondary,
                  maxLines = 1
                )
              }
            }
          }
        }
      }
    }
  }
}

private val previewTrack = Track(
  id = 101L,
  title = "Solaris Titanium Drift",
  artist = "High FEST Synthworks",
  album = "Orbital 2090",
  albumId = 77L,
  durationMs = 234_000L,
  contentUri = "",
  folderName = "Synthwave",
  folderPath = "/Music/Synthwave",
  mimeType = "audio/flac",
  dateAddedSec = 1700000000L,
  sizeBytes = 28_400_000L,
  trackNumber = 1
)

@Preview(showBackground = true, backgroundColor = 0xFF07090F)
@Composable
private fun ChromeComponentsPreview() {
  val config = PresetVault.ORBITAL_SOLAR.config
  HighFestDynamicTheme(config = config) {
    Column(
      modifier = Modifier
        .background(config.backgroundColor)
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      TrackListRow(
        track = previewTrack,
        isCurrentTrack = true,
        isPlaying = true,
        isFavorite = true,
        config = config,
        onClick = {},
        onToggleFavorite = {},
        onPlayNext = {},
        onAddToQueue = {},
        onAddToPlaylist = {}
      )
      FloatingMiniPlayer(
        playback = PlaybackUiState(
          currentTrack = previewTrack,
          isPlaying = true,
          positionMs = 94_000L,
          durationMs = 234_000L
        ),
        config = config,
        onExpand = {},
        onTogglePlayPause = {},
        onSkipNext = {}
      )
      QuantumNavigationDock(
        selected = MainDestination.HOME,
        onSelect = {},
        config = config
      )
    }
  }
}
