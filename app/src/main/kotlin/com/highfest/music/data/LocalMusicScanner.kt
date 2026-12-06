package com.highfest.music.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalMusicScanner(private val context: Context) {

  suspend fun scanLocalAudio(): List<Track> = withContext(Dispatchers.IO) {
    val projection = buildList {
      add(MediaStore.Audio.Media._ID)
      add(MediaStore.Audio.Media.TITLE)
      add(MediaStore.Audio.Media.ARTIST)
      add(MediaStore.Audio.Media.ALBUM)
      add(MediaStore.Audio.Media.ALBUM_ID)
      add(MediaStore.Audio.Media.DURATION)
      add(MediaStore.Audio.Media.DISPLAY_NAME)
      add(MediaStore.Audio.Media.MIME_TYPE)
      add(MediaStore.Audio.Media.DATE_ADDED)
      add(MediaStore.Audio.Media.SIZE)
      add(MediaStore.Audio.Media.TRACK)
      add(MediaStore.Audio.Media.IS_MUSIC)
      @Suppress("DEPRECATION")
      add(MediaStore.Audio.Media.DATA)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.MediaColumns.RELATIVE_PATH)
      }
    }.toTypedArray()

    val tracks = mutableListOf<Track>()
    try {
      context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
      )?.use { cursor ->
        val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
        val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
        val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
        val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
        val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
        val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
        val isMusicCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_MUSIC)
        @Suppress("DEPRECATION")
        val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
        val relativePathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
          -1
        }

        while (cursor.moveToNext()) {
          if (idCol < 0) continue
          val id = cursor.getLong(idCol)
          val displayName = cursor.safeString(displayNameCol)
          val dataPath = cursor.safeString(dataCol)
          val fileName = displayName.ifBlank { dataPath.substringAfterLast('/') }
          val isMusic = isMusicCol >= 0 && cursor.getInt(isMusicCol) != 0
          val matchesExtension = AUDIO_EXTENSIONS.any { ext ->
            fileName.endsWith(ext, ignoreCase = true)
          }
          if (!isMusic && !matchesExtension) continue

          val relativePath = cursor.safeString(relativePathCol)
          val (folderName, folderPath) = extractFolderInfo(relativePath, dataPath)
          val rawTitle = cursor.safeString(titleCol)
          val title = rawTitle.ifBlank {
            fileName.substringBeforeLast('.').ifBlank { "Unknown Track" }
          }
          val artist = cursor.safeString(artistCol)
            .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            ?: "Unknown Artist"
          val album = cursor.safeString(albumCol)
            .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            ?: "Unknown Album"
          val albumId = cursor.safeLong(albumIdCol)
          val durationMs = cursor.safeLong(durationCol).coerceAtLeast(0L)
          val mimeType = cursor.safeString(mimeCol)
            .ifBlank { inferMimeType(fileName) }
          val dateAddedSec = cursor.safeLong(dateAddedCol)
          val sizeBytes = cursor.safeLong(sizeCol).coerceAtLeast(0L)
          val rawTrackNumber = cursor.safeInt(trackCol)
          val trackNumber = if (rawTrackNumber >= 1000) rawTrackNumber % 1000 else rawTrackNumber
          val contentUri = ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            id
          ).toString()

          tracks += Track(
            id = id,
            title = title,
            artist = artist,
            album = album,
            albumId = albumId,
            durationMs = durationMs,
            contentUri = contentUri,
            folderName = folderName,
            folderPath = folderPath,
            mimeType = mimeType,
            dateAddedSec = dateAddedSec,
            sizeBytes = sizeBytes,
            trackNumber = trackNumber.coerceAtLeast(0)
          )
        }
      }
      tracks
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: SecurityException) {
      emptyList()
    } catch (_: Exception) {
      emptyList()
    }
  }

  suspend fun resolvePickedAudioUri(uri: Uri): Track? = withContext(Dispatchers.IO) {
    try {
      try {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      } catch (_: Exception) {
        // Not all document providers grant persistable permissions; continue with transient access.
      }

      var displayName = ""
      var sizeBytes = 0L
      context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null
      )?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (nameIdx >= 0) displayName = cursor.getString(nameIdx).orEmpty()
          if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
        }
      }

      val resolverMime = context.contentResolver.getType(uri).orEmpty()
      val retriever = MediaMetadataRetriever()
      var metaTitle = ""
      var metaArtist = ""
      var metaAlbum = ""
      var metaDuration = 0L
      var metaMime = ""
      var metaTrackNumber = 0
      try {
        retriever.setDataSource(context, uri)
        metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
        metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
          ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST).orEmpty()
        metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
        metaDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull()
          ?.coerceAtLeast(0L)
          ?: 0L
        metaMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
        metaTrackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
          ?.substringBefore('/')
          ?.trim()
          ?.toIntOrNull()
          ?.coerceAtLeast(0)
          ?: 0
      } finally {
        try {
          retriever.release()
        } catch (_: Exception) {
        }
      }

      val fallbackName = displayName
        .ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "Audio Track" }
      val title = metaTitle.ifBlank {
        fallbackName.substringBeforeLast('.').ifBlank { "Unknown Track" }
      }
      val artist = metaArtist.ifBlank { "Unknown Artist" }
      val album = metaAlbum.ifBlank { "Unknown Album" }
      val mimeType = metaMime.ifBlank { resolverMime }.ifBlank { inferMimeType(fallbackName) }
      val stableId = PICKED_ID_OFFSET + abs(uri.toString().hashCode().toLong())

      Track(
        id = stableId,
        title = title,
        artist = artist,
        album = album,
        albumId = 0L,
        durationMs = metaDuration,
        contentUri = uri.toString(),
        folderName = "Picked Files",
        folderPath = "Picked Files",
        mimeType = mimeType,
        dateAddedSec = System.currentTimeMillis() / 1000L,
        sizeBytes = sizeBytes,
        trackNumber = metaTrackNumber
      )
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: Exception) {
      null
    }
  }

  private fun extractFolderInfo(relativePath: String, dataPath: String): Pair<String, String> {
    if (relativePath.isNotBlank()) {
      val cleanPath = relativePath.trim('/').ifBlank { "Root" }
      val folderName = cleanPath.substringAfterLast('/').ifBlank { "Root" }
      return folderName to cleanPath
    }
    if (dataPath.isNotBlank()) {
      val parent = File(dataPath).parentFile
      if (parent != null) {
        val path = parent.absolutePath.ifBlank { "Root" }
        val name = parent.name.ifBlank { "Root" }
        return name to path
      }
    }
    return "Root" to "Root"
  }

  private fun inferMimeType(fileName: String): String = when {
    fileName.endsWith(".flac", ignoreCase = true) -> "audio/flac"
    fileName.endsWith(".wav", ignoreCase = true) -> "audio/wav"
    fileName.endsWith(".ogg", ignoreCase = true) -> "audio/ogg"
    fileName.endsWith(".opus", ignoreCase = true) -> "audio/opus"
    fileName.endsWith(".m4a", ignoreCase = true) || fileName.endsWith(".aac", ignoreCase = true) -> "audio/mp4"
    else -> "audio/mpeg"
  }

  private fun android.database.Cursor.safeString(columnIndex: Int): String =
    if (columnIndex >= 0 && !isNull(columnIndex)) getString(columnIndex).orEmpty() else ""

  private fun android.database.Cursor.safeLong(columnIndex: Int): Long =
    if (columnIndex >= 0 && !isNull(columnIndex)) getLong(columnIndex) else 0L

  private fun android.database.Cursor.safeInt(columnIndex: Int): Int =
    if (columnIndex >= 0 && !isNull(columnIndex)) getInt(columnIndex) else 0

  companion object {
    private const val PICKED_ID_OFFSET = 9_000_000_000L
    private val AUDIO_EXTENSIONS = listOf(".mp3", ".flac", ".wav", ".aac", ".m4a", ".ogg", ".opus")
  }
}

object AlbumArtLoader {

  private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L)
    .toInt()
    .coerceIn(4096, 32768)

  private val memoryCache = object : LruCache<Long, Bitmap>(maxCacheKb) {
    override fun sizeOf(key: Long, value: Bitmap): Int =
      (value.allocationByteCount / 1024).coerceAtLeast(1)
  }

  suspend fun loadAlbumArt(context: Context, track: Track, sizePx: Int = 512): Bitmap? =
    withContext(Dispatchers.IO) {
      val cacheKey = if (track.albumId > 0L) track.albumId else track.id
      memoryCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

      val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull() ?: return@withContext null
      val targetSize = sizePx.coerceIn(64, 1024)

      val bitmap = decodeEmbeddedPicture(context, uri, targetSize)
        ?: loadViaContentResolverThumbnail(context, uri, targetSize)
        ?: loadViaAlbumArtUri(context, track.albumId, targetSize)

      if (bitmap != null && !bitmap.isRecycled) {
        memoryCache.put(cacheKey, bitmap)
      }
      bitmap
    }

  private fun decodeEmbeddedPicture(context: Context, uri: Uri, sizePx: Int): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      val bytes = retriever.embeddedPicture ?: return null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      val opts = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, sizePx)
      }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (_: Exception) {
      null
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
      }
    }
  }

  private fun loadViaContentResolverThumbnail(
    context: Context,
    uri: Uri,
    sizePx: Int
  ): Bitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return try {
      context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
    } catch (_: Exception) {
      null
    }
  }

  private fun loadViaAlbumArtUri(
    context: Context,
    albumId: Long,
    sizePx: Int
  ): Bitmap? {
    if (albumId <= 0L) return null
    val artUri = ContentUris.withAppendedId(
      Uri.parse("content://media/external/audio/albumart"),
      albumId
    )
    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(artUri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      val opts = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, sizePx)
      }
      context.contentResolver.openInputStream(artUri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun calculateInSampleSize(width: Int, height: Int, targetPx: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var inSampleSize = 1
    while (width / (inSampleSize * 2) >= targetPx && height / (inSampleSize * 2) >= targetPx) {
      inSampleSize *= 2
    }
    return inSampleSize
  }
}

object LibraryOrganizers {

  fun sortTracks(tracks: List<Track>, sortOption: SortOption): List<Track> = when (sortOption) {
    SortOption.TITLE -> tracks.sortedWith(
      compareBy<Track> { it.title.lowercase() }.thenBy { it.artist.lowercase() }
    )
    SortOption.ARTIST -> tracks.sortedWith(
      compareBy<Track> { it.artist.lowercase() }
        .thenBy { it.album.lowercase() }
        .thenBy { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber }
        .thenBy { it.title.lowercase() }
    )
    SortOption.RECENT -> tracks.sortedWith(
      compareByDescending<Track> { it.dateAddedSec }.thenBy { it.title.lowercase() }
    )
    SortOption.DURATION -> tracks.sortedWith(
      compareByDescending<Track> { it.durationMs }.thenBy { it.title.lowercase() }
    )
  }

  fun groupAlbums(tracks: List<Track>): List<AlbumGroup> {
    if (tracks.isEmpty()) return emptyList()
    return tracks
      .groupBy { track ->
        if (track.albumId > 0L) "id:${track.albumId}" else "name:${track.album.trim().lowercase()}"
      }
      .values
      .map { albumTracks ->
        val sortedTracks = albumTracks.sortedWith(
          compareBy<Track> { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber }
            .thenBy { it.title.lowercase() }
        )
        val first = sortedTracks.first()
        val distinctArtists = sortedTracks.map { it.artist.trim() }.filter { it.isNotEmpty() }.distinct()
        val albumArtist = when {
          distinctArtists.isEmpty() -> "Unknown Artist"
          distinctArtists.size == 1 -> distinctArtists.first()
          else -> first.artist.ifBlank { "Various Artists" }
        }
        AlbumGroup(
          albumId = first.albumId,
          name = first.album.ifBlank { "Unknown Album" },
          artist = albumArtist,
          tracks = sortedTracks
        )
      }
      .sortedBy { it.name.lowercase() }
  }

  fun groupArtists(tracks: List<Track>): List<ArtistGroup> {
    if (tracks.isEmpty()) return emptyList()
    return tracks
      .groupBy { it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() }
      .values
      .map { artistTracks ->
        val sortedTracks = artistTracks.sortedWith(
          compareBy<Track> { it.album.lowercase() }
            .thenBy { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber }
            .thenBy { it.title.lowercase() }
        )
        val displayName = sortedTracks.first().artist.ifBlank { "Unknown Artist" }
        val albumCount = sortedTracks
          .map { if (it.albumId > 0L) "id:${it.albumId}" else "name:${it.album.trim().lowercase()}" }
          .distinct()
          .size
        ArtistGroup(
          name = displayName,
          tracks = sortedTracks,
          albumCount = albumCount
        )
      }
      .sortedBy { it.name.lowercase() }
  }

  fun groupFolders(tracks: List<Track>): List<FolderGroup> {
    if (tracks.isEmpty()) return emptyList()
    return tracks
      .groupBy { it.folderPath.ifBlank { it.folderName.ifBlank { "Root" } } }
      .values
      .map { folderTracks ->
        val sortedTracks = folderTracks.sortedBy { it.title.lowercase() }
        val first = sortedTracks.first()
        val folderName = first.folderName.ifBlank { "Root" }
        val folderPath = first.folderPath.ifBlank { folderName }
        FolderGroup(
          name = folderName,
          path = folderPath,
          tracks = sortedTracks
        )
      }
      .sortedBy { it.name.lowercase() }
  }

  fun filterTracks(
    tracks: List<Track>,
    query: String,
    formatFilter: String? = null,
    folderFilter: String? = null
  ): List<Track> {
    val cleanQuery = query.trim()
    val cleanFormat = formatFilter?.trim()?.takeIf { it.isNotEmpty() }
    val cleanFolder = folderFilter?.trim()?.takeIf { it.isNotEmpty() }

    if (cleanQuery.isEmpty() && cleanFormat == null && cleanFolder == null) {
      return tracks
    }

    return tracks.filter { track ->
      val matchesFormat = cleanFormat == null ||
        track.formatBadge.equals(cleanFormat, ignoreCase = true)
      val matchesFolder = cleanFolder == null ||
        track.folderPath.equals(cleanFolder, ignoreCase = true) ||
        track.folderName.equals(cleanFolder, ignoreCase = true)
      val matchesQuery = cleanQuery.isEmpty() ||
        track.title.contains(cleanQuery, ignoreCase = true) ||
        track.artist.contains(cleanQuery, ignoreCase = true) ||
        track.album.contains(cleanQuery, ignoreCase = true) ||
        track.folderName.contains(cleanQuery, ignoreCase = true)

      matchesFormat && matchesFolder && matchesQuery
    }
  }
}
