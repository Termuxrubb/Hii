package com.example.game.render

import android.annotation.SuppressLint
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.SoundEngine
import com.example.game.model.CityDistrict
import com.example.game.model.ControlInputState
import com.example.game.model.GameHudState
import com.example.game.model.VehicleType
import com.example.game.model.WeatherType
import com.example.game.settings.GameSettings
import com.example.game.settings.SettingsRepository
import com.example.game.world.CityWorld
import com.example.game.world.GooglePlacesRepository
import com.google.android.gms.location.LocationServices
import android.util.Log
import com.example.game.ai.AiUiState
import com.example.game.ai.GeminiWorldService
import com.example.game.model.ActiveMission
import com.example.game.model.RoadSurfaceType
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot

class GameViewModel(app: Application) : AndroidViewModel(app) {
    val world = CityWorld()
    val sound = SoundEngine()
    val placesRepo = GooglePlacesRepository()
    val settingsRepo = SettingsRepository(app)
    val geminiService = GeminiWorldService()
    val engine = GameEngine(world, sound)

    private val _hudState = MutableStateFlow(GameHudState())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private val _settingsState = MutableStateFlow(GameSettings())
    val settingsState: StateFlow<GameSettings> = _settingsState.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _isSearchingLocation = MutableStateFlow(false)
    val isSearchingLocation: StateFlow<Boolean> = _isSearchingLocation.asStateFlow()

    private val npcHistory = mutableListOf<Content>()

    init {
        engine.mapsKeyConfigured = placesRepo.isMapsKeyConfigured
        loadDistrict(CityDistrict.MUMBAI_MARINE)

        viewModelScope.launch {
            settingsRepo.settingsFlow.collectLatest { loaded ->
                applySettingsToRuntime(loaded)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                _hudState.value = engine.latestHudState
                delay(50)
            }
        }
    }

    private fun applySettingsToRuntime(s: GameSettings) {
        _settingsState.value = s
        engine.settings = s
        sound.masterVolume = s.masterVolume
        sound.engineVolume = s.engineVolume
        sound.hornSirenVolume = s.hornSirenVolume
        sound.ambientRadioVolume = s.ambientRadioVolume
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val next = transform(_settingsState.value)
        applySettingsToRuntime(next)
        viewModelScope.launch {
            settingsRepo.save(next)
        }
    }

    fun resetSettings() {
        val defaults = GameSettings()
        applySettingsToRuntime(defaults)
        viewModelScope.launch {
            settingsRepo.save(defaults)
        }
        engine.showToast("Settings reset to default", 1.8f)
    }

    fun startGame() {
        engine.isStarted = true
        engine.showToast("Walk to any car or bike and tap ENTER", 3.0f)
    }

    fun loadDistrict(
        district: CityDistrict,
        lat: Double = district.lat,
        lng: Double = district.lng,
        surface: RoadSurfaceType = RoadSurfaceType.ASPHALT,
        locationLabel: String = "",
    ) {
        engine.district = district
        viewModelScope.launch {
            val result = placesRepo.fetchShopsForDistrict(district, lat, lng, world.storefrontSlots, surface)
            engine.applyShops(
                shops = result.shops,
                live = result.isLiveFromGoogle,
                message = result.message,
                surface = result.surfaceType,
                locationLabel = locationLabel,
            )
        }
    }

    fun searchAnywhere(query: String, autoStart: Boolean = false) {
        if (query.trim().length < 2) {
            engine.showToast("Enter a city, town, or village name", 2.0f)
            return
        }
        viewModelScope.launch {
            _isSearchingLocation.value = true
            try {
                val found = placesRepo.searchLocationByQuery(query)
                if (found != null) {
                    loadDistrict(
                        district = CityDistrict.LIVE_GPS,
                        lat = found.lat,
                        lng = found.lng,
                        surface = found.surfaceType,
                        locationLabel = found.shortName,
                    )
                    if (autoStart) startGame()
                } else {
                    engine.showToast("Location not found — try another place", 2.4f)
                }
            } finally {
                _isSearchingLocation.value = false
            }
        }
    }

    fun clearAiDialog() {
        _aiState.value = AiUiState.Idle
    }

    fun requestAiMission() {
        val shops = world.shops
        if (shops.isEmpty()) {
            engine.showToast("Wait for nearby map POIs to load", 2.0f)
            return
        }
        val target = shops.maxByOrNull { hypot(it.x - engine.playerX, it.z - engine.playerZ) } ?: shops.first()
        val distMeters = hypot(target.x - engine.playerX, target.z - engine.playerZ).toInt().coerceAtLeast(45)
        val placeLabel = engine.customLocationName.ifBlank { engine.district.displayName }

        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("Dispatching Gemini mission...")
            try {
                val spec = geminiService.generateMission(
                    districtName = placeLabel,
                    streetName = _hudState.value.streetName.ifBlank { "Central Avenue" },
                    targetShopName = target.name,
                    targetShopCategory = target.category,
                    distanceMeters = distMeters,
                    weather = engine.weather.label,
                    hour = engine.timeOfDayHours,
                )
                engine.startMission(
                    ActiveMission(
                        title = spec.title,
                        briefing = spec.briefing,
                        targetShopName = target.name,
                        targetShopCategory = target.category,
                        targetX = target.x,
                        targetZ = target.z,
                        rewardCash = spec.rewardCash,
                        remainingSec = spec.timeLimitSec.toFloat(),
                        distanceMeters = distMeters,
                        wantedRisk = spec.wantedRisk,
                    ),
                )
                _aiState.value = AiUiState.Success(spec.title, "${spec.briefing}\nTarget: ${target.name} • Reward: $${spec.rewardCash}")
            } catch (e: TimeoutCancellationException) {
                Log.e("GameViewModel", "Mission generation timed out", e)
                _aiState.value = AiUiState.Error("Mission dispatch timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("GameViewModel", "Mission generation failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Failed to generate mission.")
            }
        }
    }

    fun cancelMission() = engine.cancelMission()

    fun triggerRadioChatter() {
        val placeLabel = engine.customLocationName.ifBlank { engine.district.displayName }
        viewModelScope.launch {
            engine.showRadioTicker("Tuning FM Metro Live...")
            try {
                val line = geminiService.streamRadioChatter(
                    districtName = placeLabel,
                    streetName = _hudState.value.streetName.ifBlank { "Main Blvd" },
                    speedKmh = _hudState.value.speedKmh,
                    weather = engine.weather.label,
                    wantedStars = engine.wantedStars,
                    onChunk = { partial -> engine.showRadioTicker("FM: $partial", 8f) },
                )
                if (line.isNotBlank()) engine.showRadioTicker("FM: $line", 9f)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("GameViewModel", "Radio chatter failed", e)
                engine.showRadioTicker("FM static: ${e.localizedMessage ?: "Signal lost"}", 5f)
            }
        }
    }

    fun requestShopGuide(shopName: String, category: String) {
        val placeLabel = engine.customLocationName.ifBlank { engine.district.displayName }
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("Reading local guide for $shopName...")
            try {
                val full = geminiService.streamShopDescription(
                    shopName = shopName,
                    category = category,
                    districtName = placeLabel,
                    weather = engine.weather.label,
                    onChunk = { partial -> _aiState.value = AiUiState.Streaming(shopName, partial) },
                )
                if (full.isNotBlank()) _aiState.value = AiUiState.Success(shopName, full)
                else _aiState.value = AiUiState.Error("No description returned.")
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiUiState.Error("Local guide timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("GameViewModel", "Shop guide failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Could not load shop guide.")
            }
        }
    }

    fun sendNpcMessage(userLine: String) {
        val trimmed = userLine.trim()
        if (trimmed.isEmpty()) return
        val placeLabel = engine.customLocationName.ifBlank { engine.district.displayName }
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("Citizen is responding...")
            try {
                val reply = geminiService.streamNpcReply(
                    history = npcHistory.toList(),
                    userLine = trimmed,
                    districtName = placeLabel,
                    streetName = _hudState.value.streetName.ifBlank { "Main Street" },
                    nearbyShop = _hudState.value.nearbyShopName,
                    weather = engine.weather.label,
                    wantedStars = engine.wantedStars,
                    onChunk = { partial -> _aiState.value = AiUiState.Streaming("Local Citizen", partial) },
                )
                if (reply.isNotBlank()) {
                    npcHistory.add(content("user") { text(trimmed) })
                    npcHistory.add(content("model") { text(reply) })
                    if (npcHistory.size > 10) {
                        npcHistory.removeAt(0)
                        npcHistory.removeAt(0)
                    }
                    _aiState.value = AiUiState.Success("Local Citizen", reply)
                } else {
                    _aiState.value = AiUiState.Error("No reply received.")
                }
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiUiState.Error("Conversation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("GameViewModel", "NPC chat failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Conversation failed.")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun activateLiveGps() {
        val ctx = getApplication<Application>()
        try {
            val fused = LocationServices.getFusedLocationProviderClient(ctx)
            fused.lastLocation
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        loadDistrict(CityDistrict.LIVE_GPS, loc.latitude, loc.longitude)
                    } else {
                        engine.showToast("GPS unavailable — loading Mumbai district", 2.8f)
                        loadDistrict(CityDistrict.MUMBAI_MARINE)
                    }
                }
                .addOnFailureListener {
                    engine.showToast("GPS unavailable — using city district", 2.8f)
                    loadDistrict(CityDistrict.MUMBAI_MARINE)
                }
        } catch (_: Throwable) {
            loadDistrict(CityDistrict.MUMBAI_MARINE)
        }
    }

    fun updateInput(transform: (ControlInputState) -> ControlInputState) {
        engine.input = transform(engine.input)
    }

    fun onCameraDrag(dx: Float, dy: Float) {
        engine.onCameraDrag(dx, dy)
    }

    fun triggerJump() = engine.triggerJump()
    fun triggerPunch() = engine.triggerPunch()
    fun triggerEnterExit() = engine.triggerEnterOrExitVehicle()
    fun spawnVehicle(type: VehicleType) = engine.spawnAndEnterVehicle(type)
    fun toggleLights() = engine.toggleHeadlights()
    fun toggleLeftIndicator() = engine.toggleLeftIndicator()
    fun toggleRightIndicator() = engine.toggleRightIndicator()
    fun cycleCamera() = engine.cycleCameraMode()
    fun repairVehicle() = engine.repairActiveVehicle()

    fun setWeather(weather: WeatherType) {
        engine.weather = weather
        engine.showToast("Weather: ${weather.label}", 1.5f)
    }

    fun setTimeOfDay(hours: Float) {
        engine.timeOfDayHours = hours.coerceIn(0f, 23.95f)
        engine.autoTimeCycle = false
    }

    fun toggleAutoTimeCycle() {
        engine.autoTimeCycle = !engine.autoTimeCycle
    }

    fun toggleMute() {
        sound.isMuted = !sound.isMuted
        engine.showToast(if (sound.isMuted) "Audio Muted" else "Audio ON", 1.2f)
    }

    fun onPause() {
        sound.stop()
    }

    fun onResume() {
        sound.start()
    }

    override fun onCleared() {
        sound.stop()
        super.onCleared()
    }
}
