package com.highfest.music.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.highfest.music.data.AlbumGroup
import com.highfest.music.data.ArtistGroup
import com.highfest.music.data.AtlasOnlineMusicSourceHook
import com.highfest.music.data.BackendSyncClient
import com.highfest.music.data.FolderGroup
import com.highfest.music.data.LibraryOrganizers
import com.highfest.music.data.LibraryPreferencesRepository
import com.highfest.music.data.LibraryTab
import com.highfest.music.data.LocalMusicScanner
import com.highfest.music.data.Playlist
import com.highfest.music.data.SortOption
import com.highfest.music.data.Track
import com.highfest.music.design.DesignPreset
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.AudioEffectsManager
import com.highfest.music.playback.EqualizerState
import com.highfest.music.playback.HighFestPlaybackService
import com.highfest.music.playback.PlaybackController
import com.highfest.music.playback.PlaybackUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HighFestViewModel(application: Application) : AndroidViewModel(application) {

  private val scanner = LocalMusicScanner(application)
  private val prefsRepo = LibraryPreferencesRepository(application)
  private val backendClient = BackendSyncClient()
  private val audioEffectsManager = AudioEffectsManager()
  private val playbackController = PlaybackController(application, viewModelScope, audioEffectsManager)

  private val _tracks = MutableStateFlow<List<Track>>(emptyList())
  val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()

  private val _pickedTracks = MutableStateFlow<List<Track>>(emptyList())

  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  private val _hasStoragePermission = MutableStateFlow(checkAudioPermission())
  val hasStoragePermission: StateFlow<Boolean> = _hasStoragePermission.asStateFlow()

  private val _selectedLibraryTab = MutableStateFlow(LibraryTab.SONGS)
  val selectedLibraryTab: StateFlow<LibraryTab> = _selectedLibraryTab.asStateFlow()

  private val _sortOption = MutableStateFlow(SortOption.TITLE)
  val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

  val designConfig: StateFlow<DesignStudioConfig> = prefsRepo.designConfig
    .stateIn(viewModelScope, SharingStarted.Eagerly, PresetVault.ORBITAL_SOLAR.config)

  val savedPresets: StateFlow<List<DesignPreset>> = prefsRepo.savedPresets
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val favoriteIds: StateFlow<Set<Long>> = prefsRepo.favoriteTrackIds
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  val playlists: StateFlow<List<Playlist>> = prefsRepo.playlists
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val recentTrackIds: StateFlow<List<Long>> = prefsRepo.recentTrackIds
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val playCounts: StateFlow<Map<Long, Int>> = prefsRepo.playCounts
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  val backendBaseUrl: StateFlow<String> = prefsRepo.backendBaseUrl
    .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryPreferencesRepository.DEFAULT_BACKEND_URL)

  val deviceSyncId: StateFlow<String> = prefsRepo.deviceSyncId
    .stateIn(viewModelScope, SharingStarted.Eagerly, "highfest-android-primary")

  private val _cloudSyncStatus = MutableStateFlow("Ready (configure backend URL)")
  val cloudSyncStatus: StateFlow<String> = _cloudSyncStatus.asStateFlow()

  private val _isCloudSyncing = MutableStateFlow(false)
  val isCloudSyncing: StateFlow<Boolean> = _isCloudSyncing.asStateFlow()

  val onlineMusicSourceHook = AtlasOnlineMusicSourceHook(backendClient) { backendBaseUrl.value }

  val playbackState: StateFlow<PlaybackUiState> = playbackController.playbackState
  val equalizerState: StateFlow<EqualizerState> = audioEffectsManager.equalizerState

  val allTracks: StateFlow<List<Track>> = combine(_tracks, _pickedTracks) { scanned, picked ->
    val seen = scanned.mapTo(HashSet()) { it.contentUri }
    scanned + picked.filterNot { it.contentUri in seen }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val albums: StateFlow<List<AlbumGroup>> = combine(allTracks) { (list) ->
    LibraryOrganizers.groupAlbums(list)
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val artists: StateFlow<List<ArtistGroup>> = combine(allTracks) { (list) ->
    LibraryOrganizers.groupArtists(list)
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val folders: StateFlow<List<FolderGroup>> = combine(allTracks) { (list) ->
    LibraryOrganizers.groupFolders(list)
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val recentTracks: StateFlow<List<Track>> = combine(allTracks, recentTrackIds) { list, ids ->
    val byId = list.associateBy { it.id }
    ids.mapNotNull { byId[it] }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val favoriteTracks: StateFlow<List<Track>> = combine(allTracks, favoriteIds) { list, favs ->
    list.filter { it.id in favs }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val topPlayedTracks: StateFlow<List<Track>> = combine(allTracks, playCounts) { list, counts ->
    list.filter { (counts[it.id] ?: 0) > 0 }
      .sortedByDescending { counts[it.id] ?: 0 }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  init {
    playbackController.fallbackTracksProvider = { allTracks.value }
    playbackController.onTrackStarted = { track ->
      viewModelScope.launch {
        prefsRepo.recordTrackPlayed(track.id)
        backendClient.recordPlayEvent(backendBaseUrl.value, deviceSyncId.value, track)
      }
    }
    playbackController.connect()

    viewModelScope.launch {
      prefsRepo.autoPlayNext.collect { enabled ->
        playbackController.setAutoPlayNext(enabled)
      }
    }

    viewModelScope.launch {
      HighFestPlaybackService.activeAudioSessionId.collect { sessionId ->
        if (sessionId > 0) {
          audioEffectsManager.attachToSession(sessionId)
        }
      }
    }

    if (_hasStoragePermission.value) {
      rescanLocalMusic()
    }
  }

  fun onPermissionResult() {
    val granted = checkAudioPermission()
    _hasStoragePermission.value = granted
    if (granted) {
      rescanLocalMusic()
    }
  }

  fun rescanLocalMusic() {
    if (_isScanning.value) return
    viewModelScope.launch {
      _isScanning.value = true
      try {
        _hasStoragePermission.value = checkAudioPermission()
        _tracks.value = scanner.scanLocalAudio()
      } finally {
        _isScanning.value = false
      }
    }
  }

  fun onAudioFilePicked(uri: Uri) {
    viewModelScope.launch {
      val resolved = scanner.resolvePickedAudioUri(uri) ?: return@launch
      val currentPicked = _pickedTracks.value
      if (currentPicked.none { it.contentUri == resolved.contentUri }) {
        _pickedTracks.value = listOf(resolved) + currentPicked
      }
      val merged = allTracks.value
      val index = merged.indexOfFirst { it.contentUri == resolved.contentUri }.coerceAtLeast(0)
      if (merged.isNotEmpty()) {
        playbackController.playTracks(merged, index)
      } else {
        playbackController.playTracks(listOf(resolved), 0)
      }
    }
  }

  fun selectLibraryTab(tab: LibraryTab) {
    _selectedLibraryTab.value = tab
  }

  fun selectSortOption(option: SortOption) {
    _sortOption.value = option
  }

  fun playTracks(tracks: List<Track>, startIndex: Int) {
    playbackController.playTracks(tracks, startIndex)
  }

  fun playNext(track: Track) {
    playbackController.playNextInQueue(track)
  }

  fun addToQueue(track: Track) {
    playbackController.addToQueue(track)
  }

  fun jumpToQueueIndex(index: Int) {
    playbackController.jumpToQueueIndex(index)
  }

  fun removeFromQueue(index: Int) {
    playbackController.removeFromQueue(index)
  }

  fun togglePlayPause() = playbackController.togglePlayPause()
  fun skipNext() = playbackController.skipNext()
  fun skipPrevious() = playbackController.skipPrevious()
  fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
  fun seekByFraction(fraction: Float) = playbackController.seekByFraction(fraction)
  fun toggleShuffle() = playbackController.toggleShuffle()
  fun cycleRepeatMode() = playbackController.cycleRepeatMode()
  fun playNextAutomatically() = playbackController.playNextAutomatically()

  fun setAutoPlayNext(enabled: Boolean) {
    playbackController.setAutoPlayNext(enabled)
    viewModelScope.launch { prefsRepo.setAutoPlayNext(enabled) }
  }

  fun toggleAutoPlayNext() {
    setAutoPlayNext(!playbackState.value.autoPlayNext)
  }

  fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)
  fun setSleepTimer(minutes: Int?) = playbackController.setSleepTimerMinutes(minutes)

  fun setEqEnabled(enabled: Boolean) = audioEffectsManager.setEnabled(enabled)
  fun setEqBand(bandIndex: Int, levelMb: Int) = audioEffectsManager.setBandLevel(bandIndex, levelMb)
  fun applyEqPreset(presetName: String) = audioEffectsManager.applyPreset(presetName)
  fun setBassBoost(strength: Int) = audioEffectsManager.setBassBoost(strength)

  fun toggleFavorite(trackId: Long) {
    viewModelScope.launch { prefsRepo.toggleFavorite(trackId) }
  }

  fun createPlaylist(name: String, initialTrackId: Long? = null) {
    viewModelScope.launch { prefsRepo.createPlaylist(name, initialTrackId) }
  }

  fun deletePlaylist(playlistId: String) {
    viewModelScope.launch { prefsRepo.deletePlaylist(playlistId) }
  }

  fun addTrackToPlaylist(playlistId: String, trackId: Long) {
    viewModelScope.launch { prefsRepo.addTrackToPlaylist(playlistId, trackId) }
  }

  fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
    viewModelScope.launch { prefsRepo.removeTrackFromPlaylist(playlistId, trackId) }
  }

  fun updateDesignConfig(config: DesignStudioConfig) {
    viewModelScope.launch { prefsRepo.updateDesignConfig(config) }
  }

  fun saveCustomPreset(name: String) {
    viewModelScope.launch { prefsRepo.saveCustomPreset(name, designConfig.value) }
  }

  fun deleteCustomPreset(presetId: String) {
    viewModelScope.launch { prefsRepo.deleteCustomPreset(presetId) }
  }

  fun resetDesignConfig() {
    viewModelScope.launch { prefsRepo.resetDesignConfig() }
  }

  fun updateBackendBaseUrl(url: String) {
    viewModelScope.launch {
      prefsRepo.updateBackendBaseUrl(url)
      _cloudSyncStatus.value = "Endpoint updated"
    }
  }

  fun testBackendConnection() {
    runCloudTask {
      val result = backendClient.checkHealth(backendBaseUrl.value)
      _cloudSyncStatus.value = result.fold(
        onSuccess = { status -> "Connected: $status" },
        onFailure = { err -> "Offline: ${err.message ?: "unreachable"}" }
      )
    }
  }

  fun pushCurrentDesignToCloud() {
    runCloudTask {
      val cfg = designConfig.value
      val preset = DesignPreset(
        id = if (cfg.presetId == "custom") "custom_${deviceSyncId.value}" else cfg.presetId,
        name = cfg.presetName,
        eraTag = "CLOUD",
        description = "Synced from High FEST Android",
        config = cfg
      )
      val result = backendClient.uploadPreset(backendBaseUrl.value, deviceSyncId.value, preset)
      _cloudSyncStatus.value = result.fold(
        onSuccess = { "Uploaded \"${preset.name}\" to Atlas" },
        onFailure = { err -> "Upload failed: ${err.message ?: "error"}" }
      )
    }
  }

  fun pullPresetsFromCloud() {
    runCloudTask {
      val result = backendClient.fetchPresets(backendBaseUrl.value, deviceSyncId.value)
      result.fold(
        onSuccess = { remote ->
          prefsRepo.mergeCloudPresets(remote)
          _cloudSyncStatus.value = "Pulled ${remote.size} preset(s) from Atlas"
        },
        onFailure = { err ->
          _cloudSyncStatus.value = "Pull failed: ${err.message ?: "error"}"
        }
      )
    }
  }

  fun backupPlaylistsToCloud() {
    runCloudTask {
      val byId = allTracks.value.associateBy { it.id }
      val result = backendClient.syncPlaylists(
        baseUrl = backendBaseUrl.value,
        userId = deviceSyncId.value,
        playlists = playlists.value,
        tracksById = byId
      )
      _cloudSyncStatus.value = result.fold(
        onSuccess = { count -> "Backed up $count playlist(s) to Atlas" },
        onFailure = { err -> "Backup failed: ${err.message ?: "error"}" }
      )
    }
  }

  fun restorePlaylistsFromCloud() {
    runCloudTask {
      val result = backendClient.fetchPlaylists(backendBaseUrl.value, deviceSyncId.value)
      result.fold(
        onSuccess = { remote ->
          prefsRepo.mergeCloudPlaylists(remote)
          _cloudSyncStatus.value = "Restored ${remote.size} playlist(s) from Atlas"
        },
        onFailure = { err ->
          _cloudSyncStatus.value = "Restore failed: ${err.message ?: "error"}"
        }
      )
    }
  }

  private fun runCloudTask(block: suspend () -> Unit) {
    if (_isCloudSyncing.value) return
    viewModelScope.launch {
      _isCloudSyncing.value = true
      try {
        block()
      } finally {
        _isCloudSyncing.value = false
      }
    }
  }

  private fun checkAudioPermission(): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(
      getApplication(),
      permission
    ) == PackageManager.PERMISSION_GRANTED
  }

  override fun onCleared() {
    playbackController.release()
    audioEffectsManager.release()
    super.onCleared()
  }
}
