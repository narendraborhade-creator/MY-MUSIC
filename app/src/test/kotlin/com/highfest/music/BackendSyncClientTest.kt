package com.highfest.music

import com.highfest.music.data.BackendSyncClient
import com.highfest.music.data.Playlist
import com.highfest.music.data.Track
import com.highfest.music.design.DesignPreset
import com.highfest.music.design.PresetVault
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendSyncClientTest {

  @Test
  fun checkHealthUploadAndFetchPresets_roundTripsOverHttp() = runTest {
    var storedPresetBody = ""
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/health") { exchange ->
      val bytes = """{"status":"ok","backend":"mongodb-atlas"}""".toByteArray()
      exchange.sendResponseHeaders(200, bytes.size.toLong())
      exchange.responseBody.use { it.write(bytes) }
    }
    server.createContext("/api/presets") { exchange ->
      if (exchange.requestMethod == "POST") {
        storedPresetBody = exchange.requestBody.bufferedReader().readText()
        val bytes = """{"preset":$storedPresetBody}""".toByteArray()
        exchange.sendResponseHeaders(201, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
      } else {
        val bytes = """{"presets":[$storedPresetBody]}""".toByteArray()
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
      }
    }
    server.createContext("/api/playlists/pl-42") { exchange ->
      val bytes = """{"playlist":{"id":"pl-42"}}""".toByteArray()
      exchange.sendResponseHeaders(200, bytes.size.toLong())
      exchange.responseBody.use { it.write(bytes) }
    }
    server.start()

    try {
      val baseUrl = "http://127.0.0.1:${server.address.port}"
      val client = BackendSyncClient()

      val health = client.checkHealth(baseUrl)
      assertTrue(health.isSuccess)
      assertEquals("OK (mongodb-atlas)", health.getOrThrow())

      val preset = DesignPreset(
        id = "solar-sync-1",
        name = "Solar Sync",
        eraTag = "2050",
        description = "Cloud test",
        config = PresetVault.SOLAR_SYNTH_2050.config
      )
      val upload = client.uploadPreset(baseUrl, "device-1", preset)
      assertTrue(upload.isSuccess)

      val fetched = client.fetchPresets(baseUrl, "device-1")
      assertTrue(fetched.isSuccess)
      assertEquals(1, fetched.getOrThrow().size)
      assertEquals("Solar Sync", fetched.getOrThrow().first().name)

      val track = Track(
        id = 7L,
        title = "Titanium Dawn",
        artist = "Solaris",
        album = "2050",
        albumId = 1L,
        durationMs = 180_000L,
        contentUri = "content://media/7",
        folderName = "Download",
        folderPath = "/sdcard/Download",
        mimeType = "audio/flac",
        dateAddedSec = 100L,
        sizeBytes = 1024L
      )
      val syncPlaylists = client.syncPlaylists(
        baseUrl = baseUrl,
        userId = "device-1",
        playlists = listOf(Playlist(id = "pl-42", name = "Evening Drive", trackIds = listOf(7L))),
        tracksById = mapOf(7L to track)
      )
      assertTrue(syncPlaylists.isSuccess)
      assertEquals(1, syncPlaylists.getOrThrow())
    } finally {
      server.stop(0)
    }
  }
}
