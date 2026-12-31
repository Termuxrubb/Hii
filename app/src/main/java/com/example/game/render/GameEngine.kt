package com.example.game.render

import com.example.game.audio.SoundEngine
import com.example.game.character.CharacterAppearance
import com.example.game.character.CharacterPose
import com.example.game.character.NpcAgent
import com.example.game.model.CameraMode
import com.example.game.model.CityDistrict
import com.example.game.model.ControlInputState
import com.example.game.model.GameHudState
import com.example.game.model.MinimapBlip
import com.example.game.model.NpcBehaviorState
import com.example.game.model.ShopPoi
import com.example.game.model.VehicleType
import com.example.game.model.WeatherType
import com.example.game.vehicle.VehicleEntity
import com.example.game.world.CityWorld
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

import com.example.game.model.ActiveMission
import com.example.game.model.RoadSurfaceType

class SmokeParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vy: Float = 0f,
    var scale: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 1f,
    var active: Boolean = false,
)

class SkidMark(
    var x: Float = 0f,
    var z: Float = 0f,
    var yawDeg: Float = 0f,
    var width: Float = 0.28f,
    var life: Float = 0f,
)

class RainDrop(
    var x: Float,
    var y: Float,
    var z: Float,
    var speed: Float,
)

class GameEngine(
    val world: CityWorld,
    val sound: SoundEngine,
) {
    @Volatile var input = ControlInputState()
    @Volatile var isStarted = false
    @Volatile var timeOfDayHours = 17.2f // Golden hour launch!
    @Volatile var autoTimeCycle = true
    @Volatile var weather = WeatherType.CLEAR
    @Volatile var cameraMode = CameraMode.THIRD_PERSON
    @Volatile var district = CityDistrict.MUMBAI_MARINE
    @Volatile var customLocationName = ""
    @Volatile var roadSurfaceType = RoadSurfaceType.ASPHALT
    @Volatile var livePlacesActive = false
    @Volatile var mapsKeyConfigured = false
    @Volatile var settings = com.example.game.settings.GameSettings()
    @Volatile private var toastText: String? = null
    @Volatile private var toastTimer = 0f
    @Volatile private var radioTickerText: String? = null
    @Volatile private var radioTickerTimer = 0f

    var healthRatio = 1f
    var armorRatio = 1f
    var wantedStars = 0
    var playerCash = 1200
    var activeMission: ActiveMission? = null
    private var wantedDecayTimer = 0f
    private var fpsAccumSec = 0f
    private var fpsFrames = 0
    var currentFps = 60

    // Player protagonist state
    val protagonistAppearance = CharacterAppearance(
        skinColor = 0xFFC58C63.toInt(),
        hairColor = 0xFF1A1614.toInt(),
        topColor = 0xFF1A222E.toInt(), // Fitted dark athletic bomber jacket
        bottomColor = 0xFF283A52.toInt(), // Indigo denim jeans
        shoeColor = 0xFFECEFF1.toInt(),
        eyeColor = 0xFF2E4B3C.toInt(),
        scale = 1.04f,
        muscleScale = 1.14f, // Muscular sculpted build!
        isProtagonist = true,
    )

    var playerX = -9.2f
    var playerZ = 6.0f
    var playerY = 0.18f
    var playerYawDeg = 90f
    var playerSpeedNorm = 0f
    var playerStridePhase = 0f
    var playerJumpY = 0f
    var playerJumpVel = 0f
    var playerPunchTimer = 0f
    var playerPunchRight = true
    var playerBreathPhase = 0f
    var playerBlinkTimer = 2.4f
    var playerSweatLevel = 0.12f

    var activeVehicle: VehicleEntity? = null
    val vehicles = ArrayList<VehicleEntity>()
    val npcs = ArrayList<NpcAgent>()
    val smokeParticles = ArrayList<SmokeParticle>(96)
    val skidMarks = ArrayList<SkidMark>(144)
    private var skidWriteIdx = 0
    val rainDrops = ArrayList<RainDrop>()

    // Multi-angle camera rig (1st, 2nd/Action, 3rd Person with smooth damping & wall avoidance)
    val cameraRig = CameraRig()
    var camYawDeg: Float
        get() = cameraRig.orbitYawDeg
        set(value) { cameraRig.orbitYawDeg = value }
    val camPosX: Float get() = cameraRig.posX
    val camPosY: Float get() = cameraRig.posY
    val camPosZ: Float get() = cameraRig.posZ
    val camLookX: Float get() = cameraRig.lookX
    val camLookY: Float get() = cameraRig.lookY
    val camLookZ: Float get() = cameraRig.lookZ
    val camFov: Float get() = cameraRig.fov
    val camRollDeg: Float get() = cameraRig.rollDeg
    var camShake: Float
        get() = cameraRig.shake
        set(value) { cameraRig.shake = value }
    var worldTimeSec = 0f

    private var prevGear = 1
    private var hudAccum = 0f
    private var nextVehicleId = 1
    private var pendingShopsReload = false

    @Volatile var latestHudState = GameHudState()
        private set

    init {
        repeat(96) { smokeParticles.add(SmokeParticle()) }
        repeat(144) { skidMarks.add(SkidMark()) }
        spawnInitialFleet()
        spawnLivingNpcs()
        initRainPool()
        snapCameraImmediate()
    }

    fun showToast(msg: String, duration: Float = 2.8f) {
        toastText = msg
        toastTimer = duration
    }

    fun showRadioTicker(msg: String, duration: Float = 7.5f) {
        radioTickerText = msg
        radioTickerTimer = duration
    }

    fun startMission(mission: ActiveMission) {
        activeMission = mission
        if (mission.wantedRisk > 0 && wantedStars < mission.wantedRisk) {
            raiseWantedLevel(1)
        }
        showToast("MISSION: ${mission.title}", 3.0f)
    }

    fun cancelMission() {
        activeMission = null
        showToast("Mission cancelled", 1.5f)
    }

    fun applyShops(
        shops: List<ShopPoi>,
        live: Boolean,
        message: String,
        surface: RoadSurfaceType = RoadSurfaceType.ASPHALT,
        locationLabel: String = "",
    ) {
        world.shops = shops
        livePlacesActive = live
        roadSurfaceType = surface
        customLocationName = locationLabel
        pendingShopsReload = true
        showToast(message, 3.2f)
    }

    fun consumeShopsReloadFlag(): Boolean {
        if (!pendingShopsReload) return false
        pendingShopsReload = false
        return true
    }

    private fun spawnInitialFleet() {
        vehicles.clear()
        // Curated parked showcase right beside spawn so the player can immediately admire & enter any car/bike!
        vehicles.add(VehicleEntity(nextVehicleId++, VehicleType.SUPERCAR, -3.5f, 4.0f, yawDeg = 0f, isParked = true, bodyColor = 0xFF00C2E8.toInt()))
        vehicles.add(VehicleEntity(nextVehicleId++, VehicleType.SPORTBIKE, -7.2f, 1.5f, yawDeg = 18f, isParked = true, bodyColor = 0xFFFF3D3D.toInt()))
        vehicles.add(VehicleEntity(nextVehicleId++, VehicleType.RUGGED_SUV, 3.6f, -12.0f, yawDeg = 0f, isParked = true, bodyColor = 0xFF2B5B42.toInt()))
        vehicles.add(VehicleEntity(nextVehicleId++, VehicleType.SPORTS_COUPE, -14.5f, -3.6f, yawDeg = 90f, isParked = true, bodyColor = 0xFFE53935.toInt()))
        vehicles.add(VehicleEntity(nextVehicleId++, VehicleType.CRUISER_MOTO, 12.0f, 3.6f, yawDeg = -90f, isParked = true, bodyColor = 0xFF263238.toInt()))
        vehicles.add(VehicleEntity(nextVehicleId++, VehicleType.SCOOTER, -3.4f, 14.5f, yawDeg = 0f, isParked = true, bodyColor = 0xFF26A69A.toInt()))
        vehicles.add(VehicleEntity(nextVehicleId++, VehicleType.DIRT_BIKE, 18.0f, -3.4f, yawDeg = 90f, isParked = true, bodyColor = 0xFFFF9100.toInt()))

        // Living AI traffic roaming multi-lane avenues (player can hijack ANY of them!)
        val aiSpecs = listOf(
            Triple(VehicleType.LUXURY_SEDAN, 56f, true),
            Triple(VehicleType.CITY_TAXI, 0f, true),
            Triple(VehicleType.POLICE_CRUISER, -56f, true),
            Triple(VehicleType.SUPERCAR, 56f, false),
            Triple(VehicleType.CITY_TAXI, 0f, false),
            Triple(VehicleType.RUGGED_SUV, -56f, false),
            Triple(VehicleType.SPORTS_COUPE, 56f, true),
            Triple(VehicleType.LUXURY_SEDAN, -56f, false),
            Triple(VehicleType.POLICE_CRUISER, 0f, false),
        )
        aiSpecs.forEachIndexed { idx, (type, roadCenter, isNS) ->
            val dir = if (idx % 2 == 0) 1f else -1f
            val laneOff = 3.2f * dir
            val posAlong = -90f + idx * 24f
            val x = if (isNS) roadCenter + laneOff else posAlong
            val z = if (isNS) posAlong else roadCenter - laneOff
            val yaw = if (isNS) (if (dir > 0f) 0f else 180f) else (if (dir > 0f) 90f else -90f)
            val v = VehicleEntity(
                id = nextVehicleId++,
                type = type,
                x = x,
                z = z,
                yawDeg = yaw,
                isTrafficAi = true,
                aiAxisNS = isNS,
                aiDirection = dir,
                bodyColor = type.defaultColor,
            )
            v.speed = 6f + (idx % 4) * 1.4f
            vehicles.add(v)
        }
    }

    private fun spawnLivingNpcs() {
        npcs.clear()
        val skinTones = intArrayOf(0xFFD8A57E.toInt(), 0xFFC0835A.toInt(), 0xFF8D5B3C.toInt(), 0xFFEBC3A2.toInt(), 0xFFA97049.toInt())
        val shirts = intArrayOf(0xFFD32F2F.toInt(), 0xFF1976D2.toInt(), 0xFF388E3C.toInt(), 0xFFF57C00.toInt(), 0xFF7B1FA2.toInt(), 0xFFECEFF1.toInt(), 0xFF00838F.toInt())
        val pants = intArrayOf(0xFF263238.toInt(), 0xFF37474F.toInt(), 0xFF1E3A5F.toInt(), 0xFF4E342E.toInt())
        val hairs = intArrayOf(0xFF181512.toInt(), 0xFF3E2723.toInt(), 0xFF212121.toInt(), 0xFF5D4037.toInt())

        for (i in 0 until 22) {
            val road = world.roadCenters[i % 3 + 1] // inner avenues
            val onNS = i % 2 == 0
            val side = if (i % 4 < 2) -1f else 1f
            val sidewalkOffset = world.roadWidth * 0.5f + 1.8f
            val along = -80f + (i * 17f) % 160f
            val x = if (onNS) road + side * sidewalkOffset else along
            val z = if (onNS) along else road + side * sidewalkOffset
            val dir = if (i % 3 == 0) -1f else 1f
            val state = when {
                i % 5 == 0 -> NpcBehaviorState.PHONE_CALL
                i % 7 == 0 -> NpcBehaviorState.WAITING_SHOP
                else -> NpcBehaviorState.WALK_SIDEWALK
            }
            npcs.add(
                NpcAgent(
                    id = i,
                    x = x,
                    z = z,
                    y = 0.18f,
                    walkDirX = if (onNS) 0f else dir,
                    walkDirZ = if (onNS) dir else 0f,
                    yawDeg = if (onNS) (if (dir > 0f) 0f else 180f) else (if (dir > 0f) 90f else -90f),
                    speed = 1.2f + (i % 3) * 0.35f,
                    state = state,
                    stateTimer = 3f + (i % 5) * 1.4f,
                    stridePhase = i * 0.7f,
                    appearance = CharacterAppearance(
                        skinColor = skinTones[i % skinTones.size],
                        hairColor = hairs[i % hairs.size],
                        topColor = shirts[i % shirts.size],
                        bottomColor = pants[i % pants.size],
                        shoeColor = 0xFF212121.toInt(),
                        eyeColor = 0xFF1E1A18.toInt(),
                        scale = 0.94f + (i % 4) * 0.04f,
                        muscleScale = 0.94f + (i % 3) * 0.06f,
                    ),
                ),
            )
        }
    }

    private fun initRainPool() {
        rainDrops.clear()
        for (i in 0 until 140) {
            rainDrops.add(
                RainDrop(
                    x = (Random.nextFloat() - 0.5f) * 34f,
                    y = Random.nextFloat() * 18f,
                    z = (Random.nextFloat() - 0.5f) * 34f,
                    speed = 19f + Random.nextFloat() * 9f,
                ),
            )
        }
    }

    fun onCameraDrag(dx: Float, dy: Float) {
        cameraRig.onTouchOrbit(dx, dy, settings.cameraSensitivity, settings.invertYAxis)
    }

    fun triggerJump() {
        if (activeVehicle != null) return
        if (playerJumpY <= 0.02f) {
            playerJumpVel = 6.2f
        }
    }

    fun triggerPunch() {
        if (activeVehicle != null || playerPunchTimer > 0.05f) return
        playerPunchTimer = 1.0f
        playerPunchRight = !playerPunchRight
        sound.triggerPunch()
        // Check melee hit cone on nearby NPCs
        val fwdX = sin(Math.toRadians(playerYawDeg.toDouble())).toFloat()
        val fwdZ = cos(Math.toRadians(playerYawDeg.toDouble())).toFloat()
        for (npc in npcs) {
            val dx = npc.x - playerX
            val dz = npc.z - playerZ
            val dist = hypot(dx, dz)
            if (dist < 2.2f && (dx * fwdX + dz * fwdZ) > 0.2f * dist) {
                npc.state = NpcBehaviorState.RAGDOLL
                npc.stateTimer = 2.6f
                npc.vx = fwdX * 7.5f
                npc.vz = fwdZ * 7.5f
                sound.triggerCrash(0.45f)
                camShake = 0.25f
                raiseWantedLevel(1)
                break
            }
        }
    }

    private fun raiseWantedLevel(by: Int) {
        wantedStars = (wantedStars + by).coerceIn(0, 5)
        wantedDecayTimer = 14f
    }

    fun triggerEnterOrExitVehicle() {
        val current = activeVehicle
        if (current != null) {
            // Exit vehicle gracefully to driver side
            val sideRad = Math.toRadians((current.yawDeg + 90f).toDouble())
            playerX = world.clampToWorld(current.x + sin(sideRad).toFloat() * (if (current.type.isBike) 1.3f else 2.0f))
            playerZ = world.clampToWorld(current.z + cos(sideRad).toFloat() * (if (current.type.isBike) 1.3f else 2.0f))
            playerY = world.sampleGroundHeight(playerX, playerZ)
            playerYawDeg = current.yawDeg
            current.driverSeatOccupied = false
            current.isBoosting = false
            current.isHonking = false
            current.isDrifting = false
            activeVehicle = null
            showToast("Exited ${current.type.displayName}", 1.6f)
            return
        }

        val nearest = findNearestVehicle(4.8f) ?: return
        nearest.isTrafficAi = false
        nearest.isParked = false
        nearest.driverSeatOccupied = true
        nearest.headlightsOn = isNightTime()
        activeVehicle = nearest
        camYawDeg = 0f
        prevGear = nearest.gear
        showToast("Driving ${nearest.type.displayName}", 2.0f)
    }

    fun spawnAndEnterVehicle(type: VehicleType) {
        val prev = activeVehicle
        val spawnX: Float
        val spawnZ: Float
        val spawnYaw: Float
        if (prev != null) {
            spawnX = prev.x
            spawnZ = prev.z
            spawnYaw = prev.yawDeg
            prev.driverSeatOccupied = false
            prev.isParked = true
        } else {
            val rad = Math.toRadians(playerYawDeg.toDouble())
            spawnX = world.clampToWorld(playerX + sin(rad).toFloat() * 2.2f)
            spawnZ = world.clampToWorld(playerZ + cos(rad).toFloat() * 2.2f)
            spawnYaw = playerYawDeg
        }
        val newVeh = VehicleEntity(
            id = nextVehicleId++,
            type = type,
            x = spawnX,
            z = spawnZ,
            yawDeg = spawnYaw,
            bodyColor = type.defaultColor,
        ).apply {
            driverSeatOccupied = true
            headlightsOn = isNightTime()
        }
        vehicles.add(newVeh)
        activeVehicle = newVeh
        camYawDeg = 0f
        showToast("${type.displayName} delivered!", 2.0f)
    }

    fun toggleHeadlights() {
        val v = activeVehicle ?: return
        if (!v.headlightsOn) {
            v.headlightsOn = true
            v.highBeamOn = false
            showToast("Low Beam ON", 1.2f)
        } else if (!v.highBeamOn) {
            v.highBeamOn = true
            showToast("High Beam ON", 1.2f)
        } else {
            v.headlightsOn = false
            v.highBeamOn = false
            showToast("Lights OFF", 1.2f)
        }
    }

    fun toggleLeftIndicator() {
        val v = activeVehicle ?: return
        v.leftIndicatorOn = !v.leftIndicatorOn
        if (v.leftIndicatorOn) v.rightIndicatorOn = false
    }

    fun toggleRightIndicator() {
        val v = activeVehicle ?: return
        v.rightIndicatorOn = !v.rightIndicatorOn
        if (v.rightIndicatorOn) v.leftIndicatorOn = false
    }

    fun cycleCameraMode() {
        val modes = CameraMode.entries
        cameraMode = modes[(cameraMode.ordinal + 1) % modes.size]
        showToast("Camera: ${cameraMode.label}", 1.2f)
    }

    fun repairActiveVehicle() {
        activeVehicle?.let {
            it.damageRatio = 0f
            it.nitroRatio = 1f
            showToast("Vehicle Repaired & Nitro Full", 1.8f)
        }
    }

    fun isNightTime(): Boolean = timeOfDayHours < 6.0f || timeOfDayHours > 18.8f

    fun getNightAmount(): Float {
        return when {
            timeOfDayHours in 7.0f..17.2f -> 0f
            timeOfDayHours in 17.2f..19.5f -> (timeOfDayHours - 17.2f) / 2.3f
            timeOfDayHours in 4.8f..7.0f -> 1f - (timeOfDayHours - 4.8f) / 2.2f
            else -> 1f
        }.coerceIn(0f, 1f)
    }

    fun getWetness(): Float = when (weather) {
        WeatherType.RAIN -> 0.92f
        WeatherType.OVERCAST -> 0.25f
        WeatherType.FOG -> 0.18f
        WeatherType.CLEAR -> 0f
    }

    private fun findNearestVehicle(maxDist: Float): VehicleEntity? {
        var best: VehicleEntity? = null
        var bestD = maxDist
        for (v in vehicles) {
            val d = hypot(v.x - playerX, v.z - playerZ)
            if (d < bestD) { bestD = d; best = v }
        }
        return best
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTimeSec += dt
        fpsAccumSec += rawDt.coerceAtLeast(0.001f)
        fpsFrames++
        if (fpsAccumSec >= 0.5f) {
            currentFps = (fpsFrames / fpsAccumSec).toInt().coerceIn(1, 144)
            fpsAccumSec = 0f
            fpsFrames = 0
        }
        if (wantedStars > 0) {
            wantedDecayTimer -= dt
            if (wantedDecayTimer <= 0f) {
                wantedStars = (wantedStars - 1).coerceAtLeast(0)
                wantedDecayTimer = 14f
            }
        }
        cameraRig.baseFovOffset = settings.baseCameraFov - 58f
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastText = null
        }
        if (radioTickerTimer > 0f) {
            radioTickerTimer -= dt
            if (radioTickerTimer <= 0f) radioTickerText = null
        }

        // Update active driving mission timer & arrival trigger
        activeMission?.let { m ->
            val dist = hypot(m.targetX - playerX, m.targetZ - playerZ)
            val nextRem = m.remainingSec - dt
            if (dist < 16f) {
                playerCash += m.rewardCash
                activeMission = null
                sound.triggerGearShiftPop()
                showToast("DELIVERED! +$${m.rewardCash}", 3.5f)
            } else if (nextRem <= 0f) {
                activeMission = null
                showToast("Mission failed — time expired", 2.8f)
            } else {
                activeMission = m.copy(remainingSec = nextRem, distanceMeters = dist.toInt())
            }
        }

        // Day-night cycle & traffic signal controller
        if (autoTimeCycle && isStarted) {
            timeOfDayHours = (timeOfDayHours + dt * 0.055f) % 24f
        }
        world.updateSignals(dt)

        // Update player on foot or active vehicle
        val curVeh = activeVehicle
        if (!isStarted) {
            playerBreathPhase += dt * 1.8f
            updateBlink(dt)
            updateTrafficAi(dt)
            updateNpcs(dt)
            cameraRig.updatePreviewOrbit(worldTimeSec)
        } else if (curVeh == null) {
            updatePlayerOnFoot(dt)
            updateTrafficAi(dt)
            updateNpcs(dt)
            cameraRig.updateOnFoot(
                mode = cameraMode,
                world = world,
                px = playerX,
                py = playerY,
                pz = playerZ,
                playerYawDeg = playerYawDeg,
                speedNorm = playerSpeedNorm,
                stridePhase = playerStridePhase,
                jumpY = playerJumpY,
                dt = dt,
            )
        } else {
            updateDrivenVehicle(curVeh, dt)
            updateTrafficAi(dt)
            updateNpcs(dt)
            cameraRig.updateInVehicle(cameraMode, world, curVeh, dt)
        }

        // Update VFX pools
        updateSmokeAndSkids(dt)
        updateRain(dt)

        // Sync live procedural audio engine
        sound.rainIntensity = if (weather == WeatherType.RAIN) 1f else 0f
        if (curVeh != null && isStarted) {
            sound.inVehicle = true
            sound.isBike = curVeh.type.isBike
            sound.rpmRatio = curVeh.rpmRatio
            sound.isHonking = curVeh.isHonking
            sound.hornFreqA = curVeh.type.hornFreqA
            sound.hornFreqB = curVeh.type.hornFreqB
            sound.isBoosting = curVeh.isBoosting
            sound.isDrifting = curVeh.isDrifting
        } else {
            sound.inVehicle = false
            sound.isHonking = false
            sound.isBoosting = false
            sound.isDrifting = false
        }

        // Push immutable HUD snapshot at ~20 Hz
        hudAccum += dt
        if (hudAccum >= 0.05f) {
            hudAccum = 0f
            publishHudState()
        }
    }

    private fun updateBlink(dt: Float) {
        playerBlinkTimer -= dt
        if (playerBlinkTimer < -0.16f) {
            playerBlinkTimer = 2.6f + Random.nextFloat() * 2.5f
        }
    }

    private fun updatePlayerOnFoot(dt: Float) {
        playerBreathPhase += dt * (1.8f + playerSpeedNorm * 2.6f)
        updateBlink(dt)

        if (playerPunchTimer > 0f) {
            playerPunchTimer = (playerPunchTimer - dt * 3.1f).coerceAtLeast(0f)
        }

        val joyX = input.moveX
        val joyY = input.moveY
        val mag = hypot(joyX, joyY).coerceAtMost(1f)
        val targetSpeedNorm = if (mag > 0.08f) (if (input.sprint) 1f else mag * 0.65f) else 0f
        playerSpeedNorm += (targetSpeedNorm - playerSpeedNorm) * (dt * 10f).coerceAtMost(1f)

        if (mag > 0.08f) {
            val moveWorldYaw = camYawDeg + Math.toDegrees(atan2(-joyX.toDouble(), -joyY.toDouble())).toFloat()
            val diff = wrapAngleDeg(moveWorldYaw - playerYawDeg)
            playerYawDeg += diff * (dt * 12f).coerceAtMost(1f)

            val maxFootSpeed = if (input.sprint) 7.4f else 4.2f
            val moveSpeed = maxFootSpeed * mag
            val rad = Math.toRadians(moveWorldYaw.toDouble())
            val nextX = world.clampToWorld(playerX + sin(rad).toFloat() * moveSpeed * dt)
            val nextZ = world.clampToWorld(playerZ + cos(rad).toFloat() * moveSpeed * dt)
            val col = world.resolveBuildingCollision(nextX, nextZ, 0.55f)
            playerX = nextX + (col?.first ?: 0f)
            playerZ = nextZ + (col?.second ?: 0f)
            playerStridePhase += dt * (if (input.sprint) 13.5f else 8.8f) * mag
            playerSweatLevel = (playerSweatLevel + dt * (if (input.sprint) 0.08f else 0.01f)).coerceAtMost(1f)
        } else {
            playerSweatLevel = (playerSweatLevel - dt * 0.02f).coerceAtLeast(0.08f)
        }

        // Jump physics
        if (playerJumpY > 0f || playerJumpVel > 0f) {
            playerJumpY += playerJumpVel * dt
            playerJumpVel -= 17.5f * dt
            if (playerJumpY <= 0f) {
                playerJumpY = 0f
                playerJumpVel = 0f
            }
        }
        val groundY = world.sampleGroundHeight(playerX, playerZ)
        playerY += (groundY - playerY) * (dt * 16f).coerceAtMost(1f)
    }

    private fun updateDrivenVehicle(v: VehicleEntity, dt: Float) {
        val type = v.type
        v.sirenPhase += dt
        val digitalSteer = (if (input.steerLeft) 1f else 0f) - (if (input.steerRight) 1f else 0f)
        val rawSteer = if (abs(input.steerAxis) > 0.02f) input.steerAxis else digitalSteer
        val steerInput = (rawSteer * settings.steerSensitivity).coerceIn(-1.25f, 1.25f)
        val throttle = if (input.gas) 1f else 0f
        val brakeIn = if (input.brake) 1f else 0f
        val handbrake = input.handbrake
        val wantBoost = input.booster && v.nitroRatio > 0.03f && throttle > 0f

        v.isBoosting = wantBoost
        v.isBraking = brakeIn > 0f || handbrake
        v.isHonking = input.horn

        if (v.isHonking) {
            v.hornWaveTimer += dt
            triggerHornWave(v.x, v.z, 34f)
        }

        if (v.isBoosting) {
            v.nitroRatio = (v.nitroRatio - dt * 0.28f).coerceAtLeast(0f)
            v.flamePulse += dt * 30f
            camShake = maxOf(camShake, 0.08f)
        } else {
            v.nitroRatio = (v.nitroRatio + dt * 0.075f).coerceAtMost(1f)
        }

        val maxSpeedMs = (type.maxSpeedKmh / 3.6f) * (if (v.isBoosting) type.nitroBoost * 0.85f else 1f) * (1f - v.damageRatio * 0.22f)
        val wetnessGrip = if (weather == WeatherType.RAIN) 0.78f else 1f

        var accel = 0f
        if (throttle > 0f) {
            accel += type.accelPower * (if (v.isBoosting) type.nitroBoost else 1f)
        }
        if (brakeIn > 0f) {
            if (v.speed > 1.0f) {
                accel -= type.brakePower * wetnessGrip
            } else {
                accel -= type.accelPower * 0.55f // reverse
            }
        }
        if (handbrake && abs(v.speed) > 2f) {
            accel -= kotlin.math.sign(v.speed) * type.brakePower * 0.45f
        }
        // Aerodynamic drag + rolling resistance
        accel -= v.speed * 0.34f
        if (throttle == 0f && brakeIn == 0f) {
            accel -= kotlin.math.sign(v.speed) * 1.4f
        }

        v.speed = (v.speed + accel * dt).coerceIn(-12f, maxSpeedMs)
        if (abs(v.speed) < 0.08f && throttle == 0f && brakeIn == 0f) v.speed = 0f

        // Smooth front wheel steering & drift lateral slip
        val targetSteer = steerInput * (if (type.isBike) 28f else 30f)
        v.steerAngleDeg += (targetSteer - v.steerAngleDeg) * (dt * 11f).coerceAtMost(1f)

        val speedFactor = (abs(v.speed) / 14f).coerceIn(0f, 1f) * (if (v.speed >= 0f) 1f else -1f)
        val turnRate = if (handbrake) 118f else 74f
        v.yawDeg += steerInput * turnRate * speedFactor * dt

        val gripFactor = type.grip * wetnessGrip * (if (handbrake) type.driftSlip * 0.45f else 1f)
        v.lateralVel += (steerInput * v.speed * (if (handbrake) 0.52f else 0.14f) - v.lateralVel * (3.2f * gripFactor)) * dt
        v.isDrifting = abs(v.speed) > 6.5f && (handbrake || abs(v.lateralVel) > 2.4f)

        val rad = Math.toRadians(v.yawDeg.toDouble())
        val fwdX = sin(rad).toFloat()
        val fwdZ = cos(rad).toFloat()
        val rightX = cos(rad).toFloat()
        val rightZ = -sin(rad).toFloat()

        val nextX = world.clampToWorld(v.x + (fwdX * v.speed + rightX * v.lateralVel) * dt)
        val nextZ = world.clampToWorld(v.z + (fwdZ * v.speed + rightZ * v.lateralVel) * dt)

        // Building collisions with bounce, spark shake & visible damage
        val col = world.resolveBuildingCollision(nextX, nextZ, type.width * 0.72f)
        if (col != null) {
            val impact = (abs(v.speed) / 22f).coerceIn(0f, 1f)
            v.x = nextX + col.first
            v.z = nextZ + col.second
            v.speed *= -0.32f
            v.lateralVel *= 0.25f
            if (impact > 0.18f) {
                v.damageRatio = (v.damageRatio + impact * 0.22f).coerceAtMost(1f)
                if (armorRatio > 0f) armorRatio = (armorRatio - impact * 0.06f).coerceAtLeast(0f)
                else healthRatio = (healthRatio - impact * 0.05f).coerceAtLeast(0.1f)
                sound.triggerCrash(impact)
                camShake = maxOf(camShake, impact * 0.55f)
            }
        } else {
            v.x = nextX
            v.z = nextZ
        }

        // Vehicle-to-vehicle bump physics
        for (other in vehicles) {
            if (other.id == v.id) continue
            val dx = v.x - other.x
            val dz = v.z - other.z
            val minDist = (type.width + other.type.width) * 0.65f + 0.5f
            val d = hypot(dx, dz)
            if (d < minDist && d > 0.01f) {
                val nx = dx / d; val nz = dz / d
                val push = (minDist - d) * 0.5f
                v.x += nx * push; v.z += nz * push
                other.x -= nx * push; other.z -= nz * push
                val impact = (abs(v.speed - other.speed) / 20f).coerceIn(0.1f, 0.9f)
                v.speed *= 0.65f
                other.speed += impact * 4f
                v.damageRatio = (v.damageRatio + impact * 0.10f).coerceAtMost(1f)
                other.damageRatio = (other.damageRatio + impact * 0.12f).coerceAtMost(1f)
                sound.triggerCrash(impact * 0.8f)
                camShake = maxOf(camShake, impact * 0.35f)
            }
        }

        // Suspension spring bounce over road potholes/curbs
        val groundY = world.sampleGroundHeight(v.x, v.z)
        val bumpTarget = groundY - v.y
        v.suspensionVel += (bumpTarget * 75f - v.suspensionBounce * 42f - v.suspensionVel * 8f) * dt
        v.suspensionBounce = (v.suspensionBounce + v.suspensionVel * dt).coerceIn(-0.14f, 0.14f)
        v.y += (groundY - v.y) * (dt * 12f).coerceAtMost(1f)

        // Realistic weight transfer (nose squat/dive + body roll or motorcycle leaning!)
        val targetPitch = (-accel * 0.24f).coerceIn(-5.5f, 5.5f)
        val targetRoll = if (type.isBike) {
            (-steerInput * (abs(v.speed) / 14f).coerceIn(0f, 1f) * 32f)
        } else {
            (steerInput * (abs(v.speed) / 20f).coerceIn(0f, 1f) * 4.5f)
        }
        v.pitchDeg += (targetPitch - v.pitchDeg) * (dt * 7f).coerceAtMost(1f)
        v.rollDeg += (targetRoll - v.rollDeg) * (dt * (if (type.isBike) 6.5f else 8f)).coerceAtMost(1f)

        // Spinning wheel angle
        v.wheelSpinDeg = (v.wheelSpinDeg + (v.speed / type.wheelRadius) * 57.2958f * dt) % 360f

        // Automatic 6-speed gearbox & RPM curve
        val speedKmh = abs(v.speed) * 3.6f
        val newGear = when {
            v.speed < -0.5f -> 0 // R
            speedKmh < 32f -> 1
            speedKmh < 68f -> 2
            speedKmh < 112f -> 3
            speedKmh < 165f -> 4
            speedKmh < 225f -> 5
            else -> 6
        }
        if (newGear > prevGear && throttle > 0f) {
            sound.triggerGearShiftPop()
        }
        prevGear = newGear
        v.gear = newGear
        val bandStart = floatArrayOf(0f, 0f, 30f, 65f, 108f, 160f, 220f)[newGear]
        val bandTop = floatArrayOf(35f, 36f, 72f, 118f, 170f, 230f, 340f)[newGear]
        v.rpmRatio = (0.16f + ((speedKmh - bandStart) / (bandTop - bandStart)).coerceIn(0f, 1f) * 0.84f + (if (v.isBoosting) 0.14f else 0f)).coerceIn(0.1f, 1.1f)

        // Emit drift tire smoke & black asphalt skid marks using zero-allocation Object Pools
        if (v.isDrifting) {
            val rearZ = -type.wheelbase * 0.45f
            val rx = v.x + fwdX * rearZ
            val rz = v.z + fwdZ * rearZ
            val tracks = if (type.isBike) floatArrayOf(0f) else floatArrayOf(-type.width * 0.36f, type.width * 0.36f)
            for (latOff in tracks) {
                val tx = rx + rightX * latOff
                val tz = rz + rightZ * latOff
                val sk = skidMarks[skidWriteIdx]
                sk.x = tx; sk.z = tz; sk.yawDeg = v.yawDeg
                sk.width = if (type.isBike) 0.18f else 0.28f
                sk.life = 10f
                skidWriteIdx = (skidWriteIdx + 1) % skidMarks.size
                if (Random.nextFloat() < 0.65f) {
                    val slot = smokeParticles.firstOrNull { !it.active }
                    if (slot != null) {
                        slot.x = tx + (Random.nextFloat() - 0.5f) * 0.25f
                        slot.y = 0.22f
                        slot.z = tz + (Random.nextFloat() - 0.5f) * 0.25f
                        slot.vy = 1.2f + Random.nextFloat() * 1.4f
                        slot.scale = 0.45f + Random.nextFloat() * 0.4f
                        slot.life = 0f
                        slot.maxLife = 0.85f + Random.nextFloat() * 0.55f
                        slot.active = true
                    }
                }
            }
        }

        // Sync player coordinates inside vehicle seat
        playerX = v.x
        playerY = v.y
        playerZ = v.z
        playerYawDeg = v.yawDeg
    }

    private fun triggerHornWave(hx: Float, hz: Float, radius: Float) {
        for (npc in npcs) {
            if (npc.state == NpcBehaviorState.RAGDOLL) continue
            val dx = npc.x - hx
            val dz = npc.z - hz
            val d = hypot(dx, dz)
            if (d < radius && d > 0.1f) {
                npc.state = NpcBehaviorState.FLEEING
                npc.stateTimer = 3.0f
                npc.walkDirX = dx / d
                npc.walkDirZ = dz / d
                npc.yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            }
        }
        for (other in vehicles) {
            if (other.id == activeVehicle?.id || !other.isTrafficAi) continue
            val d = hypot(other.x - hx, other.z - hz)
            if (d < radius) {
                other.aiYieldTimer = 1.8f
            }
        }
    }

    private fun updateTrafficAi(dt: Float) {
        val activeAiBudget = (9 * settings.trafficDensity).toInt().coerceAtLeast(3)
        var aiCount = 0
        for (v in vehicles) {
            if (!v.isTrafficAi || v.driverSeatOccupied) continue
            aiCount++
            if (aiCount > activeAiBudget && v.type != VehicleType.POLICE_CRUISER) continue
            v.sirenPhase += dt
            v.headlightsOn = isNightTime() || (wantedStars > 0 && v.type == VehicleType.POLICE_CRUISER)

            // Dynamic Police Chase AI when wantedStars > 0!
            if (wantedStars > 0 && v.type == VehicleType.POLICE_CRUISER && isStarted) {
                val dx = playerX - v.x
                val dz = playerZ - v.z
                val dist = hypot(dx, dz).coerceAtLeast(0.1f)
                val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val yawDiff = wrapAngleDeg(targetYaw - v.yawDeg)
                v.yawDeg += yawDiff * (dt * (2.6f + wantedStars * 0.45f)).coerceAtMost(1f)
                val chaseSpeed = (12.5f + wantedStars * 2.8f).coerceAtMost(28f)
                v.speed += (chaseSpeed - v.speed) * (dt * 2.4f).coerceAtMost(1f)
                v.isBraking = dist < 5.5f
                val rad = Math.toRadians(v.yawDeg.toDouble())
                val nx = world.clampToWorld(v.x + sin(rad).toFloat() * v.speed * dt)
                val nz = world.clampToWorld(v.z + cos(rad).toFloat() * v.speed * dt)
                val col = world.resolveBuildingCollision(nx, nz, v.type.width * 0.7f)
                if (col != null) {
                    v.x = nx + col.first
                    v.z = nz + col.second
                    v.speed *= 0.4f
                } else {
                    v.x = nx; v.z = nz
                }
                v.wheelSpinDeg = (v.wheelSpinDeg + (v.speed / v.type.wheelRadius) * 57.2958f * dt) % 360f
                if (dist < 4.2f && activeVehicle == null) {
                    healthRatio = (healthRatio - dt * 0.08f).coerceAtLeast(0.1f)
                }
                continue
            }

            if (v.aiYieldTimer > 0f) {
                v.aiYieldTimer -= dt
                v.speed = (v.speed - 6f * dt).coerceAtLeast(0f)
                v.isBraking = true
            } else {
                // Check traffic signal before entering intersections
                val shouldStop = !world.isInsideIntersection(v.x, v.z) &&
                    world.isRedLightForDirection(v.aiAxisNS) &&
                    isApproachingIntersection(v)
                if (shouldStop) {
                    v.speed = (v.speed - 9f * dt).coerceAtLeast(0f)
                    v.isBraking = true
                } else {
                    val target = 8.2f
                    v.speed += (target - v.speed) * (dt * 1.6f).coerceAtMost(1f)
                    v.isBraking = false
                }
            }
            val rad = Math.toRadians(v.yawDeg.toDouble())
            v.x += sin(rad).toFloat() * v.speed * dt
            v.z += cos(rad).toFloat() * v.speed * dt
            v.wheelSpinDeg = (v.wheelSpinDeg + (v.speed / v.type.wheelRadius) * 57.2958f * dt) % 360f
            // Seamless road loop wrap
            if (v.x > world.worldHalfExtent - 4f) v.x = -world.worldHalfExtent + 6f
            if (v.x < -world.worldHalfExtent + 4f) v.x = world.worldHalfExtent - 6f
            if (v.z > world.worldHalfExtent - 4f) v.z = -world.worldHalfExtent + 6f
            if (v.z < -world.worldHalfExtent + 4f) v.z = world.worldHalfExtent - 6f
        }
    }

    private fun isApproachingIntersection(v: VehicleEntity): Boolean {
        val pos = if (v.aiAxisNS) v.z else v.x
        val dir = v.aiDirection
        for (rc in world.roadCenters) {
            val delta = (rc - pos) * dir
            if (delta in 8.5f..16f) return true
        }
        return false
    }

    private fun updateNpcs(dt: Float) {
        val curVeh = activeVehicle
        for (npc in npcs) {
            npc.blinkTimer -= dt
            if (npc.blinkTimer < -0.15f) npc.blinkTimer = 2.4f + Random.nextFloat() * 3f

            // Check vehicle hit -> Ragdoll physics collapse!
            if (curVeh != null && abs(curVeh.speed) > 3.5f && npc.state != NpcBehaviorState.RAGDOLL) {
                val dx = npc.x - curVeh.x
                val dz = npc.z - curVeh.z
                val d = hypot(dx, dz)
                if (d < 2.2f) {
                    npc.state = NpcBehaviorState.RAGDOLL
                    npc.stateTimer = 3.2f
                    val pushX = if (d > 0.05f) dx / d else 1f
                    val pushZ = if (d > 0.05f) dz / d else 0f
                    npc.vx = pushX * abs(curVeh.speed) * 0.65f
                    npc.vz = pushZ * abs(curVeh.speed) * 0.65f
                    sound.triggerCrash(0.5f)
                    camShake = maxOf(camShake, 0.2f)
                    raiseWantedLevel(1)
                } else if (d < 11f && abs(curVeh.speed) > 9f) {
                    // Smart evasion jump out of speeding car path!
                    npc.state = NpcBehaviorState.FLEEING
                    npc.stateTimer = 2.5f
                    npc.walkDirX = dx / d
                    npc.walkDirZ = dz / d
                    npc.yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                }
            }

            when (npc.state) {
                NpcBehaviorState.RAGDOLL -> {
                    npc.stateTimer -= dt
                    npc.x = world.clampToWorld(npc.x + npc.vx * dt)
                    npc.z = world.clampToWorld(npc.z + npc.vz * dt)
                    npc.vx *= (1f - dt * 3.5f).coerceAtLeast(0f)
                    npc.vz *= (1f - dt * 3.5f).coerceAtLeast(0f)
                    npc.ragdollTilt += (82f - npc.ragdollTilt) * (dt * 9f).coerceAtMost(1f)
                    npc.ragdollRoll += (18f - npc.ragdollRoll) * (dt * 6f).coerceAtMost(1f)
                    if (npc.stateTimer <= 0f) {
                        npc.state = NpcBehaviorState.WALK_SIDEWALK
                        npc.ragdollTilt = 0f
                        npc.ragdollRoll = 0f
                    }
                }
                NpcBehaviorState.FLEEING -> {
                    npc.stateTimer -= dt
                    npc.x = world.clampToWorld(npc.x + npc.walkDirX * 4.5f * dt)
                    npc.z = world.clampToWorld(npc.z + npc.walkDirZ * 4.5f * dt)
                    npc.stridePhase += dt * 12f
                    if (npc.stateTimer <= 0f) npc.state = NpcBehaviorState.WALK_SIDEWALK
                }
                NpcBehaviorState.PHONE_CALL, NpcBehaviorState.WAITING_SHOP -> {
                    npc.stateTimer -= dt
                    if (npc.stateTimer <= 0f) {
                        npc.state = NpcBehaviorState.WALK_SIDEWALK
                        npc.stateTimer = 5f
                    }
                }
                else -> {
                    val nextX = world.clampToWorld(npc.x + npc.walkDirX * npc.speed * dt)
                    val nextZ = world.clampToWorld(npc.z + npc.walkDirZ * npc.speed * dt)
                    val col = world.resolveBuildingCollision(nextX, nextZ, 0.5f)
                    if (col != null || abs(nextX) > 135f || abs(nextZ) > 135f) {
                        npc.walkDirX = -npc.walkDirX
                        npc.walkDirZ = -npc.walkDirZ
                        npc.yawDeg = (npc.yawDeg + 180f) % 360f
                    } else {
                        npc.x = nextX
                        npc.z = nextZ
                    }
                    npc.stridePhase += dt * 6.5f
                }
            }
            npc.y = world.sampleGroundHeight(npc.x, npc.z)
        }
    }

    private fun updateSmokeAndSkids(dt: Float) {
        for (p in smokeParticles) {
            if (!p.active) continue
            p.life += dt
            p.y += p.vy * dt
            p.scale += dt * 1.35f
            if (p.life >= p.maxLife) p.active = false
        }
        for (sk in skidMarks) {
            if (sk.life > 0f) sk.life -= dt
        }
    }

    private fun updateRain(dt: Float) {
        if (weather != WeatherType.RAIN) return
        val cx = if (activeVehicle != null) activeVehicle!!.x else playerX
        val cz = if (activeVehicle != null) activeVehicle!!.z else playerZ
        for (drop in rainDrops) {
            drop.y -= drop.speed * dt
            if (drop.y < 0f) {
                drop.y = 16f + Random.nextFloat() * 4f
                drop.x = cx + (Random.nextFloat() - 0.5f) * 32f
                drop.z = cz + (Random.nextFloat() - 0.5f) * 32f
            }
        }
    }

    private fun snapCameraImmediate() {
        cameraRig.resetTo(playerX, playerY, playerZ)
    }

    fun buildPlayerPose(): CharacterPose {
        val gL = world.sampleGroundHeight(playerX - 0.15f, playerZ) - playerY
        val gR = world.sampleGroundHeight(playerX + 0.15f, playerZ) - playerY
        val blink = if (playerBlinkTimer < 0f) 1f - abs(playerBlinkTimer + 0.08f) / 0.08f else 0f
        return CharacterPose(
            x = playerX,
            y = playerY,
            z = playerZ,
            yawDeg = playerYawDeg,
            speedNorm = playerSpeedNorm,
            stridePhase = playerStridePhase,
            jumpOffsetY = playerJumpY,
            punchTimer = playerPunchTimer,
            punchRightHand = playerPunchRight,
            blinkAmount = blink.coerceIn(0f, 1f),
            breathPhase = playerBreathPhase,
            sweatLevel = playerSweatLevel,
            footLeftGroundOffset = gL.coerceIn(-0.18f, 0.18f),
            footRightGroundOffset = gR.coerceIn(-0.18f, 0.18f),
            wetness = getWetness(),
        )
    }

    private fun publishHudState() {
        val v = activeVehicle
        val nearVeh = if (v == null) findNearestVehicle(4.8f) else null
        var nearShop: ShopPoi? = null
        var bestShopD = 18f
        for (s in world.shops) {
            val d = hypot(s.x - playerX, s.z - playerZ)
            if (d < bestShopD) { bestShopD = d; nearShop = s }
        }
        var nearNpc = false
        if (v == null) {
            for (n in npcs) {
                if (hypot(n.x - playerX, n.z - playerZ) < 5.5f) {
                    nearNpc = true; break
                }
            }
        }
        val blips = ArrayList<MinimapBlip>(vehicles.size + npcs.size + world.shops.size)
        for (veh in vehicles) {
            if (veh.id == v?.id) continue
            val kind = when {
                veh.type == VehicleType.POLICE_CRUISER -> 2
                veh.type.isBike -> 1
                else -> 0
            }
            blips.add(MinimapBlip(veh.x, veh.z, kind, veh.yawDeg))
        }
        for (s in world.shops) blips.add(MinimapBlip(s.x, s.z, 4, 0f))
        for (n in npcs) blips.add(MinimapBlip(n.x, n.z, 3, 0f))

        latestHudState = GameHudState(
            isStarted = isStarted,
            isInVehicle = v != null,
            vehicleName = v?.type?.displayName.orEmpty(),
            vehicleType = v?.type,
            isBike = v?.type?.isBike == true,
            speedKmh = if (v != null) abs((v.speed * 3.6f).toInt()) else 0,
            rpmRatio = v?.rpmRatio ?: 0.08f,
            gear = when {
                v == null -> "N"
                v.gear == 0 -> "R"
                else -> v.gear.toString()
            },
            nitroRatio = v?.nitroRatio ?: 1f,
            isBoosting = v?.isBoosting == true,
            isHonking = v?.isHonking == true,
            isDrifting = v?.isDrifting == true,
            headlightsOn = v?.headlightsOn == true,
            highBeamOn = v?.highBeamOn == true,
            leftIndicatorOn = v?.leftIndicatorOn == true,
            rightIndicatorOn = v?.rightIndicatorOn == true,
            damageRatio = v?.damageRatio ?: 0f,
            nearbyVehiclePrompt = nearVeh?.type?.displayName,
            nearbyVehicleIsBike = nearVeh?.type?.isBike == true,
            nearbyShopName = nearShop?.name,
            nearbyShopCategory = nearShop?.category,
            nearNpcAvailable = nearNpc,
            timeOfDayHours = timeOfDayHours,
            autoTimeCycle = autoTimeCycle,
            weather = weather,
            cameraMode = cameraMode,
            district = district,
            customLocationName = customLocationName,
            roadSurfaceType = roadSurfaceType,
            livePlacesActive = livePlacesActive,
            mapsKeyConfigured = mapsKeyConfigured,
            statusToast = toastText,
            radioTicker = radioTickerText,
            isMuted = sound.isMuted,
            playerX = playerX,
            playerZ = playerZ,
            playerYaw = if (v != null) v.yawDeg else playerYawDeg,
            npcCount = npcs.size,
            vehicleCount = vehicles.size,
            wantedStars = wantedStars,
            healthRatio = healthRatio,
            armorRatio = armorRatio,
            playerCash = playerCash,
            activeMission = activeMission,
            streetName = resolveCurrentStreetName(),
            currentFps = currentFps,
            minimapBlips = blips,
        )
    }

    private fun resolveCurrentStreetName(): String {
        val avenues = when (district) {
            CityDistrict.MUMBAI_MARINE, CityDistrict.LIVE_GPS -> arrayOf("Marine Drive Promenade", "Nariman Point Blvd", "Churchgate Avenue", "Colaba Causeway")
            CityDistrict.DELHI_CP -> arrayOf("Outer Circle Marg", "Janpath Road", "Parliament Street", "Barakhamba Avenue")
            CityDistrict.TOKYO_SHIBUYA -> arrayOf("Shibuya Center-Gai", "Dogenzaka Ave", "Meiji Dori", "Koendori Street")
            CityDistrict.NEW_YORK_SOHO -> arrayOf("Broadway Ave", "Spring Street", "Canal Street", "Mercer Street")
        }
        val idx = world.nearestRoadIndex(if (abs(playerX) > abs(playerZ)) playerZ else playerX)
        return avenues[idx % avenues.size]
    }

    private fun wrapAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }
}
