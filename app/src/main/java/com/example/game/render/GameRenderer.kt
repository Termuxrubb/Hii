package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.character.CharacterMeshes
import com.example.game.character.CharacterPose
import com.example.game.character.CharacterRenderer
import com.example.game.engine.GlMesh
import com.example.game.engine.OrganicMeshBuilder
import com.example.game.engine.PbrSurfaceProgram
import com.example.game.engine.SkyDomeProgram
import com.example.game.model.NpcBehaviorState
import com.example.game.model.WeatherType
import com.example.game.vehicle.VehicleMeshes
import com.example.game.vehicle.VehicleRenderer
import com.example.game.world.SignboardTextureFactory
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full OpenGL ES 2.0 3D scene renderer:
 * - Dynamic 24-hour atmospheric sky dome (sun, moon, stars, clouds)
 * - Asphalt roads, lane dividers, zebra crossings, potholes, raised curbs/sidewalks
 * - Multi-story reflective glass buildings, balconies, AC units, dynamic Canvas shop signboards
 * - Streetlamps with night glow pools, swaying trees, 3-state traffic signals
 * - Sculpted Protagonist & living City NPCs with SSS skin & blinking eyes
 * - Clearcoat glossy cars & leaning bikes, alloy wheels, glass cabin, interiors, lights, nitro flames
 * - Drift smoke, skid marks, and rain VFX
 */
class GameRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {
    private lateinit var pbr: PbrSurfaceProgram
    private lateinit var skyProgram: SkyDomeProgram

    private lateinit var skyDome: GlMesh
    private lateinit var groundSlab: GlMesh
    private lateinit var unitBox: GlMesh
    private lateinit var roadStripNS: GlMesh
    private lateinit var roadStripEW: GlMesh
    private lateinit var laneDash: GlMesh
    private lateinit var zebraStripe: GlMesh
    private lateinit var potholeDisc: GlMesh
    private lateinit var lampPole: GlMesh
    private lateinit var lampArm: GlMesh
    private lateinit var lampBulb: GlMesh
    private lateinit var lightPool: GlMesh
    private lateinit var treeTrunk: GlMesh
    private lateinit var treeCanopy: GlMesh
    private lateinit var signQuad: GlMesh
    private lateinit var signFrame: GlMesh
    private lateinit var signalBox: GlMesh
    private lateinit var signalLamp: GlMesh
    private lateinit var smokeSphere: GlMesh
    private lateinit var rainStreak: GlMesh
    private lateinit var skidQuad: GlMesh

    private lateinit var characterRenderer: CharacterRenderer
    private lateinit var vehicleRenderer: VehicleRenderer

    private val signTextures = HashMap<String, Int>()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val skyVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspect = 1f
    private var lastFrameNs = 0L
    private var camFwdX = 0f
    private var camFwdZ = 1f

    private fun isInFrustum(x: Float, z: Float, pad: Float = 16f): Boolean {
        val dx = x - engine.camPosX
        val dz = z - engine.camPosZ
        val dot = dx * camFwdX + dz * camFwdZ
        return dot >= -pad
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glClearColor(0.05f, 0.08f, 0.14f, 1f)

        pbr = PbrSurfaceProgram()
        skyProgram = SkyDomeProgram()

        skyDome = OrganicMeshBuilder.buildSphere(260f, 14, 24)
        groundSlab = OrganicMeshBuilder.buildGroundQuad(340f, 340f, -0.02f)
        unitBox = OrganicMeshBuilder.buildBox(1f, 1f, 1f, 1f, 1f)
        roadStripNS = OrganicMeshBuilder.buildGroundQuad(engine.world.roadWidth, 310f, 0.005f)
        roadStripEW = OrganicMeshBuilder.buildGroundQuad(310f, engine.world.roadWidth, 0.008f)
        laneDash = OrganicMeshBuilder.buildGroundQuad(0.24f, 4.2f, 0.018f)
        zebraStripe = OrganicMeshBuilder.buildGroundQuad(0.75f, 3.6f, 0.022f)
        potholeDisc = OrganicMeshBuilder.buildWheelDisc(0.85f, 0.02f)
        lampPole = OrganicMeshBuilder.buildCylinder(0.08f, 0.12f, 6.4f, 8)
        lampArm = OrganicMeshBuilder.buildBox(2.2f, 0.12f, 0.12f)
        lampBulb = OrganicMeshBuilder.buildSphere(0.22f, 6, 8)
        lightPool = OrganicMeshBuilder.buildGroundQuad(9.5f, 9.5f, 0.032f)
        treeTrunk = OrganicMeshBuilder.buildCylinder(0.20f, 0.34f, 3.2f, 8)
        treeCanopy = OrganicMeshBuilder.buildTreeCanopy()
        signQuad = OrganicMeshBuilder.buildQuadZ(6.2f, 1.95f)
        signFrame = OrganicMeshBuilder.buildBox(6.45f, 2.15f, 0.28f)
        signalBox = OrganicMeshBuilder.buildBox(0.56f, 1.45f, 0.42f)
        signalLamp = OrganicMeshBuilder.buildSphere(0.16f, 6, 8)
        smokeSphere = OrganicMeshBuilder.buildSphere(0.65f, 6, 8)
        rainStreak = OrganicMeshBuilder.buildBox(0.03f, 1.25f, 0.03f)
        skidQuad = OrganicMeshBuilder.buildGroundQuad(0.32f, 1.1f, 0.028f)

        characterRenderer = CharacterRenderer(CharacterMeshes())
        vehicleRenderer = VehicleRenderer(VehicleMeshes())

        rebuildSignTextures()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    private fun rebuildSignTextures() {
        for (tex in signTextures.values) {
            GLES20.glDeleteTextures(1, intArrayOf(tex), 0)
        }
        signTextures.clear()
        for (poi in engine.world.shops) {
            signTextures[poi.id] = SignboardTextureFactory.createSignTexture(poi)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        engine.step(dt)
        if (engine.consumeShopsReloadFlag()) {
            rebuildSignTextures()
        }

        // Compute dynamic 24-hour lighting palette
        val hour = engine.timeOfDayHours
        val night = engine.getNightAmount()
        val wetness = if (engine.settings.reflectionsEnabled) engine.getWetness() else 0f
        val sunAngleRad = ((hour - 6f) / 12f) * PI.toFloat()
        val sunX = cos(sunAngleRad) * 0.65f
        val sunY = sin(sunAngleRad).coerceAtLeast(-0.35f)
        val sunZ = 0.42f

        val isSunset = hour in 16.5f..19.4f || hour in 5.0f..7.2f
        val cloudFactor = when (engine.weather) {
            WeatherType.CLEAR -> 0.14f
            WeatherType.OVERCAST -> 0.85f
            WeatherType.RAIN -> 0.96f
            WeatherType.FOG -> 0.55f
        }
        val fogDensity = when (engine.weather) {
            WeatherType.CLEAR -> 0.0042f + night * 0.0015f
            WeatherType.OVERCAST -> 0.0085f
            WeatherType.RAIN -> 0.0135f
            WeatherType.FOG -> 0.024f
        }

        val zenithR = lerp(0.18f, 0.03f, night) * (1f - cloudFactor * 0.35f) + cloudFactor * 0.18f
        val zenithG = lerp(0.46f, 0.06f, night) * (1f - cloudFactor * 0.35f) + cloudFactor * 0.21f
        val zenithB = lerp(0.86f, 0.16f, night) * (1f - cloudFactor * 0.35f) + cloudFactor * 0.25f

        val horizR = when {
            isSunset -> 0.95f * (1f - cloudFactor * 0.4f)
            night > 0.7f -> 0.08f
            else -> lerp(0.70f, 0.08f, night)
        }
        val horizG = when {
            isSunset -> 0.52f * (1f - cloudFactor * 0.3f)
            night > 0.7f -> 0.11f
            else -> lerp(0.80f, 0.12f, night)
        }
        val horizB = when {
            isSunset -> 0.30f + cloudFactor * 0.2f
            night > 0.7f -> 0.20f
            else -> lerp(0.92f, 0.22f, night)
        }

        val lightR = if (night > 0.75f) 0.42f else if (isSunset) 1.0f else 1.0f
        val lightG = if (night > 0.75f) 0.50f else if (isSunset) 0.68f else 0.96f
        val lightB = if (night > 0.75f) 0.74f else if (isSunset) 0.42f else 0.88f

        val groundAmbR = lerp(0.28f, 0.09f, night)
        val groundAmbG = lerp(0.27f, 0.10f, night)
        val groundAmbB = lerp(0.25f, 0.14f, night)

        GLES20.glClearColor(horizR, horizG, horizB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        Matrix.perspectiveM(projMatrix, 0, engine.camFov, aspect, 0.25f, 340f)
        val fwdDx = engine.camLookX - engine.camPosX
        val fwdDz = engine.camLookZ - engine.camPosZ
        val fLen = kotlin.math.hypot(fwdDx, fwdDz).coerceAtLeast(0.001f)
        val rightX = -fwdDz / fLen
        val rightZ = fwdDx / fLen
        camFwdX = fwdDx / fLen
        camFwdZ = fwdDz / fLen
        val rollRad = Math.toRadians(engine.camRollDeg.toDouble())
        val sinR = sin(rollRad).toFloat()
        val cosR = cos(rollRad).toFloat()
        Matrix.setLookAtM(
            viewMatrix, 0,
            engine.camPosX, engine.camPosY, engine.camPosZ,
            engine.camLookX, engine.camLookY, engine.camLookZ,
            rightX * sinR, cosR, rightZ * sinR,
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Sky Dome Pass (centered on camera, depth write disabled)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(skyProgram.id)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, engine.camPosX, engine.camPosY, engine.camPosZ)
        Matrix.multiplyMM(skyVpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(skyProgram.uMvp, 1, false, skyVpMatrix, 0)
        GLES20.glUniform3f(skyProgram.uSunDir, sunX, sunY, sunZ)
        GLES20.glUniform3f(skyProgram.uZenithColor, zenithR, zenithG, zenithB)
        GLES20.glUniform3f(skyProgram.uHorizonColor, horizR, horizG, horizB)
        GLES20.glUniform3f(skyProgram.uGroundColor, groundAmbR, groundAmbG, groundAmbB)
        GLES20.glUniform3f(skyProgram.uSunColor, lightR, lightG, lightB)
        GLES20.glUniform1f(skyProgram.uStarStrength, night)
        GLES20.glUniform1f(skyProgram.uCloudFactor, cloudFactor)
        GLES20.glUniform1f(skyProgram.uTime, engine.worldTimeSec)
        skyDome.draw(skyProgram.aPos, -1, -1)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)

        // 2. Setup PBR Surface Shader Globals
        GLES20.glUseProgram(pbr.id)
        GLES20.glUniform3f(pbr.uCameraPos, engine.camPosX, engine.camPosY, engine.camPosZ)
        val lDirY = if (night > 0.7f) 0.72f else sunY.coerceAtLeast(0.18f)
        val lDirX = if (night > 0.7f) -sunX else sunX
        GLES20.glUniform3f(pbr.uLightDir, lDirX, lDirY, sunZ)
        GLES20.glUniform3f(pbr.uLightColor, lightR, lightG, lightB)
        GLES20.glUniform3f(pbr.uSkyColor, zenithR + 0.16f, zenithG + 0.16f, zenithB + 0.18f)
        GLES20.glUniform3f(pbr.uGroundColor, groundAmbR, groundAmbG, groundAmbB)
        GLES20.glUniform3f(pbr.uFogColor, horizR, horizG, horizB)
        GLES20.glUniform1f(pbr.uFogDensity, fogDensity)
        GLES20.glUniform1f(pbr.uWetness, wetness)
        GLES20.glUniform1f(pbr.uTime, engine.worldTimeSec)
        GLES20.glUniform1f(pbr.uNightAmount, night)

        // Upload real-time forward headlight spotlight cone for crystal-clear night visibility
        val headVeh = engine.activeVehicle
        if (headVeh != null && (headVeh.headlightsOn || headVeh.highBeamOn)) {
            val hRad = Math.toRadians(headVeh.yawDeg.toDouble())
            val fx = sin(hRad).toFloat()
            val fz = cos(hRad).toFloat()
            val hRange = if (headVeh.highBeamOn) 78f else 48f
            val hPower = (if (headVeh.highBeamOn) 2.1f else 1.35f) * (0.35f + night * 0.9f)
            GLES20.glUniform3f(pbr.uHeadlightPos, headVeh.x + fx * (headVeh.type.length * 0.48f), headVeh.y + 0.85f, headVeh.z + fz * (headVeh.type.length * 0.48f))
            GLES20.glUniform3f(pbr.uHeadlightDir, fx, -0.09f, fz)
            GLES20.glUniform1f(pbr.uHeadlightPower, hPower)
            GLES20.glUniform1f(pbr.uHeadlightRange, hRange)
        } else {
            GLES20.glUniform1f(pbr.uHeadlightPower, 0f)
        }

        // 3. Draw Ground Sidewalk Base, Wide Multi-Lane Asphalt Roads, Markings & Crosswalks
        drawCityGroundAndRoads(night)

        // 4. Draw Multi-Story Glass Buildings, Balconies, AC Units & Dynamic 3D Shop Signboards
        drawBuildingsAndSigns(night)

        // 5. Draw Streetlamps, Swaying Trees & 3-State Traffic Signals
        drawPropsAndSignals(night)

        // 6. Draw Sculpted Protagonist (hidden in 1st-person eye/handlebar mode so view stays clear!) & City NPCs
        val activeVeh = engine.activeVehicle
        val isFirstPerson = engine.isStarted && engine.cameraMode == com.example.game.model.CameraMode.FIRST_PERSON
        if (activeVeh == null && !isFirstPerson) {
            characterRenderer.drawCharacter(pbr, vpMatrix, engine.buildPlayerPose(), engine.protagonistAppearance)
        } else if (activeVeh != null && activeVeh.type.isBike && !isFirstPerson) {
            val riderPose = CharacterPose(
                x = activeVeh.x,
                y = activeVeh.y + activeVeh.suspensionBounce,
                z = activeVeh.z,
                yawDeg = activeVeh.yawDeg,
                isRidingBike = true,
                bikeLeanDeg = activeVeh.rollDeg,
                wetness = wetness,
                breathPhase = engine.playerBreathPhase,
            )
            characterRenderer.drawCharacter(pbr, vpMatrix, riderPose, engine.protagonistAppearance)
        }

        val maxVisibleNpcs = (engine.npcs.size * engine.settings.trafficDensity).toInt().coerceAtLeast(4)
        for ((idx, npc) in engine.npcs.withIndex()) {
            if (idx >= maxVisibleNpcs) break
            if (!isInFrustum(npc.x, npc.z, 4f)) continue
            val distSq = (npc.x - engine.camPosX) * (npc.x - engine.camPosX) + (npc.z - engine.camPosZ) * (npc.z - engine.camPosZ)
            if (distSq > 98f * 98f) continue
            val blink = if (npc.blinkTimer < 0f) 1f else 0f
            val nPose = CharacterPose(
                x = npc.x,
                y = npc.y,
                z = npc.z,
                yawDeg = npc.yawDeg,
                speedNorm = when (npc.state) {
                    NpcBehaviorState.FLEEING -> 1f
                    NpcBehaviorState.PHONE_CALL, NpcBehaviorState.WAITING_SHOP -> 0f
                    else -> 0.45f
                },
                stridePhase = npc.stridePhase,
                phoneActive = npc.state == NpcBehaviorState.PHONE_CALL,
                isRagdoll = npc.state == NpcBehaviorState.RAGDOLL,
                ragdollTiltDeg = npc.ragdollTilt,
                ragdollRollDeg = npc.ragdollRoll,
                blinkAmount = blink,
                breathPhase = engine.worldTimeSec * 2f + npc.id,
                wetness = wetness,
            )
            characterRenderer.drawCharacter(pbr, vpMatrix, nPose, npc.appearance)
        }

        // 7. Draw Clearcoat Cars & Bikes (Opaque Pass with Frustum Culling)
        for (v in engine.vehicles) {
            val cockpit = isFirstPerson && activeVeh?.id == v.id
            if (!cockpit && !isInFrustum(v.x, v.z, 8f)) continue
            vehicleRenderer.drawVehicleOpaque(pbr, vpMatrix, v, wetness, engine.worldTimeSec, cockpit)
        }

        // 8. Transparent Pass (Glass cabins, shatter cracks, headlight cones, nitro flames, smoke, skids, rain, night pools)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        // Night streetlamp warm pools on asphalt/sidewalks
        if (night > 0.2f) {
            for (lamp in engine.world.streetLamps) {
                drawModel(lightPool, lamp.x, 0.02f, lamp.z, 0f, 1f, 1f, 1f) {
                    pbr.setColorHex(0xFFFFCA68.toInt(), alpha = 0.16f * night, er = 0.7f, eg = 0.55f, eb = 0.25f)
                }
            }
        }

        // Contact dynamic shadows beneath vehicles (controlled by Shadows toggle)
        if (engine.settings.shadowsEnabled) {
            for (v in engine.vehicles) {
                if (!isInFrustum(v.x, v.z, 6f)) continue
                drawModel(skidQuad, v.x, v.y + 0.01f, v.z, v.yawDeg, v.type.width * 3.1f, 1f, v.type.length * 0.92f) {
                    pbr.setColorHex(0xFF050810.toInt(), alpha = 0.42f * (1f - night * 0.4f), spec = 0f, shine = 4f)
                }
            }
        }

        // Black asphalt skid marks from drifting (object pool)
        for (sk in engine.skidMarks) {
            if (sk.life <= 0f) continue
            val a = (sk.life / 10f).coerceIn(0f, 0.65f)
            drawModel(skidQuad, sk.x, 0.0f, sk.z, sk.yawDeg, sk.width / 0.32f, 1f, 1f) {
                pbr.setColorHex(0xFF0A0C10.toInt(), alpha = a, spec = 0.05f, shine = 8f)
            }
        }

        // Vehicle transparent glass, cracks, beams, nitro flames
        for (v in engine.vehicles) {
            val cockpit = isFirstPerson && activeVeh?.id == v.id
            if (!cockpit && !isInFrustum(v.x, v.z, 8f)) continue
            vehicleRenderer.drawVehicleTransparent(pbr, vpMatrix, v, night, engine.worldTimeSec, cockpit)
        }

        // Active Gemini Mission destination beacon beam
        engine.activeMission?.let { m ->
            val pulse = 1.0f + sin(engine.worldTimeSec * 4.5f) * 0.18f
            drawModel(lampPole, m.targetX, 0.18f, m.targetZ, 0f, 10f * pulse, 7.2f, 10f * pulse) {
                pbr.setColorHex(0xFF00E5FF.toInt(), alpha = 0.24f, er = 0.1f, eg = 1.1f, eb = 1.35f)
            }
        }

        // White rising drift tire smoke (zero-allocation object pool)
        for (p in engine.smokeParticles) {
            if (!p.active) continue
            val fade = (1f - p.life / p.maxLife).coerceIn(0f, 1f) * 0.45f
            drawModel(smokeSphere, p.x, p.y, p.z, 0f, p.scale, p.scale * 0.72f, p.scale) {
                pbr.setColorHex(0xFFDCE4EC.toInt(), alpha = fade, spec = 0.1f, shine = 8f)
            }
        }

        // Falling Raindrop VFX streaks
        if (engine.weather == WeatherType.RAIN && engine.settings.rainEffectsEnabled) {
            for (drop in engine.rainDrops) {
                drawModel(rainStreak, drop.x, drop.y, drop.z, 0f, 1f, 1f, 1f) {
                    pbr.setColorHex(0xFFCAE6FF.toInt(), alpha = 0.48f, er = 0.45f, eg = 0.55f, eb = 0.75f)
                }
            }
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawCityGroundAndRoads(night: Float) {
        val w = engine.world
        val surface = engine.roadSurfaceType
        val groundColor = when (surface) {
            com.example.game.model.RoadSurfaceType.ASPHALT -> 0xFF282E38.toInt()
            com.example.game.model.RoadSurfaceType.CONCRETE -> 0xFF47505C.toInt()
            com.example.game.model.RoadSurfaceType.GRAVEL_RURAL -> 0xFF566B42.toInt() // grassy verge
        }
        val blockColor = when (surface) {
            com.example.game.model.RoadSurfaceType.ASPHALT -> 0xFF64748B.toInt()
            com.example.game.model.RoadSurfaceType.CONCRETE -> 0xFF7B8794.toInt()
            com.example.game.model.RoadSurfaceType.GRAVEL_RURAL -> 0xFF667C4E.toInt()
        }
        val roadColor = when (surface) {
            com.example.game.model.RoadSurfaceType.ASPHALT -> 0xFF1F242D.toInt()
            com.example.game.model.RoadSurfaceType.CONCRETE -> 0xFF4B5563.toInt()
            com.example.game.model.RoadSurfaceType.GRAVEL_RURAL -> 0xFF7C6852.toInt()
        }
        val roadSpec = when (surface) {
            com.example.game.model.RoadSurfaceType.ASPHALT -> 0.24f
            com.example.game.model.RoadSurfaceType.CONCRETE -> 0.14f
            com.example.game.model.RoadSurfaceType.GRAVEL_RURAL -> 0.05f
        }

        drawModel(groundSlab, 0f, 0f, 0f, 0f, 1f, 1f, 1f) {
            pbr.setColorHex(groundColor, spec = 0.12f, shine = 14f)
        }
        for (ix in 0 until w.roadCenters.size - 1) {
            for (iz in 0 until w.roadCenters.size - 1) {
                val bcx = (w.roadCenters[ix] + w.roadCenters[ix + 1]) * 0.5f
                val bcz = (w.roadCenters[iz] + w.roadCenters[iz + 1]) * 0.5f
                val padSize = w.blockPitch - w.roadWidth
                drawModel(unitBox, bcx, 0.09f, bcz, 0f, padSize, 0.18f, padSize) {
                    pbr.setColorHex(blockColor, spec = 0.10f, shine = 12f)
                }
            }
        }
        // Adaptive multi-lane road strips (Asphalt / Concrete / Rural Gravel)
        for (rc in w.roadCenters) {
            drawModel(roadStripNS, rc, 0f, 0f, 0f, 1f, 1f, 1f) {
                pbr.setColorHex(roadColor, spec = roadSpec, shine = 26f)
            }
            drawModel(roadStripEW, 0f, 0f, rc, 0f, 1f, 1f, 1f) {
                pbr.setColorHex(roadColor, spec = roadSpec, shine = 26f)
            }
            // Dashed center lane markings
            var along = -126f
            while (along <= 126f) {
                if (!w.isInsideIntersection(rc, along)) {
                    drawModel(laneDash, rc, 0f, along, 0f, 1f, 1f, 1f) {
                        pbr.setColorHex(0xFFEAB308.toInt(), spec = 0.2f, er = if (night > 0.5f) 0.15f else 0f, eg = if (night > 0.5f) 0.11f else 0f)
                    }
                }
                if (!w.isInsideIntersection(along, rc)) {
                    drawModel(laneDash, along, 0f, rc, 90f, 1f, 1f, 1f) {
                        pbr.setColorHex(0xFFEAB308.toInt(), spec = 0.2f, er = if (night > 0.5f) 0.15f else 0f, eg = if (night > 0.5f) 0.11f else 0f)
                    }
                }
                along += 11f
            }
        }
        // Zebra crossings at inner intersections
        for (rx in w.roadCenters) {
            for (rz in w.roadCenters) {
                if (abs(rx) <= 56f && abs(rz) <= 56f) {
                    for (s in -2..2) {
                        drawModel(zebraStripe, rx + s * 1.9f, 0f, rz + w.roadWidth * 0.5f + 1.8f, 0f, 1f, 1f, 1f) {
                            pbr.setColorHex(0xFFE5EAF0.toInt(), spec = 0.15f)
                        }
                        drawModel(zebraStripe, rx + w.roadWidth * 0.5f + 1.8f, 0f, rz + s * 1.9f, 90f, 1f, 1f, 1f) {
                            pbr.setColorHex(0xFFE5EAF0.toInt(), spec = 0.15f)
                        }
                    }
                }
            }
        }
        // Subtle pothole wear spots laid flat on asphalt road
        for (ph in w.potholes) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, ph.x, 0.02f, ph.z)
            Matrix.rotateM(modelMatrix, 0, 90f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 1f, ph.radius, ph.radius)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(pbr.uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(pbr.uMvp, 1, false, mvpMatrix, 0)
            pbr.setColorHex(0xFF0E1117.toInt(), spec = 0.55f, shine = 44f)
            potholeDisc.draw(pbr.aPos, pbr.aNormal, pbr.aUv)
        }
    }

    private fun drawBuildingsAndSigns(night: Float) {
        for (b in engine.world.buildings) {
            // Frustum culling + 2-tier Distance LOD culling
            if (!isInFrustum(b.x, b.z, maxOf(b.w, b.d) * 0.85f)) continue
            val distSq = (b.x - engine.camPosX) * (b.x - engine.camPosX) + (b.z - engine.camPosZ) * (b.z - engine.camPosZ)
            if (distSq > 210f * 210f) continue
            val isLodHigh = distSq < 115f * 115f

            // Main multi-story tower with procedural reflective glass window grid + warm night interiors!
            drawModel(unitBox, b.x, b.h * 0.5f + 0.18f, b.z, 0f, b.w, b.h, b.d) {
                pbr.setColorHex(b.facadeColor, spec = 0.55f, shine = 64f, clearcoat = 0.25f, windowGrid = 1f)
            }
            if (isLodHigh) {
                // Rooftop parapet trim (LOD0 only)
                drawModel(unitBox, b.x, b.h + 0.45f, b.z, 0f, b.w + 0.5f, 0.6f, b.d + 0.5f) {
                    pbr.setColorHex(b.trimColor, spec = 0.28f, shine = 24f)
                }
                // Rooftop AC units
                if (b.hasAcUnits) {
                    drawModel(unitBox, b.x - b.w * 0.2f, b.h + 1.2f, b.z, 0f, 1.9f, 1.1f, 1.4f) {
                        pbr.setColorHex(0xFF7B8794.toInt(), spec = 0.35f, shine = 30f)
                    }
                }
                // Mid-height balcony ledge
                if (b.hasBalconies) {
                    drawModel(unitBox, b.x, 7.2f, b.z, 0f, b.w + 0.9f, 0.45f, b.d + 0.9f) {
                        pbr.setColorHex(b.trimColor, spec = 0.22f, shine = 20f)
                    }
                }
            }
        }

        // Dynamic live 3D shop signboards displaying real Google Places / OpenStreetMap names
        for (poi in engine.world.shops) {
            val texId = signTextures[poi.id] ?: continue
            if (!isInFrustum(poi.x, poi.z, 8f)) continue
            val distSq = (poi.x - engine.camPosX) * (poi.x - engine.camPosX) + (poi.z - engine.camPosZ) * (poi.z - engine.camPosZ)
            if (distSq > 155f * 155f) continue

            // Metallic signboard housing
            drawModel(signFrame, poi.x, 4.35f, poi.z, poi.facingYaw, 1f, 1f, 1f) {
                pbr.setColorHex(0xFF151C28.toInt(), spec = 0.55f, shine = 48f)
            }
            // Crisp textured face with emissive neon backlight at night
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(pbr.uTexture, 0)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, poi.x, 4.35f, poi.z)
            Matrix.rotateM(modelMatrix, 0, poi.facingYaw, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, 0.16f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(pbr.uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(pbr.uMvp, 1, false, mvpMatrix, 0)
            val glow = 0.28f + night * 0.78f
            pbr.setMaterial(1f, 1f, 1f, 1f, spec = 0.35f, shine = 32f, clearcoat = 0.35f, er = glow, eg = glow, eb = glow, useTex = 1f)
            signQuad.draw(pbr.aPos, pbr.aNormal, pbr.aUv)
            GLES20.glUniform1f(pbr.uUseTexture, 0f)
        }
    }

    private fun drawPropsAndSignals(night: Float) {
        val wind = sin(engine.worldTimeSec * 1.4f) * 2.5f
        for (tree in engine.world.trees) {
            if (!isInFrustum(tree.x, tree.z, 6f)) continue
            val distSq = (tree.x - engine.camPosX) * (tree.x - engine.camPosX) + (tree.z - engine.camPosZ) * (tree.z - engine.camPosZ)
            if (distSq > 148f * 148f) continue
            drawModel(treeTrunk, tree.x, 0.18f, tree.z, 0f, tree.scale, tree.scale, tree.scale) {
                pbr.setColorHex(0xFF5D4037.toInt(), spec = 0.08f, shine = 10f)
            }
            drawModel(treeCanopy, tree.x, 0.18f, tree.z, wind, tree.scale, tree.scale, tree.scale) {
                pbr.setColorHex(0xFF2E6F40.toInt(), spec = 0.14f, shine = 14f)
            }
        }

        for (lamp in engine.world.streetLamps) {
            if (!isInFrustum(lamp.x, lamp.z, 5f)) continue
            val distSq = (lamp.x - engine.camPosX) * (lamp.x - engine.camPosX) + (lamp.z - engine.camPosZ) * (lamp.z - engine.camPosZ)
            if (distSq > 145f * 145f) continue
            drawModel(lampPole, lamp.x, 0.18f, lamp.z, lamp.facingYaw, 1f, 1f, 1f) {
                pbr.setColorHex(0xFF2C3645.toInt(), spec = 0.65f, shine = 52f)
            }
            drawModel(lampArm, lamp.x, 6.45f, lamp.z, lamp.facingYaw, 1f, 1f, 1f) {
                pbr.setColorHex(0xFF394659.toInt(), spec = 0.65f, shine = 52f)
            }
            val bulbGlow = 0.25f + night * 1.45f
            drawModel(lampBulb, lamp.x, 6.32f, lamp.z, 0f, 1f, 0.7f, 1f) {
                pbr.setColorHex(0xFFFFF3C4.toInt(), er = bulbGlow, eg = bulbGlow * 0.9f, eb = bulbGlow * 0.68f)
            }
        }

        // Synchronized 3-state traffic signals
        val phase = engine.world.signalPhase
        for (sig in engine.world.signalPosts) {
            drawModel(lampPole, sig.x, 0.18f, sig.z, 0f, 0.78f, 0.80f, 0.78f) {
                pbr.setColorHex(0xFF1E2633.toInt(), spec = 0.5f, shine = 40f)
            }
            drawModel(signalBox, sig.x, 5.2f, sig.z, if (sig.facesNorthSouth) 0f else 90f, 1f, 1f, 1f) {
                pbr.setColorHex(0xFF11161F.toInt(), spec = 0.35f, shine = 28f)
            }
            val isGreen = if (sig.facesNorthSouth) {
                phase == com.example.game.model.TrafficSignalPhase.GREEN_NS
            } else {
                phase == com.example.game.model.TrafficSignalPhase.GREEN_EW
            }
            val isYellow = if (sig.facesNorthSouth) {
                phase == com.example.game.model.TrafficSignalPhase.YELLOW_NS
            } else {
                phase == com.example.game.model.TrafficSignalPhase.YELLOW_EW
            }
            val lampColor = when {
                isGreen -> 0xFF00E676.toInt()
                isYellow -> 0xFFFFB300.toInt()
                else -> 0xFFFF1744.toInt()
            }
            val lampY = when {
                isGreen -> 4.82f
                isYellow -> 5.20f
                else -> 5.58f
            }
            val er = if (isGreen) 0.1f else 1.4f
            val eg = if (isGreen) 1.4f else if (isYellow) 1.0f else 0.08f
            val eb = if (isGreen) 0.35f else 0.05f
            drawModel(signalLamp, sig.x, lampY, sig.z + (if (sig.facesNorthSouth) 0.24f else 0f), 0f, 1f, 1f, 1f) {
                pbr.setColorHex(lampColor, er = er, eg = eg, eb = eb)
            }
        }
    }

    private inline fun drawModel(
        mesh: GlMesh,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        setupMat: () -> Unit,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (abs(yawDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(pbr.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(pbr.uMvp, 1, false, mvpMatrix, 0)
        setupMat()
        mesh.draw(pbr.aPos, pbr.aNormal, pbr.aUv)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
