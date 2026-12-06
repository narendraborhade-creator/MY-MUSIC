package com.highfest.music.data

import kotlinx.serialization.Serializable

@Serializable
data class Track(
  val id: Long,
  val title: String,
  val artist: String,
  val album: String,
  val albumId: Long,
  val durationMs: Long,
  val contentUri: String,
  val folderName: String,
  val folderPath: String,
  val mimeType: String,
  val dateAddedSec: Long,
  val sizeBytes: Long,
  val trackNumber: Int = 0
) {
  val formatBadge: String
    get() = when {
      mimeType.contains("flac", ignoreCase = true) -> "FLAC"
      mimeType.contains("wav", ignoreCase = true) -> "WAV"
      mimeType.contains("ogg", ignoreCase = true) -> "OGG"
      mimeType.contains("opus", ignoreCase = true) -> "OPUS"
      mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) -> "AAC/M4A"
      else -> "MP3"
    }
}

data class AlbumGroup(
  val albumId: Long,
  val name: String,
  val artist: String,
  val tracks: List<Track>
)

data class ArtistGroup(
  val name: String,
  val tracks: List<Track>,
  val albumCount: Int
)

data class FolderGroup(
  val name: String,
  val path: String,
  val tracks: List<Track>
)

@Serializable
data class Playlist(
  val id: String,
  val name: String,
  val trackIds: List<Long> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis()
)

enum class LibraryTab(val label: String) {
  SONGS("Songs"),
  ALBUMS("Albums"),
  ARTISTS("Artists"),
  FOLDERS("Folders"),
  PLAYLISTS("Playlists"),
  FAVORITES("Favorites")
}

enum class SortOption(val label: String) {
  TITLE("Title"),
  ARTIST("Artist"),
  RECENT("Date Added"),
  DURATION("Duration")
}

/**
 * Extension point for future online/remote music discovery (e.g., YouTube Search integration)
 * without coupling the offline local-first playback core to scraping or network calls today.
 */
interface OnlineMusicSourceHook {
  val isEnabled: Boolean get() = false
  suspend fun searchRemoteTracks(query: String): List<Track> = emptyList()
}
