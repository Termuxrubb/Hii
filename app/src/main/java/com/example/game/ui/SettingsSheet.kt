package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.settings.GameSettings
import com.example.game.settings.GraphicsPreset
import com.example.game.settings.SteeringMode
import com.example.game.settings.TargetFps
import com.example.ui.theme.AsphaltStroke
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.EmeraldGo
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Full-featured tabbed in-game Settings menu (Controls, Graphics, Audio, Camera)
 * persisting live via Jetpack DataStore Preferences.
 */
@Composable
fun SettingsModal(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        Pair("CTRL", Icons.Default.SportsEsports),
        Pair("GFX", Icons.Default.Tune),
        Pair("AUDIO", Icons.Default.GraphicEq),
        Pair("CAM", Icons.Default.Videocam),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.78f))
            .clickable { onDismiss() }
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CarbonSurface,
            border = BorderStroke(1.dp, AsphaltStroke),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = NitroCyan)
                        Text("SETTINGS", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onReset, modifier = Modifier.testTag("settings_reset_button")) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reset Defaults", tint = SignalAmber)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("settings_close_button")) {
                            Icon(Icons.Default.Close, contentDescription = "Close Settings", tint = TextSecondary)
                        }
                    }
                }

                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEachIndexed { idx, (label, icon) ->
                        val selected = idx == activeTab
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) NitroCyan.copy(alpha = 0.22f) else ObsidianBg,
                            border = BorderStroke(1.dp, if (selected) NitroCyan else AsphaltStroke),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { activeTab = idx }
                                .testTag("settings_tab_${label.lowercase()}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = label,
                                    tint = if (selected) NitroCyan else TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) NitroCyan else TextPrimary)
                            }
                        }
                    }
                }

                // Tab Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (activeTab) {
                        0 -> ControlsSettingsTab(settings, onUpdate)
                        1 -> GraphicsSettingsTab(settings, onUpdate)
                        2 -> AudioSettingsTab(settings, onUpdate)
                        3 -> CameraSettingsTab(settings, onUpdate)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlsSettingsTab(
    s: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
) {
    Text("STEERING CONTROL MODE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SteeringMode.entries.forEach { mode ->
            val selected = s.steeringMode == mode
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) NitroCyan.copy(alpha = 0.24f) else ObsidianBg,
                border = BorderStroke(1.dp, if (selected) NitroCyan else AsphaltStroke),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onUpdate { it.copy(steeringMode = mode) } }
                    .testTag("steer_mode_${mode.name.lowercase()}"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(mode.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = if (selected) NitroCyan else TextPrimary)
                }
            }
        }
    }
    SettingSliderRow(
        label = "Button Size",
        valueText = "${(s.buttonScale * 100).toInt()}%",
        value = s.buttonScale,
        range = 0.75f..1.35f,
        onChange = { v -> onUpdate { it.copy(buttonScale = v) } },
    )
    SettingSliderRow(
        label = "Button Opacity",
        valueText = "${(s.buttonOpacity * 100).toInt()}%",
        value = s.buttonOpacity,
        range = 0.35f..1.0f,
        onChange = { v -> onUpdate { it.copy(buttonOpacity = v) } },
    )
    SettingSliderRow(
        label = "Steering Sensitivity",
        valueText = "%.1fx".format(s.steerSensitivity),
        value = s.steerSensitivity,
        range = 0.5f..1.8f,
        onChange = { v -> onUpdate { it.copy(steerSensitivity = v) } },
    )
}

@Composable
private fun GraphicsSettingsTab(
    s: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
) {
    Text("QUALITY PRESET", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GraphicsPreset.entries.forEach { preset ->
            val selected = s.graphicsPreset == preset
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) SignalAmber.copy(alpha = 0.22f) else ObsidianBg,
                border = BorderStroke(1.dp, if (selected) SignalAmber else AsphaltStroke),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onUpdate { it.withPreset(preset) } }
                    .testTag("gfx_preset_${preset.name.lowercase()}"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(preset.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = if (selected) SignalAmber else TextPrimary)
                }
            }
        }
    }

    Text("TARGET FPS CAP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TargetFps.entries.forEach { fps ->
            val selected = s.targetFps == fps
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) EmeraldGo.copy(alpha = 0.22f) else ObsidianBg,
                border = BorderStroke(1.dp, if (selected) EmeraldGo else AsphaltStroke),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { onUpdate { it.copy(targetFps = fps) } }
                    .testTag("fps_cap_${fps.fps}"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("${fps.label} FPS", style = MaterialTheme.typography.labelLarge, color = if (selected) EmeraldGo else TextPrimary)
                }
            }
        }
    }

    SettingToggleRow("Motion Blur", s.motionBlurEnabled) { v -> onUpdate { it.copy(motionBlurEnabled = v) } }
    SettingToggleRow("Real-time Shadows", s.shadowsEnabled) { v -> onUpdate { it.copy(shadowsEnabled = v) } }
    SettingToggleRow("Wet Road & Paint Reflections", s.reflectionsEnabled) { v -> onUpdate { it.copy(reflectionsEnabled = v) } }
    SettingToggleRow("HDR Bloom Glow", s.bloomEnabled) { v -> onUpdate { it.copy(bloomEnabled = v) } }
    SettingToggleRow("Rain VFX Particles", s.rainEffectsEnabled) { v -> onUpdate { it.copy(rainEffectsEnabled = v) } }
    SettingToggleRow("Adaptive Resolution Scaling", s.adaptiveResolution) { v -> onUpdate { it.copy(adaptiveResolution = v) } }
    SettingToggleRow("Show FPS Counter", s.showFpsCounter) { v -> onUpdate { it.copy(showFpsCounter = v) } }
    SettingSliderRow(
        label = "Traffic & NPC Density",
        valueText = "${(s.trafficDensity * 100).toInt()}%",
        value = s.trafficDensity,
        range = 0.30f..1.0f,
        onChange = { v -> onUpdate { it.copy(trafficDensity = v) } },
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, EmeraldGo.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("LIVE AI ENGINE", style = MaterialTheme.typography.labelSmall, color = EmeraldGo)
            Text(
                "Connected via keyless Firebase AI Logic & App Check (no API key needed).",
                fontSize = 11.sp,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun AudioSettingsTab(
    s: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
) {
    SettingSliderRow("Master Volume", "${(s.masterVolume * 100).toInt()}%", s.masterVolume, 0f..1f) { v ->
        onUpdate { it.copy(masterVolume = v) }
    }
    SettingSliderRow("Engine & Exhaust SFX", "${(s.engineVolume * 100).toInt()}%", s.engineVolume, 0f..1f) { v ->
        onUpdate { it.copy(engineVolume = v) }
    }
    SettingSliderRow("Horn & Siren Volume", "${(s.hornSirenVolume * 100).toInt()}%", s.hornSirenVolume, 0f..1f) { v ->
        onUpdate { it.copy(hornSirenVolume = v) }
    }
    SettingSliderRow("Ambient / Rain / Radio", "${(s.ambientRadioVolume * 100).toInt()}%", s.ambientRadioVolume, 0f..1f) { v ->
        onUpdate { it.copy(ambientRadioVolume = v) }
    }
}

@Composable
private fun CameraSettingsTab(
    s: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
) {
    SettingSliderRow("Camera Sensitivity", "%.1fx".format(s.cameraSensitivity), s.cameraSensitivity, 0.4f..2.0f) { v ->
        onUpdate { it.copy(cameraSensitivity = v) }
    }
    SettingSliderRow("Default Field of View", "${s.baseCameraFov.toInt()}°", s.baseCameraFov, 50f..78f) { v ->
        onUpdate { it.copy(baseCameraFov = v) }
    }
    SettingToggleRow("Invert Y-Axis Swipe", s.invertYAxis) { v ->
        onUpdate { it.copy(invertYAxis = v) }
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = NitroCyan, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = NitroCyan,
                activeTrackColor = NitroCyan,
                inactiveTrackColor = AsphaltStroke,
            ),
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = NitroCyan,
                uncheckedTrackColor = ObsidianBg,
                uncheckedBorderColor = AsphaltStroke,
            ),
        )
    }
}
