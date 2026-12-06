package com.highfest.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private val formatFilters = listOf("FLAC", "MP3", "WAV", "AAC/M4A")

@Composable
fun SearchScreen(
  tracks: List<Track>,
  albums: List<AlbumGroup>,
  folders: List<FolderGroup>,
  playback: PlaybackUiState,
  favoriteIds: Set<Long>,
  config: DesignStudioConfig,
  onPlayTracks: (List<Track>, Int) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onPlayNext: (Track) -> Unit,
  onAddToQueue: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  modifier: Modifier = Modifier
) {
  var query by remember { mutableStateOf("") }
  var selectedFormat by remember { mutableStateOf<String?>(null) }
  var selectedFolderPath by remember { mutableStateOf<String?>(null) }

  val trimmedQuery = query.trim()

  val matchingTracks = remember(tracks, trimmedQuery, selectedFormat, selectedFolderPath) {
    tracks.filter { track ->
      val matchesQuery = trimmedQuery.isEmpty() ||
        track.title.contains(trimmedQuery, ignoreCase = true) ||
        track.artist.contains(trimmedQuery, ignoreCase = true) ||
        track.album.contains(trimmedQuery, ignoreCase = true) ||
        track.folderName.contains(trimmedQuery, ignoreCase = true) ||
        track.formatBadge.contains(trimmedQuery, ignoreCase = true)
      val matchesFormat = selectedFormat == null || track.formatBadge.equals(selectedFormat, ignoreCase = true)
      val matchesFolder = selectedFolderPath == null || track.folderPath == selectedFolderPath
      matchesQuery && matchesFormat && matchesFolder
    }
  }

  val matchingAlbums = remember(albums, trimmedQuery) {
    if (trimmedQuery.isEmpty()) {
      emptyList()
    } else {
      albums.filter { album ->
        album.name.contains(trimmedQuery, ignoreCase = true) ||
          album.artist.contains(trimmedQuery, ignoreCase = true)
      }.take(10)
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column {
        Text(
          text = "SONIC RADAR",
          style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold
          ),
          color = config.primaryAccent
        )
        Text(
          text = "Instant Local Search",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = config.textPrimary
        )
      }

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        singleLine = true,
        placeholder = {
          Text(
            text = "Search tracks, artists, albums, folders...",
            color = config.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = config.primaryAccent
          )
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear search",
                tint = config.textSecondary
              )
            }
          }
        },
        shape = RoundedCornerShape(config.cornerRadiusDp.coerceIn(10, 28).dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedTextColor = config.textPrimary,
          unfocusedTextColor = config.textPrimary,
          focusedContainerColor = config.surfaceColor.copy(alpha = config.glassOpacity),
          unfocusedContainerColor = config.surfaceColor.copy(alpha = config.glassOpacity * 0.85f),
          focusedBorderColor = config.primaryAccent,
          unfocusedBorderColor = config.textSecondary.copy(alpha = 0.25f)
        ),
        modifier = Modifier.fillMaxWidth()
      )
    }

    // Format filter chips
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      items(formatFilters, key = { it }) { format ->
        val selected = selectedFormat == format
        FilterChip(
          selected = selected,
          onClick = { selectedFormat = if (selected) null else format },
          label = {
            Text(
              text = format,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = config.surfaceColor.copy(alpha = 0.55f),
            labelColor = config.textSecondary,
            selectedContainerColor = config.primaryAccent.copy(alpha = 0.22f),
            selectedLabelColor = config.primaryAccent
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = config.textSecondary.copy(alpha = 0.2f),
            selectedBorderColor = config.primaryAccent.copy(alpha = 0.7f)
          )
        )
      }
    }

    // Top folder chips
    if (folders.isNotEmpty()) {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(folders.take(8), key = { it.path }) { folder ->
          val selected = selectedFolderPath == folder.path
          FilterChip(
            selected = selected,
            onClick = { selectedFolderPath = if (selected) null else folder.path },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = if (selected) config.secondaryAccent else config.textSecondary,
                modifier = Modifier.size(16.dp)
              )
            },
            label = {
              Text(
                text = "${folder.name} (${folder.tracks.size})",
                maxLines = 1
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = config.surfaceColor.copy(alpha = 0.45f),
              labelColor = config.textSecondary,
              selectedContainerColor = config.secondaryAccent.copy(alpha = 0.2f),
              selectedLabelColor = config.secondaryAccent
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = config.textSecondary.copy(alpha = 0.18f),
              selectedBorderColor = config.secondaryAccent.copy(alpha = 0.7f)
            )
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 180.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (matchingAlbums.isNotEmpty()) {
        item(key = "search_album_header") {
          HudSectionHeader(
            title = "Matching Albums",
            config = config,
            badge = "${matchingAlbums.size}"
          )
        }
        item(key = "search_album_row") {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(matchingAlbums, key = { "${it.albumId}_${it.name}" }) { album ->
              TitaniumGlassCard(
                config = config,
                onClick = {
                  if (album.tracks.isNotEmpty()) onPlayTracks(album.tracks, 0)
                },
                modifier = Modifier.width(138.dp)
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  TrackArtworkBox(
                    track = album.tracks.firstOrNull(),
                    config = config,
                    size = 118.dp
                  )
                  Text(
                    text = album.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = config.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = album.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = config.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }
      }

      item(key = "search_tracks_header") {
        HudSectionHeader(
          title = if (trimmedQuery.isEmpty() && selectedFormat == null && selectedFolderPath == null) {
            "All Indexed Tracks"
          } else {
            "Matching Tracks"
          },
          config = config,
          badge = "${matchingTracks.size}",
          actionLabel = if (matchingTracks.isNotEmpty()) "Play Results" else null,
          onAction = {
            if (matchingTracks.isNotEmpty()) onPlayTracks(matchingTracks, 0)
          }
        )
      }

      if (matchingTracks.isEmpty()) {
        item(key = "search_empty") {
          TitaniumGlassCard(config = config) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = config.primaryAccent,
                modifier = Modifier.size(30.dp)
              )
              Text(
                text = if (tracks.isEmpty()) "No Audio Indexed" else "No Matching Frequencies",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = config.textPrimary
              )
              Text(
                text = if (tracks.isEmpty()) {
                  "Scan your local device audio from Home or Library first."
                } else {
                  "Adjust your query, format chip, or folder filter to locate tracks."
                },
                style = MaterialTheme.typography.bodySmall,
                color = config.textSecondary
              )
            }
          }
        }
      } else {
        itemsIndexed(
          items = matchingTracks,
          key = { index, track -> "search_${index}_${track.id}" }
        ) { index, track ->
          TrackListRow(
            track = track,
            isCurrentTrack = playback.currentTrack?.id == track.id,
            isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
            isFavorite = track.id in favoriteIds,
            config = config,
            onClick = { onPlayTracks(matchingTracks, index) },
            onToggleFavorite = { onToggleFavorite(track.id) },
            onPlayNext = { onPlayNext(track) },
            onAddToQueue = { onAddToQueue(track) },
            onAddToPlaylist = { onAddToPlaylist(track) }
          )
        }
      }
    }
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF07090F)
@Composable
private fun SearchScreenPreview() {
  val config = PresetVault.CYBER_TELEMETRY.config
  val tracks = listOf(
    Track(1L, "Cyber Matrix", "Sector 9", "Telemetry", 1L, 210_000L, "", "Synth", "/Music/Synth", "audio/flac", 10L, 22_000_000L),
    Track(2L, "Copper Signal", "Vektor", "Obsidian", 2L, 195_000L, "", "LoFi", "/Music/LoFi", "audio/mpeg", 11L, 6_000_000L)
  )
  HighFestDynamicTheme(config = config) {
    Box(modifier = Modifier.background(config.backgroundColor)) {
      SearchScreen(
        tracks = tracks,
        albums = listOf(AlbumGroup(1L, "Telemetry", "Sector 9", tracks)),
        folders = listOf(
          FolderGroup("Synth", "/Music/Synth", tracks.take(1)),
          FolderGroup("LoFi", "/Music/LoFi", tracks.drop(1))
        ),
        playback = PlaybackUiState(currentTrack = tracks.first(), isPlaying = true),
        favoriteIds = setOf(1L),
        config = config,
        onPlayTracks = { _, _ -> },
        onToggleFavorite = {},
        onPlayNext = {},
        onAddToQueue = {},
        onAddToPlaylist = {}
      )
    }
  }
}
