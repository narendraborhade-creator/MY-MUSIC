package com.highfest.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.highfest.music.R
import com.highfest.music.data.AlbumGroup
import com.highfest.music.data.FolderGroup
import com.highfest.music.data.Track
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.PlaybackUiState
import com.highfest.music.ui.components.TrackArtworkBox
import com.highfest.music.ui.components.TrackListRow
import com.highfest.music.ui.theme.HighFestDynamicTheme
import com.highfest.music.ui.theme.HudSectionHeader
import com.highfest.music.ui.theme.TitaniumGlassCard
import java.util.Calendar

@Composable
fun HomeScreen(
  tracks: List<Track>,
  albums: List<AlbumGroup>,
  folders: List<FolderGroup>,
  recentTracks: List<Track>,
  favoriteTracks: List<Track>,
  topPlayedTracks: List<Track>,
  playback: PlaybackUiState,
  favoriteIds: Set<Long>,
  hasStoragePermission: Boolean,
  isScanning: Boolean,
  config: DesignStudioConfig,
  onRequestPermission: () -> Unit,
  onRescan: () -> Unit,
  onPickAudioFile: () -> Unit,
  onPlayTracks: (List<Track>, Int) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onPlayNext: (Track) -> Unit,
  onAddToQueue: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  onOpenStudio: () -> Unit,
  onOpenFolder: (FolderGroup) -> Unit,
  modifier: Modifier = Modifier
) {
  val greeting = remember {
    when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
      in 5..11 -> "Good Morning"
      in 12..16 -> "Good Afternoon"
      in 17..21 -> "Good Evening"
      else -> "Night Telemetry"
    }
  }

  val heavyRotation = remember(topPlayedTracks, tracks) {
    if (topPlayedTracks.isNotEmpty()) topPlayedTracks.take(8) else tracks.take(8)
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // 1. Greeting & Local Core Telemetry Banner
    item(key = "home_telemetry_banner") {
      HomeTelemetryHeader(
        greeting = greeting,
        trackCount = tracks.size,
        albumCount = albums.size,
        folderCount = folders.size,
        isScanning = isScanning,
        config = config,
        onRescan = onRescan,
        onPickAudioFile = onPickAudioFile,
        onOpenStudio = onOpenStudio
      )
    }

    // 2. Permission or Empty Library Onboarding Card
    if (!hasStoragePermission || tracks.isEmpty()) {
      item(key = "home_onboarding") {
        OnboardingCard(
          hasStoragePermission = hasStoragePermission,
          isScanning = isScanning,
          config = config,
          onRequestPermission = onRequestPermission,
          onRescan = onRescan,
          onPickAudioFile = onPickAudioFile
        )
      }
    }

    // 3. 2-Column Bento Quick-Jump Grid
    item(key = "home_bento_grid") {
      BentoQuickJumpGrid(
        tracks = tracks,
        recentTracks = recentTracks,
        favoriteTracks = favoriteTracks,
        folders = folders,
        config = config,
        onPlayTracks = onPlayTracks,
        onOpenStudio = onOpenStudio,
        onOpenFolder = onOpenFolder
      )
    }

    // 4. Horizontal Album Vault Carousel
    if (albums.isNotEmpty()) {
      item(key = "home_album_header") {
        HudSectionHeader(
          title = "Album Vault",
          config = config,
          badge = "${albums.size} CORES"
        )
      }
      item(key = "home_album_carousel") {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(vertical = 2.dp)
        ) {
          items(albums.take(15), key = { "${it.albumId}_${it.name}" }) { album ->
            AlbumVaultCard(
              album = album,
              config = config,
              onClick = {
                if (album.tracks.isNotEmpty()) {
                  onPlayTracks(album.tracks, 0)
                }
              }
            )
          }
        }
      }
    }

    // 5. Folder Nodes quick strip
    if (folders.isNotEmpty()) {
      item(key = "home_folder_strip") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HudSectionHeader(
            title = "Folder Nodes",
            config = config,
            badge = "${folders.size} DIRS"
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(folders.take(12), key = { it.path }) { folder ->
              TitaniumGlassCard(
                config = config,
                onClick = { onOpenFolder(folder) }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = config.secondaryAccent,
                    modifier = Modifier.size(18.dp)
                  )
                  Column {
                    Text(
                      text = folder.name,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                      color = config.textPrimary,
                      maxLines = 1
                    )
                    Text(
                      text = "${folder.tracks.size} tracks",
                      style = MaterialTheme.typography.labelSmall,
                      color = config.textSecondary
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // 6. Recent Transmissions
    if (recentTracks.isNotEmpty()) {
      item(key = "home_recent_header") {
        HudSectionHeader(
          title = "Recent Transmissions",
          config = config,
          badge = "${recentTracks.size}",
          actionLabel = "Play All",
          onAction = { onPlayTracks(recentTracks, 0) }
        )
      }
      itemsIndexed(
        items = recentTracks.take(5),
        key = { index, track -> "recent_${index}_${track.id}" }
      ) { index, track ->
        TrackListRow(
          track = track,
          isCurrentTrack = playback.currentTrack?.id == track.id,
          isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
          isFavorite = track.id in favoriteIds,
          config = config,
          onClick = { onPlayTracks(recentTracks, index) },
          onToggleFavorite = { onToggleFavorite(track.id) },
          onPlayNext = { onPlayNext(track) },
          onAddToQueue = { onAddToQueue(track) },
          onAddToPlaylist = { onAddToPlaylist(track) }
        )
      }
    }

    // 7. Heavy Rotation / Sonic Index
    if (heavyRotation.isNotEmpty()) {
      item(key = "home_heavy_header") {
        HudSectionHeader(
          title = if (topPlayedTracks.isNotEmpty()) "Heavy Rotation" else "Sonic Index",
          config = config,
          badge = "${heavyRotation.size} TRACKS",
          actionLabel = "Play Mix",
          onAction = { onPlayTracks(heavyRotation, 0) }
        )
      }
      itemsIndexed(
        items = heavyRotation,
        key = { index, track -> "heavy_${index}_${track.id}" }
      ) { index, track ->
        TrackListRow(
          track = track,
          isCurrentTrack = playback.currentTrack?.id == track.id,
          isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
          isFavorite = track.id in favoriteIds,
          config = config,
          onClick = { onPlayTracks(heavyRotation, index) },
          onToggleFavorite = { onToggleFavorite(track.id) },
          onPlayNext = { onPlayNext(track) },
          onAddToQueue = { onAddToQueue(track) },
          onAddToPlaylist = { onAddToPlaylist(track) }
        )
      }
    }
  }
}

@Composable
private fun HomeTelemetryHeader(
  greeting: String,
  trackCount: Int,
  albumCount: Int,
  folderCount: Int,
  isScanning: Boolean,
  config: DesignStudioConfig,
  onRescan: () -> Unit,
  onPickAudioFile: () -> Unit,
  onOpenStudio: () -> Unit
) {
  TitaniumGlassCard(
    config = config,
    accentOverride = config.primaryAccent.copy(alpha = 0.48f)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          val logoShape = RoundedCornerShape((config.cornerRadiusDp * 0.55f).coerceIn(8f, 16f).dp)
          Image(
            painter = painterResource(id = R.drawable.app_brand_logo),
            contentDescription = "High FEST app logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(46.dp)
              .clip(logoShape)
              .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                  listOf(
                    config.primaryAccent.copy(alpha = 0.65f),
                    config.secondaryAccent.copy(alpha = 0.45f)
                  )
                ),
                shape = logoShape
              )
          )

          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(config.primaryAccent)
              )
              Text(
                text = "HIGH FEST · LOCAL CORE",
                style = MaterialTheme.typography.labelSmall.copy(
                  letterSpacing = 1.4.sp,
                  fontWeight = FontWeight.Bold
                ),
                color = config.primaryAccent
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = greeting,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = config.textPrimary
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          IconButton(
            onClick = onPickAudioFile,
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(config.surfaceColor.copy(alpha = 0.85f))
          ) {
            Icon(
              imageVector = Icons.Rounded.AudioFile,
              contentDescription = "Open audio file",
              tint = config.secondaryAccent,
              modifier = Modifier.size(19.dp)
            )
          }

          IconButton(
            onClick = onRescan,
            enabled = !isScanning,
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(config.primaryAccent.copy(alpha = 0.16f))
          ) {
            if (isScanning) {
              CircularProgressIndicator(
                color = config.primaryAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Rescan library",
                tint = config.primaryAccent,
                modifier = Modifier.size(19.dp)
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        TelemetryPill(
          label = "$trackCount TRACKS",
          color = config.primaryAccent,
          config = config
        )
        TelemetryPill(
          label = "$albumCount ALBUMS",
          color = config.secondaryAccent,
          config = config
        )
        TelemetryPill(
          label = "$folderCount DIRS",
          color = config.tertiaryAccent,
          config = config
        )
        Spacer(modifier = Modifier.weight(1f))
        Surface(
          shape = CircleShape,
          color = config.secondaryAccent.copy(alpha = 0.18f),
          modifier = Modifier.clickable(onClick = onOpenStudio)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = config.secondaryAccent,
              modifier = Modifier.size(13.dp)
            )
            Text(
              text = config.presetName,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = config.secondaryAccent,
              maxLines = 1
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TelemetryPill(
  label: String,
  color: Color,
  config: DesignStudioConfig
) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = config.backgroundColor.copy(alpha = 0.55f)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold
      ),
      color = color,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
    )
  }
}

@Composable
private fun OnboardingCard(
  hasStoragePermission: Boolean,
  isScanning: Boolean,
  config: DesignStudioConfig,
  onRequestPermission: () -> Unit,
  onRescan: () -> Unit,
  onPickAudioFile: () -> Unit
) {
  TitaniumGlassCard(
    config = config,
    accentOverride = config.secondaryAccent
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(config.secondaryAccent.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (hasStoragePermission) Icons.Rounded.GraphicEq else Icons.Rounded.LockOpen,
            contentDescription = null,
            tint = config.secondaryAccent
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (!hasStoragePermission) {
              "Authorize Local Audio Vault"
            } else if (isScanning) {
              "Scanning Device Audio..."
            } else {
              "No Local Audio Indexed Yet"
            },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = config.textPrimary
          )
          Text(
            text = if (!hasStoragePermission) {
              "Grant read audio access so High FEST can index FLAC, MP3, WAV, and M4A tracks offline."
            } else {
              "Run a local storage scan or pick an audio file directly from your device."
            },
            style = MaterialTheme.typography.bodySmall,
            color = config.textSecondary
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (!hasStoragePermission) {
          Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(
              containerColor = config.primaryAccent,
              contentColor = config.backgroundColor
            ),
            modifier = Modifier.weight(1f)
          ) {
            Text("Grant Access", fontWeight = FontWeight.Bold)
          }
        } else {
          Button(
            onClick = onRescan,
            enabled = !isScanning,
            colors = ButtonDefaults.buttonColors(
              containerColor = config.primaryAccent,
              contentColor = config.backgroundColor
            ),
            modifier = Modifier.weight(1f)
          ) {
            Text(if (isScanning) "Scanning..." else "Rescan Device", fontWeight = FontWeight.Bold)
          }
        }

        OutlinedButton(
          onClick = onPickAudioFile,
          modifier = Modifier.weight(1f)
        ) {
          Text("Pick Audio File", color = config.textPrimary)
        }
      }
    }
  }
}

@Composable
private fun BentoQuickJumpGrid(
  tracks: List<Track>,
  recentTracks: List<Track>,
  favoriteTracks: List<Track>,
  folders: List<FolderGroup>,
  config: DesignStudioConfig,
  onPlayTracks: (List<Track>, Int) -> Unit,
  onOpenStudio: () -> Unit,
  onOpenFolder: (FolderGroup) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      BentoTile(
        title = "Liked Cores",
        subtitle = "${favoriteTracks.size} favorites",
        icon = Icons.Rounded.Favorite,
        accent = config.secondaryAccent,
        config = config,
        modifier = Modifier.weight(1f),
        onClick = {
          if (favoriteTracks.isNotEmpty()) onPlayTracks(favoriteTracks, 0)
        }
      )
      BentoTile(
        title = "Quantum Shuffle",
        subtitle = "${tracks.size} local tracks",
        icon = Icons.Rounded.Shuffle,
        accent = config.primaryAccent,
        config = config,
        modifier = Modifier.weight(1f),
        onClick = {
          if (tracks.isNotEmpty()) onPlayTracks(tracks.shuffled(), 0)
        }
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      BentoTile(
        title = "Recent Stream",
        subtitle = if (recentTracks.isNotEmpty()) "${recentTracks.size} played" else "Ready to play",
        icon = Icons.Rounded.History,
        accent = config.tertiaryAccent,
        config = config,
        modifier = Modifier.weight(1f),
        onClick = {
          val queue = if (recentTracks.isNotEmpty()) recentTracks else tracks
          if (queue.isNotEmpty()) onPlayTracks(queue, 0)
        }
      )
      val topFolder = folders.firstOrNull()
      if (topFolder != null) {
        BentoTile(
          title = topFolder.name,
          subtitle = "${topFolder.tracks.size} tracks in folder",
          icon = Icons.Rounded.FolderOpen,
          accent = config.primaryAccent,
          config = config,
          modifier = Modifier.weight(1f),
          onClick = { onOpenFolder(topFolder) }
        )
      } else {
        BentoTile(
          title = "Design Studio",
          subtitle = config.presetName,
          icon = Icons.Rounded.AutoAwesome,
          accent = config.secondaryAccent,
          config = config,
          modifier = Modifier.weight(1f),
          onClick = onOpenStudio
        )
      }
    }
  }
}

@Composable
private fun BentoTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  config: DesignStudioConfig,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  TitaniumGlassCard(
    config = config,
    accentOverride = accent.copy(alpha = 0.42f),
    onClick = onClick,
    modifier = modifier
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(
            Brush.linearGradient(
              listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.1f))
            )
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(19.dp)
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = config.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = config.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun AlbumVaultCard(
  album: AlbumGroup,
  config: DesignStudioConfig,
  onClick: () -> Unit
) {
  TitaniumGlassCard(
    config = config,
    onClick = onClick,
    modifier = Modifier.width(152.dp)
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box {
        TrackArtworkBox(
          track = album.tracks.firstOrNull(),
          config = config,
          size = 132.dp
        )
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .background(config.primaryAccent),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Play album",
            tint = config.backgroundColor,
            modifier = Modifier.size(20.dp)
          )
        }
      }
      Column {
        Text(
          text = album.name,
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
          color = config.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${album.artist} · ${album.tracks.size}",
          style = MaterialTheme.typography.labelSmall,
          color = config.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF07090F)
@Composable
private fun HomeScreenPreview() {
  val config = PresetVault.ORBITAL_SOLAR.config
  val sampleTracks = listOf(
    Track(1L, "Orbital Horizon", "Astra 2090", "Fusion Core", 11L, 212_000L, "", "Synth", "/Music/Synth", "audio/flac", 10L, 12_000_000L),
    Track(2L, "Titanium Pulse", "Solar Forge", "Anodized", 12L, 189_000L, "", "Ambient", "/Music/Ambient", "audio/mpeg", 11L, 6_000_000L)
  )
  HighFestDynamicTheme(config = config) {
    Box(modifier = Modifier.background(config.backgroundColor)) {
      HomeScreen(
        tracks = sampleTracks,
        albums = listOf(AlbumGroup(11L, "Fusion Core", "Astra 2090", sampleTracks)),
        folders = listOf(FolderGroup("Synth", "/Music/Synth", sampleTracks)),
        recentTracks = sampleTracks,
        favoriteTracks = sampleTracks.take(1),
        topPlayedTracks = sampleTracks,
        playback = PlaybackUiState(currentTrack = sampleTracks.first(), isPlaying = true),
        favoriteIds = setOf(1L),
        hasStoragePermission = true,
        isScanning = false,
        config = config,
        onRequestPermission = {},
        onRescan = {},
        onPickAudioFile = {},
        onPlayTracks = { _, _ -> },
        onToggleFavorite = {},
        onPlayNext = {},
        onAddToQueue = {},
        onAddToPlaylist = {},
        onOpenStudio = {},
        onOpenFolder = {}
      )
    }
  }
}
