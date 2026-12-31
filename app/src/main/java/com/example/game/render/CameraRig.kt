package com.example.game.render

import com.example.game.model.CameraMode
import com.example.game.vehicle.VehicleEntity
import com.example.game.world.CityWorld
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Multi-angle camera rig supporting seamless transitions between:
 * - 1st Person (On-foot eye-level head-bob, Car cockpit interior with steering wheel/hands, Bike handlebar + mirrors)
 * - 2nd Person / Cinematic Action (Close dynamic bumper/shoulder cam reacting to drifts, jumps, and Nitro bursts)
 * - 3rd Person (Standard open-world follow cam with 360° touch swipe orbit, speed zoom-out, and wall-collision avoidance)
 */
class CameraRig {
    var posX = 0f
    var posY = 4f
    var posZ = 10f
    var lookX = 0f
    var lookY = 1.4f
    var lookZ = 0f
    var fov = 58f
    var rollDeg = 0f
    var orbitYawDeg = 0f
    var orbitPitchDeg = 16f
    var shake = 0f

    private var lastMode: CameraMode? = null
    private var transitionTimer = 0f
    private val transitionDuration = 0.34f

    fun resetTo(px: Float, py: Float, pz: Float) {
        posX = px - 6f
        posY = py + 3.0f
        posZ = pz + 9f
        lookX = px + 3f
        lookY = py + 1.4f
        lookZ = pz - 2f
    }

    fun onTouchOrbit(dx: Float, dy: Float, sensitivity: Float = 1.0f, invertY: Boolean = false) {
        val ySign = if (invertY) -1f else 1f
        orbitYawDeg -= dx * 0.28f * sensitivity
        orbitPitchDeg = (orbitPitchDeg + dy * 0.16f * sensitivity * ySign).coerceIn(5f, 46f)
    }

    var baseFovOffset: Float = 0f

    fun addShake(amount: Float) {
        shake = maxOf(shake, amount)
    }

    fun notifyModeChanged(newMode: CameraMode) {
        if (lastMode != newMode) {
            lastMode = newMode
            transitionTimer = transitionDuration
            if (newMode == CameraMode.FIRST_PERSON) {
                orbitPitchDeg = 6f
            }
        }
    }

    fun updatePreviewOrbit(worldTimeSec: Float) {
        val angle = worldTimeSec * 0.22f
        posX = -5.0f + cos(angle) * 14f
        posY = 5.4f + sin(angle * 0.6f) * 1.1f
        posZ = 3.0f + sin(angle) * 14f
        lookX = -5.0f
        lookY = 1.5f
        lookZ = 2.0f
        fov = 54f
        rollDeg = 0f
    }

    fun updateOnFoot(
        mode: CameraMode,
        world: CityWorld,
        px: Float,
        py: Float,
        pz: Float,
        playerYawDeg: Float,
        speedNorm: Float,
        stridePhase: Float,
        jumpY: Float,
        dt: Float,
    ) {
        notifyModeChanged(mode)
        if (transitionTimer > 0f) transitionTimer = (transitionTimer - dt).coerceAtLeast(0f)

        val yawRad = Math.toRadians((if (mode == CameraMode.FIRST_PERSON) playerYawDeg + orbitYawDeg else orbitYawDeg).toDouble())
        val pitchRad = Math.toRadians(orbitPitchDeg.toDouble())
        val fx = sin(yawRad).toFloat()
        val fz = cos(yawRad).toFloat()

        val tx: Float; val ty: Float; val tz: Float
        val lx: Float; val ly: Float; val lz: Float
        val targetFov: Float
        var targetRoll = 0f

        when (mode) {
            CameraMode.FIRST_PERSON -> {
                // Realistic eye-level view with subtle stride head-bob & breath sway
                val bobY = sin(stridePhase * 2f) * 0.055f * speedNorm
                val bobX = cos(stridePhase) * 0.025f * speedNorm
                val rx = cos(yawRad).toFloat()
                val rz = -sin(yawRad).toFloat()
                tx = px + fx * 0.14f + rx * bobX
                ty = py + 1.62f + jumpY + bobY
                tz = pz + fz * 0.14f + rz * bobX
                lx = tx + fx * 14f
                ly = ty - sin(pitchRad).toFloat() * 4.5f + 0.35f
                lz = tz + fz * 14f
                targetFov = 68f + speedNorm * 6f
                targetRoll = sin(stridePhase) * 0.9f * speedNorm
            }
            CameraMode.SECOND_PERSON -> {
                // Dynamic close over-the-shoulder action view
                val rx = cos(yawRad).toFloat()
                val rz = -sin(yawRad).toFloat()
                val rawTx = px - fx * 3.1f + rx * 0.85f
                val rawTz = pz - fz * 3.1f + rz * 0.85f
                val clr = world.raycastCameraClearance(px, pz, rawTx, rawTz)
                tx = px + (rawTx - px) * clr
                ty = py + 1.95f + jumpY * 0.6f
                tz = pz + (rawTz - pz) * clr
                lx = px + fx * 5.0f
                ly = py + 1.42f + jumpY * 0.4f
                lz = pz + fz * 5.0f
                targetFov = 60f + speedNorm * 5f
            }
            CameraMode.THIRD_PERSON -> {
                val dist = 5.4f + speedNorm * 1.1f
                val horiz = dist * cos(pitchRad).toFloat()
                val rawTx = px - fx * horiz
                val rawTz = pz - fz * horiz
                val clr = world.raycastCameraClearance(px, pz, rawTx, rawTz)
                tx = px + (rawTx - px) * clr
                ty = py + 1.45f + dist * sin(pitchRad).toFloat() * clr
                tz = pz + (rawTz - pz) * clr
                lx = px
                ly = py + 1.38f + jumpY * 0.5f
                lz = pz
                targetFov = 56f + speedNorm * 4f
            }
        }

        val damp = if (mode == CameraMode.FIRST_PERSON && transitionTimer <= 0f) 18f else 8.2f
        val alpha = 1f - exp(-damp * dt)
        posX += (tx - posX) * alpha
        posY += (ty - posY) * alpha
        posZ += (tz - posZ) * alpha
        lookX += (lx - lookX) * (1f - exp(-12f * dt))
        lookY += (ly - lookY) * (1f - exp(-12f * dt))
        lookZ += (lz - lookZ) * (1f - exp(-12f * dt))
        fov += ((targetFov + baseFovOffset) - fov) * (1f - exp(-6f * dt))
        rollDeg += (targetRoll - rollDeg) * (1f - exp(-8f * dt))
        shake = (shake - dt * 1.5f).coerceAtLeast(0f)
    }

    fun updateInVehicle(
        mode: CameraMode,
        world: CityWorld,
        v: VehicleEntity,
        dt: Float,
    ) {
        notifyModeChanged(mode)
        if (transitionTimer > 0f) transitionTimer = (transitionTimer - dt).coerceAtLeast(0f)

        val vehYawRad = Math.toRadians(v.yawDeg.toDouble())
        val orbitRad = Math.toRadians((v.yawDeg + orbitYawDeg).toDouble())
        val vFwdX = sin(vehYawRad).toFloat()
        val vFwdZ = cos(vehYawRad).toFloat()
        val vRightX = cos(vehYawRad).toFloat()
        val vRightZ = -sin(vehYawRad).toFloat()

        val oFwdX = sin(orbitRad).toFloat()
        val oFwdZ = cos(orbitRad).toFloat()
        val speedNorm = (abs(v.speed) / 48f).coerceIn(0f, 1.35f)
        val driftNorm = (v.lateralVel / 9f).coerceIn(-1f, 1f)

        val tx: Float; val ty: Float; val tz: Float
        val lx: Float; val ly: Float; val lz: Float
        val targetFov: Float
        var targetRoll = 0f

        when (mode) {
            CameraMode.FIRST_PERSON -> {
                if (v.type.isBike) {
                    // Handlebar view with wing mirrors & wind rush FOV
                    val eyeZ = v.type.length * 0.04f
                    val eyeY = 1.38f + v.suspensionBounce
                    tx = v.x + vFwdX * eyeZ
                    ty = v.y + eyeY
                    tz = v.z + vFwdZ * eyeZ
                    lx = tx + vFwdX * 26f
                    ly = ty - 0.16f
                    lz = tz + vFwdZ * 26f
                    targetFov = 72f + speedNorm * 11f + (if (v.isBoosting) 11f else 0f)
                    targetRoll = v.rollDeg * 0.65f
                } else {
                    // Inside car cabin driver seat aligned directly with steering wheel (+0.36f)
                    val l = v.type.length * 0.5f
                    val seatX = 0.36f
                    val seatZ = l * 0.20f - 0.54f
                    val eyeY = v.type.height * 0.78f + v.suspensionBounce
                    tx = v.x + vRightX * seatX + vFwdX * seatZ
                    ty = v.y + eyeY
                    tz = v.z + vRightZ * seatX + vFwdZ * seatZ
                    lx = tx + vFwdX * 26f
                    ly = ty - 0.08f
                    lz = tz + vFwdZ * 26f
                    targetFov = 70f + speedNorm * 8f + (if (v.isBoosting) 10f else 0f)
                    targetRoll = v.rollDeg * 0.55f
                }
            }
            CameraMode.SECOND_PERSON -> {
                // Cinematic action camera sweeping dramatically during drifts & Nitro bursts
                val sweep = driftNorm * 2.1f
                val dist = (if (v.type.isBike) 3.9f else 4.9f) + (if (v.isBoosting) 1.4f else 0f)
                val height = (if (v.type.isBike) 1.65f else 1.85f) + (if (v.isBoosting) -0.22f else 0f)
                val rawTx = v.x - oFwdX * dist + vRightX * (sweep + 0.55f)
                val rawTz = v.z - oFwdZ * dist + vRightZ * (sweep + 0.55f)
                val clr = world.raycastCameraClearance(v.x, v.z, rawTx, rawTz)
                tx = v.x + (rawTx - v.x) * clr
                ty = v.y + height + v.suspensionBounce * 0.5f
                tz = v.z + (rawTz - v.z) * clr
                lx = v.x + vFwdX * 8.5f
                ly = v.y + 0.95f
                lz = v.z + vFwdZ * 8.5f
                targetFov = 64f + speedNorm * 10f + (if (v.isBoosting) 14f else 0f)
                targetRoll = -driftNorm * 3.8f + (if (v.type.isBike) v.rollDeg * 0.3f else 0f)
            }
            CameraMode.THIRD_PERSON -> {
                // Standard open-world follow camera with speed zoom-out & wall-collision avoidance
                val dist = (if (v.type.isBike) 5.8f else 7.6f) + speedNorm * 2.6f + (if (v.isBoosting) 1.8f else 0f)
                val height = (if (v.type.isBike) 2.5f else 3.2f) + speedNorm * 0.55f
                val rawTx = v.x - oFwdX * dist
                val rawTz = v.z - oFwdZ * dist
                val clr = world.raycastCameraClearance(v.x, v.z, rawTx, rawTz)
                tx = v.x + (rawTx - v.x) * clr
                ty = v.y + height
                tz = v.z + (rawTz - v.z) * clr
                lx = v.x + vFwdX * 4.5f
                ly = v.y + 1.1f
                lz = v.z + vFwdZ * 4.5f
                targetFov = 58f + speedNorm * 11f + (if (v.isBoosting) 12f else 0f)
                targetRoll = -driftNorm * 1.4f
            }
        }

        val shakeX = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake * 0.55f else 0f
        val shakeY = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake * 0.38f else 0f
        shake = (shake - dt * 1.5f).coerceAtLeast(0f)

        val damp = if (mode == CameraMode.FIRST_PERSON && transitionTimer <= 0f) 26f else 8.4f
        val alpha = 1f - exp(-damp * dt)
        posX += (tx + shakeX - posX) * alpha
        posY += (ty + shakeY - posY) * alpha
        posZ += (tz - posZ) * alpha
        val lookAlpha = if (mode == CameraMode.FIRST_PERSON && transitionTimer <= 0f) 1f else (1f - exp(-14f * dt))
        lookX += (lx - lookX) * lookAlpha
        lookY += (ly - lookY) * lookAlpha
        lookZ += (lz - lookZ) * lookAlpha
        fov += ((targetFov + baseFovOffset) - fov) * (1f - exp(-5.6f * dt))
        rollDeg += (targetRoll - rollDeg) * (1f - exp(-7.5f * dt))
    }
}
