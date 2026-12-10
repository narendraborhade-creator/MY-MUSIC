package com.highfest.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.highfest.music.data.AlbumGroup
import com.highfest.music.data.ArtistGroup
import com.highfest.music.data.FolderGroup
import com.highfest.music.data.LibraryTab
import com.highfest.music.data.Playlist
import com.highfest.music.data.SortOption
import com.highfest.music.data.Track
import com.highfest.music.design.DesignPreset
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.playback.EqualizerState
import com.highfest.music.playback.PlaybackUiState
import com.highfest.music.ui.components.FloatingMiniPlayer
import com.highfest.music.ui.components.MainDestination
import com.highfest.music.ui.components.QuantumNavigationDock
import com.highfest.music.ui.screens.HomeScreen
import com.highfest.music.ui.screens.LibraryScreen
import com.highfest.music.ui.screens.NowPlayingScreen
import com.highfest.music.ui.screens.SearchScreen
import com.highfest.music.ui.studio.DesignStudioScreen
import com.highfest.music.ui.theme.FuturisticBackdrop
import com.highfest.music.ui.theme.HighFestDynamicTheme
import com.highfest.music.ui.theme.TitaniumGlassCard

@Composable
fun HighFestRoute(
  viewModel: HighFestViewModel,
  onRequestStoragePermission: () -> Unit,
  onPickAudioFile: () -> Unit,
  openNowPlayingRequestKey: Int = 0
) {
  val tracks by viewModel.allTracks.collectAsStateWithLifecycle()
  val albums by viewModel.albums.collectAsStateWithLifecycle()
  val artists by viewModel.artists.collectAsStateWithLifecycle()
  val folders by viewModel.folders.collectAsStateWithLifecycle()
  val recentTracks by viewModel.recentTracks.collectAsStateWithLifecycle()
  val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
  val topPlayedTracks by viewModel.topPlayedTracks.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
  val selectedTab by viewModel.selectedLibraryTab.collectAsStateWithLifecycle()
  val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
  val hasPermission by viewModel.hasStoragePermission.collectAsStateWithLifecycle()
  val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
  val designConfig by viewModel.designConfig.collectAsStateWithLifecycle()
  val savedPresets by viewModel.savedPresets.collectAsStateWithLifecycle()
  val playback by viewModel.playbackState.collectAsStateWithLifecycle()
  val equalizer by viewModel.equalizerState.collectAsStateWithLifecycle()
  val backendUrl by viewModel.backendBaseUrl.collectAsStateWithLifecycle()
  val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
  val isCloudSyncing by viewModel.isCloudSyncing.collectAsStateWithLifecycle()

  HighFestAppContent(
    tracks = tracks,
    albums = albums,
    artists = artists,
    folders = folders,
    recentTracks = recentTracks,
    favoriteTracks = favoriteTracks,
    topPlayedTracks = topPlayedTracks,
    playlists = playlists,
    favoriteIds = favoriteIds,
    selectedLibraryTab = selectedTab,
    sortOption = sortOption,
    hasStoragePermission = hasPermission,
    isScanning = isScanning,
    config = designConfig,
    savedPresets = savedPresets,
    playback = playback,
    equalizerState = equalizer,
    onRequestPermission = onRequestStoragePermission,
    onRescan = viewModel::rescanLocalMusic,
    onPickAudioFile = onPickAudioFile,
    onSelectLibraryTab = viewModel::selectLibraryTab,
    onSelectSort = viewModel::selectSortOption,
    onPlayTracks = viewModel::playTracks,
    onToggleFavorite = viewModel::toggleFavorite,
    onPlayNext = viewModel::playNext,
    onAddToQueue = viewModel::addToQueue,
    onJumpToQueueIndex = viewModel::jumpToQueueIndex,
    onRemoveFromQueue = viewModel::removeFromQueue,
    onTogglePlayPause = viewModel::togglePlayPause,
    onSkipNext = viewModel::skipNext,
    onSkipPrevious = viewModel::skipPrevious,
    onSeekTo = viewModel::seekTo,
    onSeekByFraction = viewModel::seekByFraction,
    onToggleShuffle = viewModel::toggleShuffle,
    onCycleRepeat = viewModel::cycleRepeatMode,
    onToggleAutoPlayNext = viewModel::toggleAutoPlayNext,
    onSetPlaybackSpeed = viewModel::setPlaybackSpeed,
    onSetSleepTimer = viewModel::setSleepTimer,
    onSetEqEnabled = viewModel::setEqEnabled,
    onSetEqBand = viewModel::setEqBand,
    onApplyEqPreset = viewModel::applyEqPreset,
    onSetBassBoost = viewModel::setBassBoost,
    onCreatePlaylist = { name, initialId -> viewModel.createPlaylist(name, initialId) },
    onDeletePlaylist = viewModel::deletePlaylist,
    onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
    onRemoveFromPlaylist = viewModel::removeTrackFromPlaylist,
    onUpdateConfig = viewModel::updateDesignConfig,
    onSavePreset = viewModel::saveCustomPreset,
    onDeletePreset = viewModel::deleteCustomPreset,
    onResetDefault = viewModel::resetDesignConfig,
    backendUrl = backendUrl,
    cloudSyncStatus = cloudSyncStatus,
    isCloudSyncing = isCloudSyncing,
    onUpdateBackendUrl = viewModel::updateBackendBaseUrl,
    onPingBackend = viewModel::testBackendConnection,
    onPushPresetToCloud = viewModel::pushCurrentDesignToCloud,
    onPullPresetsFromCloud = viewModel::pullPresetsFromCloud,
    onBackupPlaylistsToCloud = viewModel::backupPlaylistsToCloud,
    onRestorePlaylistsFromCloud = viewModel::restorePlaylistsFromCloud,
    openNowPlayingRequestKey = openNowPlayingRequestKey
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HighFestAppContent(
  tracks: List<Track>,
  albums: List<AlbumGroup>,
  artists: List<ArtistGroup>,
  folders: List<FolderGroup>,
  recentTracks: List<Track>,
  favoriteTracks: List<Track>,
  topPlayedTracks: List<Track>,
  playlists: List<Playlist>,
  favoriteIds: Set<Long>,
  selectedLibraryTab: LibraryTab,
  sortOption: SortOption,
  hasStoragePermission: Boolean,
  isScanning: Boolean,
  config: DesignStudioConfig,
  savedPresets: List<DesignPreset>,
  playback: PlaybackUiState,
  equalizerState: EqualizerState,
  onRequestPermission: () -> Unit,
  onRescan: () -> Unit,
  onPickAudioFile: () -> Unit,
  onSelectLibraryTab: (LibraryTab) -> Unit,
  onSelectSort: (SortOption) -> Unit,
  onPlayTracks: (List<Track>, Int) -> Unit,
  onToggleFavorite: (Long) -> Unit,
  onPlayNext: (Track) -> Unit,
  onAddToQueue: (Track) -> Unit,
  onJumpToQueueIndex: (Int) -> Unit,
  onRemoveFromQueue: (Int) -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekByFraction: (Float) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetSleepTimer: (Int?) -> Unit,
  onSetEqEnabled: (Boolean) -> Unit,
  onSetEqBand: (Int, Int) -> Unit,
  onApplyEqPreset: (String) -> Unit,
  onSetBassBoost: (Int) -> Unit,
  onCreatePlaylist: (String, Long?) -> Unit,
  onDeletePlaylist: (String) -> Unit,
  onAddTrackToPlaylist: (String, Long) -> Unit,
  onRemoveFromPlaylist: (String, Long) -> Unit,
  onUpdateConfig: (DesignStudioConfig) -> Unit,
  onSavePreset: (String) -> Unit,
  onDeletePreset: (String) -> Unit,
  onResetDefault: () -> Unit,
  backendUrl: String = "http://10.0.2.2:4000",
  cloudSyncStatus: String = "Ready",
  isCloudSyncing: Boolean = false,
  onUpdateBackendUrl: (String) -> Unit = {},
  onPingBackend: () -> Unit = {},
  onPushPresetToCloud: () -> Unit = {},
  onPullPresetsFromCloud: () -> Unit = {},
  onBackupPlaylistsToCloud: () -> Unit = {},
  onRestorePlaylistsFromCloud: () -> Unit = {},
  onToggleAutoPlayNext: () -> Unit = {},
  openNowPlayingRequestKey: Int = 0
) {
  var currentDestination by remember { mutableStateOf(MainDestination.HOME) }
  var showNowPlaying by remember { mutableStateOf(false) }
  var trackPendingPlaylist by remember { mutableStateOf<Track?>(null) }
  var showNewPlaylistForTrack by remember { mutableStateOf(false) }
  var newPlaylistName by remember { mutableStateOf("") }

  LaunchedEffect(openNowPlayingRequestKey) {
    if (openNowPlayingRequestKey > 0) {
      showNowPlaying = true
    }
  }

  val pulseLevel = remember(playback.spectrumLevels) {
    if (playback.spectrumLevels.isEmpty()) 0.15f
    else playback.spectrumLevels.average().toFloat()
  }

  HighFestDynamicTheme(config = config) {
    Box(modifier = Modifier.fillMaxSize()) {
      FuturisticBackdrop(
        config = config,
        isPlaying = playback.isPlaying,
        pulseLevel = pulseLevel,
        modifier = Modifier.fillMaxSize()
      )

      Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            AnimatedVisibility(
              visible = playback.currentTrack != null && !showNowPlaying,
              enter = slideInVertically { it / 2 } + fadeIn(),
              exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
              FloatingMiniPlayer(
                playback = playback,
                config = config,
                onExpand = { showNowPlaying = true },
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext
              )
            }

            QuantumNavigationDock(
              selected = currentDestination,
              onSelect = { currentDestination = it },
              config = config
            )
          }
        }
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        ) {
          AnimatedContent(
            targetState = currentDestination,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "main_tab_transition"
          ) { destination ->
            when (destination) {
              MainDestination.HOME -> HomeScreen(
                tracks = tracks,
                albums = albums,
                folders = folders,
                recentTracks = recentTracks,
                favoriteTracks = favoriteTracks,
                topPlayedTracks = topPlayedTracks,
                playback = playback,
                favoriteIds = favoriteIds,
                hasStoragePermission = hasStoragePermission,
                isScanning = isScanning,
                config = config,
                onRequestPermission = onRequestPermission,
                onRescan = onRescan,
                onPickAudioFile = onPickAudioFile,
                onPlayTracks = onPlayTracks,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = { trackPendingPlaylist = it },
                onOpenStudio = { currentDestination = MainDestination.STUDIO },
                onOpenFolder = {
                  onSelectLibraryTab(LibraryTab.FOLDERS)
                  currentDestination = MainDestination.LIBRARY
                }
              )

              MainDestination.LIBRARY -> LibraryScreen(
                tracks = tracks,
                albums = albums,
                artists = artists,
                folders = folders,
                playlists = playlists,
                favoriteIds = favoriteIds,
                selectedTab = selectedLibraryTab,
                sortOption = sortOption,
                playback = playback,
                hasStoragePermission = hasStoragePermission,
                config = config,
                onSelectTab = onSelectLibraryTab,
                onSelectSort = onSelectSort,
                onRequestPermission = onRequestPermission,
                onRescan = onRescan,
                onPickAudioFile = onPickAudioFile,
                onPlayTracks = onPlayTracks,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = { trackPendingPlaylist = it },
                onCreatePlaylist = { name -> onCreatePlaylist(name, null) },
                onDeletePlaylist = onDeletePlaylist,
                onRemoveFromPlaylist = onRemoveFromPlaylist
              )

              MainDestination.SEARCH -> SearchScreen(
                tracks = tracks,
                albums = albums,
                folders = folders,
                playback = playback,
                favoriteIds = favoriteIds,
                config = config,
                onPlayTracks = onPlayTracks,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = { trackPendingPlaylist = it }
              )

              MainDestination.STUDIO -> DesignStudioScreen(
                config = config,
                savedPresets = savedPresets,
                onUpdateConfig = onUpdateConfig,
                onSavePreset = onSavePreset,
                onDeletePreset = onDeletePreset,
                onResetDefault = onResetDefault,
                backendUrl = backendUrl,
                cloudSyncStatus = cloudSyncStatus,
                isCloudSyncing = isCloudSyncing,
                onUpdateBackendUrl = onUpdateBackendUrl,
                onPingBackend = onPingBackend,
                onPushPresetToCloud = onPushPresetToCloud,
                onPullPresetsFromCloud = onPullPresetsFromCloud,
                onBackupPlaylistsToCloud = onBackupPlaylistsToCloud,
                onRestorePlaylistsFromCloud = onRestorePlaylistsFromCloud
              )
            }
          }
        }
      }

      AnimatedVisibility(
        visible = showNowPlaying,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut()
      ) {
        Box(
          modifier = Modifier.fillMaxSize()
        ) {
          NowPlayingScreen(
            playback = playback,
            equalizerState = equalizerState,
            isFavorite = playback.currentTrack?.id in favoriteIds,
            config = config,
            onCollapse = { showNowPlaying = false },
            onOpenStudio = {
              showNowPlaying = false
              currentDestination = MainDestination.STUDIO
            },
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onSeekTo = onSeekTo,
            onSeekByFraction = onSeekByFraction,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onToggleAutoPlayNext = onToggleAutoPlayNext,
            onToggleFavorite = {
              playback.currentTrack?.id?.let(onToggleFavorite)
            },
            onJumpToQueueIndex = onJumpToQueueIndex,
            onRemoveFromQueue = onRemoveFromQueue,
            onSetEqEnabled = onSetEqEnabled,
            onSetEqBand = onSetEqBand,
            onApplyEqPreset = onApplyEqPreset,
            onSetBassBoost = onSetBassBoost,
            onSetPlaybackSpeed = onSetPlaybackSpeed,
            onSetSleepTimer = onSetSleepTimer
          )
        }
      }

      val targetTrack = trackPendingPlaylist
      if (targetTrack != null) {
        ModalBottomSheet(
          onDismissRequest = { trackPendingPlaylist = null },
          containerColor = config.surfaceColor,
          contentColor = config.textPrimary
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text(
              text = "Add \"${targetTrack.title}\" to Playlist",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = config.textPrimary
            )

            TitaniumGlassCard(
              config = config,
              accentOverride = config.primaryAccent,
              onClick = { showNewPlaylistForTrack = true }
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = null,
                  tint = config.primaryAccent
                )
                Text(
                  text = "Create New Playlist",
                  style = MaterialTheme.typography.titleSmall,
                  color = config.primaryAccent,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }

            if (playlists.isEmpty()) {
              Text(
                text = "No playlists created yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = config.textSecondary,
                modifier = Modifier.padding(vertical = 8.dp)
              )
            } else {
              LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(220.dp)
              ) {
                items(playlists, key = { it.id }) { playlist ->
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = config.backgroundColor.copy(alpha = 0.5f),
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        onAddTrackToPlaylist(playlist.id, targetTrack.id)
                        trackPendingPlaylist = null
                      }
                  ) {
                    Row(
                      modifier = Modifier.padding(14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = config.secondaryAccent
                      )
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = playlist.name,
                          style = MaterialTheme.typography.titleSmall,
                          color = config.textPrimary
                        )
                        Text(
                          text = "${playlist.trackIds.size} tracks",
                          style = MaterialTheme.typography.labelSmall,
                          color = config.textSecondary
                        )
                      }
                    }
                  }
                }
              }
            }
            Spacer(modifier = Modifier.height(16.dp))
          }
        }
      }

      if (showNewPlaylistForTrack && targetTrack != null) {
        AlertDialog(
          onDismissRequest = {
            showNewPlaylistForTrack = false
            newPlaylistName = ""
          },
          containerColor = config.surfaceColor,
          title = { Text("New Playlist", color = config.textPrimary) },
          text = {
            OutlinedTextField(
              value = newPlaylistName,
              onValueChange = { newPlaylistName = it },
              singleLine = true,
              label = { Text("Playlist name") },
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = config.primaryAccent,
                unfocusedBorderColor = config.textSecondary.copy(alpha = 0.4f),
                focusedTextColor = config.textPrimary,
                unfocusedTextColor = config.textPrimary
              )
            )
          },
          confirmButton = {
            TextButton(
              onClick = {
                onCreatePlaylist(newPlaylistName, targetTrack.id)
                newPlaylistName = ""
                showNewPlaylistForTrack = false
                trackPendingPlaylist = null
              }
            ) {
              Text("Create & Add", color = config.primaryAccent)
            }
          },
          dismissButton = {
            TextButton(
              onClick = {
                showNewPlaylistForTrack = false
                newPlaylistName = ""
              }
            ) {
              Text("Cancel", color = config.textSecondary)
            }
          }
        )
      }
    }
  }
}
