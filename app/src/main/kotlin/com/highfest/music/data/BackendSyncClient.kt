package com.highfest.music.data

import com.highfest.music.design.DesignPreset
import com.highfest.music.design.DesignStudioConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class HealthResponse(
  val status: String = "",
  val backend: String = ""
)

@Serializable
private data class PresetsResponse(
  val presets: List<CloudPresetDto> = emptyList()
)

@Serializable
private data class CloudPresetDto(
  val id: String,
  val userId: String = "default-device",
  val name: String,
  val eraTag: String = "CUSTOM",
  val description: String = "Synced High FEST preset",
  val isPublic: Boolean = true,
  val config: DesignStudioConfig
)

@Serializable
private data class PlaylistsResponse(
  val playlists: List<CloudPlaylistDto> = emptyList()
)

@Serializable
private data class CloudPlaylistDto(
  val id: String,
  val userId: String = "default-device",
  val name: String,
  val trackIds: List<Long> = emptyList(),
  val trackSummaries: List<TrackSummaryDto> = emptyList(),
  val createdAtMs: Long = 0L
)

@Serializable
private data class TrackSummaryDto(
  val id: Long,
  val title: String,
  val artist: String,
  val album: String,
  val formatBadge: String,
  val durationMs: Long
)

@Serializable
private data class PlayEventDto(
  val userId: String,
  val trackTitle: String,
  val artist: String,
  val formatBadge: String,
  val durationMs: Long
)

@Serializable
private data class CatalogSearchResponse(
  val tracks: List<Track> = emptyList()
)

class BackendSyncClient {

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  suspend fun checkHealth(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val responseText = request(
        url = "${normalizeBaseUrl(baseUrl)}/health",
        method = "GET"
      )
      val parsed = json.decodeFromString<HealthResponse>(responseText)
      "${parsed.status.uppercase()} (${parsed.backend.ifBlank { "api" }})"
    }
  }

  suspend fun fetchPresets(baseUrl: String, userId: String): Result<List<DesignPreset>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val encodedUser = URLEncoder.encode(userId, "UTF-8")
        val responseText = request(
          url = "${normalizeBaseUrl(baseUrl)}/api/presets?userId=$encodedUser",
          method = "GET"
        )
        val parsed = json.decodeFromString<PresetsResponse>(responseText)
        parsed.presets.map { dto ->
          DesignPreset(
            id = dto.id,
            name = dto.name,
            eraTag = dto.eraTag,
            description = dto.description,
            config = dto.config.copy(presetId = dto.id, presetName = dto.name)
          )
        }
      }
    }

  suspend fun uploadPreset(
    baseUrl: String,
    userId: String,
    preset: DesignPreset
  ): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val payload = CloudPresetDto(
        id = preset.id,
        userId = userId,
        name = preset.name,
        eraTag = preset.eraTag,
        description = preset.description,
        isPublic = true,
        config = preset.config
      )
      request(
        url = "${normalizeBaseUrl(baseUrl)}/api/presets",
        method = "POST",
        jsonBody = json.encodeToString(payload)
      )
      Unit
    }
  }

  suspend fun syncPlaylists(
    baseUrl: String,
    userId: String,
    playlists: List<Playlist>,
    tracksById: Map<Long, Track>
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val base = normalizeBaseUrl(baseUrl)
      var synced = 0
      playlists.forEach { playlist ->
        val encodedId = URLEncoder.encode(playlist.id, "UTF-8")
        val summaries = playlist.trackIds.mapNotNull { trackId ->
          tracksById[trackId]?.let { t ->
            TrackSummaryDto(
              id = t.id,
              title = t.title,
              artist = t.artist,
              album = t.album,
              formatBadge = t.formatBadge,
              durationMs = t.durationMs
            )
          }
        }
        val payload = CloudPlaylistDto(
          id = playlist.id,
          userId = userId,
          name = playlist.name,
          trackIds = playlist.trackIds,
          trackSummaries = summaries,
          createdAtMs = playlist.createdAtMs
        )
        request(
          url = "$base/api/playlists/$encodedId",
          method = "PUT",
          jsonBody = json.encodeToString(payload)
        )
        synced += 1
      }
      synced
    }
  }

  suspend fun fetchPlaylists(baseUrl: String, userId: String): Result<List<Playlist>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val encodedUser = URLEncoder.encode(userId, "UTF-8")
        val responseText = request(
          url = "${normalizeBaseUrl(baseUrl)}/api/playlists?userId=$encodedUser",
          method = "GET"
        )
        val parsed = json.decodeFromString<PlaylistsResponse>(responseText)
        parsed.playlists.map { dto ->
          Playlist(
            id = dto.id,
            name = dto.name,
            trackIds = dto.trackIds,
            createdAtMs = dto.createdAtMs
          )
        }
      }
    }

  suspend fun recordPlayEvent(baseUrl: String, userId: String, track: Track) {
    withContext(Dispatchers.IO) {
      runCatching {
        val payload = PlayEventDto(
          userId = userId,
          trackTitle = track.title,
          artist = track.artist,
          formatBadge = track.formatBadge,
          durationMs = track.durationMs
        )
        request(
          url = "${normalizeBaseUrl(baseUrl)}/api/telemetry/plays",
          method = "POST",
          jsonBody = json.encodeToString(payload)
        )
      }
    }
  }

  suspend fun searchCatalog(baseUrl: String, query: String): List<Track> =
    withContext(Dispatchers.IO) {
      runCatching {
        val encodedQ = URLEncoder.encode(query, "UTF-8")
        val responseText = request(
          url = "${normalizeBaseUrl(baseUrl)}/api/catalog/search?q=$encodedQ",
          method = "GET"
        )
        json.decodeFromString<CatalogSearchResponse>(responseText).tracks
      }.getOrDefault(emptyList())
    }

  private fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
      trimmed
    } else {
      "http://$trimmed"
    }
  }

  private fun request(
    url: String,
    method: String,
    jsonBody: String? = null
  ): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
      requestMethod = method
      connectTimeout = 4_000
      readTimeout = 6_000
      setRequestProperty("Accept", "application/json")
      if (jsonBody != null) {
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
      }
    }

    try {
      if (jsonBody != null) {
        OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
          writer.write(jsonBody)
          writer.flush()
        }
      }

      val statusCode = connection.responseCode
      val stream = if (statusCode in 200..299) {
        connection.inputStream
      } else {
        connection.errorStream
      }
      val body = stream?.use { input ->
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
      }.orEmpty()

      if (statusCode !in 200..299) {
        throw IllegalStateException("HTTP $statusCode: ${body.ifBlank { connection.responseMessage }}")
      }
      return body
    } finally {
      connection.disconnect()
    }
  }
}

class AtlasOnlineMusicSourceHook(
  private val client: BackendSyncClient,
  private val baseUrlProvider: () -> String
) : OnlineMusicSourceHook {
  override val isEnabled: Boolean get() = baseUrlProvider().isNotBlank()

  override suspend fun searchRemoteTracks(query: String): List<Track> {
    val baseUrl = baseUrlProvider()
    if (baseUrl.isBlank()) return emptyList()
    return client.searchCatalog(baseUrl, query)
  }
}
