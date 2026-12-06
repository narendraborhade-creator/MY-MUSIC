package com.highfest.music.ui.studio

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.highfest.music.design.DesignPreset
import com.highfest.music.design.DesignStudioConfig
import com.highfest.music.design.DockStyle
import com.highfest.music.design.FontStyleOption
import com.highfest.music.design.NowPlayingModule
import com.highfest.music.design.PresetVault
import com.highfest.music.design.VisualizerStyle
import com.highfest.music.ui.components.AudioVisualizerStage
import com.highfest.music.ui.components.MiniWaveformBar
import com.highfest.music.ui.theme.FuturisticBackdrop
import com.highfest.music.ui.theme.HighFestDynamicTheme
import com.highfest.music.ui.theme.HudSectionHeader
import com.highfest.music.ui.theme.TitaniumGlassCard
import java.util.Locale
import kotlin.math.roundToInt

private enum class ColorChannel(val label: String) {
  BACKGROUND("Background"),
  PRIMARY("Primary Glow"),
  SECONDARY("Secondary Titanium")
}

private val BackgroundSwatches = listOf(
  0xFF07090FL,
  0xFF050711L,
  0xFF0E0B0AL,
  0xFF040806L,
  0xFF090614L,
  0xFF0B1018L
)

private val PrimarySwatches = listOf(
  0xFF00F0FFL,
  0xFF22D3EEL,
  0xFFFF7A3DL,
  0xFF10FF88L,
  0xFFE879F9L,
  0xFF38BDF8L
)

private val SecondarySwatches = listOf(
  0xFFFF7A3DL,
  0xFFA855F7L,
  0xFFFFB020L,
  0xFF38BDF8L,
  0xFF34D399L,
  0xFFFF3D71L
)

@Composable
fun DesignStudioScreen(
  config: DesignStudioConfig,
  savedPresets: List<DesignPreset>,
  onUpdateConfig: (DesignStudioConfig) -> Unit,
  onSavePreset: (String) -> Unit,
  onDeletePreset: (String) -> Unit,
  onResetDefault: () -> Unit,
  modifier: Modifier = Modifier,
  backendUrl: String = "http://10.0.2.2:4000",
  cloudSyncStatus: String = "Ready",
  isCloudSyncing: Boolean = false,
  onUpdateBackendUrl: (String) -> Unit = {},
  onPingBackend: () -> Unit = {},
  onPushPresetToCloud: () -> Unit = {},
  onPullPresetsFromCloud: () -> Unit = {},
  onBackupPlaylistsToCloud: () -> Unit = {},
  onRestorePlaylistsFromCloud: () -> Unit = {}
) {
  var previewPlaying by remember { mutableStateOf(true) }
  var previewProgress by remember { mutableFloatStateOf(0.42f) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var presetDraftName by remember { mutableStateOf("") }
  var activeColorChannel by remember { mutableStateOf(ColorChannel.PRIMARY) }

  val sectionSpacing = if (config.compactDensity) 12.dp else 18.dp
  val cardPadding = if (config.compactDensity) 12.dp else 16.dp
  val previewSpectrum = remember {
    listOf(
      0.32f, 0.56f, 0.74f, 0.62f, 0.88f, 0.94f, 0.70f, 0.52f,
      0.66f, 0.84f, 0.78f, 0.45f, 0.58f, 0.72f, 0.64f, 0.40f,
      0.50f, 0.68f, 0.80f, 0.61f, 0.48f, 0.36f, 0.44f, 0.28f
    )
  }

  val updateCustom: (DesignStudioConfig.() -> DesignStudioConfig) -> Unit = { transform ->
    onUpdateConfig(
      config.transform().copy(
        presetId = "custom",
        presetName = "Custom Forge"
      )
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
    verticalArrangement = Arrangement.spacedBy(sectionSpacing)
  ) {
    // 1. Live Interactive Mini-Preview Card
    item(key = "mini_preview") {
      StudioLivePreviewCard(
        config = config,
        isPlaying = previewPlaying,
        progressFraction = previewProgress,
        spectrumLevels = previewSpectrum,
        onTogglePlay = { previewPlaying = !previewPlaying },
        onSeekFraction = { previewProgress = it }
      )
    }

    // 2. Preset Vault Strip + Save / Reset
    item(key = "preset_vault") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HudSectionHeader(
          title = "Preset Vault",
          config = config,
          badge = config.presetName,
          actionLabel = "Reset",
          onAction = onResetDefault
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            onClick = {
              presetDraftName = ""
              showSaveDialog = true
            },
            shape = RoundedCornerShape(config.cornerRadiusDp.dp),
            color = config.primaryAccent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, config.primaryAccent.copy(alpha = 0.55f))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = "Save preset",
                tint = config.primaryAccent,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = "Save Current",
                style = MaterialTheme.typography.labelLarge,
                color = config.primaryAccent
              )
            }
          }

          Surface(
            onClick = onResetDefault,
            shape = RoundedCornerShape(config.cornerRadiusDp.dp),
            color = config.surfaceColor.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, config.textSecondary.copy(alpha = 0.30f))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reset default",
                tint = config.textSecondary,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = "Defaults",
                style = MaterialTheme.typography.labelLarge,
                color = config.textSecondary
              )
            }
          }
        }

        val allPresets = remember(savedPresets) {
          val builtInIds = PresetVault.builtInPresets.map { it.id }.toSet()
          PresetVault.builtInPresets + savedPresets.filterNot { it.id in builtInIds }
        }
        val builtInIds = remember { PresetVault.builtInPresets.map { it.id }.toSet() }

        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          items(allPresets, key = { it.id }) { preset ->
            val isSelected = config.presetId == preset.id
            val isCustomSaved = preset.id !in builtInIds
            PresetCardItem(
              preset = preset,
              selected = isSelected,
              canDelete = isCustomSaved,
              config = config,
              onSelect = { onUpdateConfig(preset.config) },
              onDelete = { onDeletePreset(preset.id) }
            )
          }
        }
      }
    }

    // 3. Color & Material Forge
    item(key = "color_material_forge") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HudSectionHeader(
          title = "Color & Material Forge",
          config = config,
          badge = activeColorChannel.label
        )
        TitaniumGlassCard(config = config) {
          Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            // Channel tabs
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              ColorChannel.entries.forEach { channel ->
                val selected = channel == activeColorChannel
                val previewColor = when (channel) {
                  ColorChannel.BACKGROUND -> config.backgroundColor
                  ColorChannel.PRIMARY -> config.primaryAccent
                  ColorChannel.SECONDARY -> config.secondaryAccent
                }
                Surface(
                  onClick = { activeColorChannel = channel },
                  modifier = Modifier.weight(1f),
                  shape = RoundedCornerShape(12.dp),
                  color = if (selected) {
                    config.primaryAccent.copy(alpha = 0.16f)
                  } else {
                    config.backgroundColor.copy(alpha = 0.48f)
                  },
                  border = BorderStroke(
                    width = if (selected) 1.2.dp else 0.8.dp,
                    color = if (selected) config.primaryAccent else config.textSecondary.copy(alpha = 0.25f)
                  )
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Box(
                      modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    )
                    Text(
                      text = when (channel) {
                        ColorChannel.BACKGROUND -> "BG"
                        ColorChannel.PRIMARY -> "Primary"
                        ColorChannel.SECONDARY -> "Titanium"
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = if (selected) config.textPrimary else config.textSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }

            // Swatches + Hue / RGB sliders for the active channel
            val activeHex = when (activeColorChannel) {
              ColorChannel.BACKGROUND -> config.backgroundHex
              ColorChannel.PRIMARY -> config.primaryAccentHex
              ColorChannel.SECONDARY -> config.secondaryAccentHex
            }
            val activeSwatches = when (activeColorChannel) {
              ColorChannel.BACKGROUND -> BackgroundSwatches
              ColorChannel.PRIMARY -> PrimarySwatches
              ColorChannel.SECONDARY -> SecondarySwatches
            }

            val applyChannelHex: (Long) -> Unit = { newHex ->
              updateCustom {
                when (activeColorChannel) {
                  ColorChannel.BACKGROUND -> copy(
                    backgroundHex = newHex,
                    surfaceHex = deriveSurfaceHex(newHex)
                  )

                  ColorChannel.PRIMARY -> copy(primaryAccentHex = newHex)
                  ColorChannel.SECONDARY -> copy(secondaryAccentHex = newHex)
                }
              }
            }

            ColorChannelEditor(
              currentHex = activeHex,
              swatches = activeSwatches,
              config = config,
              onHexChanged = applyChannelHex
            )

            // Material Sliders
            StudioSliderRow(
              label = "Glass Opacity",
              valueText = "${(config.glassOpacity * 100).roundToInt()}%",
              value = config.glassOpacity,
              valueRange = 0.20f..0.92f,
              config = config,
              onValueChange = { value -> updateCustom { copy(glassOpacity = value) } }
            )
            StudioSliderRow(
              label = "Glow Intensity",
              valueText = "${(config.glowIntensity * 100).roundToInt()}%",
              value = config.glowIntensity,
              valueRange = 0.20f..1.80f,
              config = config,
              onValueChange = { value -> updateCustom { copy(glowIntensity = value) } }
            )
            StudioSliderRow(
              label = "Titanium Bezel",
              valueText = "${(config.titaniumBezelStrength * 100).roundToInt()}%",
              value = config.titaniumBezelStrength,
              valueRange = 0.0f..1.0f,
              config = config,
              onValueChange = { value -> updateCustom { copy(titaniumBezelStrength = value) } }
            )
            StudioSliderRow(
              label = "Motion Speed",
              valueText = String.format(Locale.US, "%.1fx", config.backgroundMotionSpeed),
              value = config.backgroundMotionSpeed,
              valueRange = 0.0f..2.0f,
              config = config,
              onValueChange = { value -> updateCustom { copy(backgroundMotionSpeed = value) } }
            )

            // Material Toggles
            StudioToggleRow(
              title = "HUD Scanline & Grid Overlay",
              subtitle = "2050 tactical reticle lines across backdrop",
              checked = config.scanlineOverlay,
              config = config,
              onCheckedChange = { checked -> updateCustom { copy(scanlineOverlay = checked) } }
            )
            StudioToggleRow(
              title = "Adaptive Album Glow",
              subtitle = "Blend visualizer aura with active track art",
              checked = config.adaptiveAlbumGlow,
              config = config,
              onCheckedChange = { checked -> updateCustom { copy(adaptiveAlbumGlow = checked) } }
            )
          }
        }
      }
    }

    // 4. Visualizer Style Selector
    item(key = "visualizer_selector") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HudSectionHeader(
          title = "Visualizer Core",
          config = config,
          badge = config.visualizerStyle.displayName
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          VisualizerStyle.entries.forEach { style ->
            val selected = config.visualizerStyle == style
            TitaniumGlassCard(
              config = config,
              accentOverride = if (selected) config.primaryAccent else null,
              onClick = { updateCustom { copy(visualizerStyle = style) } }
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = cardPadding, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = style.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) config.primaryAccent else config.textPrimary
                  )
                  Text(
                    text = style.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = config.textSecondary
                  )
                }
                if (selected) {
                  Box(
                    modifier = Modifier
                      .size(26.dp)
                      .clip(CircleShape)
                      .background(config.primaryAccent.copy(alpha = 0.22f))
                      .border(1.dp, config.primaryAccent, CircleShape),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Selected",
                      tint = config.primaryAccent,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // 5. Modular Now Playing Layout Sequencer
    item(key = "module_sequencer") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HudSectionHeader(
          title = "Now Playing Sequencer",
          config = config,
          badge = "${config.visibleModules.size}/${config.moduleOrder.size} active"
        )
        TitaniumGlassCard(config = config) {
          Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            config.moduleOrder.forEachIndexed { index, module ->
              val isVisible = module !in config.hiddenModules
              val canHide = !isVisible || config.visibleModules.size > 1
              Surface(
                shape = RoundedCornerShape((config.cornerRadiusDp * 0.65f).coerceAtLeast(6f).dp),
                color = if (isVisible) {
                  config.backgroundColor.copy(alpha = 0.54f)
                } else {
                  config.backgroundColor.copy(alpha = 0.25f)
                },
                border = BorderStroke(
                  0.8.dp,
                  if (isVisible) config.primaryAccent.copy(alpha = 0.28f) else config.textSecondary.copy(alpha = 0.16f)
                )
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${index + 1}. ${module.displayName}",
                      style = MaterialTheme.typography.labelLarge,
                      color = if (isVisible) config.textPrimary else config.textSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = module.description,
                      style = MaterialTheme.typography.bodyMedium,
                      color = config.textSecondary.copy(alpha = if (isVisible) 0.88f else 0.52f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  IconButton(
                    onClick = { onUpdateConfig(config.moveModule(module, -1)) },
                    enabled = index > 0,
                    modifier = Modifier.size(34.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ArrowUpward,
                      contentDescription = "Move up",
                      tint = if (index > 0) config.primaryAccent else config.textSecondary.copy(alpha = 0.28f),
                      modifier = Modifier.size(18.dp)
                    )
                  }
                  IconButton(
                    onClick = { onUpdateConfig(config.moveModule(module, +1)) },
                    enabled = index < config.moduleOrder.lastIndex,
                    modifier = Modifier.size(34.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ArrowDownward,
                      contentDescription = "Move down",
                      tint = if (index < config.moduleOrder.lastIndex) {
                        config.primaryAccent
                      } else {
                        config.textSecondary.copy(alpha = 0.28f)
                      },
                      modifier = Modifier.size(18.dp)
                    )
                  }
                  IconButton(
                    onClick = { onUpdateConfig(config.toggleModuleVisibility(module)) },
                    enabled = canHide,
                    modifier = Modifier.size(34.dp)
                  ) {
                    Icon(
                      imageVector = if (isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                      contentDescription = if (isVisible) "Hide module" else "Show module",
                      tint = if (isVisible) config.secondaryAccent else config.textSecondary.copy(alpha = 0.55f),
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // 6. Geometry, Typography & Dock Style
    item(key = "geometry_typography_dock") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HudSectionHeader(
          title = "Geometry, Typography & Dock",
          config = config
        )
        TitaniumGlassCard(config = config) {
          Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            StudioSliderRow(
              label = "Corner Radius",
              valueText = "${config.cornerRadiusDp} dp",
              value = config.cornerRadiusDp.toFloat(),
              valueRange = 4f..32f,
              config = config,
              onValueChange = { v ->
                updateCustom { copy(cornerRadiusDp = v.roundToInt().coerceIn(4, 32)) }
              }
            )

            StudioToggleRow(
              title = "Compact Density",
              subtitle = "Tighter vertical padding for dense HUD view",
              checked = config.compactDensity,
              config = config,
              onCheckedChange = { checked -> updateCustom { copy(compactDensity = checked) } }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Font Style",
                style = MaterialTheme.typography.labelLarge,
                color = config.textPrimary
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                FontStyleOption.entries.forEach { option ->
                  val selected = config.fontStyle == option
                  SelectionPill(
                    label = option.displayName,
                    selected = selected,
                    config = config,
                    onClick = { updateCustom { copy(fontStyle = option) } }
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Navigation Dock Style",
                style = MaterialTheme.typography.labelLarge,
                color = config.textPrimary
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                DockStyle.entries.forEach { dock ->
                  val selected = config.dockStyle == dock
                  SelectionPill(
                    label = dock.displayName,
                    selected = selected,
                    config = config,
                    onClick = { updateCustom { copy(dockStyle = dock) } }
                  )
                }
              }
            }
          }
        }
      }
    }

    // 7. MongoDB Atlas Backend Sync
    item(key = "atlas_cloud_sync") {
      AtlasCloudSyncSection(
        config = config,
        backendUrl = backendUrl,
        cloudSyncStatus = cloudSyncStatus,
        isCloudSyncing = isCloudSyncing,
        onUpdateBackendUrl = onUpdateBackendUrl,
        onPingBackend = onPingBackend,
        onPushPresetToCloud = onPushPresetToCloud,
        onPullPresetsFromCloud = onPullPresetsFromCloud,
        onBackupPlaylistsToCloud = onBackupPlaylistsToCloud,
        onRestorePlaylistsFromCloud = onRestorePlaylistsFromCloud
      )
    }
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      containerColor = config.surfaceColor,
      titleContentColor = config.textPrimary,
      textContentColor = config.textSecondary,
      title = {
        Text(
          text = "Save Custom Preset",
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Store your current obsidian-titanium material & layout configuration in the Preset Vault.",
            style = MaterialTheme.typography.bodyMedium
          )
          OutlinedTextField(
            value = presetDraftName,
            onValueChange = { presetDraftName = it },
            singleLine = true,
            placeholder = { Text("e.g. Hyperion Solar 2077") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val cleaned = presetDraftName.trim()
            if (cleaned.isNotEmpty()) {
              onSavePreset(cleaned)
              showSaveDialog = false
            }
          },
          enabled = presetDraftName.trim().isNotEmpty(),
          colors = ButtonDefaults.buttonColors(
            containerColor = config.primaryAccent,
            contentColor = Color(0xFF04070D)
          )
        ) {
          Text("Save Preset")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) {
          Text("Cancel", color = config.textSecondary)
        }
      }
    )
  }
}

@Composable
private fun StudioLivePreviewCard(
  config: DesignStudioConfig,
  isPlaying: Boolean,
  progressFraction: Float,
  spectrumLevels: List<Float>,
  onTogglePlay: () -> Unit,
  onSeekFraction: (Float) -> Unit
) {
  TitaniumGlassCard(config = config) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(184.dp)
    ) {
      FuturisticBackdrop(
        config = config,
        isPlaying = isPlaying,
        pulseLevel = 0.65f,
        modifier = Modifier.matchParentSize()
      )

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "LIVE FORGE PREVIEW",
              style = MaterialTheme.typography.labelSmall,
              color = config.primaryAccent
            )
            Text(
              text = "${config.presetName} • ${config.visualizerStyle.displayName}",
              style = MaterialTheme.typography.titleMedium,
              color = config.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            MiniWaveformBar(
              isPlaying = isPlaying,
              config = config,
              spectrumLevels = spectrumLevels,
              modifier = Modifier
                .width(56.dp)
                .height(20.dp)
            )
            Surface(
              onClick = onTogglePlay,
              shape = CircleShape,
              color = config.primaryAccent.copy(alpha = 0.20f),
              border = BorderStroke(1.dp, config.primaryAccent.copy(alpha = 0.65f))
            ) {
              Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                tint = config.primaryAccent,
                modifier = Modifier
                  .padding(6.dp)
                  .size(18.dp)
              )
            }
          }
        }

        AudioVisualizerStage(
          style = config.visualizerStyle,
          config = config,
          isPlaying = isPlaying,
          spectrumLevels = spectrumLevels,
          progressFraction = progressFraction,
          albumBitmap = null,
          onSeekFraction = onSeekFraction,
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "${config.fontStyle.displayName} • ${config.cornerRadiusDp}dp",
            style = MaterialTheme.typography.labelSmall,
            color = config.textSecondary
          )
          Text(
            text = config.dockStyle.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = config.secondaryAccent
          )
        }
      }
    }
  }
}

@Composable
private fun PresetCardItem(
  preset: DesignPreset,
  selected: Boolean,
  canDelete: Boolean,
  config: DesignStudioConfig,
  onSelect: () -> Unit,
  onDelete: () -> Unit
) {
  val cardShape = RoundedCornerShape(config.cornerRadiusDp.dp)
  Surface(
    onClick = onSelect,
    modifier = Modifier.width(176.dp),
    shape = cardShape,
    color = preset.config.surfaceColor.copy(alpha = 0.88f),
    border = BorderStroke(
      width = if (selected) 1.6.dp else 0.9.dp,
      brush = Brush.linearGradient(
        colors = if (selected) {
          listOf(config.primaryAccent, config.secondaryAccent)
        } else {
          listOf(
            preset.config.primaryAccent.copy(alpha = 0.40f),
            preset.config.secondaryAccent.copy(alpha = 0.25f)
          )
        }
      )
    )
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = preset.config.primaryAccent.copy(alpha = 0.16f)
        ) {
          Text(
            text = preset.eraTag,
            style = MaterialTheme.typography.labelSmall,
            color = preset.config.primaryAccent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1
          )
        }
        if (canDelete) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete preset",
            tint = config.textSecondary,
            modifier = Modifier
              .size(18.dp)
              .clip(CircleShape)
              .clickable(onClick = onDelete)
          )
        }
      }

      Text(
        text = preset.name,
        style = MaterialTheme.typography.titleMedium,
        color = preset.config.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SwatchDot(preset.config.backgroundColor)
        SwatchDot(preset.config.primaryAccent)
        SwatchDot(preset.config.secondaryAccent)
        SwatchDot(preset.config.tertiaryAccent)
      }
    }
  }
}

@Composable
private fun SwatchDot(color: Color) {
  Box(
    modifier = Modifier
      .size(14.dp)
      .clip(CircleShape)
      .background(color)
      .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
  )
}

@Composable
private fun ColorChannelEditor(
  currentHex: Long,
  swatches: List<Long>,
  config: DesignStudioConfig,
  onHexChanged: (Long) -> Unit
) {
  val currentColor = Color(currentHex)
  val argb = currentColor.toArgb()
  val r = (argb shr 16) and 0xFF
  val g = (argb shr 8) and 0xFF
  val b = argb and 0xFF

  val hsv = remember(argb) {
    FloatArray(3).also { AndroidColor.colorToHSV(argb, it) }
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // Swatches row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      swatches.forEach { swatchHex ->
        val isMatch = (swatchHex and 0xFFFFFFL) == (currentHex and 0xFFFFFFL)
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(swatchHex))
            .border(
              width = if (isMatch) 2.2.dp else 1.dp,
              color = if (isMatch) config.textPrimary else Color.White.copy(alpha = 0.28f),
              shape = CircleShape
            )
            .clickable { onHexChanged(swatchHex) }
        )
      }
    }

    // Hue Slider
    StudioSliderRow(
      label = "Hue",
      valueText = "${hsv[0].roundToInt()}°",
      value = hsv[0],
      valueRange = 0f..360f,
      config = config,
      onValueChange = { newHue ->
        val sat = if (hsv[1] < 0.08f) 0.72f else hsv[1]
        val value = if (hsv[2] < 0.08f) 0.65f else hsv[2]
        val packed = AndroidColor.HSVToColor(floatArrayOf(newHue, sat, value))
        onHexChanged(0xFF000000L or (packed.toLong() and 0x00FFFFFFL))
      }
    )

    // RGB Sliders
    StudioSliderRow(
      label = "Red (R)",
      valueText = "$r",
      value = r.toFloat(),
      valueRange = 0f..255f,
      config = config,
      onValueChange = { newR ->
        onHexChanged(packRgbHex(newR.roundToInt(), g, b))
      }
    )
    StudioSliderRow(
      label = "Green (G)",
      valueText = "$g",
      value = g.toFloat(),
      valueRange = 0f..255f,
      config = config,
      onValueChange = { newG ->
        onHexChanged(packRgbHex(r, newG.roundToInt(), b))
      }
    )
    StudioSliderRow(
      label = "Blue (B)",
      valueText = "$b",
      value = b.toFloat(),
      valueRange = 0f..255f,
      config = config,
      onValueChange = { newB ->
        onHexChanged(packRgbHex(r, g, newB.roundToInt()))
      }
    )
  }
}

@Composable
private fun StudioSliderRow(
  label: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  config: DesignStudioConfig,
  onValueChange: (Float) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = config.textPrimary
      )
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = config.primaryAccent
      )
    }
    Slider(
      value = value.coerceIn(valueRange.start, valueRange.endInclusive),
      onValueChange = onValueChange,
      valueRange = valueRange,
      colors = SliderDefaults.colors(
        thumbColor = config.primaryAccent,
        activeTrackColor = config.primaryAccent,
        inactiveTrackColor = config.textSecondary.copy(alpha = 0.24f)
      )
    )
  }
}

@Composable
private fun StudioToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  config: DesignStudioConfig,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = config.textPrimary
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = config.textSecondary
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color(0xFF04070D),
        checkedTrackColor = config.primaryAccent,
        uncheckedThumbColor = config.textSecondary,
        uncheckedTrackColor = config.backgroundColor.copy(alpha = 0.7f),
        uncheckedBorderColor = config.textSecondary.copy(alpha = 0.4f)
      )
    )
  }
}

@Composable
private fun SelectionPill(
  label: String,
  selected: Boolean,
  config: DesignStudioConfig,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(999.dp),
    color = if (selected) {
      config.primaryAccent.copy(alpha = 0.20f)
    } else {
      config.backgroundColor.copy(alpha = 0.45f)
    },
    border = BorderStroke(
      width = if (selected) 1.2.dp else 0.8.dp,
      color = if (selected) config.primaryAccent else config.textSecondary.copy(alpha = 0.28f)
    )
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = if (selected) config.primaryAccent else config.textSecondary,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      maxLines = 1
    )
  }
}

private fun packRgbHex(r: Int, g: Int, b: Int): Long {
  val rr = r.coerceIn(0, 255).toLong()
  val gg = g.coerceIn(0, 255).toLong()
  val bb = b.coerceIn(0, 255).toLong()
  return 0xFF000000L or (rr shl 16) or (gg shl 8) or bb
}

private fun deriveSurfaceHex(bgHex: Long): Long {
  val r = (((bgHex shr 16) and 0xFF) + 12L).coerceAtMost(255L)
  val g = (((bgHex shr 8) and 0xFF) + 14L).coerceAtMost(255L)
  val b = ((bgHex and 0xFF) + 20L).coerceAtMost(255L)
  return 0xFF000000L or (r shl 16) or (g shl 8) or b
}

@Composable
private fun AtlasCloudSyncSection(
  config: DesignStudioConfig,
  backendUrl: String,
  cloudSyncStatus: String,
  isCloudSyncing: Boolean,
  onUpdateBackendUrl: (String) -> Unit,
  onPingBackend: () -> Unit,
  onPushPresetToCloud: () -> Unit,
  onPullPresetsFromCloud: () -> Unit,
  onBackupPlaylistsToCloud: () -> Unit,
  onRestorePlaylistsFromCloud: () -> Unit
) {
  var urlDraft by remember(backendUrl) { mutableStateOf(backendUrl) }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    HudSectionHeader(
      title = "ATLAS CLOUD SYNC",
      config = config,
      badge = if (isCloudSyncing) "SYNCING..." else "BACKEND API"
    )

    TitaniumGlassCard(config = config, accentOverride = config.secondaryAccent.copy(alpha = 0.6f)) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "Status: $cloudSyncStatus",
          style = MaterialTheme.typography.labelLarge,
          color = config.primaryAccent
        )

        OutlinedTextField(
          value = urlDraft,
          onValueChange = { urlDraft = it },
          singleLine = true,
          label = { Text("High FEST Backend URL") },
          placeholder = { Text("http://10.0.2.2:4000") },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = config.primaryAccent,
            unfocusedBorderColor = config.textSecondary.copy(alpha = 0.35f),
            focusedTextColor = config.textPrimary,
            unfocusedTextColor = config.textPrimary,
            focusedLabelColor = config.primaryAccent,
            unfocusedLabelColor = config.textSecondary
          ),
          modifier = Modifier.fillMaxWidth()
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = {
              onUpdateBackendUrl(urlDraft)
              onPingBackend()
            },
            enabled = !isCloudSyncing,
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save & Ping", maxLines = 1)
          }
          OutlinedButton(
            onClick = onPushPresetToCloud,
            enabled = !isCloudSyncing,
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Push Skin", maxLines = 1)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = onPullPresetsFromCloud,
            enabled = !isCloudSyncing,
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Pull Skins", maxLines = 1)
          }
          OutlinedButton(
            onClick = onBackupPlaylistsToCloud,
            enabled = !isCloudSyncing,
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sync Playlists", maxLines = 1)
          }
        }

        TextButton(
          onClick = onRestorePlaylistsFromCloud,
          enabled = !isCloudSyncing
        ) {
          Text("Restore Playlists from Atlas", color = config.secondaryAccent)
        }
      }
    }
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF07090F)
@Composable
private fun DesignStudioScreenPreview() {
  var previewConfig by remember { mutableStateOf(PresetVault.ORBITAL_SOLAR.config) }
  HighFestDynamicTheme(previewConfig) {
    Box(modifier = Modifier.fillMaxSize()) {
      FuturisticBackdrop(
        config = previewConfig,
        isPlaying = true,
        pulseLevel = 0.55f
      )
      DesignStudioScreen(
        config = previewConfig,
        savedPresets = emptyList(),
        onUpdateConfig = { previewConfig = it },
        onSavePreset = {},
        onDeletePreset = {},
        onResetDefault = { previewConfig = PresetVault.ORBITAL_SOLAR.config }
      )
    }
  }
}
