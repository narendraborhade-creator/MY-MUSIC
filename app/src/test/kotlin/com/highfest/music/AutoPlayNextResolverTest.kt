package com.highfest.music

import com.highfest.music.data.Track
import com.highfest.music.playback.AutoPlayNextResolver
import com.highfest.music.playback.PlaybackUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoPlayNextResolverTest {

  private fun track(id: Long, title: String = "Track $id") = Track(
    id = id,
    title = title,
    artist = "Artist $id",
    album = "Album $id",
    albumId = id,
    durationMs = 180_000L,
    contentUri = "content://media/external/audio/media/$id",
    folderName = "Music",
    folderPath = "/Music",
    mimeType = "audio/mpeg",
    dateAddedSec = 1_700_000_000L + id,
    sizeBytes = 4_000_000L,
    trackNumber = id.toInt()
  )

  @Test
  fun playbackUiState_enablesAutoPlayNextByDefault() {
    val state = PlaybackUiState()
    assertTrue(state.autoPlayNext)
  }

  @Test
  fun resolveNext_advancesWithinCurrentQueueWhenNotAtEnd() {
    val t1 = track(1L)
    val t2 = track(2L)
    val t3 = track(3L)
    val queue = listOf(t1, t2, t3)

    val result = AutoPlayNextResolver.resolveNext(
      currentTrack = t1,
      currentQueue = queue,
      libraryTracks = queue,
      currentIndex = 0,
      shuffleEnabled = false
    )

    assertNotNull(result)
    assertEquals(queue, result!!.tracks)
    assertEquals(1, result.startIndex)
  }

  @Test
  fun resolveNext_continuesIntoLibraryWhenSingleTrackQueueEnds() {
    val t1 = track(1L)
    val t2 = track(2L)
    val t3 = track(3L)
    val library = listOf(t1, t2, t3)

    val result = AutoPlayNextResolver.resolveNext(
      currentTrack = t1,
      currentQueue = listOf(t1),
      libraryTracks = library,
      currentIndex = 0,
      shuffleEnabled = false
    )

    assertNotNull(result)
    assertEquals(library, result!!.tracks)
    assertEquals(1, result.startIndex)
  }

  @Test
  fun resolveNext_wrapsToFirstLibraryTrackWhenLastTrackEnds() {
    val t1 = track(1L)
    val t2 = track(2L)
    val library = listOf(t1, t2)

    val result = AutoPlayNextResolver.resolveNext(
      currentTrack = t2,
      currentQueue = library,
      libraryTracks = library,
      currentIndex = 1,
      shuffleEnabled = false
    )

    assertNotNull(result)
    assertEquals(library, result!!.tracks)
    assertEquals(0, result.startIndex)
  }

  @Test
  fun resolveNext_shuffleAvoidsRepeatingCurrentTrackWhenMultipleExist() {
    val t1 = track(1L)
    val t2 = track(2L)
    val t3 = track(3L)
    val library = listOf(t1, t2, t3)

    val result = AutoPlayNextResolver.resolveNext(
      currentTrack = t1,
      currentQueue = library,
      libraryTracks = library,
      currentIndex = 0,
      shuffleEnabled = true,
      randomIndexProvider = { 0 }
    )

    assertNotNull(result)
    assertEquals(library, result!!.tracks)
    assertEquals(1, result.startIndex)
  }

  @Test
  fun resolveNext_returnsNullWhenOnlySameSingleTrackExists() {
    val t1 = track(1L)

    val result = AutoPlayNextResolver.resolveNext(
      currentTrack = t1,
      currentQueue = listOf(t1),
      libraryTracks = listOf(t1),
      currentIndex = 0,
      shuffleEnabled = false
    )

    assertNull(result)
  }

  @Test
  fun resolveNext_returnsNullWhenNoTracksExist() {
    val result = AutoPlayNextResolver.resolveNext(
      currentTrack = null,
      currentQueue = emptyList(),
      libraryTracks = emptyList(),
      currentIndex = -1,
      shuffleEnabled = false
    )

    assertNull(result)
  }
}
