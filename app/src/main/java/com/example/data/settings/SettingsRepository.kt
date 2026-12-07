package com.example.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.player.PlayerSkin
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

enum class ConsoleHudMode(val label: String) {
    AUTO("Auto"),
    CONSOLE("Console"),
    TOUCH("Touch")
}

data class GameSettings(
    val graphicsPreset: GraphicsPreset = GraphicsPreset.MEDIUM,
    val renderDistanceChunks: Int = 5,
    val targetFps: Int = 60,
    val fovDegrees: Float = 72f,
    val lookSensitivity: Float = 1.0f,
    val hudScale: Float = 1.0f,
    val showCoordinates: Boolean = true,
    val invertY: Boolean = false,
    val selectedSkinId: String = PlayerSkin.RANGER.id,
    val masterVolume: Float = 0.75f,
    val musicVolume: Float = 0.45f,
    val weatherEnabled: Boolean = true,
    val consoleHudMode: ConsoleHudMode = ConsoleHudMode.AUTO,
    val gamepadSensitivity: Float = 1.0f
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
        val PLAYER_SKIN_ID = stringPreferencesKey("player_skin_id")
        val MASTER_VOLUME = floatPreferencesKey("master_volume")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val WEATHER_ENABLED = booleanPreferencesKey("weather_enabled")
        val CONSOLE_HUD_MODE = stringPreferencesKey("console_hud_mode")
        val GAMEPAD_SENSITIVITY = floatPreferencesKey("gamepad_sensitivity")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        val presetName = prefs[Keys.GRAPHICS_PRESET] ?: GraphicsPreset.MEDIUM.name
        val preset = GraphicsPreset.entries.firstOrNull { it.name == presetName } ?: GraphicsPreset.MEDIUM
        val hudModeName = prefs[Keys.CONSOLE_HUD_MODE] ?: ConsoleHudMode.AUTO.name
        val hudMode = ConsoleHudMode.entries.firstOrNull { it.name == hudModeName } ?: ConsoleHudMode.AUTO
        GameSettings(
            graphicsPreset = preset,
            renderDistanceChunks = (prefs[Keys.RENDER_DISTANCE] ?: preset.defaultRenderDistance).coerceIn(3, 8),
            targetFps = prefs[Keys.TARGET_FPS] ?: preset.defaultFps,
            fovDegrees = (prefs[Keys.FOV] ?: 72f).coerceIn(58f, 96f),
            lookSensitivity = (prefs[Keys.LOOK_SENS] ?: 1.0f).coerceIn(0.4f, 2.2f),
            hudScale = (prefs[Keys.HUD_SCALE] ?: 1.0f).coerceIn(0.8f, 1.35f),
            showCoordinates = prefs[Keys.SHOW_COORDS] ?: true,
            invertY = prefs[Keys.INVERT_Y] ?: false,
            selectedSkinId = PlayerSkin.fromId(prefs[Keys.PLAYER_SKIN_ID]).id,
            masterVolume = (prefs[Keys.MASTER_VOLUME] ?: 0.75f).coerceIn(0f, 1f),
            musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.45f).coerceIn(0f, 1f),
            weatherEnabled = prefs[Keys.WEATHER_ENABLED] ?: true,
            consoleHudMode = hudMode,
            gamepadSensitivity = (prefs[Keys.GAMEPAD_SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.5f)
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
            val currentHudMode = ConsoleHudMode.entries.firstOrNull {
                it.name == (prefs[Keys.CONSOLE_HUD_MODE] ?: ConsoleHudMode.AUTO.name)
            } ?: ConsoleHudMode.AUTO
            val current = GameSettings(
                graphicsPreset = currentPreset,
                renderDistanceChunks = prefs[Keys.RENDER_DISTANCE] ?: currentPreset.defaultRenderDistance,
                targetFps = prefs[Keys.TARGET_FPS] ?: currentPreset.defaultFps,
                fovDegrees = prefs[Keys.FOV] ?: 72f,
                lookSensitivity = prefs[Keys.LOOK_SENS] ?: 1.0f,
                hudScale = prefs[Keys.HUD_SCALE] ?: 1.0f,
                showCoordinates = prefs[Keys.SHOW_COORDS] ?: true,
                invertY = prefs[Keys.INVERT_Y] ?: false,
                selectedSkinId = PlayerSkin.fromId(prefs[Keys.PLAYER_SKIN_ID]).id,
                masterVolume = prefs[Keys.MASTER_VOLUME] ?: 0.75f,
                musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
                weatherEnabled = prefs[Keys.WEATHER_ENABLED] ?: true,
                consoleHudMode = currentHudMode,
                gamepadSensitivity = prefs[Keys.GAMEPAD_SENSITIVITY] ?: 1.0f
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
            prefs[Keys.PLAYER_SKIN_ID] = PlayerSkin.fromId(updated.selectedSkinId).id
            prefs[Keys.MASTER_VOLUME] = updated.masterVolume.coerceIn(0f, 1f)
            prefs[Keys.MUSIC_VOLUME] = updated.musicVolume.coerceIn(0f, 1f)
            prefs[Keys.WEATHER_ENABLED] = updated.weatherEnabled
            prefs[Keys.CONSOLE_HUD_MODE] = updated.consoleHudMode.name
            prefs[Keys.GAMEPAD_SENSITIVITY] = updated.gamepadSensitivity.coerceIn(0.4f, 2.5f)
        }
    }
}
