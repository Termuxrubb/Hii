package com.example.game.settings

enum class SteeringMode(val label: String) {
    BUTTONS("Touch"),
    WHEEL("Wheel"),
    GYRO("Tilt"),
}

enum class GraphicsPreset(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    ULTRA("Ultra"),
}

enum class TargetFps(val fps: Int, val label: String) {
    FPS_30(30, "30"),
    FPS_60(60, "60"),
    FPS_90(90, "90"),
    FPS_120(120, "120"),
}

/**
 * Complete customizable control, graphics, audio, and camera configuration
 * persisted via Jetpack DataStore Preferences.
 */
data class GameSettings(
    // Controls
    val steeringMode: SteeringMode = SteeringMode.BUTTONS,
    val buttonScale: Float = 1.0f,
    val buttonOpacity: Float = 0.85f,
    val steerSensitivity: Float = 1.0f,
    // Graphics & VFX
    val graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    val motionBlurEnabled: Boolean = true,
    val shadowsEnabled: Boolean = true,
    val reflectionsEnabled: Boolean = true,
    val bloomEnabled: Boolean = true,
    val rainEffectsEnabled: Boolean = true,
    val showFpsCounter: Boolean = false,
    val targetFps: TargetFps = TargetFps.FPS_60,
    val trafficDensity: Float = 0.85f,
    val adaptiveResolution: Boolean = true,
    // Audio
    val masterVolume: Float = 0.90f,
    val engineVolume: Float = 0.85f,
    val hornSirenVolume: Float = 0.90f,
    val ambientRadioVolume: Float = 0.65f,
    // Camera
    val cameraSensitivity: Float = 1.0f,
    val invertYAxis: Boolean = false,
    val baseCameraFov: Float = 58f,
) {
    fun withPreset(preset: GraphicsPreset): GameSettings = when (preset) {
        GraphicsPreset.LOW -> copy(
            graphicsPreset = preset,
            motionBlurEnabled = false,
            shadowsEnabled = false,
            reflectionsEnabled = false,
            bloomEnabled = false,
            rainEffectsEnabled = false,
            targetFps = TargetFps.FPS_30,
            trafficDensity = 0.45f,
            adaptiveResolution = true,
        )
        GraphicsPreset.MEDIUM -> copy(
            graphicsPreset = preset,
            motionBlurEnabled = false,
            shadowsEnabled = true,
            reflectionsEnabled = false,
            bloomEnabled = true,
            rainEffectsEnabled = true,
            targetFps = TargetFps.FPS_60,
            trafficDensity = 0.65f,
            adaptiveResolution = true,
        )
        GraphicsPreset.HIGH -> copy(
            graphicsPreset = preset,
            motionBlurEnabled = true,
            shadowsEnabled = true,
            reflectionsEnabled = true,
            bloomEnabled = true,
            rainEffectsEnabled = true,
            targetFps = TargetFps.FPS_60,
            trafficDensity = 0.85f,
            adaptiveResolution = false,
        )
        GraphicsPreset.ULTRA -> copy(
            graphicsPreset = preset,
            motionBlurEnabled = true,
            shadowsEnabled = true,
            reflectionsEnabled = true,
            bloomEnabled = true,
            rainEffectsEnabled = true,
            targetFps = TargetFps.FPS_120,
            trafficDensity = 1.0f,
            adaptiveResolution = false,
        )
    }
}
