package com.example.game.vehicle

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.engine.GlMesh
import com.example.game.engine.OrganicMeshBuilder
import com.example.game.engine.PbrSurfaceProgram
import com.example.game.model.VehicleType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class VehicleEntity(
    val id: Int,
    val type: VehicleType,
    var x: Float,
    var z: Float,
    var y: Float = 0f,
    var yawDeg: Float = 0f,
    var bodyColor: Int = type.defaultColor,
    var isTrafficAi: Boolean = false,
    var isParked: Boolean = false,
    var aiAxisNS: Boolean = true,
    var aiDirection: Float = 1f,
) {
    var speed: Float = 0f            // m/s signed (+ forward, - reverse)
    var lateralVel: Float = 0f       // m/s drift slip velocity
    var steerAngleDeg: Float = 0f    // visual front wheel steer
    var wheelSpinDeg: Float = 0f
    var pitchDeg: Float = 0f         // dive/squat weight transfer
    var rollDeg: Float = 0f          // corner body roll or bike lean bank
    var suspensionBounce: Float = 0f
    var suspensionVel: Float = 0f
    var rpmRatio: Float = 0.1f
    var gear: Int = 1
    var nitroRatio: Float = 1f
    var isBoosting: Boolean = false
    var isDrifting: Boolean = false
    var isBraking: Boolean = false
    var isHonking: Boolean = false
    var hornWaveTimer: Float = 0f
    var headlightsOn: Boolean = false
    var highBeamOn: Boolean = false
    var leftIndicatorOn: Boolean = false
    var rightIndicatorOn: Boolean = false
    var damageRatio: Float = 0f      // 0=pristine, 1=heavily dented/shattered
    var sirenPhase: Float = 0f
    var aiYieldTimer: Float = 0f
    var doorOpenAmount: Float = 0f   // 0=closed, 1=open during enter/exit
    var flamePulse: Float = 0f
    var driverSeatOccupied: Boolean = false
}

class VehicleMeshes {
    val bodyByType: Map<VehicleType, GlMesh> = VehicleType.entries.associateWith { type ->
        if (type.isBike) OrganicMeshBuilder.buildBikeBody(type)
        else OrganicMeshBuilder.buildCarBodyShell(type)
    }
    val glassByType: Map<VehicleType, GlMesh> = VehicleType.entries
        .filter { !it.isBike }
        .associateWith { OrganicMeshBuilder.buildCarCabinGlass(it) }

    val carTire: GlMesh = OrganicMeshBuilder.buildTire(0.36f, 0.24f)
    val carRim: GlMesh = OrganicMeshBuilder.buildWheelDisc(0.24f, 0.17f)
    val bikeTire: GlMesh = OrganicMeshBuilder.buildTire(0.32f, 0.14f)
    val bikeRim: GlMesh = OrganicMeshBuilder.buildWheelDisc(0.22f, 0.09f)
    val caliper: GlMesh = OrganicMeshBuilder.buildBox(0.10f, 0.14f, 0.10f)
    val spoiler: GlMesh = OrganicMeshBuilder.buildBox(1.56f, 0.08f, 0.28f)
    val spoilerStrut: GlMesh = OrganicMeshBuilder.buildBox(0.08f, 0.26f, 0.18f)
    val seat: GlMesh = OrganicMeshBuilder.buildBox(0.46f, 0.42f, 0.40f)
    val dashboard: GlMesh = OrganicMeshBuilder.buildBox(1.38f, 0.24f, 0.34f)
    val steeringWheel: GlMesh = OrganicMeshBuilder.buildTire(0.16f, 0.04f)
    val lightPod: GlMesh = OrganicMeshBuilder.buildSphere(0.12f, 8, 10, 1.35f, 0.65f, 0.65f)
    val exhaustTip: GlMesh = OrganicMeshBuilder.buildCylinder(0.06f, 0.06f, 0.24f, 10, true)
    val flameOuter: GlMesh = OrganicMeshBuilder.buildFlameCone(0.12f, 1.35f)
    val flameCore: GlMesh = OrganicMeshBuilder.buildFlameCone(0.065f, 0.85f)
    val handlebar: GlMesh = OrganicMeshBuilder.buildCylinder(0.025f, 0.025f, 0.72f, 8, true)
    val forkTube: GlMesh = OrganicMeshBuilder.buildCylinder(0.028f, 0.028f, 0.62f, 8, true)
    val taxiSign: GlMesh = OrganicMeshBuilder.buildBox(0.56f, 0.16f, 0.20f)
    val policeBarHalf: GlMesh = OrganicMeshBuilder.buildBox(0.46f, 0.12f, 0.24f)
    val beamCone: GlMesh = OrganicMeshBuilder.buildFlameCone(1.85f, 11.5f)
    val crackStrip: GlMesh = OrganicMeshBuilder.buildBox(0.52f, 0.02f, 0.06f)
    val driverHand: GlMesh = OrganicMeshBuilder.buildSphere(0.052f, 8, 8, 0.9f, 1.05f, 0.72f)
    val dashCluster: GlMesh = OrganicMeshBuilder.buildBox(0.32f, 0.08f, 0.04f)
    val mirrorPod: GlMesh = OrganicMeshBuilder.buildBox(0.16f, 0.09f, 0.05f)
}

/**
 * Renders sculpted clearcoat vehicles & leaning motorcycles with:
 * - Metallic glossy paint + Fresnel clearcoat
 * - Transparent tinted glass cabin revealing dashboard, seats & steering wheel
 * - Spinning alloy wheels with red/yellow brake calipers
 * - Working headlights, high-beam cones, brake lights, reverse lights, turn indicators
 * - Blue/Orange dual Nitro exhaust flame VFX
 * - Visible dent tilt & shattered-glass crack marks on damage
 */
class VehicleRenderer(private val meshes: VehicleMeshes) {
    private val baseM = FloatArray(16)
    private val partM = FloatArray(16)
    private val mvp = FloatArray(16)

    private fun draw(
        program: PbrSurfaceProgram,
        vp: FloatArray,
        world: FloatArray,
        mesh: GlMesh,
        colorHex: Int,
        alpha: Float = 1f,
        spec: Float = 0.45f,
        shine: Float = 48f,
        clearcoat: Float = 0.0f,
        er: Float = 0f,
        eg: Float = 0f,
        eb: Float = 0f,
    ) {
        Matrix.multiplyMM(mvp, 0, vp, 0, world, 0)
        GLES20.glUniformMatrix4fv(program.uModel, 1, false, world, 0)
        GLES20.glUniformMatrix4fv(program.uMvp, 1, false, mvp, 0)
        program.setColorHex(colorHex, alpha, spec, shine, clearcoat, 0f, er, eg, eb)
        mesh.draw(program.aPos, program.aNormal, program.aUv)
    }

    fun drawVehicleOpaque(
        program: PbrSurfaceProgram,
        vp: FloatArray,
        v: VehicleEntity,
        wetness: Float,
        timeSec: Float,
        isFirstPersonCockpit: Boolean = false,
    ) {
        val type = v.type
        Matrix.setIdentityM(baseM, 0)
        Matrix.translateM(baseM, 0, v.x, v.y + v.suspensionBounce, v.z)
        Matrix.rotateM(baseM, 0, v.yawDeg, 0f, 1f, 0f)
        // Damage crunch tilt
        val damageTilt = v.damageRatio * 3.8f
        Matrix.rotateM(baseM, 0, v.pitchDeg + damageTilt * 0.45f, 1f, 0f, 0f)
        Matrix.rotateM(baseM, 0, v.rollDeg + damageTilt * 0.35f, 0f, 0f, 1f)

        val paintCoat = (0.86f + wetness * 0.14f) * (1f - v.damageRatio * 0.35f)
        val bodyMesh = meshes.bodyByType.getValue(type)

        if (type.isBike) {
            drawBikeOpaque(program, vp, v, paintCoat, timeSec)
            return
        }

        // 1. Clearcoat sculpted body shell
        draw(
            program, vp, baseM, bodyMesh, v.bodyColor,
            spec = 0.78f - v.damageRatio * 0.25f,
            shine = 78f - v.damageRatio * 35f,
            clearcoat = paintCoat,
        )

        val l = type.length * 0.5f
        val w = type.width * 0.5f
        val h = type.height

        // 2. Visible detailed interior (dashboard, twin front seats, steering wheel)
        val dashZ = l * 0.20f
        System.arraycopy(baseM, 0, partM, 0, 16)
        Matrix.translateM(partM, 0, 0f, h * 0.56f, dashZ)
        draw(program, vp, partM, meshes.dashboard, 0xFF1A1F28.toInt(), spec = 0.2f, shine = 20f)

        // Glowing dashboard instrument strip visible from inside cockpit
        System.arraycopy(baseM, 0, partM, 0, 16)
        Matrix.translateM(partM, 0, 0.36f, h * 0.67f, dashZ - 0.14f)
        val dashGlow = if (v.headlightsOn || isFirstPersonCockpit) 1.0f else 0.35f
        draw(
            program, vp, partM, meshes.dashCluster, 0xFF00E5FF.toInt(),
            er = 0.04f * dashGlow, eg = 0.85f * dashGlow, eb = 1.1f * dashGlow,
        )

        // Steering wheel facing driver seat (left-side interior)
        System.arraycopy(baseM, 0, partM, 0, 16)
        Matrix.translateM(partM, 0, 0.36f, h * 0.65f, dashZ - 0.16f)
        Matrix.rotateM(partM, 0, 90f, 0f, 1f, 0f)
        Matrix.rotateM(partM, 0, 22f, 0f, 0f, 1f)
        Matrix.rotateM(partM, 0, v.steerAngleDeg * 2.2f, 1f, 0f, 0f)
        draw(program, vp, partM, meshes.steeringWheel, 0xFF0E1117.toInt(), spec = 0.4f, shine = 32f)

        // Driver hands gripping the steering wheel when seated
        if (v.driverSeatOccupied) {
            for (side in -1..1 step 2) {
                val gripM = FloatArray(16)
                System.arraycopy(partM, 0, gripM, 0, 16)
                Matrix.translateM(gripM, 0, 0f, 0.04f, side * 0.15f)
                draw(program, vp, gripM, meshes.driverHand, 0xFFC58C63.toInt(), spec = 0.30f, shine = 26f)
            }
        }

        for (side in -1..1 step 2) {
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, side * 0.38f, h * 0.54f, -0.22f)
            draw(program, vp, partM, meshes.seat, 0xFF282E38.toInt(), spec = 0.18f, shine = 18f)
        }

        // 3. Rear sport spoiler for Supercar / Coupe
        if (type == VehicleType.SUPERCAR || type == VehicleType.SPORTS_COUPE) {
            val spY = h * 0.90f
            val spZ = -l * 0.86f
            for (side in -1..1 step 2) {
                System.arraycopy(baseM, 0, partM, 0, 16)
                Matrix.translateM(partM, 0, side * 0.48f, spY - 0.12f, spZ)
                draw(program, vp, partM, meshes.spoilerStrut, 0xFF141820.toInt(), spec = 0.5f, shine = 48f)
            }
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, 0f, spY, spZ - 0.04f)
            Matrix.scaleM(partM, 0, type.width / 1.9f, 1f, 1f)
            draw(program, vp, partM, meshes.spoiler, v.bodyColor, spec = 0.8f, shine = 80f, clearcoat = 0.9f)
        }

        // 4. Special roof attachments (Taxi sign / Police lightbar)
        if (type == VehicleType.CITY_TAXI) {
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, 0f, h * 1.07f, -0.10f)
            draw(program, vp, partM, meshes.taxiSign, 0xFFFFD54F.toInt(), er = 0.85f, eg = 0.65f, eb = 0.15f)
        } else if (type == VehicleType.POLICE_CRUISER) {
            val flashRed = sin(v.sirenPhase * 12f) > 0f
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, -0.25f, h * 1.06f, -0.05f)
            draw(
                program, vp, partM, meshes.policeBarHalf, 0xFFFF1744.toInt(),
                er = if (flashRed) 1.4f else 0.18f, eg = 0.02f, eb = 0.04f,
            )
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, 0.25f, h * 1.06f, -0.05f)
            draw(
                program, vp, partM, meshes.policeBarHalf, 0xFF2979FF.toInt(),
                er = 0.02f, eg = if (!flashRed) 0.35f else 0.05f, eb = if (!flashRed) 1.5f else 0.20f,
            )
        }

        // 5. Headlights (one flickers/dims when heavily damaged), brake lights, reverse & indicators
        val blinkOn = sin(timeSec * 8f) > 0f
        val headGlow = if (v.highBeamOn) 1.8f else if (v.headlightsOn) 1.05f else 0.22f
        val brakeGlow = if (v.isBraking) 1.45f else 0.28f
        val reversing = v.speed < -0.4f

        for (side in -1..1 step 2) {
            val damagedHead = side == 1 && v.damageRatio > 0.68f
            val hGlow = if (damagedHead) 0.08f else headGlow
            // Front headlight pod
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, side * (w * 0.68f), h * 0.38f, l * 0.94f)
            draw(program, vp, partM, meshes.lightPod, 0xFFFFF8E1.toInt(), er = hGlow, eg = hGlow * 0.96f, eb = hGlow * 0.85f)

            // Rear brake/tail light
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, side * (w * 0.68f), h * 0.48f, -l * 0.96f)
            draw(program, vp, partM, meshes.lightPod, 0xFFFF1744.toInt(), er = brakeGlow, eg = 0.04f, eb = 0.06f)

            // Reverse light
            if (reversing) {
                System.arraycopy(baseM, 0, partM, 0, 16)
                Matrix.translateM(partM, 0, side * (w * 0.44f), h * 0.48f, -l * 0.97f)
                Matrix.scaleM(partM, 0, 0.7f, 0.7f, 0.7f)
                draw(program, vp, partM, meshes.lightPod, 0xFFFFFFFF.toInt(), er = 1.1f, eg = 1.1f, eb = 1.1f)
            }

            // Amber indicators (front & rear corners)
            val indActive = (side == 1 && v.leftIndicatorOn && blinkOn) || (side == -1 && v.rightIndicatorOn && blinkOn)
            if (indActive) {
                System.arraycopy(baseM, 0, partM, 0, 16)
                Matrix.translateM(partM, 0, side * (w * 0.84f), h * 0.42f, l * 0.88f)
                Matrix.scaleM(partM, 0, 0.55f, 0.55f, 0.55f)
                draw(program, vp, partM, meshes.lightPod, 0xFFFFAB00.toInt(), er = 1.4f, eg = 0.85f, eb = 0.05f)

                System.arraycopy(baseM, 0, partM, 0, 16)
                Matrix.translateM(partM, 0, side * (w * 0.84f), h * 0.46f, -l * 0.92f)
                Matrix.scaleM(partM, 0, 0.55f, 0.55f, 0.55f)
                draw(program, vp, partM, meshes.lightPod, 0xFFFFAB00.toInt(), er = 1.4f, eg = 0.85f, eb = 0.05f)
            }

            // Dual exhaust tips
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, side * (w * 0.48f), 0.24f, -l * 0.98f)
            Matrix.rotateM(partM, 0, 90f, 1f, 0f, 0f)
            draw(program, vp, partM, meshes.exhaustTip, 0xFF90A4AE.toInt(), spec = 0.9f, shine = 80f, clearcoat = 0.5f)
        }

        // 6. Four spinning alloy wheels with brake calipers
        val wx = w * 0.96f
        val wzFront = type.wheelbase * 0.52f
        val wzRear = -type.wheelbase * 0.50f
        val wy = type.wheelRadius * 0.95f
        val wheelScale = type.wheelRadius / 0.36f
        val caliperColor = if (type == VehicleType.SUPERCAR || type == VehicleType.SPORTS_COUPE) 0xFFFF1744.toInt() else 0xFFFFB300.toInt()

        for (front in 0..1) {
            for (side in -1..1 step 2) {
                val isFront = front == 1
                System.arraycopy(baseM, 0, partM, 0, 16)
                Matrix.translateM(partM, 0, side * wx, wy, if (isFront) wzFront else wzRear)
                if (isFront) Matrix.rotateM(partM, 0, v.steerAngleDeg, 0f, 1f, 0f)
                Matrix.scaleM(partM, 0, wheelScale, wheelScale, wheelScale)

                // Stationary brake caliper inside rim
                draw(program, vp, partM, meshes.caliper, caliperColor, spec = 0.6f, shine = 48f)

                // Rotating tire + alloy rim
                Matrix.rotateM(partM, 0, v.wheelSpinDeg, 1f, 0f, 0f)
                draw(program, vp, partM, meshes.carTire, 0xFF171A20.toInt(), spec = 0.14f + wetness * 0.25f, shine = 18f)
                draw(program, vp, partM, meshes.carRim, 0xFFD2DBE6.toInt(), spec = 0.95f, shine = 96f, clearcoat = 0.7f)
            }
        }
    }

    private fun drawBikeOpaque(
        program: PbrSurfaceProgram,
        vp: FloatArray,
        v: VehicleEntity,
        paintCoat: Float,
        timeSec: Float,
    ) {
        val type = v.type
        val l = type.length * 0.44f
        val wy = type.wheelRadius * 0.96f
        val scale = type.wheelRadius / 0.32f

        // Sculpted fairing & tank
        draw(
            program, vp, baseM, meshes.bodyByType.getValue(type), v.bodyColor,
            spec = 0.85f, shine = 86f, clearcoat = paintCoat,
        )

        // Handlebars, wing mirrors & front forks
        System.arraycopy(baseM, 0, partM, 0, 16)
        Matrix.translateM(partM, 0, 0f, 0.98f, l * 0.46f)
        Matrix.rotateM(partM, 0, v.steerAngleDeg * 0.65f, 0f, 1f, 0f)
        Matrix.rotateM(partM, 0, 90f, 0f, 0f, 1f)
        draw(program, vp, partM, meshes.handlebar, 0xFF1C2330.toInt(), spec = 0.8f, shine = 64f)

        for (side in -1..1 step 2) {
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, side * 0.34f, 1.12f, l * 0.48f)
            draw(program, vp, partM, meshes.mirrorPod, 0xFFCFD8DC.toInt(), spec = 0.96f, shine = 100f, clearcoat = 0.9f)
        }

        for (side in -1..1 step 2) {
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, side * 0.11f, 0.66f, l * 0.70f)
            Matrix.rotateM(partM, 0, -24f, 1f, 0f, 0f)
            draw(program, vp, partM, meshes.forkTube, 0xFFDCE4EE.toInt(), spec = 0.95f, shine = 96f)
        }

        // Front headlight & rear tail light
        val hGlow = if (v.highBeamOn) 1.7f else if (v.headlightsOn) 1.0f else 0.3f
        System.arraycopy(baseM, 0, partM, 0, 16)
        Matrix.translateM(partM, 0, 0f, 0.82f, l * 0.98f)
        draw(program, vp, partM, meshes.lightPod, 0xFFFFF8E1.toInt(), er = hGlow, eg = hGlow * 0.95f, eb = hGlow * 0.85f)

        val bGlow = if (v.isBraking) 1.5f else 0.35f
        System.arraycopy(baseM, 0, partM, 0, 16)
        Matrix.translateM(partM, 0, 0f, 0.78f, -l * 0.98f)
        draw(program, vp, partM, meshes.lightPod, 0xFFFF1744.toInt(), er = bGlow, eg = 0.04f, eb = 0.06f)

        // Two spinning spoked tires
        for (front in 0..1) {
            val isFront = front == 1
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, 0f, wy, if (isFront) l * 0.86f else -l * 0.86f)
            if (isFront) Matrix.rotateM(partM, 0, v.steerAngleDeg * 0.7f, 0f, 1f, 0f)
            Matrix.scaleM(partM, 0, scale, scale, scale)
            Matrix.rotateM(partM, 0, v.wheelSpinDeg, 1f, 0f, 0f)
            draw(program, vp, partM, meshes.bikeTire, 0xFF171A20.toInt(), spec = 0.16f, shine = 20f)
            draw(program, vp, partM, meshes.bikeRim, 0xFFCFD8DC.toInt(), spec = 0.95f, shine = 92f)
        }
        // Exhaust tip
        System.arraycopy(baseM, 0, partM, 0, 16)
        Matrix.translateM(partM, 0, 0.18f, 0.36f, -l * 0.82f)
        Matrix.rotateM(partM, 0, 90f, 1f, 0f, 0f)
        draw(program, vp, partM, meshes.exhaustTip, 0xFFB0BEC5.toInt(), spec = 0.92f, shine = 86f)
    }

    /**
     * Transparent pass: tinted glossy cabin glass, glass shatter crack marks,
     * headlight beam cones at night, and flickering blue/orange Nitro exhaust flames!
     */
    fun drawVehicleTransparent(
        program: PbrSurfaceProgram,
        vp: FloatArray,
        v: VehicleEntity,
        nightAmount: Float,
        timeSec: Float,
        isFirstPersonCockpit: Boolean = false,
    ) {
        val type = v.type
        Matrix.setIdentityM(baseM, 0)
        Matrix.translateM(baseM, 0, v.x, v.y + v.suspensionBounce, v.z)
        Matrix.rotateM(baseM, 0, v.yawDeg, 0f, 1f, 0f)
        val damageTilt = v.damageRatio * 3.8f
        Matrix.rotateM(baseM, 0, v.pitchDeg + damageTilt * 0.45f, 1f, 0f, 0f)
        Matrix.rotateM(baseM, 0, v.rollDeg + damageTilt * 0.35f, 0f, 0f, 1f)

        val l = type.length * 0.5f
        val w = type.width * 0.5f
        val h = type.height

        if (!type.isBike) {
            val glassMesh = meshes.glassByType.getValue(type)
            val glassColor = if (v.damageRatio > 0.5f) 0xFF283542.toInt() else 0xFF0A1422.toInt()
            val glassAlpha = if (isFirstPersonCockpit) 0.10f else (0.58f + v.damageRatio * 0.18f)
            draw(
                program, vp, baseM, glassMesh, glassColor,
                alpha = glassAlpha,
                spec = 0.96f, shine = 120f, clearcoat = if (isFirstPersonCockpit) 0.18f else 0.95f,
            )
            // Visible glass shatter streaks on heavy impact
            if (v.damageRatio > 0.42f) {
                System.arraycopy(baseM, 0, partM, 0, 16)
                Matrix.translateM(partM, 0, 0.18f, h * 0.80f, l * 0.18f)
                Matrix.rotateM(partM, 0, 32f, 0f, 0f, 1f)
                draw(program, vp, partM, meshes.crackStrip, 0xFFE2ECF5.toInt(), alpha = 0.72f, er = 0.25f, eg = 0.28f, eb = 0.32f)
            }
        }

        // Headlight volumetric cones at dusk/night
        if ((v.headlightsOn || v.highBeamOn) && nightAmount > 0.15f) {
            val coneAlpha = (if (v.highBeamOn) 0.16f else 0.09f) * nightAmount
            val scaleLen = if (v.highBeamOn) 1.45f else 0.95f
            System.arraycopy(baseM, 0, partM, 0, 16)
            Matrix.translateM(partM, 0, 0f, h * 0.32f, l * 0.98f)
            Matrix.rotateM(partM, 0, 180f, 0f, 1f, 0f)
            Matrix.scaleM(partM, 0, if (type.isBike) 0.55f else 1.1f, 0.55f, scaleLen)
            draw(program, vp, partM, meshes.beamCone, 0xFFFFF3C4.toInt(), alpha = coneAlpha, er = 0.9f, eg = 0.85f, eb = 0.65f)
        }

        // Blue/Orange flickering Nitro Booster exhaust flames
        if (v.isBoosting) {
            val flicker = 0.82f + 0.36f * abs(sin(timeSec * 42f + v.id))
            val offsets = if (type.isBike) floatArrayOf(0.18f) else floatArrayOf(-w * 0.48f, w * 0.48f)
            for (ex in offsets) {
                System.arraycopy(baseM, 0, partM, 0, 16)
                Matrix.translateM(partM, 0, ex, if (type.isBike) 0.36f else 0.24f, -l * (if (type.isBike) 0.90f else 1.04f))
                Matrix.scaleM(partM, 0, flicker, flicker, flicker * (if (type.isBike) 0.85f else 1.35f))
                draw(
                    program, vp, partM, meshes.flameOuter, 0xFF00C8FF.toInt(),
                    alpha = 0.78f, er = 0.05f, eg = 0.75f, eb = 1.6f,
                )
                Matrix.scaleM(partM, 0, 0.95f, 0.95f, 0.9f)
                draw(
                    program, vp, partM, meshes.flameCore, 0xFFFF9100.toInt(),
                    alpha = 0.90f, er = 1.5f, eg = 0.65f, eb = 0.05f,
                )
            }
        }
    }
}
