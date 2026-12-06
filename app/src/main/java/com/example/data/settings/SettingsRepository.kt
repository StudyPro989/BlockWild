package com.example.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "blockwild_settings")

enum class GraphicsPreset(
    val label: String,
    val defaultRenderDistance: Int,
    val defaultFps: Int,
    val enableAmbientOcclusion: Boolean
) {
    LOW("Low", 3, 30, false),
    MEDIUM("Medium", 5, 60, true),
    HIGH("High", 7, 60, true)
}

data class GameSettings(
    val graphicsPreset: GraphicsPreset = GraphicsPreset.MEDIUM,
    val renderDistanceChunks: Int = 5,
    val targetFps: Int = 60,
    val fovDegrees: Float = 72f,
    val lookSensitivity: Float = 1.0f,
    val hudScale: Float = 1.0f,
    val showCoordinates: Boolean = true,
    val invertY: Boolean = false
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val GRAPHICS_PRESET = stringPreferencesKey("graphics_preset")
        val RENDER_DISTANCE = intPreferencesKey("render_distance")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val FOV = floatPreferencesKey("fov_degrees")
        val LOOK_SENS = floatPreferencesKey("look_sensitivity")
        val HUD_SCALE = floatPreferencesKey("hud_scale")
        val SHOW_COORDS = booleanPreferencesKey("show_coords")
        val INVERT_Y = booleanPreferencesKey("invert_y")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        val presetName = prefs[Keys.GRAPHICS_PRESET] ?: GraphicsPreset.MEDIUM.name
        val preset = GraphicsPreset.entries.firstOrNull { it.name == presetName } ?: GraphicsPreset.MEDIUM
        GameSettings(
            graphicsPreset = preset,
            renderDistanceChunks = (prefs[Keys.RENDER_DISTANCE] ?: preset.defaultRenderDistance).coerceIn(3, 8),
            targetFps = prefs[Keys.TARGET_FPS] ?: preset.defaultFps,
            fovDegrees = (prefs[Keys.FOV] ?: 72f).coerceIn(58f, 96f),
            lookSensitivity = (prefs[Keys.LOOK_SENS] ?: 1.0f).coerceIn(0.4f, 2.2f),
            hudScale = (prefs[Keys.HUD_SCALE] ?: 1.0f).coerceIn(0.8f, 1.35f),
            showCoordinates = prefs[Keys.SHOW_COORDS] ?: true,
            invertY = prefs[Keys.INVERT_Y] ?: false
        )
    }

    suspend fun applyGraphicsPreset(preset: GraphicsPreset) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GRAPHICS_PRESET] = preset.name
            prefs[Keys.RENDER_DISTANCE] = preset.defaultRenderDistance
            prefs[Keys.TARGET_FPS] = preset.defaultFps
        }
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val currentPreset = GraphicsPreset.entries.firstOrNull {
                it.name == (prefs[Keys.GRAPHICS_PRESET] ?: GraphicsPreset.MEDIUM.name)
            } ?: GraphicsPreset.MEDIUM
            val current = GameSettings(
                graphicsPreset = currentPreset,
                renderDistanceChunks = prefs[Keys.RENDER_DISTANCE] ?: currentPreset.defaultRenderDistance,
                targetFps = prefs[Keys.TARGET_FPS] ?: currentPreset.defaultFps,
                fovDegrees = prefs[Keys.FOV] ?: 72f,
                lookSensitivity = prefs[Keys.LOOK_SENS] ?: 1.0f,
                hudScale = prefs[Keys.HUD_SCALE] ?: 1.0f,
                showCoordinates = prefs[Keys.SHOW_COORDS] ?: true,
                invertY = prefs[Keys.INVERT_Y] ?: false
            )
            val updated = transform(current)
            prefs[Keys.GRAPHICS_PRESET] = updated.graphicsPreset.name
            prefs[Keys.RENDER_DISTANCE] = updated.renderDistanceChunks.coerceIn(3, 8)
            prefs[Keys.TARGET_FPS] = updated.targetFps
            prefs[Keys.FOV] = updated.fovDegrees.coerceIn(58f, 96f)
            prefs[Keys.LOOK_SENS] = updated.lookSensitivity.coerceIn(0.4f, 2.2f)
            prefs[Keys.HUD_SCALE] = updated.hudScale.coerceIn(0.8f, 1.35f)
            prefs[Keys.SHOW_COORDS] = updated.showCoordinates
            prefs[Keys.INVERT_Y] = updated.invertY
        }
    }
}
