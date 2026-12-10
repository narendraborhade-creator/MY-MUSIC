package com.highfest.music

import com.highfest.music.data.Track
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.playback.RepeatModeOption
import com.highfest.music.widget.HighFestWidgetSnapshot
import com.highfest.music.widget.LivePlaybackBridge
import com.highfest.music.widget.WidgetSizeResolver
import com.highfest.music.widget.WidgetSizeTier
import com.highfest.music.widget.formatWidgetDuration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HighFestWidgetStateTest {

  @Before
  fun setUp() {
    LivePlaybackBridge.clearSession()
    LivePlaybackBridge.setUiControllerAttached(false)
  }

  @After
  fun tearDown() {
    LivePlaybackBridge.clearSession()
    LivePlaybackBridge.setUiControllerAttached(false)
  }

  private fun sampleTrack(
    id: Long = 1L,
    title: String = "Solar Drift",
    artist: String = "Nova Pulse",
    album: String = "Orbital Echoes",
    durationMs: Long = 200_000L,
    mimeType: String = "audio/flac"
  ) = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    albumId = 42L,
    durationMs = durationMs,
    contentUri = "content://media/external/audio/media/$id",
    folderName = "Music",
    folderPath = "/Music",
    mimeType = mimeType,
    dateAddedSec = 1_700_000_000L,
    sizeBytes = 12_000_000L,
    trackNumber = 1
  )

  private fun snapshot(
    track: Track? = null,
    isPlaying: Boolean = false,
    isFavorite: Boolean = false,
    shuffleEnabled: Boolean = false,
    repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    positionMs: Long = 0L,
    durationMs: Long = 0L,
    queueSize: Int = 0,
    hasPermission: Boolean = true,
    designConfig: DesignStudioConfig = DesignStudioConfig(presetName = "Orbital Solar")
  ) = HighFestWidgetSnapshot(
    track = track,
    isPlaying = isPlaying,
    isFavorite = isFavorite,
    shuffleEnabled = shuffleEnabled,
    repeatMode = repeatMode,
    positionMs = positionMs,
    durationMs = durationMs,
    queueSize = queueSize,
    hasPermission = hasPermission,
    designConfig = designConfig
  )

  // --- WidgetSizeResolver tests ---

  @Test
  fun resolveTier_returnsCompactBelow110Dp() {
    assertEquals(WidgetSizeTier.COMPACT_4X1, WidgetSizeResolver.resolveTier(minWidthDp = 250, minHeightDp = 0))
    assertEquals(WidgetSizeTier.COMPACT_4X1, WidgetSizeResolver.resolveTier(minWidthDp = 250, minHeightDp = 40))
    assertEquals(WidgetSizeTier.COMPACT_4X1, WidgetSizeResolver.resolveTier(minWidthDp = 320, minHeightDp = 109))
  }

  @Test
  fun resolveTier_returnsExpandedAtOrAbove110Dp() {
    assertEquals(WidgetSizeTier.EXPANDED_4X2, WidgetSizeResolver.resolveTier(minWidthDp = 250, minHeightDp = 110))
    assertEquals(WidgetSizeTier.EXPANDED_4X2, WidgetSizeResolver.resolveTier(minWidthDp = 180, minHeightDp = 111))
    assertEquals(WidgetSizeTier.EXPANDED_4X2, WidgetSizeResolver.resolveTier(minWidthDp = 320, minHeightDp = 220))
  }

  // --- HighFestWidgetSnapshot.progressPercent tests ---

  @Test
  fun progressPercent_zeroDurationAndNoTrackDurationReturnsZero() {
    val snap = snapshot(track = sampleTrack(durationMs = 0L), positionMs = 15_000L, durationMs = 0L)
    assertEquals(0, snap.progressPercent)
  }

  @Test
  fun progressPercent_midTrackComputesPercentage() {
    val snap = snapshot(track = sampleTrack(durationMs = 200_000L), positionMs = 50_000L, durationMs = 200_000L)
    assertEquals(25, snap.progressPercent)
  }

  @Test
  fun progressPercent_clampsPositionBeyondDurationAndNegativePosition() {
    val over = snapshot(track = sampleTrack(durationMs = 100_000L), positionMs = 150_000L, durationMs = 100_000L)
    assertEquals(100, over.progressPercent)

    val under = snapshot(track = sampleTrack(durationMs = 100_000L), positionMs = -5_000L, durationMs = 100_000L)
    assertEquals(0, under.progressPercent)
  }

  @Test
  fun progressPercent_fallsBackToTrackDurationWhenSnapshotDurationIsNonPositive() {
    val snap = snapshot(track = sampleTrack(durationMs = 200_000L), positionMs = 100_000L, durationMs = 0L)
    assertEquals(50, snap.progressPercent)
    assertEquals("03:20", snap.totalTimeText)
  }

  // --- HighFestWidgetSnapshot titleText & subtitleText tests ---

  @Test
  fun titleAndSubtitle_whenMissingPermission() {
    val snap = snapshot(track = sampleTrack(), queueSize = 5, hasPermission = false)
    assertEquals("Audio Permission Needed", snap.titleText)
    assertEquals("Tap to open High FEST & grant access", snap.subtitleText)
  }

  @Test
  fun titleAndSubtitle_whenTrackNullAndQueueNonEmpty() {
    val snap = snapshot(track = null, queueSize = 7, hasPermission = true)
    assertEquals("High FEST", snap.titleText)
    assertEquals("7 tracks ready · Tap to play", snap.subtitleText)
  }

  @Test
  fun titleAndSubtitle_whenTrackNullAndQueueEmpty() {
    val snap = snapshot(track = null, queueSize = 0, hasPermission = true)
    assertEquals("High FEST", snap.titleText)
    assertEquals("Tap to launch futuristic audio", snap.subtitleText)
  }

  @Test
  fun titleAndSubtitle_whenTrackPresentWithDistinctArtistAndAlbum() {
    val snap = snapshot(
      track = sampleTrack(title = "Quantum Horizon", artist = "Kaelen", album = "Starlight"),
      hasPermission = true
    )
    assertEquals("Quantum Horizon", snap.titleText)
    assertEquals("Kaelen · Starlight", snap.subtitleText)
  }

  @Test
  fun titleAndSubtitle_whenTrackPresentWithSameArtistAndAlbumOmitsDuplicateAlbum() {
    val sameExact = snapshot(
      track = sampleTrack(title = "Single", artist = "Nova", album = "Nova"),
      hasPermission = true
    )
    assertEquals("Nova", sameExact.subtitleText)

    val sameCaseInsensitive = snapshot(
      track = sampleTrack(title = "Single", artist = "Nova", album = " nova "),
      hasPermission = true
    )
    assertEquals("Nova", sameCaseInsensitive.subtitleText)

    val blankTitleAndArtist = snapshot(
      track = sampleTrack(title = "   ", artist = "", album = ""),
      hasPermission = true
    )
    assertEquals("Untitled Track", blankTitleAndArtist.titleText)
    assertEquals("Unknown Artist", blankTitleAndArtist.subtitleText)
  }

  // --- HighFestWidgetSnapshot.badgeText tests ---

  @Test
  fun badgeText_withAndWithoutTrack() {
    val config = DesignStudioConfig(presetName = "Neon Pulse")
    val withTrack = snapshot(
      track = sampleTrack(mimeType = "audio/flac"),
      designConfig = config
    )
    assertEquals("FLAC · NEON PULSE", withTrack.badgeText)

    val withoutTrack = snapshot(
      track = null,
      designConfig = config
    )
    assertEquals("HIGH FEST · NEON PULSE", withoutTrack.badgeText)
  }

  // --- formatWidgetDuration tests ---

  @Test
  fun formatWidgetDuration_handlesZeroNegativeMinutesAndHours() {
    assertEquals("00:00", formatWidgetDuration(0L))
    assertEquals("00:00", formatWidgetDuration(-12_000L))
    assertEquals("00:09", formatWidgetDuration(9_500L))
    assertEquals("03:45", formatWidgetDuration(225_000L))
    assertEquals("1:02:03", formatWidgetDuration(3_723_000L))
  }

  // --- LivePlaybackBridge tests ---

  @Test
  fun livePlaybackBridge_updateFromPlayerUpdatesAllFieldsAndSession() {
    val track = sampleTrack(id = 99L, title = "Hyperion")
    LivePlaybackBridge.updateFromPlayer(
      currentTrack = track,
      isPlaying = true,
      positionMs = 42_500L,
      durationMs = 180_000L,
      shuffleEnabled = true,
      repeatMode = RepeatModeOption.ALL,
      queueSize = 4
    )

    assertEquals(track, LivePlaybackBridge.currentTrack)
    assertTrue(LivePlaybackBridge.isPlaying)
    assertEquals(42_500L, LivePlaybackBridge.positionMs)
    assertEquals(180_000L, LivePlaybackBridge.durationMs)
    assertTrue(LivePlaybackBridge.shuffleEnabled)
    assertEquals(RepeatModeOption.ALL, LivePlaybackBridge.repeatMode)
    assertEquals(4, LivePlaybackBridge.queueSize)
    assertTrue(LivePlaybackBridge.hasActiveSession)

    // Negative values clamp to 0 and empty inactive parameters yield hasActiveSession = false
    LivePlaybackBridge.updateFromPlayer(
      currentTrack = null,
      isPlaying = false,
      positionMs = -10L,
      durationMs = -20L,
      shuffleEnabled = false,
      repeatMode = RepeatModeOption.ONE,
      queueSize = -3
    )
    assertNull(LivePlaybackBridge.currentTrack)
    assertFalse(LivePlaybackBridge.isPlaying)
    assertEquals(0L, LivePlaybackBridge.positionMs)
    assertEquals(0L, LivePlaybackBridge.durationMs)
    assertEquals(RepeatModeOption.ONE, LivePlaybackBridge.repeatMode)
    assertEquals(0, LivePlaybackBridge.queueSize)
    assertFalse(LivePlaybackBridge.hasActiveSession)
  }

  @Test
  fun livePlaybackBridge_clearSessionResetsAllPlaybackFields() {
    LivePlaybackBridge.updateFromPlayer(
      currentTrack = sampleTrack(),
      isPlaying = true,
      positionMs = 15_000L,
      durationMs = 120_000L,
      shuffleEnabled = true,
      repeatMode = RepeatModeOption.ONE,
      queueSize = 3,
      hasActiveSession = true
    )

    LivePlaybackBridge.clearSession()

    assertNull(LivePlaybackBridge.currentTrack)
    assertFalse(LivePlaybackBridge.isPlaying)
    assertEquals(0L, LivePlaybackBridge.positionMs)
    assertEquals(0L, LivePlaybackBridge.durationMs)
    assertFalse(LivePlaybackBridge.shuffleEnabled)
    assertEquals(RepeatModeOption.OFF, LivePlaybackBridge.repeatMode)
    assertEquals(0, LivePlaybackBridge.queueSize)
    assertFalse(LivePlaybackBridge.hasActiveSession)
  }

  @Test
  fun livePlaybackBridge_setUiControllerAttachedTogglesCorrectly() {
    assertFalse(LivePlaybackBridge.isUiControllerAttached)
    LivePlaybackBridge.setUiControllerAttached(true)
    assertTrue(LivePlaybackBridge.isUiControllerAttached)
    LivePlaybackBridge.setUiControllerAttached(false)
    assertFalse(LivePlaybackBridge.isUiControllerAttached)
  }
}
