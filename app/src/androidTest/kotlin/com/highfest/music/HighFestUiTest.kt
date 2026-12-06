package com.highfest.music

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.highfest.music.data.LibraryTab
import com.highfest.music.data.SortOption
import com.highfest.music.data.Track
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.EqualizerState
import com.highfest.music.playback.PlaybackUiState
import com.highfest.music.ui.HighFestAppContent
import org.junit.Rule
import org.junit.Test

class HighFestUiTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun homeAndDesignStudio_switchThemesLive() {
    val sampleTrack = Track(
      id = 1L,
      title = "Orbital Horizon",
      artist = "Chrono Synth",
      album = "2090 Echoes",
      albumId = 10L,
      durationMs = 215_000L,
      contentUri = "content://media/external/audio/media/1",
      folderName = "Download",
      folderPath = "/storage/emulated/0/Download",
      mimeType = "audio/flac",
      dateAddedSec = 1_700_000_000L,
      sizeBytes = 24_000_000L
    )

    var activeConfig by mutableStateOf(PresetVault.ORBITAL_SOLAR.config)

    composeTestRule.setContent {
      HighFestAppContent(
        tracks = listOf(sampleTrack),
        albums = emptyList(),
        artists = emptyList(),
        folders = emptyList(),
        recentTracks = listOf(sampleTrack),
        favoriteTracks = emptyList(),
        topPlayedTracks = listOf(sampleTrack),
        playlists = emptyList(),
        favoriteIds = emptySet(),
        selectedLibraryTab = LibraryTab.SONGS,
        sortOption = SortOption.TITLE,
        hasStoragePermission = true,
        isScanning = false,
        config = activeConfig,
        savedPresets = emptyList(),
        playback = PlaybackUiState(currentTrack = sampleTrack, isPlaying = false),
        equalizerState = EqualizerState(),
        onRequestPermission = {},
        onRescan = {},
        onPickAudioFile = {},
        onSelectLibraryTab = {},
        onSelectSort = {},
        onPlayTracks = { _, _ -> },
        onToggleFavorite = {},
        onPlayNext = {},
        onAddToQueue = {},
        onJumpToQueueIndex = {},
        onRemoveFromQueue = {},
        onTogglePlayPause = {},
        onSkipNext = {},
        onSkipPrevious = {},
        onSeekTo = {},
        onSeekByFraction = {},
        onToggleShuffle = {},
        onCycleRepeat = {},
        onSetPlaybackSpeed = {},
        onSetSleepTimer = {},
        onSetEqEnabled = {},
        onSetEqBand = { _, _ -> },
        onApplyEqPreset = {},
        onSetBassBoost = {},
        onCreatePlaylist = { _, _ -> },
        onDeletePlaylist = {},
        onAddTrackToPlaylist = { _, _ -> },
        onRemoveFromPlaylist = { _, _ -> },
        onUpdateConfig = { activeConfig = it },
        onSavePreset = {},
        onDeletePreset = {},
        onResetDefault = { activeConfig = PresetVault.ORBITAL_SOLAR.config }
      )
    }

    composeTestRule.onAllNodesWithText("Orbital Horizon").onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithText("Studio").performClick()
    composeTestRule.onNodeWithText("LIVE FORGE PREVIEW").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Solar-Synth Titanium").onFirst().performClick()
    composeTestRule.waitForIdle()
    assert(activeConfig.presetId == PresetVault.SOLAR_SYNTH_2050.id)
  }
}
