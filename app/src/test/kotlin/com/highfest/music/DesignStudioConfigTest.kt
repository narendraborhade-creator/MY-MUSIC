package com.highfest.music

import com.highfest.music.design.DesignPreset
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.DockStyle
import com.highfest.music.design.FontStyleOption
import com.highfest.music.design.NowPlayingModule
import com.highfest.music.design.PresetVault
import com.highfest.music.design.VisualizerStyle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignStudioConfigTest {

  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun configSerialization_roundTripPreservesAllFields() {
    val original = DesignStudioConfig(
      presetId = "custom_forge_99",
      presetName = "Nebula Copper",
      backgroundHex = 0xFF0A0B10L,
      surfaceHex = 0xFF1A1F2EL,
      primaryAccentHex = 0xFFFF6B35L,
      secondaryAccentHex = 0xFF00E5FFL,
      tertiaryAccentHex = 0xFFC084FCL,
      textPrimaryHex = 0xFFFFFFFFL,
      textSecondaryHex = 0xFFA1B2C3L,
      glassOpacity = 0.42f,
      glowIntensity = 1.4f,
      titaniumBezelStrength = 0.85f,
      scanlineOverlay = false,
      cornerRadiusDp = 18,
      fontStyle = FontStyleOption.TELEMETRY_MONO,
      compactDensity = true,
      visualizerStyle = VisualizerStyle.PLASMA_WAVE,
      dockStyle = DockStyle.MINIMAL_PILL,
      moduleOrder = listOf(
        NowPlayingModule.HEADER_TELEMETRY,
        NowPlayingModule.SPECTRUM_STAGE,
        NowPlayingModule.HOLO_ARTWORK,
        NowPlayingModule.TRACK_IDENTITY,
        NowPlayingModule.TRANSPORT_CORE,
        NowPlayingModule.QUICK_TELEMETRY_DECK
      ),
      hiddenModules = setOf(NowPlayingModule.QUICK_TELEMETRY_DECK),
      adaptiveAlbumGlow = false,
      backgroundMotionSpeed = 1.5f
    )

    val encoded = json.encodeToString(original)
    val decoded = json.decodeFromString<DesignStudioConfig>(encoded)

    assertEquals(original, decoded)
  }

  @Test
  fun presetSerialization_ignoresUnknownKeysGracefully() {
    val rawJson = """
      {
        "id": "custom_1",
        "name": "Orbital Test",
        "eraTag": "2090",
        "description": "Test preset",
        "futureUnusedField": true,
        "config": {
          "presetId": "custom_1",
          "presetName": "Orbital Test",
          "visualizerStyle": "QUANTUM_ORB",
          "unknownNestedFlag": 42
        }
      }
    """.trimIndent()

    val preset = json.decodeFromString<DesignPreset>(rawJson)
    assertEquals("custom_1", preset.id)
    assertEquals("Orbital Test", preset.name)
    assertEquals(VisualizerStyle.QUANTUM_ORB, preset.config.visualizerStyle)
  }

  @Test
  fun moveModule_reordersWithinBoundsAndMarksCustom() {
    val base = PresetVault.ORBITAL_SOLAR.config
    val movedUp = base.moveModule(NowPlayingModule.SPECTRUM_STAGE, -1)

    assertEquals("custom", movedUp.presetId)
    assertEquals("Custom Forge", movedUp.presetName)
    assertEquals(
      NowPlayingModule.SPECTRUM_STAGE,
      movedUp.moduleOrder[2]
    )
    assertEquals(
      NowPlayingModule.TRACK_IDENTITY,
      movedUp.moduleOrder[3]
    )

    // Boundary clamp: moving first element further up should be a no-op
    val atTop = base.moveModule(base.moduleOrder.first(), -1)
    assertEquals(base, atTop)

    // Boundary clamp: moving last element further down should be a no-op
    val atBottom = base.moveModule(base.moduleOrder.last(), 1)
    assertEquals(base, atBottom)
  }

  @Test
  fun toggleModuleVisibility_preventsHidingAllModules() {
    var config = DesignStudioConfig()
    val allModules = NowPlayingModule.entries

    // Hide all but one module
    for (module in allModules.dropLast(1)) {
      config = config.toggleModuleVisibility(module)
    }

    assertEquals(1, config.visibleModules.size)
    val lastRemaining = config.visibleModules.single()

    // Attempting to hide the last remaining visible module must be blocked
    val afterBlockedToggle = config.toggleModuleVisibility(lastRemaining)
    assertEquals(1, afterBlockedToggle.visibleModules.size)
    assertTrue(lastRemaining in afterBlockedToggle.visibleModules)

    // Re-enabling a hidden module succeeds
    val restored = afterBlockedToggle.toggleModuleVisibility(allModules.first())
    assertEquals(2, restored.visibleModules.size)
    assertFalse(allModules.first() in restored.hiddenModules)
  }

  @Test
  fun visibleModules_fallbackWhenManuallyConstructedAllHidden() {
    val brokenConfig = DesignStudioConfig(
      hiddenModules = NowPlayingModule.entries.toSet()
    )

    assertEquals(
      listOf(NowPlayingModule.HOLO_ARTWORK, NowPlayingModule.TRANSPORT_CORE),
      brokenConfig.visibleModules
    )
  }

  @Test
  fun presetVault_containsFiveUniqueBuiltInPresets() {
    val presets = PresetVault.builtInPresets
    assertEquals(5, presets.size)
    assertEquals(5, presets.map { it.id }.distinct().size)
  }
}
