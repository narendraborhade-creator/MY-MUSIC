package com.highfest.music.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.highfest.music.design.DesignPreset
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.PresetVault
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.highFestDataStore by preferencesDataStore(name = "highfest_prefs")

class LibraryPreferencesRepository(private val context: Context) {

  private val json = Json { ignoreUnknownKeys = true }

  private val preferencesFlow: Flow<Preferences> = context.highFestDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }

  val designConfig: Flow<DesignStudioConfig> = preferencesFlow.map { prefs ->
    val raw = prefs[KEY_DESIGN_CONFIG]
    if (raw.isNullOrBlank()) {
      PresetVault.ORBITAL_SOLAR.config
    } else {
      runCatching { json.decodeFromString<DesignStudioConfig>(raw) }
        .getOrElse { PresetVault.ORBITAL_SOLAR.config }
    }
  }

  val savedPresets: Flow<List<DesignPreset>> = preferencesFlow.map { prefs ->
    val raw = prefs[KEY_SAVED_PRESETS]
    if (raw.isNullOrBlank()) {
      emptyList()
    } else {
      runCatching { json.decodeFromString<List<DesignPreset>>(raw) }
        .getOrElse { emptyList() }
    }
  }

  val favoriteTrackIds: Flow<Set<Long>> = preferencesFlow.map { prefs ->
    val raw = prefs[KEY_FAVORITE_IDS]
    if (raw.isNullOrBlank()) {
      emptySet()
    } else {
      runCatching { json.decodeFromString<Set<Long>>(raw) }
        .getOrElse { emptySet() }
    }
  }

  val playlists: Flow<List<Playlist>> = preferencesFlow.map { prefs ->
    val raw = prefs[KEY_PLAYLISTS]
    if (raw.isNullOrBlank()) {
      emptyList()
    } else {
      runCatching { json.decodeFromString<List<Playlist>>(raw) }
        .getOrElse { emptyList() }
    }
  }

  val recentTrackIds: Flow<List<Long>> = preferencesFlow.map { prefs ->
    val raw = prefs[KEY_RECENT_IDS]
    if (raw.isNullOrBlank()) {
      emptyList()
    } else {
      runCatching { json.decodeFromString<List<Long>>(raw) }
        .getOrElse { emptyList() }
    }
  }

  val playCounts: Flow<Map<Long, Int>> = preferencesFlow.map { prefs ->
    val raw = prefs[KEY_PLAY_COUNTS]
    if (raw.isNullOrBlank()) {
      emptyMap()
    } else {
      runCatching { json.decodeFromString<Map<Long, Int>>(raw) }
        .getOrElse { emptyMap() }
    }
  }

  val backendBaseUrl: Flow<String> = preferencesFlow.map { prefs ->
    prefs[KEY_BACKEND_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_BACKEND_URL
  }

  val deviceSyncId: Flow<String> = preferencesFlow.map { prefs ->
    prefs[KEY_DEVICE_SYNC_ID]?.takeIf { it.isNotBlank() } ?: DEFAULT_SYNC_ID
  }

  val autoPlayNext: Flow<Boolean> = preferencesFlow.map { prefs ->
    prefs[KEY_AUTO_PLAY_NEXT] ?: true
  }

  suspend fun getCurrentFavorites(): Set<Long> = favoriteTrackIds.first()

  suspend fun getCurrentDesignConfig(): DesignStudioConfig = designConfig.first()

  suspend fun getCurrentRecentTrackIds(): List<Long> = recentTrackIds.first()

  suspend fun getCurrentAutoPlayNext(): Boolean = autoPlayNext.first()

  suspend fun updateDesignConfig(config: DesignStudioConfig) {
    context.highFestDataStore.edit { prefs ->
      prefs[KEY_DESIGN_CONFIG] = json.encodeToString(config)
    }
    notifyWidgetSync()
  }

  suspend fun saveCustomPreset(name: String, config: DesignStudioConfig) {
    val cleanName = name.trim().ifBlank { "Custom Forge" }
    val presetId = "custom_${UUID.randomUUID()}"
    val presetConfig = config.copy(presetId = presetId, presetName = cleanName)
    val newPreset = DesignPreset(
      id = presetId,
      name = cleanName,
      eraTag = "CUSTOM",
      description = "User forged 2050/2090 skin",
      config = presetConfig
    )
    context.highFestDataStore.edit { prefs ->
      val current = decodeList<DesignPreset>(prefs[KEY_SAVED_PRESETS])
      prefs[KEY_SAVED_PRESETS] = json.encodeToString(current + newPreset)
      prefs[KEY_DESIGN_CONFIG] = json.encodeToString(presetConfig)
    }
    notifyWidgetSync()
  }

  suspend fun deleteCustomPreset(presetId: String) {
    context.highFestDataStore.edit { prefs ->
      val current = decodeList<DesignPreset>(prefs[KEY_SAVED_PRESETS])
      prefs[KEY_SAVED_PRESETS] = json.encodeToString(current.filterNot { it.id == presetId })
    }
  }

  suspend fun resetDesignConfig() {
    updateDesignConfig(PresetVault.ORBITAL_SOLAR.config)
  }

  suspend fun toggleFavorite(trackId: Long) {
    context.highFestDataStore.edit { prefs ->
      val current = decodeSet<Long>(prefs[KEY_FAVORITE_IDS])
      val updated = if (trackId in current) current - trackId else current + trackId
      prefs[KEY_FAVORITE_IDS] = json.encodeToString(updated)
    }
    notifyWidgetSync()
  }

  suspend fun createPlaylist(name: String, initialTrackId: Long? = null) {
    val cleanName = name.trim().ifBlank { "Untitled Mix" }
    val playlist = Playlist(
      id = UUID.randomUUID().toString(),
      name = cleanName,
      trackIds = listOfNotNull(initialTrackId),
      createdAtMs = System.currentTimeMillis()
    )
    context.highFestDataStore.edit { prefs ->
      val current = decodeList<Playlist>(prefs[KEY_PLAYLISTS])
      prefs[KEY_PLAYLISTS] = json.encodeToString(current + playlist)
    }
  }

  suspend fun deletePlaylist(playlistId: String) {
    context.highFestDataStore.edit { prefs ->
      val current = decodeList<Playlist>(prefs[KEY_PLAYLISTS])
      prefs[KEY_PLAYLISTS] = json.encodeToString(current.filterNot { it.id == playlistId })
    }
  }

  suspend fun renamePlaylist(playlistId: String, newName: String) {
    val cleanName = newName.trim()
    if (cleanName.isEmpty()) return
    context.highFestDataStore.edit { prefs ->
      val current = decodeList<Playlist>(prefs[KEY_PLAYLISTS])
      val updated = current.map { playlist ->
        if (playlist.id == playlistId) playlist.copy(name = cleanName) else playlist
      }
      prefs[KEY_PLAYLISTS] = json.encodeToString(updated)
    }
  }

  suspend fun addTrackToPlaylist(playlistId: String, trackId: Long) {
    context.highFestDataStore.edit { prefs ->
      val current = decodeList<Playlist>(prefs[KEY_PLAYLISTS])
      val updated = current.map { playlist ->
        if (playlist.id == playlistId && trackId !in playlist.trackIds) {
          playlist.copy(trackIds = playlist.trackIds + trackId)
        } else {
          playlist
        }
      }
      prefs[KEY_PLAYLISTS] = json.encodeToString(updated)
    }
  }

  suspend fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
    context.highFestDataStore.edit { prefs ->
      val current = decodeList<Playlist>(prefs[KEY_PLAYLISTS])
      val updated = current.map { playlist ->
        if (playlist.id == playlistId) {
          playlist.copy(trackIds = playlist.trackIds.filterNot { it == trackId })
        } else {
          playlist
        }
      }
      prefs[KEY_PLAYLISTS] = json.encodeToString(updated)
    }
  }

  suspend fun recordTrackPlayed(trackId: Long) {
    context.highFestDataStore.edit { prefs ->
      val recent = decodeList<Long>(prefs[KEY_RECENT_IDS])
      val updatedRecent = (listOf(trackId) + recent.filterNot { it == trackId }).take(MAX_RECENT_TRACKS)
      prefs[KEY_RECENT_IDS] = json.encodeToString(updatedRecent)

      val counts = decodeMap<Long, Int>(prefs[KEY_PLAY_COUNTS]).toMutableMap()
      counts[trackId] = (counts[trackId] ?: 0) + 1
      prefs[KEY_PLAY_COUNTS] = json.encodeToString(counts)
    }
    notifyWidgetSync()
  }

  suspend fun updateBackendBaseUrl(url: String) {
    val clean = url.trim().ifBlank { DEFAULT_BACKEND_URL }
    context.highFestDataStore.edit { prefs ->
      prefs[KEY_BACKEND_URL] = clean
    }
  }

  suspend fun setAutoPlayNext(enabled: Boolean) {
    context.highFestDataStore.edit { prefs ->
      prefs[KEY_AUTO_PLAY_NEXT] = enabled
    }
    notifyWidgetSync()
  }

  suspend fun mergeCloudPresets(cloudPresets: List<DesignPreset>) {
    if (cloudPresets.isEmpty()) return
    context.highFestDataStore.edit { prefs ->
      val existing = decodeList<DesignPreset>(prefs[KEY_SAVED_PRESETS])
      val byId = existing.associateBy { it.id }.toMutableMap()
      cloudPresets.forEach { preset -> byId[preset.id] = preset }
      prefs[KEY_SAVED_PRESETS] = json.encodeToString(byId.values.toList())
    }
  }

  suspend fun mergeCloudPlaylists(cloudPlaylists: List<Playlist>) {
    if (cloudPlaylists.isEmpty()) return
    context.highFestDataStore.edit { prefs ->
      val existing = decodeList<Playlist>(prefs[KEY_PLAYLISTS])
      val byId = existing.associateBy { it.id }.toMutableMap()
      cloudPlaylists.forEach { playlist -> byId[playlist.id] = playlist }
      prefs[KEY_PLAYLISTS] = json.encodeToString(byId.values.toList())
    }
  }

  private fun notifyWidgetSync() {
    onWidgetSyncRequested?.invoke(context.applicationContext ?: context)
  }

  private inline fun <reified T> decodeList(raw: String?): List<T> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { json.decodeFromString<List<T>>(raw) }.getOrElse { emptyList() }
  }

  private inline fun <reified T> decodeSet(raw: String?): Set<T> {
    if (raw.isNullOrBlank()) return emptySet()
    return runCatching { json.decodeFromString<Set<T>>(raw) }.getOrElse { emptySet() }
  }

  private inline fun <reified K, reified V> decodeMap(raw: String?): Map<K, V> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching { json.decodeFromString<Map<K, V>>(raw) }.getOrElse { emptyMap() }
  }

  companion object {
    @Volatile
    var onWidgetSyncRequested: ((Context) -> Unit)? = null

    private const val MAX_RECENT_TRACKS = 50
    const val DEFAULT_BACKEND_URL = "http://10.0.2.2:4000"
    private const val DEFAULT_SYNC_ID = "highfest-android-primary"
    private val KEY_DESIGN_CONFIG = stringPreferencesKey("design_config")
    private val KEY_SAVED_PRESETS = stringPreferencesKey("saved_presets")
    private val KEY_FAVORITE_IDS = stringPreferencesKey("favorite_track_ids")
    private val KEY_PLAYLISTS = stringPreferencesKey("playlists")
    private val KEY_RECENT_IDS = stringPreferencesKey("recent_track_ids")
    private val KEY_PLAY_COUNTS = stringPreferencesKey("play_counts")
    private val KEY_BACKEND_URL = stringPreferencesKey("backend_base_url")
    private val KEY_DEVICE_SYNC_ID = stringPreferencesKey("device_sync_id")
    private val KEY_AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
  }
}
