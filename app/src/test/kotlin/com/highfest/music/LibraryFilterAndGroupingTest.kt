package com.highfest.music

import com.highfest.music.data.LibraryOrganizers
import com.highfest.music.data.SortOption
import com.highfest.music.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFilterAndGroupingTest {

  private val sampleTracks = listOf(
    Track(
      id = 1L,
      title = "Solaris Horizon",
      artist = "Nova Pulse",
      album = "2050 Titanium",
      albumId = 100L,
      durationMs = 240_000L,
      contentUri = "content://media/external/audio/media/1",
      folderName = "Synthwave",
      folderPath = "Music/Synthwave",
      mimeType = "audio/flac",
      dateAddedSec = 1_700_000_200L,
      sizeBytes = 32_000_000L,
      trackNumber = 2
    ),
    Track(
      id = 2L,
      title = "Amber Ignition",
      artist = "Nova Pulse",
      album = "2050 Titanium",
      albumId = 100L,
      durationMs = 185_000L,
      contentUri = "content://media/external/audio/media/2",
      folderName = "Synthwave",
      folderPath = "Music/Synthwave",
      mimeType = "audio/mpeg",
      dateAddedSec = 1_700_000_100L,
      sizeBytes = 6_500_000L,
      trackNumber = 1
    ),
    Track(
      id = 3L,
      title = "Zero Gravity Drift",
      artist = "Aether Core",
      album = "Orbital Glass",
      albumId = 200L,
      durationMs = 310_000L,
      contentUri = "content://media/external/audio/media/3",
      folderName = "Ambient",
      folderPath = "Music/Ambient",
      mimeType = "audio/wav",
      dateAddedSec = 1_700_000_400L,
      sizeBytes = 48_000_000L,
      trackNumber = 1
    ),
    Track(
      id = 4L,
      title = "Cybernetic Echo",
      artist = "nova pulse",
      album = "Sub-Bass Telemetry",
      albumId = 300L,
      durationMs = 150_000L,
      contentUri = "content://media/external/audio/media/4",
      folderName = "Downloads",
      folderPath = "Download",
      mimeType = "audio/mp4",
      dateAddedSec = 1_700_000_300L,
      sizeBytes = 5_200_000L,
      trackNumber = 4
    )
  )

  @Test
  fun sortTracks_handlesAllSortOptionsCorrectly() {
    val byTitle = LibraryOrganizers.sortTracks(sampleTracks, SortOption.TITLE)
    assertEquals(listOf(2L, 4L, 1L, 3L), byTitle.map { it.id })

    val byArtist = LibraryOrganizers.sortTracks(sampleTracks, SortOption.ARTIST)
    assertEquals(listOf(3L, 2L, 1L, 4L), byArtist.map { it.id })

    val byRecent = LibraryOrganizers.sortTracks(sampleTracks, SortOption.RECENT)
    assertEquals(listOf(3L, 4L, 1L, 2L), byRecent.map { it.id })

    val byDuration = LibraryOrganizers.sortTracks(sampleTracks, SortOption.DURATION)
    assertEquals(listOf(3L, 1L, 2L, 4L), byDuration.map { it.id })
  }

  @Test
  fun groupAlbums_groupsAndOrdersTracksByTrackNumber() {
    val albums = LibraryOrganizers.groupAlbums(sampleTracks)
    assertEquals(3, albums.size)
    assertEquals(listOf("2050 Titanium", "Orbital Glass", "Sub-Bass Telemetry"), albums.map { it.name })

    val titanium = albums.first()
    assertEquals(100L, titanium.albumId)
    assertEquals("Nova Pulse", titanium.artist)
    assertEquals(listOf(2L, 1L), titanium.tracks.map { it.id })
  }

  @Test
  fun groupArtists_mergesCaseInsensitiveAndCountsAlbums() {
    val artists = LibraryOrganizers.groupArtists(sampleTracks)
    assertEquals(2, artists.size)

    val aether = artists[0]
    assertEquals("Aether Core", aether.name)
    assertEquals(1, aether.albumCount)
    assertEquals(1, aether.tracks.size)

    val nova = artists[1]
    assertEquals(2, nova.albumCount)
    assertEquals(3, nova.tracks.size)
  }

  @Test
  fun groupFolders_groupsByFolderPath() {
    val folders = LibraryOrganizers.groupFolders(sampleTracks)
    assertEquals(3, folders.size)
    assertEquals(listOf("Ambient", "Downloads", "Synthwave"), folders.map { it.name })

    val synthwave = folders.last()
    assertEquals("Music/Synthwave", synthwave.path)
    assertEquals(listOf(2L, 1L), synthwave.tracks.map { it.id })
  }

  @Test
  fun filterTracks_matchesQueryFormatAndFolder() {
    // Blank filters return all tracks
    assertEquals(4, LibraryOrganizers.filterTracks(sampleTracks, "  ").size)

    // Query matches title, artist, album, or folderName case-insensitively
    val queryMatches = LibraryOrganizers.filterTracks(sampleTracks, "titanium")
    assertEquals(listOf(1L, 2L), queryMatches.map { it.id })

    // Format filter matches Track.formatBadge
    val flacOnly = LibraryOrganizers.filterTracks(sampleTracks, "", formatFilter = "FLAC")
    assertEquals(listOf(1L), flacOnly.map { it.id })

    val aacOnly = LibraryOrganizers.filterTracks(sampleTracks, "", formatFilter = "AAC/M4A")
    assertEquals(listOf(4L), aacOnly.map { it.id })

    // Folder filter matches folderPath or folderName
    val folderOnly = LibraryOrganizers.filterTracks(sampleTracks, "", folderFilter = "Music/Synthwave")
    assertEquals(listOf(1L, 2L), folderOnly.map { it.id })

    // Combined query + format + folder
    val combined = LibraryOrganizers.filterTracks(
      tracks = sampleTracks,
      query = "amber",
      formatFilter = "MP3",
      folderFilter = "Synthwave"
    )
    assertEquals(listOf(2L), combined.map { it.id })

    val emptyResult = LibraryOrganizers.filterTracks(
      tracks = sampleTracks,
      query = "amber",
      formatFilter = "FLAC"
    )
    assertTrue(emptyResult.isEmpty())
  }
}
