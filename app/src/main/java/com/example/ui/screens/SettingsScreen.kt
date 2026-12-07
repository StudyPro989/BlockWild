package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.settings.ConsoleHudMode
import com.example.data.settings.GameSettings
import com.example.data.settings.GraphicsPreset
import com.example.engine.player.PlayerSkin
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.SlateTimber
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onApplyPreset: (GraphicsPreset) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.96f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        ScreenTopBar(
            title = stringResource(R.string.settings_title),
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left Pane: Graphics Presets & Rendering
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTimber),
                border = BorderStroke(1.dp, StoneBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.graphics_preset_label), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GraphicsPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.graphicsPreset == preset,
                                onClick = { onApplyPreset(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MossEmerald,
                                    selectedLabelColor = WarmParchment
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("preset_chip_${preset.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "${stringResource(R.string.render_distance_label)}: ${settings.renderDistanceChunks} chunks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                    Slider(
                        value = settings.renderDistanceChunks.toFloat(),
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(renderDistanceChunks = v.roundToInt()) }
                        },
                        valueRange = 3f..8f,
                        steps = 4,
                        colors = SliderDefaults.colors(thumbColor = SunlitAmber, activeTrackColor = MossEmerald),
                        modifier = Modifier.testTag("render_distance_slider")
                    )

                    Text(stringResource(R.string.target_fps_label), style = MaterialTheme.typography.bodyMedium, color = MutedLichen)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 60).forEach { fps ->
                            FilterChip(
                                selected = settings.targetFps == fps,
                                onClick = { onUpdateSettings { it.copy(targetFps = fps) } },
                                label = { Text("$fps FPS") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SunlitAmber,
                                    selectedLabelColor = DeepObsidian
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fps_chip_$fps")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.dynamic_weather_label), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.weatherEnabled,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(weatherEnabled = checked) } },
                            modifier = Modifier.testTag("weather_enabled_switch")
                        )
                    }

                    Text(
                        text = "${stringResource(R.string.fov_label)}: ${settings.fovDegrees.roundToInt()}°",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                    Slider(
                        value = settings.fovDegrees,
                        onValueChange = { v -> onUpdateSettings { it.copy(fovDegrees = v) } },
                        valueRange = 58f..96f,
                        colors = SliderDefaults.colors(thumbColor = SunlitAmber, activeTrackColor = MossEmerald),
                        modifier = Modifier.testTag("fov_slider")
                    )
                }
            }

            // Right Pane: Touch Controls, Audio & HUD
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTimber),
                border = BorderStroke(1.dp, StoneBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.sfx_volume_label)}: ${(settings.masterVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                    Slider(
                        value = settings.masterVolume,
                        onValueChange = { v -> onUpdateSettings { it.copy(masterVolume = v) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = SunlitAmber, activeTrackColor = MossEmerald),
                        modifier = Modifier.testTag("sfx_volume_slider")
                    )

                    Text(
                        text = "${stringResource(R.string.music_volume_label)}: ${(settings.musicVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                    Slider(
                        value = settings.musicVolume,
                        onValueChange = { v -> onUpdateSettings { it.copy(musicVolume = v) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = SunlitAmber, activeTrackColor = MossEmerald),
                        modifier = Modifier.testTag("music_volume_slider")
                    )

                    Text(
                        text = "${stringResource(R.string.look_sensitivity_label)}: ${"%.1f".format(settings.lookSensitivity)}x",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                    Slider(
                        value = settings.lookSensitivity,
                        onValueChange = { v -> onUpdateSettings { it.copy(lookSensitivity = v) } },
                        valueRange = 0.4f..2.2f,
                        colors = SliderDefaults.colors(thumbColor = SunlitAmber, activeTrackColor = MossEmerald),
                        modifier = Modifier.testTag("sensitivity_slider")
                    )

                    Text(
                        text = "${stringResource(R.string.hud_scale_label)}: ${(settings.hudScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                    Slider(
                        value = settings.hudScale,
                        onValueChange = { v -> onUpdateSettings { it.copy(hudScale = v) } },
                        valueRange = 0.8f..1.3f,
                        colors = SliderDefaults.colors(thumbColor = SunlitAmber, activeTrackColor = MossEmerald),
                        modifier = Modifier.testTag("hud_scale_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.show_coords_label), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.showCoordinates,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(showCoordinates = checked) } },
                            modifier = Modifier.testTag("show_coords_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.invert_y_label), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.invertY,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(invertY = checked) } },
                            modifier = Modifier.testTag("invert_y_switch")
                        )
                    }

                    Text(stringResource(R.string.console_hud_mode_label), style = MaterialTheme.typography.bodyMedium, color = MutedLichen)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConsoleHudMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.consoleHudMode == mode,
                                onClick = { onUpdateSettings { it.copy(consoleHudMode = mode) } },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MossEmerald,
                                    selectedLabelColor = WarmParchment
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("hud_mode_chip_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "${stringResource(R.string.gamepad_sensitivity_label)}: ${"%.1f".format(settings.gamepadSensitivity)}x",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                    Slider(
                        value = settings.gamepadSensitivity,
                        onValueChange = { v -> onUpdateSettings { it.copy(gamepadSensitivity = v) } },
                        valueRange = 0.4f..2.5f,
                        colors = SliderDefaults.colors(thumbColor = SunlitAmber, activeTrackColor = MossEmerald),
                        modifier = Modifier.testTag("gamepad_sensitivity_slider")
                    )

                    Text("Explorer Skin", style = MaterialTheme.typography.bodyMedium, color = MutedLichen)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerSkin.entries.forEach { skin ->
                            FilterChip(
                                selected = settings.selectedSkinId == skin.id,
                                onClick = { onUpdateSettings { it.copy(selectedSkinId = skin.id) } },
                                label = { Text(skin.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SunlitAmber,
                                    selectedLabelColor = DeepObsidian
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_skin_chip_${skin.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}
