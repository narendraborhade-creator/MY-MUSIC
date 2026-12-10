package com.highfest.music.playback

import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.highfest.music.data.Track

object TrackMediaItemCodec {
  private const val KEY_ID = "hf_id"
  private const val KEY_TITLE = "hf_title"
  private const val KEY_ARTIST = "hf_artist"
  private const val KEY_ALBUM = "hf_album"
  private const val KEY_ALBUM_ID = "hf_album_id"
  private const val KEY_DURATION_MS = "hf_duration_ms"
  private const val KEY_CONTENT_URI = "hf_content_uri"
  private const val KEY_FOLDER_NAME = "hf_folder_name"
  private const val KEY_FOLDER_PATH = "hf_folder_path"
  private const val KEY_MIME_TYPE = "hf_mime_type"
  private const val KEY_DATE_ADDED_SEC = "hf_date_added_sec"
  private const val KEY_SIZE_BYTES = "hf_size_bytes"
  private const val KEY_TRACK_NUMBER = "hf_track_number"

  fun toMediaItem(track: Track): MediaItem {
    val artworkUri = if (track.albumId > 0L) {
      ContentUris.withAppendedId(
        Uri.parse("content://media/external/audio/albumart"),
        track.albumId
      )
    } else {
      null
    }

    val extras = Bundle().apply {
      putLong(KEY_ID, track.id)
      putString(KEY_TITLE, track.title)
      putString(KEY_ARTIST, track.artist)
      putString(KEY_ALBUM, track.album)
      putLong(KEY_ALBUM_ID, track.albumId)
      putLong(KEY_DURATION_MS, track.durationMs)
      putString(KEY_CONTENT_URI, track.contentUri)
      putString(KEY_FOLDER_NAME, track.folderName)
      putString(KEY_FOLDER_PATH, track.folderPath)
      putString(KEY_MIME_TYPE, track.mimeType)
      putLong(KEY_DATE_ADDED_SEC, track.dateAddedSec)
      putLong(KEY_SIZE_BYTES, track.sizeBytes)
      putInt(KEY_TRACK_NUMBER, track.trackNumber)
    }

    val metadata = MediaMetadata.Builder()
      .setTitle(track.title)
      .setArtist(track.artist)
      .setAlbumTitle(track.album)
      .setArtworkUri(artworkUri)
      .setExtras(extras)
      .build()

    return MediaItem.Builder()
      .setMediaId(track.id.toString())
      .setUri(Uri.parse(track.contentUri))
      .setMediaMetadata(metadata)
      .build()
  }

  fun toTrackOrNull(mediaItem: MediaItem): Track? {
    val extras = mediaItem.mediaMetadata.extras ?: return null
    if (!extras.containsKey(KEY_ID)) return null
    val contentUri = extras.getString(KEY_CONTENT_URI)
      ?.takeIf { it.isNotBlank() }
      ?: return null

    val metadata = mediaItem.mediaMetadata
    return Track(
      id = extras.getLong(KEY_ID),
      title = extras.getString(KEY_TITLE) ?: metadata.title?.toString().orEmpty(),
      artist = extras.getString(KEY_ARTIST) ?: metadata.artist?.toString().orEmpty(),
      album = extras.getString(KEY_ALBUM) ?: metadata.albumTitle?.toString().orEmpty(),
      albumId = extras.getLong(KEY_ALBUM_ID, 0L),
      durationMs = extras.getLong(KEY_DURATION_MS, 0L),
      contentUri = contentUri,
      folderName = extras.getString(KEY_FOLDER_NAME).orEmpty(),
      folderPath = extras.getString(KEY_FOLDER_PATH).orEmpty(),
      mimeType = extras.getString(KEY_MIME_TYPE).orEmpty(),
      dateAddedSec = extras.getLong(KEY_DATE_ADDED_SEC, 0L),
      sizeBytes = extras.getLong(KEY_SIZE_BYTES, 0L),
      trackNumber = extras.getInt(KEY_TRACK_NUMBER, 0)
    )
  }
}

fun Track.toMediaItem(): MediaItem = TrackMediaItemCodec.toMediaItem(this)

fun MediaItem.toTrackOrNull(): Track? = TrackMediaItemCodec.toTrackOrNull(this)
