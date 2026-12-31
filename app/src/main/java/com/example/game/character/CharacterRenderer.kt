package com.example.game.character

import android.opengl.Matrix
import com.example.game.engine.GlMesh
import com.example.game.engine.OrganicMeshBuilder
import com.example.game.engine.PbrSurfaceProgram
import com.example.game.model.NpcBehaviorState
import kotlin.math.cos
import kotlin.math.sin

data class CharacterAppearance(
    val skinColor: Int,
    val hairColor: Int,
    val topColor: Int,
    val bottomColor: Int,
    val shoeColor: Int,
    val eyeColor: Int,
    val scale: Float = 1f,
    val muscleScale: Float = 1f,
    val isProtagonist: Boolean = false,
)

data class CharacterPose(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yawDeg: Float = 0f,
    val speedNorm: Float = 0f,        // 0=idle, 0.5=walk, 1.0=sprint
    val stridePhase: Float = 0f,
    val jumpOffsetY: Float = 0f,
    val punchTimer: Float = 0f,       // > 0 punches with alternating arms
    val punchRightHand: Boolean = true,
    val phoneActive: Boolean = false,
    val isRidingBike: Boolean = false,
    val bikeLeanDeg: Float = 0f,
    val isRagdoll: Boolean = false,
    val ragdollTiltDeg: Float = 0f,
    val ragdollRollDeg: Float = 0f,
    val blinkAmount: Float = 0f,      // 0=open, 1=closed eyelids
    val breathPhase: Float = 0f,
    val sweatLevel: Float = 0f,
    val footLeftGroundOffset: Float = 0f,
    val footRightGroundOffset: Float = 0f,
    val wetness: Float = 0f,
)

/**
 * High-detail articulated humanoid renderer with:
 * - Sculpted muscular torso, tapered waist, chest pectorals, shoulder deltoids
 * - Contoured head with jawline, nose bridge, brow ridge, ears, layered hair
 * - Glossy cornea/iris eyes with animated blinking eyelids
 * - Subsurface Scattering (SSS) wrap shading on skin & cloth sheen/wetness sync
 * - Full skeletal hierarchy (pelvis -> spine -> neck -> head, arms/elbows, legs/knees/feet)
 * - Foot Ground IK offset, Hand IK steering/phone pose, punching combo, ragdoll tumble
 */
class CharacterMeshes {
    val torso: GlMesh = OrganicMeshBuilder.buildSculptedTorso()
    val head: GlMesh = OrganicMeshBuilder.buildSculptedHead()
    val hairCap: GlMesh = OrganicMeshBuilder.buildHairCap()
    val eyeBall: GlMesh = OrganicMeshBuilder.buildSphere(0.017f, 8, 10)
    val pupil: GlMesh = OrganicMeshBuilder.buildSphere(0.009f, 6, 8)
    val eyelid: GlMesh = OrganicMeshBuilder.buildSphere(0.019f, 6, 8, 1.1f, 0.7f, 0.6f)
    val brow: GlMesh = OrganicMeshBuilder.buildBox(0.042f, 0.011f, 0.014f)
    val ear: GlMesh = OrganicMeshBuilder.buildSphere(0.022f, 6, 8, 0.45f, 1.1f, 0.75f)
    val neck: GlMesh = OrganicMeshBuilder.buildCylinder(0.056f, 0.064f, 0.11f, 12)
    val deltoid: GlMesh = OrganicMeshBuilder.buildSphere(0.072f, 10, 12, 1.0f, 0.92f, 0.92f)
    val upperArm: GlMesh = OrganicMeshBuilder.buildMuscleLimb(0.29f, 0.060f, 0.066f, 0.046f, 0.44f)
    val forearm: GlMesh = OrganicMeshBuilder.buildMuscleLimb(0.27f, 0.047f, 0.048f, 0.033f, 0.30f)
    val hand: GlMesh = OrganicMeshBuilder.buildSphere(0.040f, 8, 8, 0.85f, 1.15f, 0.65f)
    val thigh: GlMesh = OrganicMeshBuilder.buildMuscleLimb(0.43f, 0.092f, 0.095f, 0.064f, 0.42f)
    val calf: GlMesh = OrganicMeshBuilder.buildMuscleLimb(0.41f, 0.064f, 0.066f, 0.042f, 0.34f)
    val foot: GlMesh = OrganicMeshBuilder.buildSculptedFoot()
    val phone: GlMesh = OrganicMeshBuilder.buildBox(0.068f, 0.135f, 0.012f)
}

class CharacterRenderer(private val meshes: CharacterMeshes) {
    private val rootM = FloatArray(16)
    private val pelvisM = FloatArray(16)
    private val torsoM = FloatArray(16)
    private val headM = FloatArray(16)
    private val limbM = FloatArray(16)
    private val subM = FloatArray(16)
    private val mvp = FloatArray(16)

    private fun drawPart(
        program: PbrSurfaceProgram,
        vpMatrix: FloatArray,
        worldMat: FloatArray,
        mesh: GlMesh,
        colorHex: Int,
        spec: Float = 0.25f,
        shine: Float = 28f,
        clearcoat: Float = 0f,
        sssWrap: Float = 0f,
        er: Float = 0f,
        eg: Float = 0f,
        eb: Float = 0f,
    ) {
        Matrix.multiplyMM(mvp, 0, vpMatrix, 0, worldMat, 0)
        android.opengl.GLES20.glUniformMatrix4fv(program.uModel, 1, false, worldMat, 0)
        android.opengl.GLES20.glUniformMatrix4fv(program.uMvp, 1, false, mvp, 0)
        program.setColorHex(
            colorHex = colorHex,
            spec = spec,
            shine = shine,
            clearcoat = clearcoat,
            sssWrap = sssWrap,
            er = er,
            eg = eg,
            eb = eb,
        )
        mesh.draw(program.aPos, program.aNormal, program.aUv)
    }

    fun drawCharacter(
        program: PbrSurfaceProgram,
        vpMatrix: FloatArray,
        pose: CharacterPose,
        app: CharacterAppearance,
    ) {
        val s = app.scale
        val mScale = app.muscleScale
        val skinSpec = 0.28f + pose.sweatLevel * 0.35f + pose.wetness * 0.28f
        val skinShine = 24f + pose.sweatLevel * 42f + pose.wetness * 35f
        val clothSpec = 0.12f + pose.wetness * 0.28f
        val clothCoat = if (app.isProtagonist) 0.18f + pose.wetness * 0.25f else pose.wetness * 0.20f

        Matrix.setIdentityM(rootM, 0)
        Matrix.translateM(rootM, 0, pose.x, pose.y + pose.jumpOffsetY, pose.z)
        Matrix.rotateM(rootM, 0, pose.yawDeg, 0f, 1f, 0f)
        if (pose.isRagdoll) {
            Matrix.translateM(rootM, 0, 0f, 0.22f, 0f)
            Matrix.rotateM(rootM, 0, pose.ragdollTiltDeg, 1f, 0f, 0f)
            Matrix.rotateM(rootM, 0, pose.ragdollRollDeg, 0f, 0f, 1f)
        } else if (pose.isRidingBike) {
            Matrix.rotateM(rootM, 0, pose.bikeLeanDeg, 0f, 0f, 1f)
        }
        Matrix.scaleM(rootM, 0, s, s, s)

        // Procedural stride / breathing offsets
        val walkSwing = sin(pose.stridePhase) * 34f * pose.speedNorm
        val bounce = if (pose.isRidingBike || pose.isRagdoll) 0f else {
            kotlin.math.abs(cos(pose.stridePhase)) * 0.048f * pose.speedNorm
        }
        val breath = sin(pose.breathPhase) * 0.012f
        val forwardLean = if (pose.isRidingBike) 24f else pose.speedNorm * 11f
        val pelvisY = if (pose.isRidingBike) 0.68f else 0.86f + bounce

        // Pelvis base
        System.arraycopy(rootM, 0, pelvisM, 0, 16)
        Matrix.translateM(pelvisM, 0, 0f, pelvisY, 0f)

        // Sculpted athletic torso with slight twist & breathing expansion
        System.arraycopy(pelvisM, 0, torsoM, 0, 16)
        val twistYaw = if (pose.punchTimer > 0f) {
            if (pose.punchRightHand) -24f * sin(pose.punchTimer * 3.14f) else 24f * sin(pose.punchTimer * 3.14f)
        } else {
            -sin(pose.stridePhase) * 8f * pose.speedNorm
        }
        Matrix.rotateM(torsoM, 0, twistYaw, 0f, 1f, 0f)
        Matrix.rotateM(torsoM, 0, forwardLean, 1f, 0f, 0f)
        Matrix.scaleM(torsoM, 0, mScale * (1f + breath * 1.4f), 1f, mScale * (1f + breath * 2.2f))
        drawPart(program, vpMatrix, torsoM, meshes.torso, app.topColor, clothSpec, 26f, clothCoat)

        // Neck (skin with SSS)
        System.arraycopy(torsoM, 0, subM, 0, 16)
        Matrix.translateM(subM, 0, 0f, 0.56f, 0f)
        drawPart(program, vpMatrix, subM, meshes.neck, app.skinColor, skinSpec, skinShine, 0f, 0.42f)

        // Sculpted Head
        System.arraycopy(torsoM, 0, headM, 0, 16)
        Matrix.translateM(headM, 0, 0f, 0.74f, 0.015f)
        Matrix.rotateM(headM, 0, -forwardLean * 0.7f, 1f, 0f, 0f)
        if (pose.phoneActive) Matrix.rotateM(headM, 0, -10f, 0f, 0f, 1f)
        drawPart(program, vpMatrix, headM, meshes.head, app.skinColor, skinSpec, skinShine, 0.04f, 0.46f)

        // Hair cap
        System.arraycopy(headM, 0, subM, 0, 16)
        Matrix.translateM(subM, 0, 0f, 0.016f, -0.008f)
        drawPart(program, vpMatrix, subM, meshes.hairCap, app.hairColor, 0.42f + pose.wetness * 0.25f, 38f, 0.14f)

        // Ears (SSS warm glow)
        for (side in -1..1 step 2) {
            System.arraycopy(headM, 0, subM, 0, 16)
            Matrix.translateM(subM, 0, side * 0.104f, -0.008f, -0.012f)
            drawPart(program, vpMatrix, subM, meshes.ear, app.skinColor, skinSpec, skinShine, 0f, 0.65f)
        }

        // Eyebrows
        for (side in -1..1 step 2) {
            System.arraycopy(headM, 0, subM, 0, 16)
            Matrix.translateM(subM, 0, side * 0.036f, 0.046f, 0.098f)
            Matrix.rotateM(subM, 0, side * -6f, 0f, 0f, 1f)
            drawPart(program, vpMatrix, subM, meshes.brow, app.hairColor, 0.15f, 16f)
        }

        // Glossy Eyes (sclera + iris/pupil + animated blinking eyelids)
        for (side in -1..1 step 2) {
            System.arraycopy(headM, 0, subM, 0, 16)
            Matrix.translateM(subM, 0, side * 0.035f, 0.020f, 0.096f)
            drawPart(program, vpMatrix, subM, meshes.eyeBall, 0xFFF2F5FA.toInt(), 0.92f, 96f, 0.85f)

            Matrix.translateM(subM, 0, 0f, 0f, 0.013f)
            drawPart(program, vpMatrix, subM, meshes.pupil, app.eyeColor, 0.95f, 110f, 0.90f)

            if (pose.blinkAmount > 0.08f) {
                System.arraycopy(headM, 0, subM, 0, 16)
                Matrix.translateM(subM, 0, side * 0.035f, 0.028f - pose.blinkAmount * 0.010f, 0.099f)
                Matrix.scaleM(subM, 0, 1f, pose.blinkAmount.coerceIn(0.1f, 1.3f), 1f)
                drawPart(program, vpMatrix, subM, meshes.eyelid, app.skinColor, skinSpec, skinShine, 0f, 0.4f)
            }
        }

        // Arms (Deltoid -> Bicep -> Forearm -> Hand) with Punch / Bike Hand IK / Phone Call overrides
        for (side in -1..1 step 2) {
            val isRight = side == 1
            System.arraycopy(torsoM, 0, limbM, 0, 16)
            Matrix.translateM(limbM, 0, side * 0.245f, 0.50f, 0f)
            drawPart(program, vpMatrix, limbM, meshes.deltoid, app.topColor, clothSpec, 28f, clothCoat)

            val upperPitch: Float
            val elbowBend: Float
            val armRoll: Float
            when {
                pose.isRidingBike -> {
                    upperPitch = -56f
                    elbowBend = -22f
                    armRoll = side * -12f
                }
                pose.punchTimer > 0f && (isRight == pose.punchRightHand) -> {
                    val punchArc = sin(pose.punchTimer * 3.14159f)
                    upperPitch = -92f * punchArc
                    elbowBend = -18f * (1f - punchArc)
                    armRoll = side * 6f
                }
                pose.phoneActive && isRight -> {
                    upperPitch = -58f
                    elbowBend = -98f
                    armRoll = -16f
                }
                else -> {
                    upperPitch = if (isRight) walkSwing else -walkSwing
                    elbowBend = -16f - (pose.speedNorm * 32f)
                    armRoll = side * 7f
                }
            }
            Matrix.rotateM(limbM, 0, armRoll, 0f, 0f, 1f)
            Matrix.rotateM(limbM, 0, upperPitch, 1f, 0f, 0f)
            // Upper arm (t-shirt/jacket sleeve on protagonist or NPC)
            drawPart(program, vpMatrix, limbM, meshes.upperArm, app.topColor, clothSpec, 24f, clothCoat)

            // Forearm (muscular skin with SSS)
            Matrix.translateM(limbM, 0, 0f, -0.27f, 0f)
            Matrix.rotateM(limbM, 0, elbowBend, 1f, 0f, 0f)
            drawPart(program, vpMatrix, limbM, meshes.forearm, app.skinColor, skinSpec, skinShine, 0f, 0.44f)

            // Hand
            Matrix.translateM(limbM, 0, 0f, -0.26f, 0f)
            drawPart(program, vpMatrix, limbM, meshes.hand, app.skinColor, skinSpec, skinShine, 0f, 0.46f)

            // Glowing smartphone prop for phone-call NPCs
            if (pose.phoneActive && isRight) {
                System.arraycopy(limbM, 0, subM, 0, 16)
                Matrix.translateM(subM, 0, -0.02f, 0.02f, 0.03f)
                drawPart(program, vpMatrix, subM, meshes.phone, 0xFF1A222E.toInt(), 0.9f, 64f, 0.7f, 0f, 0.1f, 0.25f, 0.4f)
            }
        }

        // Legs (Thigh -> Calf -> Foot) with Foot Ground IK offsets
        for (side in -1..1 step 2) {
            val isLeft = side == -1
            val ikOffset = if (isLeft) pose.footLeftGroundOffset else pose.footRightGroundOffset
            System.arraycopy(pelvisM, 0, limbM, 0, 16)
            Matrix.translateM(limbM, 0, side * 0.112f, ikOffset * 0.5f, 0f)

            val thighPitch: Float
            val kneeBend: Float
            if (pose.isRidingBike) {
                thighPitch = -64f
                kneeBend = 76f
            } else {
                thighPitch = if (isLeft) -walkSwing else walkSwing
                kneeBend = if (thighPitch > 0f) 10f + pose.speedNorm * 22f else 6f + pose.speedNorm * 32f * (-sin(pose.stridePhase * (if (isLeft) 1f else -1f))).coerceAtLeast(0f)
            }
            Matrix.rotateM(limbM, 0, thighPitch, 1f, 0f, 0f)
            drawPart(program, vpMatrix, limbM, meshes.thigh, app.bottomColor, clothSpec, 22f, pose.wetness * 0.18f)

            Matrix.translateM(limbM, 0, 0f, -0.41f, 0f)
            Matrix.rotateM(limbM, 0, kneeBend, 1f, 0f, 0f)
            drawPart(program, vpMatrix, limbM, meshes.calf, app.bottomColor, clothSpec, 20f, pose.wetness * 0.18f)

            Matrix.translateM(limbM, 0, 0f, -0.40f + ikOffset * 0.5f, 0.01f)
            drawPart(program, vpMatrix, limbM, meshes.foot, app.shoeColor, 0.35f + pose.wetness * 0.3f, 36f, 0.25f)
        }
    }
}

class NpcAgent(
    val id: Int,
    var x: Float,
    var z: Float,
    var y: Float = 0.18f,
    var yawDeg: Float = 0f,
    var speed: Float = 1.4f,
    var walkDirX: Float = 1f,
    var walkDirZ: Float = 0f,
    var state: NpcBehaviorState = NpcBehaviorState.WALK_SIDEWALK,
    var stateTimer: Float = 4f,
    var stridePhase: Float = 0f,
    var vx: Float = 0f,
    var vz: Float = 0f,
    var ragdollTilt: Float = 0f,
    var ragdollRoll: Float = 0f,
    var blinkTimer: Float = 1.5f,
    val appearance: CharacterAppearance,
)
