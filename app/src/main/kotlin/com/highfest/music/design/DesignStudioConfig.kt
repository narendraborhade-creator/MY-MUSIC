package com.highfest.music.design

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

@Serializable
enum class VisualizerStyle(val displayName: String, val subtitle: String) {
  PLASMA_WAVE("Plasma Wave", "2090 harmonic energy ribbons"),
  QUANTUM_ORB("Quantum Orb", "Gravitational halo & pulse rings"),
  SOLAR_ROTARY("Solar Rotary", "2050 anodized titanium filament dial"),
  TACTICAL_BARS("Tactical Bars", "Cybernetic peak-hold spectrum")
}

@Serializable
enum class FontStyleOption(val displayName: String) {
  ORBITAL_SANS("Orbital Sans"),
  TELEMETRY_MONO("Telemetry Mono"),
  SOLAR_GEOMETRIC("Solar Geometric"),
  EDITORIAL_WIDE("Editorial Wide")
}

@Serializable
enum class DockStyle(val displayName: String) {
  FLOATING_CAPSULE("Floating Capsule"),
  ORBITAL_BAR("Orbital Bar"),
  MINIMAL_PILL("Minimal Pill")
}

@Serializable
enum class NowPlayingModule(val displayName: String, val description: String) {
  HEADER_TELEMETRY("Telemetry Header", "Codec, sample rate, active preset & close trigger"),
  HOLO_ARTWORK("Holo Artwork Stage", "3D-framed album core with reactive aura"),
  TRACK_IDENTITY("Track Identity", "Kinetic title, artist, album & favorite trigger"),
  SPECTRUM_STAGE("Visualizer & Scrubber", "Live audio-reactive visualizer + seek timeline"),
  TRANSPORT_CORE("Quantum Transport", "Play/pause core, skip, shuffle & repeat controls"),
  QUICK_TELEMETRY_DECK("Utility Deck", "Queue, 5-band Equalizer, Sleep Timer & Track Info")
}

@Serializable
data class DesignStudioConfig(
  val presetId: String = PresetVault.ORBITAL_SOLAR.id,
  val presetName: String = PresetVault.ORBITAL_SOLAR.name,
  val backgroundHex: Long = 0xFF07090FL,
  val surfaceHex: Long = 0xFF121723L,
  val primaryAccentHex: Long = 0xFF00F0FFL,
  val secondaryAccentHex: Long = 0xFFFF7A3DL,
  val tertiaryAccentHex: Long = 0xFFA855F7L,
  val textPrimaryHex: Long = 0xFFF3F7FFL,
  val textSecondaryHex: Long = 0xFF9AA8C7L,
  val glassOpacity: Float = 0.58f,
  val glowIntensity: Float = 1.0f,
  val titaniumBezelStrength: Float = 0.72f,
  val scanlineOverlay: Boolean = true,
  val cornerRadiusDp: Int = 22,
  val fontStyle: FontStyleOption = FontStyleOption.ORBITAL_SANS,
  val compactDensity: Boolean = false,
  val visualizerStyle: VisualizerStyle = VisualizerStyle.SOLAR_ROTARY,
  val dockStyle: DockStyle = DockStyle.FLOATING_CAPSULE,
  val moduleOrder: List<NowPlayingModule> = NowPlayingModule.entries,
  val hiddenModules: Set<NowPlayingModule> = emptySet(),
  val adaptiveAlbumGlow: Boolean = true,
  val backgroundMotionSpeed: Float = 1.0f
) {
  val backgroundColor: Color get() = Color(backgroundHex)
  val surfaceColor: Color get() = Color(surfaceHex)
  val primaryAccent: Color get() = Color(primaryAccentHex)
  val secondaryAccent: Color get() = Color(secondaryAccentHex)
  val tertiaryAccent: Color get() = Color(tertiaryAccentHex)
  val textPrimary: Color get() = Color(textPrimaryHex)
  val textSecondary: Color get() = Color(textSecondaryHex)

  val visibleModules: List<NowPlayingModule>
    get() = moduleOrder.filter { it !in hiddenModules }
      .ifEmpty { listOf(NowPlayingModule.HOLO_ARTWORK, NowPlayingModule.TRANSPORT_CORE) }

  fun moveModule(module: NowPlayingModule, delta: Int): DesignStudioConfig {
    val current = moduleOrder.toMutableList()
    val index = current.indexOf(module)
    if (index == -1) return this
    val target = (index + delta).coerceIn(0, current.lastIndex)
    if (target == index) return this
    current.removeAt(index)
    current.add(target, module)
    return copy(presetId = "custom", presetName = "Custom Forge", moduleOrder = current)
  }

  fun toggleModuleVisibility(module: NowPlayingModule): DesignStudioConfig {
    val updated = if (module in hiddenModules) {
      hiddenModules - module
    } else {
      // Keep at least transport or artwork visible so user cannot lock out controls.
      if (visibleModules.size <= 1) hiddenModules else hiddenModules + module
    }
    return copy(presetId = "custom", presetName = "Custom Forge", hiddenModules = updated)
  }
}

@Serializable
data class DesignPreset(
  val id: String,
  val name: String,
  val eraTag: String,
  val description: String,
  val config: DesignStudioConfig
)

object PresetVault {
  val ORBITAL_SOLAR = DesignPreset(
    id = "orbital_solar",
    name = "High FEST Fusion",
    eraTag = "2050 × 2090",
    description = "Obsidian glass & neon cyan merged with anodized solar-copper titanium",
    config = DesignStudioConfig(
      presetId = "orbital_solar",
      presetName = "High FEST Fusion",
      backgroundHex = 0xFF07090FL,
      surfaceHex = 0xFF121723L,
      primaryAccentHex = 0xFF00F0FFL,
      secondaryAccentHex = 0xFFFF7A3DL,
      tertiaryAccentHex = 0xFFA855F7L,
      glassOpacity = 0.58f,
      glowIntensity = 1.0f,
      titaniumBezelStrength = 0.78f,
      scanlineOverlay = true,
      cornerRadiusDp = 22,
      fontStyle = FontStyleOption.ORBITAL_SANS,
      visualizerStyle = VisualizerStyle.SOLAR_ROTARY,
      dockStyle = DockStyle.FLOATING_CAPSULE
    )
  )

  val ORBITAL_GLASS_2090 = DesignPreset(
    id = "orbital_glass",
    name = "Orbital Glass",
    eraTag = "2090",
    description = "Deep space obsidian with plasma cyan/violet biometric halos",
    config = DesignStudioConfig(
      presetId = "orbital_glass",
      presetName = "Orbital Glass",
      backgroundHex = 0xFF050711L,
      surfaceHex = 0xFF0F1629L,
      primaryAccentHex = 0xFF22D3EEL,
      secondaryAccentHex = 0xFFA855F7L,
      tertiaryAccentHex = 0xFF38BDF8L,
      glassOpacity = 0.45f,
      glowIntensity = 1.25f,
      titaniumBezelStrength = 0.45f,
      scanlineOverlay = true,
      cornerRadiusDp = 26,
      fontStyle = FontStyleOption.ORBITAL_SANS,
      visualizerStyle = VisualizerStyle.QUANTUM_ORB,
      dockStyle = DockStyle.FLOATING_CAPSULE
    )
  )

  val SOLAR_SYNTH_2050 = DesignPreset(
    id = "solar_synth",
    name = "Solar-Synth Titanium",
    eraTag = "2050",
    description = "Warm brushed titanium bezels with glowing copper & amber OLED filaments",
    config = DesignStudioConfig(
      presetId = "solar_synth",
      presetName = "Solar-Synth Titanium",
      backgroundHex = 0xFF0E0B0AL,
      surfaceHex = 0xFF1D1714L,
      primaryAccentHex = 0xFFFF7A3DL,
      secondaryAccentHex = 0xFFFFB020L,
      tertiaryAccentHex = 0xFFFF3D71L,
      textPrimaryHex = 0xFFFFF6EDL,
      textSecondaryHex = 0xFFC7B2A3L,
      glassOpacity = 0.68f,
      glowIntensity = 0.95f,
      titaniumBezelStrength = 0.95f,
      scanlineOverlay = false,
      cornerRadiusDp = 16,
      fontStyle = FontStyleOption.SOLAR_GEOMETRIC,
      visualizerStyle = VisualizerStyle.SOLAR_ROTARY,
      dockStyle = DockStyle.ORBITAL_BAR
    )
  )

  val CYBER_TELEMETRY = DesignPreset(
    id = "cyber_telemetry",
    name = "Cyber Telemetry",
    eraTag = "2050 HUD",
    description = "Tactical grid geometry, emerald/amber scopes & monospace readouts",
    config = DesignStudioConfig(
      presetId = "cyber_telemetry",
      presetName = "Cyber Telemetry",
      backgroundHex = 0xFF040806L,
      surfaceHex = 0xFF0C1510L,
      primaryAccentHex = 0xFF10FF88L,
      secondaryAccentHex = 0xFFFFB020L,
      tertiaryAccentHex = 0xFF00E5FFL,
      textPrimaryHex = 0xFFE6FFF2L,
      textSecondaryHex = 0xFF83B39AL,
      glassOpacity = 0.72f,
      glowIntensity = 0.85f,
      titaniumBezelStrength = 0.88f,
      scanlineOverlay = true,
      cornerRadiusDp = 6,
      fontStyle = FontStyleOption.TELEMETRY_MONO,
      visualizerStyle = VisualizerStyle.TACTICAL_BARS,
      dockStyle = DockStyle.ORBITAL_BAR
    )
  )

  val LIQUID_HOLO = DesignPreset(
    id = "liquid_holo",
    name = "Liquid Holo",
    eraTag = "2090",
    description = "Iridescent spatial gradients, ultra-round pills & floating plasma waves",
    config = DesignStudioConfig(
      presetId = "liquid_holo",
      presetName = "Liquid Holo",
      backgroundHex = 0xFF090614L,
      surfaceHex = 0xFF17112BL,
      primaryAccentHex = 0xFFE879F9L,
      secondaryAccentHex = 0xFF38BDF8L,
      tertiaryAccentHex = 0xFF34D399L,
      textPrimaryHex = 0xFFFAF5FFL,
      textSecondaryHex = 0xFFBBAAD8L,
      glassOpacity = 0.38f,
      glowIntensity = 1.35f,
      titaniumBezelStrength = 0.30f,
      scanlineOverlay = false,
      cornerRadiusDp = 30,
      fontStyle = FontStyleOption.EDITORIAL_WIDE,
      visualizerStyle = VisualizerStyle.PLASMA_WAVE,
      dockStyle = DockStyle.MINIMAL_PILL
    )
  )

  val builtInPresets: List<DesignPreset> = listOf(
    ORBITAL_SOLAR,
    ORBITAL_GLASS_2090,
    SOLAR_SYNTH_2050,
    CYBER_TELEMETRY,
    LIQUID_HOLO
  )
}
