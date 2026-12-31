package com.example.game.model

enum class WeatherType(val label: String) {
    CLEAR("Clear"),
    OVERCAST("Overcast"),
    RAIN("Rain"),
    FOG("Fog"),
}

enum class CameraMode(val label: String, val badge: String) {
    THIRD_PERSON("3rd Person", "3RD"),
    SECOND_PERSON("2nd / Action", "2ND"),
    FIRST_PERSON("1st Person", "1ST"),
}

enum class CityDistrict(
    val displayName: String,
    val shortName: String,
    val lat: Double,
    val lng: Double,
) {
    MUMBAI_MARINE("Marine Drive, Mumbai", "Mumbai", 18.9432, 72.8235),
    DELHI_CP("Connaught Place, Delhi", "Delhi", 28.6315, 77.2167),
    TOKYO_SHIBUYA("Shibuya Crossing, Tokyo", "Tokyo", 35.6595, 139.7004),
    NEW_YORK_SOHO("SoHo Broadway, NYC", "New York", 40.7233, -74.0030),
    LIVE_GPS("Live GPS Location", "GPS Live", 18.9432, 72.8235),
}

enum class VehicleType(
    val displayName: String,
    val shortTag: String,
    val isBike: Boolean,
    val length: Float,
    val width: Float,
    val height: Float,
    val wheelbase: Float,
    val wheelRadius: Float,
    val massKg: Float,
    val maxSpeedKmh: Float,
    val accelPower: Float,
    val brakePower: Float,
    val grip: Float,
    val driftSlip: Float,
    val nitroBoost: Float,
    val hornFreqA: Float,
    val hornFreqB: Float,
    val defaultColor: Int,
) {
    SUPERCAR(
        "Apex GT-R", "Super", false, 4.5f, 1.98f, 1.18f, 2.75f, 0.36f,
        1420f, 315f, 22f, 28f, 1.18f, 0.72f, 1.78f, 440f, 554f, 0xFF00C2E8.toInt(),
    ),
    SPORTS_COUPE(
        "Vipera RS", "Sport", false, 4.38f, 1.90f, 1.28f, 2.68f, 0.35f,
        1480f, 278f, 18.5f, 25f, 1.10f, 0.68f, 1.68f, 420f, 520f, 0xFFE53935.toInt(),
    ),
    LUXURY_SEDAN(
        "Sovereign V8", "Sedan", false, 4.85f, 1.90f, 1.44f, 2.95f, 0.36f,
        1820f, 240f, 14.5f, 22f, 1.02f, 0.80f, 1.50f, 370f, 465f, 0xFFCFD8DC.toInt(),
    ),
    RUGGED_SUV(
        "Atlas 4x4", "SUV", false, 4.78f, 2.04f, 1.88f, 2.92f, 0.44f,
        2280f, 205f, 13.0f, 20f, 0.96f, 0.86f, 1.45f, 245f, 308f, 0xFF2E5940.toInt(),
    ),
    CITY_TAXI(
        "Metro Cab", "Taxi", false, 4.46f, 1.82f, 1.48f, 2.70f, 0.34f,
        1520f, 192f, 12.2f, 21f, 0.98f, 0.78f, 1.42f, 395f, 498f, 0xFFFFB800.toInt(),
    ),
    POLICE_CRUISER(
        "Interceptor PD", "Police", false, 4.72f, 1.92f, 1.50f, 2.86f, 0.36f,
        1750f, 268f, 17.8f, 26f, 1.12f, 0.74f, 1.65f, 520f, 660f, 0xFF152238.toInt(),
    ),
    SPORTBIKE(
        "Kuro 1000RR", "Bike", true, 2.08f, 0.78f, 1.14f, 1.44f, 0.32f,
        205f, 295f, 26f, 28f, 1.15f, 0.82f, 1.85f, 760f, 760f, 0xFFFF5252.toInt(),
    ),
    CRUISER_MOTO(
        "Ironhawk V2", "Cruiser", true, 2.34f, 0.92f, 1.12f, 1.62f, 0.34f,
        310f, 210f, 16f, 22f, 1.00f, 0.85f, 1.55f, 340f, 410f, 0xFF2B303A.toInt(),
    ),
    SCOOTER(
        "Volt City 125", "Scooter", true, 1.82f, 0.72f, 1.10f, 1.28f, 0.24f,
        118f, 118f, 12f, 18f, 1.02f, 0.90f, 1.40f, 890f, 890f, 0xFF26A69A.toInt(),
    ),
    DIRT_BIKE(
        "Terra X 450", "Dirt", true, 2.16f, 0.82f, 1.24f, 1.50f, 0.34f,
        115f, 185f, 21f, 24f, 1.08f, 0.70f, 1.60f, 810f, 810f, 0xFFFF9100.toInt(),
    ),
}

enum class TrafficSignalPhase {
    GREEN_NS,
    YELLOW_NS,
    GREEN_EW,
    YELLOW_EW,
}

enum class NpcBehaviorState {
    WALK_SIDEWALK,
    CROSSING,
    PHONE_CALL,
    WAITING_SHOP,
    EVADE_JUMP,
    FLEEING,
    RAGDOLL,
    GETTING_UP,
}

data class ShopPoi(
    val id: String,
    val name: String,
    val category: String,
    val x: Float,
    val z: Float,
    val facingYaw: Float,
    val accentColor: Int,
    val isLiveFromGoogle: Boolean = false,
)

data class MinimapBlip(
    val x: Float,
    val z: Float,
    val kind: Int, // 0=car, 1=bike, 2=police, 3=npc, 4=shop
    val yaw: Float = 0f,
)

enum class RoadSurfaceType(val label: String) {
    ASPHALT("City Asphalt"),
    CONCRETE("Town Concrete"),
    GRAVEL_RURAL("Rural Gravel"),
}

data class SearchedLocation(
    val displayName: String,
    val shortName: String,
    val lat: Double,
    val lng: Double,
    val surfaceType: RoadSurfaceType,
)

data class ActiveMission(
    val title: String,
    val briefing: String,
    val targetShopName: String,
    val targetShopCategory: String,
    val targetX: Float,
    val targetZ: Float,
    val rewardCash: Int,
    val remainingSec: Float,
    val distanceMeters: Int,
    val wantedRisk: Int,
)

data class GameHudState(
    val isStarted: Boolean = false,
    val isInVehicle: Boolean = false,
    val vehicleName: String = "",
    val vehicleType: VehicleType? = null,
    val isBike: Boolean = false,
    val speedKmh: Int = 0,
    val rpmRatio: Float = 0.08f,
    val gear: String = "N",
    val nitroRatio: Float = 1f,
    val isBoosting: Boolean = false,
    val isHonking: Boolean = false,
    val isDrifting: Boolean = false,
    val headlightsOn: Boolean = false,
    val highBeamOn: Boolean = false,
    val leftIndicatorOn: Boolean = false,
    val rightIndicatorOn: Boolean = false,
    val damageRatio: Float = 0f,
    val nearbyVehiclePrompt: String? = null,
    val nearbyVehicleIsBike: Boolean = false,
    val nearbyShopName: String? = null,
    val nearbyShopCategory: String? = null,
    val nearNpcAvailable: Boolean = false,
    val timeOfDayHours: Float = 16.5f,
    val autoTimeCycle: Boolean = true,
    val weather: WeatherType = WeatherType.CLEAR,
    val cameraMode: CameraMode = CameraMode.THIRD_PERSON,
    val district: CityDistrict = CityDistrict.MUMBAI_MARINE,
    val customLocationName: String = "",
    val roadSurfaceType: RoadSurfaceType = RoadSurfaceType.ASPHALT,
    val livePlacesActive: Boolean = false,
    val mapsKeyConfigured: Boolean = false,
    val statusToast: String? = null,
    val radioTicker: String? = null,
    val isMuted: Boolean = false,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val npcCount: Int = 0,
    val vehicleCount: Int = 0,
    val wantedStars: Int = 0,
    val healthRatio: Float = 1f,
    val armorRatio: Float = 1f,
    val playerCash: Int = 1200,
    val activeMission: ActiveMission? = null,
    val streetName: String = "",
    val currentFps: Int = 60,
    val minimapBlips: List<MinimapBlip> = emptyList(),
)

data class ControlInputState(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val sprint: Boolean = false,
    val steerLeft: Boolean = false,
    val steerRight: Boolean = false,
    val steerAxis: Float = 0f, // analog steering from On-Screen Wheel or Tilt/Gyro (-1..+1, +left)
    val gas: Boolean = false,
    val brake: Boolean = false,
    val handbrake: Boolean = false,
    val horn: Boolean = false,
    val booster: Boolean = false,
)
