package com.example.game.engine

import com.example.game.model.VehicleType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates smooth high-segment organic meshes (NO boxy/voxel cubes or raw cylinders)
 * for human anatomy, sculpted cars/bikes, trees, streetlamps, and environmental props.
 */
object OrganicMeshBuilder {

    fun buildSphere(radius: Float, latSegs: Int = 14, lonSegs: Int = 18, sx: Float = 1f, sy: Float = 1f, sz: Float = 1f): GlMesh {
        val mb = MeshBuilder()
        for (i in 0..latSegs) {
            val v = i.toFloat() / latSegs
            val theta = v * PI.toFloat()
            val sinT = sin(theta)
            val cosT = cos(theta)
            for (j in 0..lonSegs) {
                val u = j.toFloat() / lonSegs
                val phi = u * (2f * PI.toFloat())
                val x = cos(phi) * sinT * radius * sx
                val y = cosT * radius * sy
                val z = sin(phi) * sinT * radius * sz
                mb.addVertex(x, y, z, x / sx, y / sy, z / sz, u, v)
            }
        }
        val stride = lonSegs + 1
        for (i in 0 until latSegs) {
            for (j in 0 until lonSegs) {
                val a = i * stride + j
                val b = a + stride
                mb.addQuad(a, a + 1, b + 1, b)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Anatomically sculpted human head with cranial rounding, jawline taper,
     * cheekbones, chin projection, brow ridge, and subtle nose bump.
     */
    fun buildSculptedHead(segsLat: Int = 18, segsLon: Int = 24): GlMesh {
        val mb = MeshBuilder()
        for (i in 0..segsLat) {
            val v = i.toFloat() / segsLat
            val theta = v * PI.toFloat()
            val sinT = sin(theta)
            val cosT = cos(theta)
            for (j in 0..segsLon) {
                val u = j.toFloat() / segsLon
                val phi = u * 2f * PI.toFloat()
                val cx = cos(phi) * sinT
                val cy = cosT
                val cz = sin(phi) * sinT

                // Base oval cranium
                var x = cx * 0.105f
                var y = cy * 0.132f
                var z = cz * 0.114f

                // Taper jawline below eye line
                if (cy < 0f) {
                    val jawT = (-cy).coerceIn(0f, 1f)
                    val sideFactor = 1f - 0.30f * jawT * jawT
                    x *= sideFactor
                    // Strong forward chin projection
                    if (cz > 0.25f) z += jawT * 0.014f * (cz - 0.25f)
                }
                // Subtle cheekbone contour
                if (cy in -0.25f..0.18f && cz > 0.2f) {
                    x *= 1.07f
                }
                // Prominent brow ridge
                if (cy in 0.08f..0.34f && cz > 0.55f) {
                    z += 0.011f * (1f - kotlin.math.abs(cy - 0.21f) / 0.13f)
                }
                // Sculpted nose bridge facing +Z
                val noseX = kotlin.math.abs(cx)
                if (cy in -0.28f..0.12f && cz > 0.65f && noseX < 0.24f) {
                    val tipBoost = 1f - ((cy + 0.14f) / 0.26f).pow(2).coerceIn(0f, 1f)
                    val widthFade = 1f - noseX / 0.24f
                    z += 0.030f * tipBoost * widthFade
                }
                // Back of skull rounding
                if (cz < -0.3f && cy > -0.2f) {
                    z -= 0.014f * (-cz - 0.3f)
                }

                mb.addVertex(x, y, z, cx, cy, cz, u, v)
            }
        }
        val stride = segsLon + 1
        for (i in 0 until segsLat) {
            for (j in 0 until segsLon) {
                val a = i * stride + j
                val b = a + stride
                mb.addQuad(a, a + 1, b + 1, b)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Sculpted layered hair cap with swept front pompadour/volume crest.
     */
    fun buildHairCap(): GlMesh {
        val mb = MeshBuilder()
        val lat = 10
        val lon = 20
        for (i in 0..lat) {
            val v = i.toFloat() / lat
            val theta = v * (PI.toFloat() * 0.62f)
            val sinT = sin(theta)
            val cosT = cos(theta)
            for (j in 0..lon) {
                val u = j.toFloat() / lon
                val phi = u * 2f * PI.toFloat()
                val cx = cos(phi) * sinT
                val cy = cosT
                val cz = sin(phi) * sinT
                var x = cx * 0.114f
                var y = cy * 0.142f
                var z = cz * 0.123f
                // Swept forward crest volume & layered strands wave
                val strand = 0.005f * sin(phi * 11f)
                if (cz > 0.2f && cy > 0.3f) {
                    y += 0.022f * cz * cy
                    z += 0.012f * cz
                }
                x += cx * strand
                z += cz * strand
                mb.addVertex(x, y, z, cx, cy, cz, u, v)
            }
        }
        val stride = lon + 1
        for (i in 0 until lat) {
            for (j in 0 until lon) {
                val a = i * stride + j
                val b = a + stride
                mb.addQuad(a, a + 1, b + 1, b)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Anatomically sculpted athletic torso: V-taper waist, flared lats,
     * defined pectoral chest swell, broad rounded shoulders, and tapered hips.
     */
    fun buildSculptedTorso(segsLon: Int = 22): GlMesh {
        val mb = MeshBuilder()
        // stations from bottom pelvis (y=0) up to base of neck (y=0.60)
        data class Station(val y: Float, val rx: Float, val rz: Float, val chestBump: Float, val backCurve: Float)
        val stations = listOf(
            Station(0.00f, 0.155f, 0.112f, 0.00f, 0.01f),
            Station(0.08f, 0.168f, 0.118f, 0.00f, 0.01f),
            Station(0.18f, 0.146f, 0.106f, 0.008f, -0.012f), // Athletic narrow waist
            Station(0.28f, 0.168f, 0.118f, 0.016f, -0.008f), // Abs & lower lats
            Station(0.40f, 0.214f, 0.136f, 0.036f, 0.008f),  // Flared lats & sculpted pecs
            Station(0.50f, 0.236f, 0.132f, 0.026f, 0.012f),  // Broad muscular shoulders
            Station(0.57f, 0.138f, 0.098f, 0.008f, 0.004f),  // Trapezius slope
            Station(0.61f, 0.068f, 0.068f, 0.00f, 0.00f),    // Neck base
        )
        for ((si, s) in stations.withIndex()) {
            val v = si.toFloat() / (stations.size - 1)
            for (j in 0..segsLon) {
                val u = j.toFloat() / segsLon
                val phi = u * 2f * PI.toFloat()
                val c = cos(phi)
                val sn = sin(phi)
                var x = c * s.rx
                var z = sn * s.rz + s.backCurve
                // Dual pectoral chest muscle curve facing +Z
                if (sn > 0.25f) {
                    val pecSplit = 1f - 0.18f * kotlin.math.exp(-c * c * 18f)
                    z += s.chestBump * (sn - 0.25f) * pecSplit
                }
                // Subtle lat/shoulder flare
                if (si in 4..5 && kotlin.math.abs(c) > 0.6f) {
                    x *= 1.05f
                }
                mb.addVertex(x, s.y, z, c, 0f, sn, u, v)
            }
        }
        val stride = segsLon + 1
        for (si in 0 until stations.size - 1) {
            for (j in 0 until segsLon) {
                val a = si * stride + j
                val b = a + stride
                mb.addQuad(a, b, b + 1, a + 1)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Sculpted muscular limb segment extending downward from (0,0,0) to (0,-length,0)
     * with organic bicep/quad/calf bulge profile and smooth end caps.
     */
    fun buildMuscleLimb(
        length: Float,
        topR: Float,
        midR: Float,
        botR: Float,
        bulgeOffset: Float = 0.42f,
        segsLon: Int = 14,
    ): GlMesh {
        val mb = MeshBuilder()
        val steps = 7
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val y = -t * length
            val bulge = sin((t / (1f)).coerceIn(0f, 1f) * PI.toFloat()).pow(1.2f)
            val baseR = topR * (1f - t) + botR * t
            val r = when (i) {
                0 -> topR * 0.6f
                steps -> botR * 0.5f
                else -> baseR + (midR - baseR) * bulge * (1f + 0.22f * cos((t - bulgeOffset) * PI.toFloat()))
            }
            for (j in 0..segsLon) {
                val u = j.toFloat() / segsLon
                val phi = u * 2f * PI.toFloat()
                val cx = cos(phi)
                val cz = sin(phi)
                val muscleZ = if (cz > 0f && t in 0.2f..0.75f) 1.12f else 0.96f
                mb.addVertex(cx * r, y, cz * r * muscleZ, cx, 0f, cz, u, t)
            }
        }
        val stride = segsLon + 1
        for (i in 0 until steps) {
            for (j in 0 until segsLon) {
                val a = i * stride + j
                val b = a + stride
                mb.addQuad(a, a + 1, b + 1, b)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Sculpted human shoe/foot pointing toward +Z.
     */
    fun buildSculptedFoot(): GlMesh {
        val mb = MeshBuilder()
        val len = 0.25f
        val stations = listOf(
            Triple(-0.04f, 0.045f, 0.055f),
            Triple(0.03f, 0.052f, 0.068f),
            Triple(0.11f, 0.055f, 0.056f),
            Triple(0.18f, 0.050f, 0.038f),
            Triple(len - 0.02f, 0.032f, 0.022f),
        )
        val segs = 12
        for ((si, st) in stations.withIndex()) {
            val z = st.first; val rx = st.second; val ry = st.third
            for (j in 0..segs) {
                val phi = j.toFloat() / segs * 2f * PI.toFloat()
                val cx = cos(phi) * rx
                val cy = sin(phi) * ry
                val y = if (cy < 0f) -0.02f else cy * 0.95f
                mb.addVertex(cx, y, z, cx, cy, 0f, j.toFloat() / segs, si.toFloat() / (stations.size - 1))
            }
        }
        val stride = segs + 1
        for (si in 0 until stations.size - 1) {
            for (j in 0 until segs) {
                val a = si * stride + j
                val b = a + stride
                mb.addQuad(a, b, b + 1, a + 1)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Smooth multi-station lofted aerodynamic car body shell + separate cabin greenhouse.
     * Oriented facing +Z (front nose at +length/2, tail at -length/2).
     */
    fun buildCarBodyShell(type: VehicleType): GlMesh {
        val l = type.length * 0.5f
        val w = type.width * 0.5f
        val h = type.height

        data class Profile(val z: Float, val halfW: Float, val yBottom: Float, val yTop: Float, val crown: Float, val taper: Float)

        val profiles = when (type) {
            VehicleType.SUPERCAR -> listOf(
                Profile(-l, w * 0.86f, 0.24f, h * 0.72f, 0.06f, 0.84f),
                Profile(-l * 0.78f, w * 1.00f, 0.19f, h * 0.80f, 0.08f, 0.88f),
                Profile(-l * 0.42f, w * 1.02f, 0.18f, h * 0.84f, 0.10f, 0.90f),
                Profile(0.0f, w * 0.96f, 0.17f, h * 0.78f, 0.09f, 0.92f),
                Profile(l * 0.48f, w * 0.99f, 0.17f, h * 0.62f, 0.08f, 0.90f),
                Profile(l * 0.86f, w * 0.90f, 0.17f, h * 0.45f, 0.05f, 0.82f),
                Profile(l, w * 0.70f, 0.20f, h * 0.34f, 0.02f, 0.70f),
            )
            VehicleType.RUGGED_SUV -> listOf(
                Profile(-l, w * 0.92f, 0.40f, h * 0.92f, 0.08f, 0.90f),
                Profile(-l * 0.75f, w * 1.00f, 0.34f, h * 0.96f, 0.08f, 0.92f),
                Profile(0.0f, w * 1.00f, 0.33f, h * 0.95f, 0.08f, 0.92f),
                Profile(l * 0.38f, w * 0.99f, 0.33f, h * 0.66f, 0.06f, 0.92f),
                Profile(l * 0.85f, w * 0.94f, 0.35f, h * 0.60f, 0.05f, 0.88f),
                Profile(l, w * 0.80f, 0.38f, h * 0.50f, 0.02f, 0.82f),
            )
            else -> listOf(
                Profile(-l, w * 0.86f, 0.28f, h * 0.66f, 0.06f, 0.86f),
                Profile(-l * 0.75f, w * 0.98f, 0.22f, h * 0.74f, 0.07f, 0.90f),
                Profile(-l * 0.35f, w * 1.00f, 0.22f, h * 0.74f, 0.07f, 0.92f),
                Profile(l * 0.12f, w * 0.99f, 0.22f, h * 0.68f, 0.07f, 0.92f),
                Profile(l * 0.55f, w * 0.97f, 0.22f, h * 0.58f, 0.06f, 0.90f),
                Profile(l * 0.88f, w * 0.89f, 0.24f, h * 0.48f, 0.04f, 0.84f),
                Profile(l, w * 0.72f, 0.27f, h * 0.40f, 0.02f, 0.74f),
            )
        }

        val mb = MeshBuilder()
        val ringPts = 14
        for ((si, p) in profiles.withIndex()) {
            val v = si.toFloat() / (profiles.size - 1)
            for (j in 0..ringPts) {
                val u = j.toFloat() / ringPts
                val phi = u * 2f * PI.toFloat()
                val c = cos(phi)
                val s = sin(phi)
                // Superellipse cross section for sleek rounded automotive fenders
                val rx = kotlin.math.sign(c) * kotlin.math.abs(c).pow(0.58f) * p.halfW
                val ryNorm = kotlin.math.sign(s) * kotlin.math.abs(s).pow(0.52f)
                val yMid = (p.yBottom + p.yTop) * 0.5f
                val yHalf = (p.yTop - p.yBottom) * 0.5f
                var y = yMid + ryNorm * yHalf
                var x = rx
                if (s > 0.2f) {
                    x *= (p.taper + (1f - p.taper) * (1f - s))
                    y += p.crown * (1f - c * c)
                }
                mb.addVertex(x, y, p.z, c, s, 0f, u, v)
            }
        }
        val stride = ringPts + 1
        for (si in 0 until profiles.size - 1) {
            for (j in 0 until ringPts) {
                val a = si * stride + j
                val b = a + stride
                mb.addQuad(a, b, b + 1, a + 1)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Sleek rounded glass cabin greenhouse that sits over the car interior.
     */
    fun buildCarCabinGlass(type: VehicleType): GlMesh {
        val l = type.length * 0.5f
        val w = type.width * 0.42f
        val base = if (type == VehicleType.RUGGED_SUV) type.height * 0.56f else type.height * 0.58f
        val peak = type.height * 1.02f
        val zRear = if (type == VehicleType.RUGGED_SUV) -l * 0.80f else -l * 0.52f
        val zFront = if (type == VehicleType.SUPERCAR) l * 0.28f else l * 0.26f

        data class CProf(val z: Float, val hw: Float, val yBot: Float, val yTop: Float)
        val stations = listOf(
            CProf(zRear, w * 0.82f, base, base + (peak - base) * 0.22f),
            CProf(zRear + (zFront - zRear) * 0.26f, w * 0.94f, base, peak * 0.97f),
            CProf(zRear + (zFront - zRear) * 0.62f, w * 0.95f, base, peak),
            CProf(zFront, w * 0.84f, base, base + (peak - base) * 0.14f),
        )
        val mb = MeshBuilder()
        val ring = 12
        for ((si, s) in stations.withIndex()) {
            for (j in 0..ring) {
                val phi = j.toFloat() / ring * PI.toFloat() // arch over top
                val x = cos(phi) * s.hw
                val y = s.yBot + sin(phi).pow(0.68f) * (s.yTop - s.yBot)
                mb.addVertex(x, y, s.z, cos(phi), sin(phi), 0f, j.toFloat() / ring, si.toFloat() / (stations.size - 1))
            }
        }
        val stride = ring + 1
        for (si in 0 until stations.size - 1) {
            for (j in 0 until ring) {
                val a = si * stride + j
                val b = a + stride
                mb.addQuad(a, a + 1, b + 1, b)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Sculpted motorcycle fairing & fuel tank silhouette oriented along +Z.
     */
    fun buildBikeBody(type: VehicleType): GlMesh {
        val l = type.length * 0.42f
        val hw = type.width * 0.36f
        data class BProf(val z: Float, val rx: Float, val yBot: Float, val yTop: Float)
        val stations = when (type) {
            VehicleType.SCOOTER -> listOf(
                BProf(-l * 0.95f, hw * 0.75f, 0.42f, 0.78f),
                BProf(-l * 0.25f, hw * 0.90f, 0.28f, 0.72f),
                BProf(l * 0.35f, hw * 0.65f, 0.24f, 0.36f),
                BProf(l * 0.72f, hw * 0.92f, 0.34f, 0.96f),
                BProf(l * 0.95f, hw * 0.62f, 0.48f, 0.88f),
            )
            VehicleType.CRUISER_MOTO -> listOf(
                BProf(-l, hw * 0.62f, 0.46f, 0.70f),
                BProf(-l * 0.30f, hw * 0.78f, 0.38f, 0.66f),
                BProf(l * 0.22f, hw * 1.08f, 0.44f, 0.88f),
                BProf(l * 0.68f, hw * 0.76f, 0.56f, 0.92f),
                BProf(l * 0.96f, hw * 0.46f, 0.60f, 0.80f),
            )
            else -> listOf(
                BProf(-l, hw * 0.42f, 0.72f, 0.90f),
                BProf(-l * 0.35f, hw * 0.74f, 0.48f, 0.78f),
                BProf(l * 0.18f, hw * 1.02f, 0.42f, 0.94f),
                BProf(l * 0.65f, hw * 0.88f, 0.40f, 0.98f),
                BProf(l * 0.96f, hw * 0.52f, 0.52f, 0.84f),
            )
        }
        val mb = MeshBuilder()
        val ring = 12
        for ((si, s) in stations.withIndex()) {
            for (j in 0..ring) {
                val phi = j.toFloat() / ring * 2f * PI.toFloat()
                val x = cos(phi) * s.rx
                val yMid = (s.yBot + s.yTop) * 0.5f
                val y = yMid + sin(phi) * (s.yTop - s.yBot) * 0.5f
                mb.addVertex(x, y, s.z, cos(phi), sin(phi), 0f, j.toFloat() / ring, si.toFloat() / (stations.size - 1))
            }
        }
        val stride = ring + 1
        for (si in 0 until stations.size - 1) {
            for (j in 0 until ring) {
                val a = si * stride + j
                val b = a + stride
                mb.addQuad(a, b, b + 1, a + 1)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    /**
     * Smooth torus tire + alloy wheel hub oriented in YZ plane (axle along X).
     */
    fun buildTire(outerRadius: Float, width: Float): GlMesh {
        val tubeR = (outerRadius * 0.28f).coerceAtMost(width * 0.55f)
        val majorR = outerRadius - tubeR * 0.85f
        val majSegs = 20
        val minSegs = 10
        val mb = MeshBuilder()
        for (i in 0..majSegs) {
            val u = i.toFloat() / majSegs
            val theta = u * 2f * PI.toFloat()
            val ct = cos(theta); val st = sin(theta)
            for (j in 0..minSegs) {
                val v = j.toFloat() / minSegs
                val phi = v * 2f * PI.toFloat()
                val cp = cos(phi); val sp = sin(phi)
                val r = majorR + cp * tubeR
                val x = sp * (width * 0.5f)
                val y = ct * r
                val z = st * r
                mb.addVertex(x, y, z, sp, ct * cp, st * cp, u, v)
            }
        }
        val stride = minSegs + 1
        for (i in 0 until majSegs) {
            for (j in 0 until minSegs) {
                val a = i * stride + j
                val b = a + stride
                mb.addQuad(a, b, b + 1, a + 1)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }

    fun buildCylinder(radiusTop: Float, radiusBot: Float, height: Float, segs: Int = 14, centeredY: Boolean = false): GlMesh {
        val mb = MeshBuilder()
        val y0 = if (centeredY) -height * 0.5f else 0f
        val y1 = if (centeredY) height * 0.5f else height
        for (i in 0..1) {
            val y = if (i == 0) y0 else y1
            val r = if (i == 0) radiusBot else radiusTop
            for (j in 0..segs) {
                val phi = j.toFloat() / segs * 2f * PI.toFloat()
                val c = cos(phi); val s = sin(phi)
                mb.addVertex(c * r, y, s * r, c, 0f, s, j.toFloat() / segs, i.toFloat())
            }
        }
        val stride = segs + 1
        for (j in 0 until segs) {
            mb.addQuad(j, stride + j, stride + j + 1, j + 1)
        }
        // Top cap center
        val topCenter = mb.addVertex(0f, y1, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
        for (j in 0 until segs) {
            mb.addTriangle(topCenter, stride + j, stride + j + 1)
        }
        val botCenter = mb.addVertex(0f, y0, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
        for (j in 0 until segs) {
            mb.addTriangle(botCenter, j + 1, j)
        }
        return mb.build()
    }

    fun buildWheelDisc(radius: Float, width: Float): GlMesh {
        val mb = MeshBuilder()
        val segs = 14
        val hx = width * 0.5f
        val cR = mb.addVertex(hx, 0f, 0f, 1f, 0f, 0f, 0.5f, 0.5f)
        val cL = mb.addVertex(-hx, 0f, 0f, -1f, 0f, 0f, 0.5f, 0.5f)
        val ringR = IntArray(segs + 1)
        val ringL = IntArray(segs + 1)
        for (j in 0..segs) {
            val phi = j.toFloat() / segs * 2f * PI.toFloat()
            val y = cos(phi) * radius
            val z = sin(phi) * radius
            ringR[j] = mb.addVertex(hx, y, z, 1f, 0f, 0f, 0.5f + 0.5f * cos(phi), 0.5f + 0.5f * sin(phi))
            ringL[j] = mb.addVertex(-hx, y, z, -1f, 0f, 0f, 0.5f + 0.5f * cos(phi), 0.5f + 0.5f * sin(phi))
        }
        for (j in 0 until segs) {
            mb.addTriangle(cR, ringR[j + 1], ringR[j])
            mb.addTriangle(cL, ringL[j], ringL[j + 1])
        }
        return mb.build()
    }

    fun buildBox(sx: Float, sy: Float, sz: Float, uvScaleX: Float = 1f, uvScaleY: Float = 1f): GlMesh {
        val mb = MeshBuilder()
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        fun face(nx: Float, ny: Float, nz: Float, p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray, ux: Float, uy: Float) {
            val a = mb.addVertex(p0[0], p0[1], p0[2], nx, ny, nz, 0f, 0f)
            val b = mb.addVertex(p1[0], p1[1], p1[2], nx, ny, nz, ux, 0f)
            val c = mb.addVertex(p2[0], p2[1], p2[2], nx, ny, nz, ux, uy)
            val d = mb.addVertex(p3[0], p3[1], p3[2], nx, ny, nz, 0f, uy)
            mb.addQuad(a, b, c, d)
        }
        face(0f, 0f, 1f, floatArrayOf(-hx, -hy, hz), floatArrayOf(hx, -hy, hz), floatArrayOf(hx, hy, hz), floatArrayOf(-hx, hy, hz), uvScaleX, uvScaleY)
        face(0f, 0f, -1f, floatArrayOf(hx, -hy, -hz), floatArrayOf(-hx, -hy, -hz), floatArrayOf(-hx, hy, -hz), floatArrayOf(hx, hy, -hz), uvScaleX, uvScaleY)
        face(1f, 0f, 0f, floatArrayOf(hx, -hy, hz), floatArrayOf(hx, -hy, -hz), floatArrayOf(hx, hy, -hz), floatArrayOf(hx, hy, hz), uvScaleX, uvScaleY)
        face(-1f, 0f, 0f, floatArrayOf(-hx, -hy, -hz), floatArrayOf(-hx, -hy, hz), floatArrayOf(-hx, hy, hz), floatArrayOf(-hx, hy, -hz), uvScaleX, uvScaleY)
        face(0f, 1f, 0f, floatArrayOf(-hx, hy, hz), floatArrayOf(hx, hy, hz), floatArrayOf(hx, hy, -hz), floatArrayOf(-hx, hy, -hz), 1f, 1f)
        face(0f, -1f, 0f, floatArrayOf(-hx, -hy, -hz), floatArrayOf(hx, -hy, -hz), floatArrayOf(hx, -hy, hz), floatArrayOf(-hx, -hy, hz), 1f, 1f)
        return mb.build()
    }

    /**
     * Single quad facing +Z (used for live shop signboards, crosswalks, decals).
     */
    fun buildQuadZ(width: Float, height: Float): GlMesh {
        val mb = MeshBuilder()
        val hx = width * 0.5f; val hy = height * 0.5f
        val a = mb.addVertex(-hx, -hy, 0f, 0f, 0f, 1f, 0f, 1f)
        val b = mb.addVertex(hx, -hy, 0f, 0f, 0f, 1f, 1f, 1f)
        val c = mb.addVertex(hx, hy, 0f, 0f, 0f, 1f, 1f, 0f)
        val d = mb.addVertex(-hx, hy, 0f, 0f, 0f, 1f, 0f, 0f)
        mb.addQuad(a, b, c, d)
        return mb.build()
    }

    fun buildGroundQuad(width: Float, length: Float, yOffset: Float = 0f): GlMesh {
        val mb = MeshBuilder()
        val hx = width * 0.5f; val hz = length * 0.5f
        val a = mb.addVertex(-hx, yOffset, hz, 0f, 1f, 0f, 0f, 1f)
        val b = mb.addVertex(hx, yOffset, hz, 0f, 1f, 0f, 1f, 1f)
        val c = mb.addVertex(hx, yOffset, -hz, 0f, 1f, 0f, 1f, 0f)
        val d = mb.addVertex(-hx, yOffset, -hz, 0f, 1f, 0f, 0f, 0f)
        mb.addQuad(a, b, c, d)
        return mb.build()
    }

    /**
     * Smooth flame cone pointing toward -Z for exhaust Nitro afterburner VFX.
     */
    fun buildFlameCone(radius: Float, length: Float): GlMesh {
        val mb = MeshBuilder()
        val segs = 12
        val tip = mb.addVertex(0f, 0f, -length, 0f, 0f, -1f, 0.5f, 1f)
        val ring = IntArray(segs + 1)
        for (j in 0..segs) {
            val phi = j.toFloat() / segs * 2f * PI.toFloat()
            ring[j] = mb.addVertex(cos(phi) * radius, sin(phi) * radius, 0f, cos(phi), sin(phi), 0.3f, j.toFloat() / segs, 0f)
        }
        for (j in 0 until segs) {
            mb.addTriangle(ring[j], tip, ring[j + 1])
        }
        return mb.build()
    }

    fun buildTreeCanopy(): GlMesh {
        val mb = MeshBuilder()
        val lat = 10; val lon = 14
        for (i in 0..lat) {
            val theta = i.toFloat() / lat * PI.toFloat()
            val sinT = sin(theta); val cosT = cos(theta)
            for (j in 0..lon) {
                val phi = j.toFloat() / lon * 2f * PI.toFloat()
                val lump = 1f + 0.16f * sin(phi * 5f + theta * 3f) + 0.08f * cos(phi * 7f)
                val x = cos(phi) * sinT * 2.2f * lump
                val y = cosT * 1.9f * lump + 4.4f
                val z = sin(phi) * sinT * 2.2f * lump
                mb.addVertex(x, y, z, x, y - 4.4f, z, j.toFloat() / lon, i.toFloat() / lat)
            }
        }
        val stride = lon + 1
        for (i in 0 until lat) {
            for (j in 0 until lon) {
                val a = i * stride + j
                val b = a + stride
                mb.addQuad(a, a + 1, b + 1, b)
            }
        }
        mb.recomputeSmoothNormals()
        return mb.build()
    }
}
