package com.example.game.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "metro_drive_settings")

/**
 * Persistent DataStore Preferences repository for all player control,
 * graphics, audio, and camera settings.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val STEERING_MODE = stringPreferencesKey("steering_mode")
        val BUTTON_SCALE = floatPreferencesKey("button_scale")
        val BUTTON_OPACITY = floatPreferencesKey("button_opacity")
        val STEER_SENSITIVITY = floatPreferencesKey("steer_sensitivity")

        val GRAPHICS_PRESET = stringPreferencesKey("graphics_preset")
        val MOTION_BLUR = booleanPreferencesKey("motion_blur")
        val SHADOWS = booleanPreferencesKey("shadows")
        val REFLECTIONS = booleanPreferencesKey("reflections")
        val BLOOM = booleanPreferencesKey("bloom")
        val RAIN_EFFECTS = booleanPreferencesKey("rain_effects")
        val SHOW_FPS = booleanPreferencesKey("show_fps")
        val TARGET_FPS = stringPreferencesKey("target_fps")
        val TRAFFIC_DENSITY = floatPreferencesKey("traffic_density")
        val ADAPTIVE_RES = booleanPreferencesKey("adaptive_res")

        val MASTER_VOL = floatPreferencesKey("master_vol")
        val ENGINE_VOL = floatPreferencesKey("engine_vol")
        val HORN_SIREN_VOL = floatPreferencesKey("horn_siren_vol")
        val AMBIENT_VOL = floatPreferencesKey("ambient_vol")

        val CAM_SENSITIVITY = floatPreferencesKey("cam_sensitivity")
        val INVERT_Y = booleanPreferencesKey("invert_y")
        val BASE_FOV = floatPreferencesKey("base_fov")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { p ->
        val mode = p[Keys.STEERING_MODE]?.let { runCatching { SteeringMode.valueOf(it) }.getOrNull() } ?: SteeringMode.BUTTONS
        val preset = p[Keys.GRAPHICS_PRESET]?.let { runCatching { GraphicsPreset.valueOf(it) }.getOrNull() } ?: GraphicsPreset.HIGH
        val fps = p[Keys.TARGET_FPS]?.let { runCatching { TargetFps.valueOf(it) }.getOrNull() } ?: TargetFps.FPS_60

        GameSettings(
            steeringMode = mode,
            buttonScale = (p[Keys.BUTTON_SCALE] ?: 1.0f).coerceIn(0.75f, 1.35f),
            buttonOpacity = (p[Keys.BUTTON_OPACITY] ?: 0.85f).coerceIn(0.35f, 1.0f),
            steerSensitivity = (p[Keys.STEER_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 1.8f),
            graphicsPreset = preset,
            motionBlurEnabled = p[Keys.MOTION_BLUR] ?: true,
            shadowsEnabled = p[Keys.SHADOWS] ?: true,
            reflectionsEnabled = p[Keys.REFLECTIONS] ?: true,
            bloomEnabled = p[Keys.BLOOM] ?: true,
            rainEffectsEnabled = p[Keys.RAIN_EFFECTS] ?: true,
            showFpsCounter = p[Keys.SHOW_FPS] ?: false,
            targetFps = fps,
            trafficDensity = (p[Keys.TRAFFIC_DENSITY] ?: 0.85f).coerceIn(0.3f, 1.0f),
            adaptiveResolution = p[Keys.ADAPTIVE_RES] ?: true,
            masterVolume = (p[Keys.MASTER_VOL] ?: 0.90f).coerceIn(0f, 1f),
            engineVolume = (p[Keys.ENGINE_VOL] ?: 0.85f).coerceIn(0f, 1f),
            hornSirenVolume = (p[Keys.HORN_SIREN_VOL] ?: 0.90f).coerceIn(0f, 1f),
            ambientRadioVolume = (p[Keys.AMBIENT_VOL] ?: 0.65f).coerceIn(0f, 1f),
            cameraSensitivity = (p[Keys.CAM_SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.0f),
            invertYAxis = p[Keys.INVERT_Y] ?: false,
            baseCameraFov = (p[Keys.BASE_FOV] ?: 58f).coerceIn(50f, 78f),
        )
    }

    suspend fun save(settings: GameSettings) {
        context.settingsDataStore.edit { p ->
            p[Keys.STEERING_MODE] = settings.steeringMode.name
            p[Keys.BUTTON_SCALE] = settings.buttonScale
            p[Keys.BUTTON_OPACITY] = settings.buttonOpacity
            p[Keys.STEER_SENSITIVITY] = settings.steerSensitivity

            p[Keys.GRAPHICS_PRESET] = settings.graphicsPreset.name
            p[Keys.MOTION_BLUR] = settings.motionBlurEnabled
            p[Keys.SHADOWS] = settings.shadowsEnabled
            p[Keys.REFLECTIONS] = settings.reflectionsEnabled
            p[Keys.BLOOM] = settings.bloomEnabled
            p[Keys.RAIN_EFFECTS] = settings.rainEffectsEnabled
            p[Keys.SHOW_FPS] = settings.showFpsCounter
            p[Keys.TARGET_FPS] = settings.targetFps.name
            p[Keys.TRAFFIC_DENSITY] = settings.trafficDensity
            p[Keys.ADAPTIVE_RES] = settings.adaptiveResolution

            p[Keys.MASTER_VOL] = settings.masterVolume
            p[Keys.ENGINE_VOL] = settings.engineVolume
            p[Keys.HORN_SIREN_VOL] = settings.hornSirenVolume
            p[Keys.AMBIENT_VOL] = settings.ambientRadioVolume

            p[Keys.CAM_SENSITIVITY] = settings.cameraSensitivity
            p[Keys.INVERT_Y] = settings.invertYAxis
            p[Keys.BASE_FOV] = settings.baseCameraFov
        }
    }
}
