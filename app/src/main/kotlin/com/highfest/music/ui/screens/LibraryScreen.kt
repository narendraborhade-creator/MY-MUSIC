package com.highfest.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.highfest.music.data.AlbumGroup
import com.highfest.music.data.ArtistGroup
import com.highfest.music.data.FolderGroup
import com.highfest.music.data.LibraryTab
import com.highfest.music.data.Playlist
import com.highfest.music.data.SortOption
import com.highfest.music.data.Track
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.PlaybackUiState
import com.highfest.music.ui.components.TrackArtworkBox
import com.highfest.music.ui.components.TrackListRow
import com.highfest.music.ui.theme.HighFestDynamicTheme
import com.highfest.music.ui.theme.HudSectionHeader
import com.highfest.music.ui.theme.TitaniumGlassCard

@Composable
fun LibraryScreen(
  tracks: List<Track>,
  albums: List<AlbumGroup>,
  artists: List<ArtistGroup>,
  folders: List<FolderGroup>,
  playlists: List<Playlist>,
  favoriteIds: Set<Long>,
  selectedTab: LibraryTab,
  sortOption: SortOption,
  playback: PlaybackUiState,
  hasStoragePermission: Boolean,
  config: DesignStudioConfig,
  onSelectTab: (LibraryTab) -> Unit,
  onSelectSort: (SortOption) -> Unit,
  onRequestPermission: () -> Unit,
  onRescan: () -> Unit,
  onPickAudioFile: () -> Unit,
  onPlayTracks: (List<Track>, Int) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onPlayNext: (Track) -> Unit,
  onAddToQueue: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  onCreatePlaylist: (String) -> Unit,
  onDeletePlaylist: (String) -> Unit,
  onRemoveFromPlaylist: (String, Long) -> Unit,
  modifier: Modifier = Modifier
) {
  var sortMenuExpanded by remember { mutableStateOf(false) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }

  // Active drill-down keys cleared automatically when switching tabs
  var selectedAlbumKey by remember(selectedTab) { mutableStateOf<Pair<Long, String>?>(null) }
  var selectedArtistName by remember(selectedTab) { mutableStateOf<String?>(null) }
  var selectedFolderPath by remember(selectedTab) { mutableStateOf<String?>(null) }
  var selectedPlaylistId by remember(selectedTab) { mutableStateOf<String?>(null) }

  val sortedTracks = remember(tracks, sortOption) { applySort(tracks, sortOption) }
  val favoriteTracks = remember(sortedTracks, favoriteIds) {
    sortedTracks.filter { it.id in favoriteIds }
  }
  val trackById = remember(tracks) { tracks.associateBy { it.id } }

  val activeAlbum = remember(albums, selectedAlbumKey) {
    selectedAlbumKey?.let { (id, name) -> albums.find { it.albumId == id && it.name == name } }
  }
  val activeArtist = remember(artists, selectedArtistName) {
    selectedArtistName?.let { name -> artists.find { it.name == name } }
  }
  val activeFolder = remember(folders, selectedFolderPath) {
    selectedFolderPath?.let { path -> folders.find { it.path == path } }
  }
  val activePlaylist = remember(playlists, selectedPlaylistId) {
    selectedPlaylistId?.let { id -> playlists.find { it.id == id } }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding()
  ) {
    // Top Library HUD Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column {
        Text(
          text = "AUDIO VAULT",
          style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold
          ),
          color = config.primaryAccent
        )
        Text(
          text = "Your Library",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = config.textPrimary
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        IconButton(
          onClick = onPickAudioFile,
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(config.surfaceColor.copy(alpha = 0.7f))
        ) {
          Icon(
            imageVector = Icons.Rounded.AudioFile,
            contentDescription = "Pick audio file",
            tint = config.secondaryAccent,
            modifier = Modifier.size(18.dp)
          )
        }

        IconButton(
          onClick = onRescan,
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(config.surfaceColor.copy(alpha = 0.7f))
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Rescan library",
            tint = config.primaryAccent,
            modifier = Modifier.size(18.dp)
          )
        }

        Box {
          Surface(
            shape = CircleShape,
            color = config.surfaceColor.copy(alpha = 0.8f),
            modifier = Modifier.clickable { sortMenuExpanded = true }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Sort,
                contentDescription = "Sort",
                tint = config.primaryAccent,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = sortOption.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = config.textPrimary
              )
            }
          }

          DropdownMenu(
            expanded = sortMenuExpanded,
            onDismissRequest = { sortMenuExpanded = false },
            containerColor = config.surfaceColor
          ) {
            SortOption.entries.forEach { option ->
              DropdownMenuItem(
                text = {
                  Text(
                    text = option.label,
                    color = if (option == sortOption) config.primaryAccent else config.textPrimary,
                    fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal
                  )
                },
                onClick = {
                  sortMenuExpanded = false
                  onSelectSort(option)
                }
              )
            }
          }
        }
      }
    }

    // Tab Selector Strip
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      items(LibraryTab.entries, key = { it.name }) { tab ->
        val selected = tab == selectedTab
        FilterChip(
          selected = selected,
          onClick = { onSelectTab(tab) },
          label = {
            Text(
              text = tab.label,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = config.surfaceColor.copy(alpha = 0.5f),
            labelColor = config.textSecondary,
            selectedContainerColor = config.primaryAccent.copy(alpha = 0.22f),
            selectedLabelColor = config.primaryAccent
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = config.textSecondary.copy(alpha = 0.22f),
            selectedBorderColor = config.primaryAccent.copy(alpha = 0.7f)
          )
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 180.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (!hasStoragePermission && tracks.isEmpty()) {
        item(key = "lib_permission_card") {
          TitaniumGlassCard(config = config, accentOverride = config.secondaryAccent) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.LockOpen,
                  contentDescription = null,
                  tint = config.secondaryAccent
                )
                Text(
                  text = "Storage Access Required",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = config.textPrimary
                )
              }
              Text(
                text = "Grant audio read permission to browse all local songs, albums, artists, and folders.",
                style = MaterialTheme.typography.bodySmall,
                color = config.textSecondary
              )
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                  onClick = onRequestPermission,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = config.primaryAccent,
                    contentColor = config.backgroundColor
                  )
                ) {
                  Text("Grant Permission", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onPickAudioFile) {
                  Text("Pick File", color = config.textPrimary)
                }
              }
            }
          }
        }
      }

      when (selectedTab) {
        LibraryTab.SONGS -> {
          if (sortedTracks.isNotEmpty()) {
            item(key = "songs_actions") {
              PlayShuffleActionBar(
                countLabel = "${sortedTracks.size} SONGS",
                config = config,
                onPlayAll = { onPlayTracks(sortedTracks, 0) },
                onShuffleAll = { onPlayTracks(sortedTracks.shuffled(), 0) }
              )
            }
            itemsIndexed(sortedTracks, key = { index, t -> "song_${index}_${t.id}" }) { index, track ->
              TrackListRow(
                track = track,
                isCurrentTrack = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isFavorite = track.id in favoriteIds,
                config = config,
                onClick = { onPlayTracks(sortedTracks, index) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
              )
            }
          } else {
            item(key = "songs_empty") {
              EmptyStateCard("No Songs Found", "Tap Rescan or Pick Audio File to load local tracks.", config)
            }
          }
        }

        LibraryTab.ALBUMS -> {
          if (activeAlbum != null) {
            val albumTracks = applySort(activeAlbum.tracks, sortOption)
            item(key = "album_drill_header") {
              DrillDownHeaderCard(
                title = activeAlbum.name,
                subtitle = "${activeAlbum.artist} · ${albumTracks.size} tracks",
                leadTrack = albumTracks.firstOrNull(),
                config = config,
                onBack = { selectedAlbumKey = null },
                onPlayAll = { if (albumTracks.isNotEmpty()) onPlayTracks(albumTracks, 0) },
                onShuffleAll = { if (albumTracks.isNotEmpty()) onPlayTracks(albumTracks.shuffled(), 0) }
              )
            }
            itemsIndexed(albumTracks, key = { index, t -> "alb_${index}_${t.id}" }) { index, track ->
              TrackListRow(
                track = track,
                isCurrentTrack = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isFavorite = track.id in favoriteIds,
                config = config,
                onClick = { onPlayTracks(albumTracks, index) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
              )
            }
          } else if (albums.isEmpty()) {
            item(key = "albums_empty") {
              EmptyStateCard("No Albums Indexed", "Albums appear automatically from local audio metadata.", config)
            }
          } else {
            items(albums, key = { "${it.albumId}_${it.name}" }) { album ->
              GroupRowCard(
                title = album.name,
                subtitle = "${album.artist} · ${album.tracks.size} tracks",
                leadTrack = album.tracks.firstOrNull(),
                fallbackIcon = Icons.Rounded.Album,
                config = config,
                onClick = { selectedAlbumKey = album.albumId to album.name },
                onQuickPlay = {
                  if (album.tracks.isNotEmpty()) onPlayTracks(album.tracks, 0)
                }
              )
            }
          }
        }

        LibraryTab.ARTISTS -> {
          if (activeArtist != null) {
            val artistTracks = applySort(activeArtist.tracks, sortOption)
            item(key = "artist_drill_header") {
              DrillDownHeaderCard(
                title = activeArtist.name,
                subtitle = "${activeArtist.albumCount} albums · ${artistTracks.size} tracks",
                leadTrack = artistTracks.firstOrNull(),
                config = config,
                onBack = { selectedArtistName = null },
                onPlayAll = { if (artistTracks.isNotEmpty()) onPlayTracks(artistTracks, 0) },
                onShuffleAll = { if (artistTracks.isNotEmpty()) onPlayTracks(artistTracks.shuffled(), 0) }
              )
            }
            itemsIndexed(artistTracks, key = { index, t -> "art_${index}_${t.id}" }) { index, track ->
              TrackListRow(
                track = track,
                isCurrentTrack = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isFavorite = track.id in favoriteIds,
                config = config,
                onClick = { onPlayTracks(artistTracks, index) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
              )
            }
          } else if (artists.isEmpty()) {
            item(key = "artists_empty") {
              EmptyStateCard("No Artists Indexed", "Local artists will appear once tracks are scanned.", config)
            }
          } else {
            items(artists, key = { it.name }) { artist ->
              GroupRowCard(
                title = artist.name,
                subtitle = "${artist.albumCount} albums · ${artist.tracks.size} tracks",
                leadTrack = artist.tracks.firstOrNull(),
                fallbackIcon = Icons.Rounded.Person,
                config = config,
                onClick = { selectedArtistName = artist.name },
                onQuickPlay = {
                  if (artist.tracks.isNotEmpty()) onPlayTracks(artist.tracks, 0)
                }
              )
            }
          }
        }

        LibraryTab.FOLDERS -> {
          if (activeFolder != null) {
            val folderTracks = applySort(activeFolder.tracks, sortOption)
            item(key = "folder_drill_header") {
              DrillDownHeaderCard(
                title = activeFolder.name,
                subtitle = "${activeFolder.path} · ${folderTracks.size} tracks",
                leadTrack = folderTracks.firstOrNull(),
                config = config,
                onBack = { selectedFolderPath = null },
                onPlayAll = { if (folderTracks.isNotEmpty()) onPlayTracks(folderTracks, 0) },
                onShuffleAll = { if (folderTracks.isNotEmpty()) onPlayTracks(folderTracks.shuffled(), 0) }
              )
            }
            itemsIndexed(folderTracks, key = { index, t -> "fld_${index}_${t.id}" }) { index, track ->
              TrackListRow(
                track = track,
                isCurrentTrack = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isFavorite = track.id in favoriteIds,
                config = config,
                onClick = { onPlayTracks(folderTracks, index) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
              )
            }
          } else if (folders.isEmpty()) {
            item(key = "folders_empty") {
              EmptyStateCard("No Folders Indexed", "Folders containing local audio will appear here.", config)
            }
          } else {
            items(folders, key = { it.path }) { folder ->
              GroupRowCard(
                title = folder.name,
                subtitle = "${folder.path} · ${folder.tracks.size} tracks",
                leadTrack = folder.tracks.firstOrNull(),
                fallbackIcon = Icons.Rounded.FolderOpen,
                config = config,
                onClick = { selectedFolderPath = folder.path },
                onQuickPlay = {
                  if (folder.tracks.isNotEmpty()) onPlayTracks(folder.tracks, 0)
                }
              )
            }
          }
        }

        LibraryTab.PLAYLISTS -> {
          if (activePlaylist != null) {
            val playlistTracks = activePlaylist.trackIds.mapNotNull { trackById[it] }
            item(key = "playlist_drill_header") {
              DrillDownHeaderCard(
                title = activePlaylist.name,
                subtitle = "${playlistTracks.size} tracks in playlist",
                leadTrack = playlistTracks.firstOrNull(),
                config = config,
                onBack = { selectedPlaylistId = null },
                onPlayAll = { if (playlistTracks.isNotEmpty()) onPlayTracks(playlistTracks, 0) },
                onShuffleAll = { if (playlistTracks.isNotEmpty()) onPlayTracks(playlistTracks.shuffled(), 0) }
              )
            }
            if (playlistTracks.isEmpty()) {
              item(key = "playlist_tracks_empty") {
                EmptyStateCard(
                  "Playlist Is Empty",
                  "Use the 3-dot menu on any track to add songs to ${activePlaylist.name}.",
                  config
                )
              }
            } else {
              itemsIndexed(playlistTracks, key = { index, t -> "pl_${activePlaylist.id}_${index}_${t.id}" }) { index, track ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Box(modifier = Modifier.weight(1f)) {
                    TrackListRow(
                      track = track,
                      isCurrentTrack = playback.currentTrack?.id == track.id,
                      isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                      isFavorite = track.id in favoriteIds,
                      config = config,
                      onClick = { onPlayTracks(playlistTracks, index) },
                      onToggleFavorite = { onToggleFavorite(track.id) },
                      onPlayNext = { onPlayNext(track) },
                      onAddToQueue = { onAddToQueue(track) },
                      onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                  }
                  IconButton(
                    onClick = { onRemoveFromPlaylist(activePlaylist.id, track.id) },
                    modifier = Modifier.size(34.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.RemoveCircleOutline,
                      contentDescription = "Remove from playlist",
                      tint = config.secondaryAccent,
                      modifier = Modifier.size(19.dp)
                    )
                  }
                }
              }
            }
          } else {
            item(key = "playlists_header") {
              HudSectionHeader(
                title = "Custom Playlists",
                config = config,
                badge = "${playlists.size}",
                actionLabel = "+ New",
                onAction = { showCreatePlaylistDialog = true }
              )
            }
            if (playlists.isEmpty()) {
              item(key = "playlists_empty") {
                TitaniumGlassCard(config = config) {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    Text(
                      text = "No Custom Playlists Yet",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      color = config.textPrimary
                    )
                    Text(
                      text = "Build offline mixes for workouts, focus sessions, or late-night drives.",
                      style = MaterialTheme.typography.bodySmall,
                      color = config.textSecondary
                    )
                    Button(
                      onClick = { showCreatePlaylistDialog = true },
                      colors = ButtonDefaults.buttonColors(
                        containerColor = config.primaryAccent,
                        contentColor = config.backgroundColor
                      )
                    ) {
                      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Create Playlist", fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            } else {
              items(playlists, key = { it.id }) { playlist ->
                val resolvedTracks = playlist.trackIds.mapNotNull { trackById[it] }
                TitaniumGlassCard(
                  config = config,
                  onClick = { selectedPlaylistId = playlist.id }
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    TrackArtworkBox(
                      track = resolvedTracks.firstOrNull(),
                      config = config,
                      size = 50.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = config.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        text = "${resolvedTracks.size} tracks",
                        style = MaterialTheme.typography.bodySmall,
                        color = config.textSecondary
                      )
                    }
                    if (resolvedTracks.isNotEmpty()) {
                      IconButton(onClick = { onPlayTracks(resolvedTracks, 0) }) {
                        Icon(
                          imageVector = Icons.Rounded.PlayArrow,
                          contentDescription = "Play playlist",
                          tint = config.primaryAccent
                        )
                      }
                    }
                    IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete playlist",
                        tint = config.secondaryAccent
                      )
                    }
                  }
                }
              }
            }
          }
        }

        LibraryTab.FAVORITES -> {
          if (favoriteTracks.isNotEmpty()) {
            item(key = "fav_actions") {
              PlayShuffleActionBar(
                countLabel = "${favoriteTracks.size} FAVORITES",
                config = config,
                onPlayAll = { onPlayTracks(favoriteTracks, 0) },
                onShuffleAll = { onPlayTracks(favoriteTracks.shuffled(), 0) }
              )
            }
            itemsIndexed(favoriteTracks, key = { index, t -> "fav_${index}_${t.id}" }) { index, track ->
              TrackListRow(
                track = track,
                isCurrentTrack = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isFavorite = true,
                config = config,
                onClick = { onPlayTracks(favoriteTracks, index) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
              )
            }
          } else {
            item(key = "fav_empty") {
              EmptyStateCard(
                title = "No Favorites Marked",
                body = "Tap the heart icon on any track or in Now Playing to pin it here.",
                config = config,
                icon = Icons.Rounded.Favorite
              )
            }
          }
        }
      }
    }
  }

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      config = config,
      onDismiss = { showCreatePlaylistDialog = false },
      onCreate = { name ->
        onCreatePlaylist(name)
        showCreatePlaylistDialog = false
      }
    )
  }
}

private fun applySort(tracks: List<Track>, sortOption: SortOption): List<Track> = when (sortOption) {
  SortOption.TITLE -> tracks.sortedBy { it.title.lowercase() }
  SortOption.ARTIST -> tracks.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
  SortOption.RECENT -> tracks.sortedByDescending { it.dateAddedSec }
  SortOption.DURATION -> tracks.sortedByDescending { it.durationMs }
}

@Composable
private fun PlayShuffleActionBar(
  countLabel: String,
  config: DesignStudioConfig,
  onPlayAll: () -> Unit,
  onShuffleAll: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = countLabel,
      style = MaterialTheme.typography.labelSmall.copy(
        letterSpacing = 1.1.sp,
        fontWeight = FontWeight.Bold
      ),
      color = config.textSecondary,
      modifier = Modifier.weight(1f)
    )
    Button(
      onClick = onPlayAll,
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = config.primaryAccent,
        contentColor = config.backgroundColor
      )
    ) {
      Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(4.dp))
      Text("Play All", fontWeight = FontWeight.Bold)
    }
    OutlinedButton(
      onClick = onShuffleAll,
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
      Icon(
        Icons.Rounded.Shuffle,
        contentDescription = null,
        tint = config.secondaryAccent,
        modifier = Modifier.size(17.dp)
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text("Shuffle", color = config.textPrimary)
    }
  }
}

@Composable
private fun DrillDownHeaderCard(
  title: String,
  subtitle: String,
  leadTrack: Track?,
  config: DesignStudioConfig,
  onBack: () -> Unit,
  onPlayAll: () -> Unit,
  onShuffleAll: () -> Unit
) {
  TitaniumGlassCard(config = config, accentOverride = config.primaryAccent.copy(alpha = 0.55f)) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(config.backgroundColor.copy(alpha = 0.5f))
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = config.textPrimary
          )
        }
        TrackArtworkBox(track = leadTrack, config = config, size = 54.dp)
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = config.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = config.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
      PlayShuffleActionBar(
        countLabel = "QUEUE READY",
        config = config,
        onPlayAll = onPlayAll,
        onShuffleAll = onShuffleAll
      )
    }
  }
}

@Composable
private fun GroupRowCard(
  title: String,
  subtitle: String,
  leadTrack: Track?,
  fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
  config: DesignStudioConfig,
  onClick: () -> Unit,
  onQuickPlay: () -> Unit
) {
  TitaniumGlassCard(config = config, onClick = onClick) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (leadTrack != null) {
        TrackArtworkBox(track = leadTrack, config = config, size = 50.dp)
      } else {
        Box(
          modifier = Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(config.primaryAccent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(fallbackIcon, contentDescription = null, tint = config.primaryAccent)
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
          color = config.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = config.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      IconButton(onClick = onQuickPlay) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = "Play group",
          tint = config.primaryAccent
        )
      }
    }
  }
}

@Composable
private fun EmptyStateCard(
  title: String,
  body: String,
  config: DesignStudioConfig,
  icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.AutoMirrored.Rounded.QueueMusic
) {
  TitaniumGlassCard(config = config) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = config.primaryAccent,
        modifier = Modifier.size(28.dp)
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = config.textPrimary
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = config.textSecondary
      )
    }
  }
}

@Composable
private fun CreatePlaylistDialog(
  config: DesignStudioConfig,
  onDismiss: () -> Unit,
  onCreate: (String) -> Unit
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = config.surfaceColor,
    title = {
      Text(
        text = "Create Playlist",
        color = config.textPrimary,
        fontWeight = FontWeight.Bold
      )
    },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        singleLine = true,
        label = { Text("Playlist Name") },
        placeholder = { Text("e.g. 2090 Late Night") },
        colors = OutlinedTextFieldDefaults.colors(
          focusedTextColor = config.textPrimary,
          unfocusedTextColor = config.textPrimary,
          focusedBorderColor = config.primaryAccent,
          unfocusedBorderColor = config.textSecondary.copy(alpha = 0.4f),
          focusedLabelColor = config.primaryAccent,
          unfocusedLabelColor = config.textSecondary
        ),
        modifier = Modifier.fillMaxWidth()
      )
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = name.trim()
          if (trimmed.isNotEmpty()) onCreate(trimmed)
        },
        enabled = name.trim().isNotEmpty(),
        colors = ButtonDefaults.buttonColors(
          containerColor = config.primaryAccent,
          contentColor = config.backgroundColor
        )
      ) {
        Text("Create", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = config.textSecondary)
      }
    }
  )
}

@Preview(showBackground = true, backgroundColor = 0xFF07090F)
@Composable
private fun LibraryScreenPreview() {
  val config = PresetVault.ORBITAL_SOLAR.config
  val tracks = listOf(
    Track(1L, "Solar Flare", "Nova Unit", "2050", 1L, 200_000L, "", "EDM", "/Music/EDM", "audio/flac", 10L, 12_000_000L),
    Track(2L, "Glass Meridian", "Vektor", "Obsidian", 2L, 180_000L, "", "Ambient", "/Music/Ambient", "audio/mpeg", 11L, 7_000_000L)
  )
  HighFestDynamicTheme(config = config) {
    Box(modifier = Modifier.background(config.backgroundColor)) {
      LibraryScreen(
        tracks = tracks,
        albums = listOf(AlbumGroup(1L, "2050", "Nova Unit", tracks)),
        artists = listOf(ArtistGroup("Nova Unit", tracks, 1)),
        folders = listOf(FolderGroup("EDM", "/Music/EDM", tracks)),
        playlists = listOf(Playlist("p1", "Orbital Drive", listOf(1L))),
        favoriteIds = setOf(1L),
        selectedTab = LibraryTab.SONGS,
        sortOption = SortOption.TITLE,
        playback = PlaybackUiState(currentTrack = tracks.first(), isPlaying = false),
        hasStoragePermission = true,
        config = config,
        onSelectTab = {},
        onSelectSort = {},
        onRequestPermission = {},
        onRescan = {},
        onPickAudioFile = {},
        onPlayTracks = { _, _ -> },
        onToggleFavorite = {},
        onPlayNext = {},
        onAddToQueue = {},
        onAddToPlaylist = {},
        onCreatePlaylist = {},
        onDeletePlaylist = {},
        onRemoveFromPlaylist = { _, _ -> }
      )
    }
  }
}
