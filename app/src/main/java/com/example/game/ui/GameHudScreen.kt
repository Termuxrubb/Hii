package com.example.game.ui

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.model.CityDistrict
import com.example.game.model.GameHudState
import com.example.game.model.VehicleType
import com.example.game.model.WeatherType
import com.example.game.render.GameRenderer
import com.example.game.render.GameViewModel
import com.example.ui.theme.AsphaltStroke
import com.example.ui.theme.BrakeCrimson
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.EmeraldGo
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboOrange
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import com.example.game.ai.AiUiState
import com.example.game.settings.GameSettings
import com.example.game.settings.SteeringMode

@Composable
fun GameHudScreen(
    viewModel: GameViewModel,
    hud: GameHudState,
    settings: GameSettings,
    aiState: AiUiState,
    isSearchingLocation: Boolean,
    onRequestLocation: () -> Unit,
) {
    var showGarageSheet by remember { mutableStateOf(false) }
    var showWorldSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var npcChatMode by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // Full-bleed real-time 3D OpenGL ES world viewport
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        viewModel.onCameraDrag(dragAmount.x, dragAmount.y)
                    }
                },
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(GameRenderer(viewModel.engine))
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
        )

        // Subtle speed lines tint during Nitro boost
        if (hud.isBoosting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, NitroCyan.copy(alpha = 0.22f)),
                        ),
                    ),
            )
        }

        if (!hud.isStarted) {
            TitleOverlay(
                hud = hud,
                isSearching = isSearchingLocation,
                onPlay = { viewModel.startGame() },
                onLiveHere = { onRequestLocation() },
                onSearchLocation = { query -> viewModel.searchAnywhere(query, autoStart = false) },
                onPickDistrict = { d ->
                    if (d == CityDistrict.LIVE_GPS) onRequestLocation() else viewModel.loadDistrict(d)
                },
            )
        } else {
            // Active Game HUD
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                // Top Telemetry Row: Minimap + Location badge + Quick actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        MinimapRadar(hud = hud)
                        // Health & Armor bars + Street name
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianBg.copy(alpha = 0.76f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AsphaltStroke.copy(alpha = 0.7f)),
                            modifier = Modifier.width(102.dp),
                        ) {
                            Column(modifier = Modifier.padding(5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                LinearProgressIndicator(
                                    progress = { hud.healthRatio.coerceIn(0f, 1f) },
                                    color = EmeraldGo,
                                    trackColor = AsphaltStroke,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(3.dp)),
                                )
                                LinearProgressIndicator(
                                    progress = { hud.armorRatio.coerceIn(0f, 1f) },
                                    color = NitroCyan,
                                    trackColor = AsphaltStroke,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(3.dp)),
                                )
                            }
                        }
                        if (hud.streetName.isNotEmpty()) {
                            Text(
                                text = "${hud.streetName} • $${hud.playerCash}",
                                fontSize = 9.sp,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(164.dp),
                            )
                        }
                        if (hud.nearbyShopName != null) {
                            ShopBadge(
                                name = hud.nearbyShopName,
                                category = hud.nearbyShopCategory.orEmpty(),
                                isLive = hud.livePlacesActive,
                                onClick = {
                                    npcChatMode = false
                                    viewModel.requestShopGuide(hud.nearbyShopName, hud.nearbyShopCategory.orEmpty())
                                },
                            )
                        }
                    }

                    // Top-Right Action Bar (48dp touch targets!)
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TopGlassButton(
                                icon = Icons.Default.Flag,
                                contentDesc = "Gemini Mission",
                                testTag = "dispatch_mission_button",
                                tint = SignalAmber,
                                onClick = {
                                    npcChatMode = false
                                    viewModel.requestAiMission()
                                },
                            )
                            TopGlassButton(
                                icon = Icons.Default.Radio,
                                contentDesc = "Live FM Radio",
                                testTag = "radio_chatter_button",
                                tint = NitroCyan,
                                onClick = { viewModel.triggerRadioChatter() },
                            )
                            TopGlassButton(
                                icon = Icons.Default.Garage,
                                contentDesc = "Open Garage",
                                testTag = "open_garage_button",
                                tint = NitroCyan,
                                onClick = { showGarageSheet = true; showWorldSheet = false },
                            )
                            TopGlassButton(
                                icon = Icons.Default.WbSunny,
                                contentDesc = "World, Maps & Weather",
                                testTag = "open_world_button",
                                tint = SignalAmber,
                                onClick = { showWorldSheet = true; showGarageSheet = false },
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianBg.copy(alpha = 0.72f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, NitroCyan.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.cycleCamera() }
                                    .testTag("camera_toggle_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Default.Videocam, contentDescription = "Switch Camera", tint = NitroCyan, modifier = Modifier.size(18.dp))
                                    Text(hud.cameraMode.badge, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                            TopGlassButton(
                                icon = Icons.Default.Settings,
                                contentDesc = "Open Settings",
                                testTag = "open_settings_button",
                                tint = TextPrimary,
                                onClick = { showSettingsSheet = true; showGarageSheet = false; showWorldSheet = false },
                            )
                            TopGlassButton(
                                icon = if (hud.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDesc = "Toggle Audio",
                                testTag = "mute_toggle_button",
                                tint = if (hud.isMuted) BrakeCrimson else EmeraldGo,
                                onClick = { viewModel.toggleMute() },
                            )
                        }

                        // Wanted Stars indicator (lights up when colliding with NPCs!)
                        if (hud.wantedStars > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                repeat(5) { idx ->
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Wanted Star",
                                        tint = if (idx < hud.wantedStars) SignalAmber else AsphaltStroke,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        // Compact Clock, Weather & optional FPS pill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBg.copy(alpha = 0.72f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AsphaltStroke.copy(alpha = 0.8f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = formatClock(hud.timeOfDayHours),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalAmber,
                                )
                                Text("•", color = TextMuted, fontSize = 11.sp)
                                Text(
                                    text = hud.weather.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                )
                                if (settings.showFpsCounter) {
                                    Text("•", color = TextMuted, fontSize = 11.sp)
                                    Text(
                                        text = "${hud.currentFps} FPS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldGo,
                                    )
                                }
                            }
                        }

                        // Speedometer cluster when inside vehicle
                        if (hud.isInVehicle) {
                            SpeedometerCluster(hud = hud)
                        }
                    }
                }

                // Active Mission HUD Card & FM Radio Ticker
                hud.activeMission?.let { m ->
                    ActiveMissionPill(
                        mission = m,
                        onCancel = { viewModel.cancelMission() },
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                    )
                }
                AnimatedVisibility(
                    visible = hud.radioTicker != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                ) {
                    RadioTickerBanner(text = hud.radioTicker.orEmpty())
                }

                // Floating Toast Banner
                AnimatedVisibility(
                    visible = hud.statusToast != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianBg.copy(alpha = 0.84f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NitroCyan.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = hud.statusToast.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Context Enter Car/Bike or Talk to NPC Prompt
                Row(
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!hud.isInVehicle && hud.nearNpcAvailable) {
                        Button(
                            onClick = {
                                npcChatMode = true
                                viewModel.sendNpcMessage("Hey, what's happening around here today?")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.height(48.dp).testTag("talk_npc_button"),
                        ) {
                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Talk to citizen", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("TALK", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (!hud.isInVehicle && hud.nearbyVehiclePrompt != null) {
                        Button(
                            onClick = { viewModel.triggerEnterExit() },
                            colors = ButtonDefaults.buttonColors(containerColor = NitroCyan, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("enter_vehicle_prompt"),
                        ) {
                            Icon(
                                imageVector = if (hud.nearbyVehicleIsBike) Icons.Default.TwoWheeler else Icons.Default.DirectionsCar,
                                contentDescription = "Enter vehicle",
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ENTER ${hud.nearbyVehiclePrompt.uppercase()}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                // Secondary Vehicle Controls Bar (Lights, Indicators, Repair, Exit)
                if (hud.isInVehicle) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniTogglePill(
                            label = "L",
                            active = hud.leftIndicatorOn,
                            activeColor = SignalAmber,
                            testTag = "indicator_left_button",
                            onClick = { viewModel.toggleLeftIndicator() },
                        )
                        Spacer(Modifier.width(6.dp))
                        MiniTogglePill(
                            icon = Icons.Default.Highlight,
                            active = hud.headlightsOn,
                            activeColor = if (hud.highBeamOn) NitroCyan else SignalAmber,
                            testTag = "headlights_button",
                            onClick = { viewModel.toggleLights() },
                        )
                        Spacer(Modifier.width(6.dp))
                        MiniTogglePill(
                            label = "R",
                            active = hud.rightIndicatorOn,
                            activeColor = SignalAmber,
                            testTag = "indicator_right_button",
                            onClick = { viewModel.toggleRightIndicator() },
                        )
                        Spacer(Modifier.width(6.dp))
                        MiniTogglePill(
                            icon = Icons.Default.Build,
                            active = hud.damageRatio > 0.25f,
                            activeColor = EmeraldGo,
                            testTag = "repair_vehicle_button",
                            onClick = { viewModel.repairVehicle() },
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = { viewModel.triggerEnterExit() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrakeCrimson.copy(alpha = 0.9f),
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp).testTag("exit_vehicle_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Exit Vehicle", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("EXIT", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Bottom Controls Cluster (respects user Button Opacity & Scale!)
                Box(modifier = Modifier.alpha(settings.buttonOpacity)) {
                    if (!hud.isInVehicle) {
                        OnFootControls(viewModel = viewModel)
                    } else {
                        VehicleControls(viewModel = viewModel, hud = hud, settings = settings)
                    }
                }
            }
        }

        // Garage & Vehicle Fleet Spawner Overlay
        if (showGarageSheet) {
            GarageModal(
                onSelect = { type ->
                    viewModel.spawnVehicle(type)
                    showGarageSheet = false
                },
                onDismiss = { showGarageSheet = false },
            )
        }

        // World, Google Maps District, Day/Night & Weather Overlay
        if (showWorldSheet) {
            WorldSettingsModal(
                hud = hud,
                onSelectDistrict = { d ->
                    if (d == CityDistrict.LIVE_GPS) onRequestLocation() else viewModel.loadDistrict(d)
                },
                onSelectWeather = { viewModel.setWeather(it) },
                onChangeTime = { viewModel.setTimeOfDay(it) },
                onToggleAutoTime = { viewModel.toggleAutoTimeCycle() },
                onDismiss = { showWorldSheet = false },
            )
        }

        // Deep Customizable In-Game Settings Overlay
        if (showSettingsSheet) {
            SettingsModal(
                settings = settings,
                onUpdate = { transform -> viewModel.updateSettings(transform) },
                onReset = { viewModel.resetSettings() },
                onDismiss = { showSettingsSheet = false },
            )
        }

        // Live Gemini Mission / Shop Guide / NPC Chat Dialog Overlay
        if (aiState !is AiUiState.Idle) {
            AiDialogModal(
                state = aiState,
                allowNpcReply = npcChatMode,
                onSendNpcMessage = { msg -> viewModel.sendNpcMessage(msg) },
                onDismiss = {
                    npcChatMode = false
                    viewModel.clearAiDialog()
                },
            )
        }
    }
}

@Composable
private fun TitleOverlay(
    hud: GameHudState,
    isSearching: Boolean,
    onPlay: () -> Unit,
    onLiveHere: () -> Unit,
    onSearchLocation: (String) -> Unit,
    onPickDistrict: (CityDistrict) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        ObsidianBg.copy(alpha = 0.86f),
                        ObsidianBg.copy(alpha = 0.42f),
                        ObsidianBg.copy(alpha = 0.72f),
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Branding + "Live Here" + "Search Anywhere"
            Column(
                modifier = Modifier.weight(1.1f).padding(end = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NitroCyan.copy(alpha = 0.18f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NitroCyan.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = "OPEN WORLD • 3D • ${hud.roadSurfaceType.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NitroCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = "METRO DRIVE",
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Drive any car or bike. Explore live GPS cities, towns & villages worldwide.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                // Search Anywhere interactive bar (OpenStreetMap Nominatim)
                Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 390.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search any city, town, village...", fontSize = 12.sp, color = TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NitroCyan,
                            unfocusedBorderColor = AsphaltStroke,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = ObsidianBg.copy(alpha = 0.72f),
                            unfocusedContainerColor = ObsidianBg.copy(alpha = 0.72f),
                        ),
                        modifier = Modifier.weight(1f).testTag("search_anywhere_input"),
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NitroCyan,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(enabled = !isSearching) { onSearchLocation(searchQuery) }
                            .testTag("search_anywhere_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSearching) {
                                CircularProgressIndicator(color = ObsidianBg, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Search, contentDescription = "Search location", tint = ObsidianBg)
                            }
                        }
                    }
                }
            }

            // Right: Mode selectors + Enter City CTA
            Column(
                modifier = Modifier.widthIn(max = 330.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Button(
                    onClick = onLiveHere,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGo, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("live_here_gps_button"),
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Live GPS Here", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (hud.customLocationName.isNotBlank()) "GPS: ${hud.customLocationName.uppercase()}" else "LIVE HERE (MY GPS)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CityDistrict.entries.filter { it != CityDistrict.LIVE_GPS }) { d ->
                        val selected = d == hud.district
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) NitroCyan.copy(alpha = 0.22f) else CarbonSurface.copy(alpha = 0.78f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) NitroCyan else AsphaltStroke),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { onPickDistrict(d) }
                                .testTag("district_chip_${d.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = d.shortName, tint = if (selected) NitroCyan else TextSecondary, modifier = Modifier.size(14.dp))
                                Text(d.shortName.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (selected) NitroCyan else TextPrimary)
                            }
                        }
                    }
                }

                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(containerColor = NitroCyan, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("play_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Start Game", modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ENTER CITY", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}

@Composable
private fun OnFootControls(viewModel: GameViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        VirtualJoystick(
            onMove = { x, y ->
                viewModel.updateInput { it.copy(moveX = x, moveY = y) }
            },
        )
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HoldActionCircle(
                    label = "SPRINT",
                    icon = Icons.AutoMirrored.Filled.DirectionsRun,
                    accent = SignalAmber,
                    testTag = "sprint_button",
                    onHoldChange = { held -> viewModel.updateInput { it.copy(sprint = held) } },
                )
                TapActionCircle(
                    label = "JUMP",
                    accent = EmeraldGo,
                    testTag = "jump_button",
                    onClick = { viewModel.triggerJump() },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TapActionCircle(
                    label = "PUNCH",
                    icon = Icons.Default.SportsMma,
                    accent = BrakeCrimson,
                    testTag = "punch_button",
                    onClick = { viewModel.triggerPunch() },
                )
                TapActionCircle(
                    label = "CAR",
                    icon = Icons.Default.DirectionsCar,
                    accent = NitroCyan,
                    testTag = "enter_car_fab",
                    onClick = { viewModel.triggerEnterExit() },
                )
            }
        }
    }
}

@Composable
private fun VehicleControls(viewModel: GameViewModel, hud: GameHudState, settings: GameSettings) {
    val sc = settings.buttonScale
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        // Left: Dynamic Steering Mode (Touch Buttons / On-Screen Steering Wheel / Tilt Gyro)
        when (settings.steeringMode) {
            SteeringMode.BUTTONS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldSteerPad(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDesc = "Steer Left",
                        testTag = "steer_left_button",
                        onHold = { held -> viewModel.updateInput { it.copy(steerLeft = held) } },
                    )
                    HoldSteerPad(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDesc = "Steer Right",
                        testTag = "steer_right_button",
                        onHold = { held -> viewModel.updateInput { it.copy(steerRight = held) } },
                    )
                }
            }
            SteeringMode.WHEEL -> {
                OnScreenSteeringWheel(
                    sizeDp = (126f * sc).toInt().coerceIn(96, 168),
                    onSteerAxis = { axis -> viewModel.updateInput { it.copy(steerAxis = axis) } },
                )
            }
            SteeringMode.GYRO -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianBg.copy(alpha = 0.72f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NitroCyan.copy(alpha = 0.65f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("TILT STEER", style = MaterialTheme.typography.labelLarge, color = NitroCyan)
                        Text("Rotate phone left/right", fontSize = 10.sp, color = TextSecondary)
                    }
                }
            }
        }

        // Right: Horn, Drift, Nitro Booster, Brake & Gas pedals
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldActionCircle(
                    label = "HORN",
                    icon = Icons.Default.Campaign,
                    accent = SignalAmber,
                    testTag = "horn_button",
                    sizeDp = (58f * sc).toInt().coerceIn(48, 78),
                    onHoldChange = { held -> viewModel.updateInput { it.copy(horn = held) } },
                )
                HoldActionCircle(
                    label = "NITRO",
                    icon = Icons.Default.ElectricBolt,
                    accent = if (hud.isBoosting) TurboOrange else NitroCyan,
                    testTag = "nitro_booster_button",
                    sizeDp = (64f * sc).toInt().coerceIn(50, 84),
                    onHoldChange = { held -> viewModel.updateInput { it.copy(booster = held) } },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                HoldPedalButton(
                    label = "DRIFT",
                    color = SignalAmber,
                    heightDp = (58f * sc).toInt().coerceIn(48, 78),
                    widthDp = (62f * sc).toInt().coerceIn(52, 82),
                    testTag = "handbrake_drift_button",
                    onHold = { held -> viewModel.updateInput { it.copy(handbrake = held) } },
                )
                HoldPedalButton(
                    label = "BRK",
                    color = BrakeCrimson,
                    heightDp = (66f * sc).toInt().coerceIn(52, 88),
                    widthDp = (62f * sc).toInt().coerceIn(52, 82),
                    testTag = "brake_pedal_button",
                    onHold = { held -> viewModel.updateInput { it.copy(brake = held) } },
                )
                HoldPedalButton(
                    label = "GAS",
                    color = EmeraldGo,
                    heightDp = (84f * sc).toInt().coerceIn(64, 112),
                    widthDp = (70f * sc).toInt().coerceIn(58, 92),
                    testTag = "gas_pedal_button",
                    onHold = { held -> viewModel.updateInput { it.copy(gas = held) } },
                )
            }
        }
    }
}

@Composable
private fun OnScreenSteeringWheel(
    sizeDp: Int,
    onSteerAxis: (Float) -> Unit,
) {
    var wheelAngle by remember { mutableStateOf(0f) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.56f))
            .rotate(wheelAngle)
            .testTag("on_screen_steering_wheel")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { wheelAngle = 0f; onSteerAxis(0f) },
                    onDragCancel = { wheelAngle = 0f; onSteerAxis(0f) },
                ) { change, drag ->
                    change.consume()
                    wheelAngle = (wheelAngle + drag.x * 1.15f).coerceIn(-105f, 105f)
                    onSteerAxis(-wheelAngle / 105f)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val r = size.minDimension * 0.45f
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(color = NitroCyan, radius = r, center = c, style = Stroke(width = 14f))
            drawCircle(color = ObsidianBg, radius = r * 0.28f, center = c)
            drawLine(color = AsphaltStroke, start = Offset(c.x - r, c.y), end = Offset(c.x + r, c.y), strokeWidth = 14f)
            drawLine(color = AsphaltStroke, start = c, end = Offset(c.x, c.y + r), strokeWidth = 14f)
            drawLine(color = SignalAmber, start = Offset(c.x, c.y - r - 8f), end = Offset(c.x, c.y - r + 14f), strokeWidth = 8f)
        }
    }
}

@Composable
private fun VirtualJoystick(onMove: (Float, Float) -> Unit) {
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    val maxR = 46f

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.56f))
            .border(1.5.dp, AsphaltStroke, CircleShape)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f; knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f; knobY = 0f
                        onMove(0f, 0f)
                    },
                ) { change, drag ->
                    change.consume()
                    val nx = knobX + drag.x
                    val ny = knobY + drag.y
                    val d = hypot(nx, ny)
                    if (d > maxR) {
                        knobX = nx / d * maxR
                        knobY = ny / d * maxR
                    } else {
                        knobX = nx; knobY = ny
                    }
                    onMove(knobX / maxR, knobY / maxR)
                }
            },
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(NitroCyan.copy(alpha = 0.85f))
                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HoldSteerPad(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    onHold: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(68.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (pressed) NitroCyan.copy(alpha = 0.85f) else ObsidianBg.copy(alpha = 0.68f))
            .border(1.5.dp, if (pressed) Color.White else AsphaltStroke, RoundedCornerShape(18.dp))
            .testTag(testTag)
            .pointerInteropFilter { ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> { pressed = true; onHold(true); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { pressed = false; onHold(false); true }
                    else -> false
                }
            },
    ) {
        Icon(icon, contentDescription = contentDesc, tint = if (pressed) ObsidianBg else TextPrimary, modifier = Modifier.size(30.dp))
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HoldPedalButton(
    label: String,
    color: Color,
    heightDp: Int,
    widthDp: Int,
    testTag: String,
    onHold: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed) color else ObsidianBg.copy(alpha = 0.72f))
            .border(1.8.dp, color, RoundedCornerShape(16.dp))
            .testTag(testTag)
            .pointerInteropFilter { ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> { pressed = true; onHold(true); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { pressed = false; onHold(false); true }
                    else -> false
                }
            },
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (pressed) ObsidianBg else color)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HoldActionCircle(
    label: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    sizeDp: Int = 56,
    onHoldChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (pressed) accent else ObsidianBg.copy(alpha = 0.72f))
            .border(1.8.dp, accent, CircleShape)
            .testTag(testTag)
            .pointerInteropFilter { ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> { pressed = true; onHoldChange(true); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { pressed = false; onHoldChange(false); true }
                    else -> false
                }
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = if (pressed) ObsidianBg else accent, modifier = Modifier.size(20.dp))
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (pressed) ObsidianBg else TextPrimary)
        }
    }
}

@Composable
private fun TapActionCircle(
    label: String,
    accent: Color,
    testTag: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.72f))
            .border(1.5.dp, accent, CircleShape)
            .clickable { onClick() }
            .testTag(testTag),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (icon == null) accent else TextPrimary)
        }
    }
}

@Composable
private fun TopGlassButton(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg.copy(alpha = 0.72f),
        border = androidx.compose.foundation.BorderStroke(1.dp, AsphaltStroke),
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun MiniTogglePill(
    label: String? = null,
    icon: ImageVector? = null,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) activeColor.copy(alpha = 0.28f) else ObsidianBg.copy(alpha = 0.72f),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (active) activeColor else AsphaltStroke),
        modifier = Modifier
            .size(48.dp)
            .clickable { onClick() }
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = testTag, tint = if (active) activeColor else TextSecondary, modifier = Modifier.size(20.dp))
            } else {
                Text(label.orEmpty(), style = MaterialTheme.typography.labelLarge, color = if (active) activeColor else TextSecondary)
            }
        }
    }
}

@Composable
private fun MinimapRadar(hud: GameHudState) {
    Box(
        modifier = Modifier
            .size(98.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianBg.copy(alpha = 0.78f))
            .border(1.5.dp, AsphaltStroke, RoundedCornerShape(18.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val scale = 0.78f // pixels per world meter

            // Grid roads relative to player
            val roadCenters = floatArrayOf(-112f, -56f, 0f, 56f, 112f)
            for (rc in roadCenters) {
                val dx = (rc - hud.playerX) * scale
                val dz = (rc - hud.playerZ) * scale
                if (cx + dx in 0f..w) {
                    drawLine(Color(0xFF334155), Offset(cx + dx, 0f), Offset(cx + dx, h), strokeWidth = 9f)
                }
                if (cy + dz in 0f..h) {
                    drawLine(Color(0xFF334155), Offset(0f, cy + dz), Offset(w, cy + dz), strokeWidth = 9f)
                }
            }

            // World blips (shops, cars, bikes, police, NPCs)
            for (blip in hud.minimapBlips) {
                val bx = cx + (blip.x - hud.playerX) * scale
                val by = cy + (blip.z - hud.playerZ) * scale
                if (bx !in 4f..(w - 4f) || by !in 4f..(h - 4f)) continue
                val col = when (blip.kind) {
                    2 -> PoliceBlue
                    1 -> TurboOrange
                    4 -> SignalAmber
                    3 -> Color(0xFF90A4AE)
                    else -> Color(0xFFE2E8F0)
                }
                val r = if (blip.kind == 3) 2.2f else 4f
                drawCircle(col, radius = r, center = Offset(bx, by))
            }

            // Active Mission GPS Route Line
            hud.activeMission?.let { m ->
                val tx = (cx + (m.targetX - hud.playerX) * scale).coerceIn(6f, w - 6f)
                val ty = (cy + (m.targetZ - hud.playerZ) * scale).coerceIn(6f, h - 6f)
                drawLine(NitroCyan, Offset(cx, cy), Offset(tx, ty), strokeWidth = 3.5f)
                drawCircle(SignalAmber, radius = 5.5f, center = Offset(tx, ty))
            }

            // Player directional chevron at center
            val yawRad = Math.toRadians(hud.playerYaw.toDouble())
            val fx = sin(yawRad).toFloat()
            val fz = cos(yawRad).toFloat()
            val rx = cos(yawRad).toFloat()
            val rz = -sin(yawRad).toFloat()
            val path = Path().apply {
                moveTo(cx + fx * 8f, cy + fz * 8f)
                lineTo(cx - fx * 6f + rx * 5f, cy - fz * 6f + rz * 5f)
                lineTo(cx - fx * 6f - rx * 5f, cy - fz * 6f - rz * 5f)
                close()
            }
            drawPath(path, NitroCyan)
        }
        Text(
            text = hud.customLocationName.ifBlank { hud.district.shortName }.uppercase(),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp, start = 4.dp, end = 4.dp),
        )
    }
}

@Composable
private fun ShopBadge(name: String, category: String, isLive: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg.copy(alpha = 0.78f),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isLive) EmeraldGo else SignalAmber.copy(alpha = 0.7f)),
        modifier = Modifier
            .clickable { onClick() }
            .testTag("shop_guide_badge"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = (if (isLive) "LIVE • " else "") + category + " • INFO",
                fontSize = 9.sp,
                color = if (isLive) EmeraldGo else SignalAmber,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SpeedometerCluster(hud: GameHudState) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianBg.copy(alpha = 0.80f),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (hud.isBoosting) NitroCyan else AsphaltStroke),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).width(126.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 7f, cap = StrokeCap.Round)
                    drawArc(
                        color = AsphaltStroke,
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        style = stroke,
                        size = Size(size.width, size.height),
                    )
                    drawArc(
                        color = if (hud.isBoosting) TurboOrange else if (hud.rpmRatio > 0.82f) BrakeCrimson else NitroCyan,
                        startAngle = 140f,
                        sweepAngle = 260f * hud.rpmRatio.coerceIn(0f, 1f),
                        useCenter = false,
                        style = stroke,
                        size = Size(size.width, size.height),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = hud.speedKmh.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                    )
                    Text("KM/H", fontSize = 8.sp, color = TextSecondary)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "G${hud.gear}",
                    style = MaterialTheme.typography.labelLarge,
                    color = SignalAmber,
                )
                Text(
                    text = hud.vehicleName,
                    fontSize = 10.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LinearProgressIndicator(
                progress = { hud.nitroRatio.coerceIn(0f, 1f) },
                color = if (hud.isBoosting) TurboOrange else NitroCyan,
                trackColor = AsphaltStroke,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
            )
            if (hud.damageRatio > 0.05f) {
                LinearProgressIndicator(
                    progress = { (1f - hud.damageRatio).coerceIn(0f, 1f) },
                    color = if (hud.damageRatio > 0.6f) BrakeCrimson else SignalAmber,
                    trackColor = AsphaltStroke,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

@Composable
private fun GarageModal(
    onSelect: (VehicleType) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.72f))
            .clickable { onDismiss() }
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CarbonSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, AsphaltStroke),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(enabled = false) {},
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("VEHICLE FLEET", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Garage", tint = TextSecondary)
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(340.dp),
                ) {
                    items(VehicleType.entries) { type ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianBg.copy(alpha = 0.75f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AsphaltStroke),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(type) }
                                .testTag("spawn_${type.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(type.defaultColor).copy(alpha = 0.25f)),
                                    ) {
                                        Icon(
                                            imageVector = if (type.isBike) Icons.Default.TwoWheeler else Icons.Default.DirectionsCar,
                                            contentDescription = type.displayName,
                                            tint = Color(type.defaultColor),
                                        )
                                    }
                                    Column {
                                        Text(type.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            "${type.shortTag} • Top ${type.maxSpeedKmh.toInt()} km/h",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                                Text("DRIVE", style = MaterialTheme.typography.labelLarge, color = NitroCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldSettingsModal(
    hud: GameHudState,
    onSelectDistrict: (CityDistrict) -> Unit,
    onSelectWeather: (WeatherType) -> Unit,
    onChangeTime: (Float) -> Unit,
    onToggleAutoTime: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.72f))
            .clickable { onDismiss() }
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CarbonSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, AsphaltStroke),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(enabled = false) {},
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Public, contentDescription = "World", tint = NitroCyan)
                        Text("WORLD & WEATHER", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close World Menu", tint = TextSecondary)
                    }
                }

                // District selector + Live GPS
                Text("AREA & GOOGLE MAPS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CityDistrict.entries) { d ->
                        val active = hud.district == d
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) NitroCyan.copy(alpha = 0.22f) else ObsidianBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (active) NitroCyan else AsphaltStroke),
                            modifier = Modifier.height(48.dp).clickable { onSelectDistrict(d) },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(d.shortName, style = MaterialTheme.typography.labelLarge, color = if (active) NitroCyan else TextPrimary)
                            }
                        }
                    }
                }
                Text(
                    text = if (hud.livePlacesActive) "Live Google Places POIs active" else if (hud.mapsKeyConfigured) "MAPS_API_KEY set • waiting for network" else "Preset city POIs active • add MAPS_API_KEY in Secrets for live Google shop signboards",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hud.livePlacesActive) EmeraldGo else SignalAmber,
                )

                // Weather selector
                Text("WEATHER", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeatherType.entries.forEach { w ->
                        val active = hud.weather == w
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) NitroCyan.copy(alpha = 0.22f) else ObsidianBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (active) NitroCyan else AsphaltStroke),
                            modifier = Modifier.weight(1f).height(48.dp).clickable { onSelectWeather(w) }.testTag("weather_${w.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(w.label, style = MaterialTheme.typography.labelLarge, color = if (active) NitroCyan else TextPrimary)
                            }
                        }
                    }
                }

                // 24-Hour Day-Night Cycle Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("TIME OF DAY: ${formatClock(hud.timeOfDayHours)}", style = MaterialTheme.typography.labelSmall, color = SignalAmber)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hud.autoTimeCycle) EmeraldGo.copy(alpha = 0.2f) else ObsidianBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (hud.autoTimeCycle) EmeraldGo else AsphaltStroke),
                        modifier = Modifier.clickable { onToggleAutoTime() }.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(if (hud.autoTimeCycle) "AUTO ON" else "MANUAL", fontSize = 10.sp, color = if (hud.autoTimeCycle) EmeraldGo else TextSecondary, fontWeight = FontWeight.Bold)
                    }
                }
                Slider(
                    value = hud.timeOfDayHours,
                    onValueChange = onChangeTime,
                    valueRange = 0f..23.9f,
                    colors = SliderDefaults.colors(thumbColor = SignalAmber, activeTrackColor = SignalAmber),
                    modifier = Modifier.testTag("time_of_day_slider"),
                )
            }
        }
    }
}

private fun formatClock(hours: Float): String {
    val h = hours.toInt().coerceIn(0, 23)
    val m = ((hours - h) * 60f).toInt().coerceIn(0, 59)
    return "%02d:%02d".format(h, m)
}
