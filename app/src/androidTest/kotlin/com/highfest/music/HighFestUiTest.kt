package com.highfest.music

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.highfest.music.data.LibraryTab
import com.highfest.music.data.SortOption
import com.highfest.music.data.Track
import com.highfest.music.design.PresetVault
import com.highfest.music.playback.EqualizerState
import com.highfest.music.playback.PlaybackUiState
import com.highfest.music.ui.HighFestAppContent
import com.highfest.music.widget.SolarRotaryDialSheet
import org.junit.Assert.assertTrue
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

  @Test
  fun solarRotaryDialSheet_playPauseStepRotateAndDragSeek() {
    val sampleTrack = Track(
      id = 7L,
      title = "Solar Turbine",
      artist = "Anodized Pulse",
      album = "2050 Orbit",
      albumId = 20L,
      durationMs = 180_000L,
      contentUri = "content://media/external/audio/media/7",
      folderName = "Music",
      folderPath = "/storage/emulated/0/Music",
      mimeType = "audio/flac",
      dateAddedSec = 1_700_000_000L,
      sizeBytes = 18_000_000L
    )

    var isPlaying by mutableStateOf(false)
    var positionMs by mutableStateOf(30_000L)
    var rotateBackClicks = 0
    var rotateForwardClicks = 0
    var draggedSeekPosition: Long? = null

    composeTestRule.setContent {
      SolarRotaryDialSheet(
        config = PresetVault.ORBITAL_SOLAR.config,
        track = sampleTrack,
        isPlaying = isPlaying,
        positionMs = positionMs,
        durationMs = sampleTrack.durationMs,
        isFavorite = false,
        onTogglePlayPause = { isPlaying = !isPlaying },
        onStepRotateBack = {
          rotateBackClicks++
          positionMs = (positionMs - 10_000L).coerceAtLeast(0L)
        },
        onStepRotateForward = {
          rotateForwardClicks++
          positionMs = (positionMs + 10_000L).coerceAtMost(sampleTrack.durationMs)
        },
        onSeekToPosition = { targetMs ->
          draggedSeekPosition = targetMs
          positionMs = targetMs
        },
        onSeekByFraction = { fraction ->
          positionMs = (sampleTrack.durationMs * fraction).toLong()
        },
        onPrevious = {},
        onNext = {},
        onToggleFavorite = {},
        onOpenFullPlayer = {},
        onDismiss = {}
      )
    }

    composeTestRule.onNodeWithText("Solar Turbine").assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Play").performClick()
    composeTestRule.waitForIdle()
    assertTrue(isPlaying)
    composeTestRule.onNodeWithContentDescription("Pause").performClick()
    composeTestRule.waitForIdle()
    assertTrue(!isPlaying)

    composeTestRule.onNodeWithContentDescription("Rotate Forward 10s").performClick()
    composeTestRule.onNodeWithContentDescription("Rotate Back 10s").performClick()
    composeTestRule.waitForIdle()
    assertTrue(rotateForwardClicks == 1)
    assertTrue(rotateBackClicks == 1)
    assertTrue(positionMs == 30_000L)

    composeTestRule.onNodeWithContentDescription("Solar Rotary Dial").performTouchInput {
      val start = Offset(visibleSize.width * 0.25f, visibleSize.height * 0.25f)
      val end = Offset(visibleSize.width * 0.75f, visibleSize.height * 0.25f)
      down(start)
      moveTo(Offset(visibleSize.width * 0.50f, visibleSize.height * 0.18f))
      moveTo(end)
      up()
    }
    composeTestRule.waitForIdle()
    assertTrue((draggedSeekPosition ?: 0L) > 30_000L)
  }
}
