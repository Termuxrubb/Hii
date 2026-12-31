package com.example.game.world

import com.example.game.model.ShopPoi
import com.example.game.model.TrafficSignalPhase
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

data class BuildingBlock(
    val x: Float,
    val z: Float,
    val w: Float,
    val d: Float,
    val h: Float,
    val facadeColor: Int,
    val trimColor: Int,
    val hasBalconies: Boolean,
    val hasAcUnits: Boolean,
)

data class StreetLamp(val x: Float, val z: Float, val facingYaw: Float)
data class TreeProp(val x: Float, val z: Float, val scale: Float)
data class SignalPost(val x: Float, val z: Float, val facesNorthSouth: Boolean)
data class PotholeSpot(val x: Float, val z: Float, val radius: Float)
data class BuildingCollisionRect(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)

/**
 * Procedural open-world city grid anchored on local ENU meters:
 * - Wide 14m multi-lane asphalt roads at regular block intervals (56m spacing)
 * - Raised curbs & sidewalks (+0.18m height), lane markings, zebra crossings, potholes
 * - Multi-story reflective glass buildings with balconies, AC units, and awnings
 * - Storefront slots mapped directly to Google Places / district real shop signboards
 * - Traffic signal controller shared across AI traffic and crossing pedestrians
 */
class CityWorld {
    val blockPitch = 56f           // distance between road centers
    val roadWidth = 14f            // wide multi-lane asphalt road
    val sidewalkWidth = 4.2f       // raised pedestrian sidewalk width
    val worldHalfExtent = 148f     // playable district half-size (~300m x 300m)

    val roadCenters = floatArrayOf(-112f, -56f, 0f, 56f, 112f)
    val buildings = ArrayList<BuildingBlock>()
    val collisionRects = ArrayList<BuildingCollisionRect>()
    val streetLamps = ArrayList<StreetLamp>()
    val trees = ArrayList<TreeProp>()
    val signalPosts = ArrayList<SignalPost>()
    val potholes = ArrayList<PotholeSpot>()
    val storefrontSlots = ArrayList<Triple<Float, Float, Float>>() // x, z, facingYaw

    var shops: List<ShopPoi> = emptyList()
    var signalPhase: TrafficSignalPhase = TrafficSignalPhase.GREEN_NS
    private var signalTimer = 0f

    init {
        generateCityLayout()
    }

    private fun generateCityLayout() {
        val facadePalette = intArrayOf(
            0xFF334155.toInt(),
            0xFF475569.toInt(),
            0xFF3F4E5F.toInt(),
            0xFF5C4B43.toInt(),
            0xFF3B4D4B.toInt(),
            0xFF4B4453.toInt(),
            0xFF525A66.toInt(),
        )
        val trimPalette = intArrayOf(
            0xFF94A3B8.toInt(),
            0xFFCBD5E1.toInt(),
            0xFFE2C9A6.toInt(),
            0xFF8AA8B8.toInt(),
        )

        var seed = 17
        fun nextRand(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return (seed % 10000) / 10000f
        }

        // Populate city blocks between every adjacent road center
        for (ix in 0 until roadCenters.size - 1) {
            for (iz in 0 until roadCenters.size - 1) {
                val blockCenterX = (roadCenters[ix] + roadCenters[ix + 1]) * 0.5f
                val blockCenterZ = (roadCenters[iz] + roadCenters[iz + 1]) * 0.5f
                val usableHalf = (blockPitch - roadWidth - sidewalkWidth * 2f) * 0.5f - 1.2f // ~15.6m

                // Create 2 distinct multi-story buildings per block for skyline variety
                val splitX = (ix + iz) % 2 == 0
                val subCount = if ((ix + iz) % 3 == 0) 1 else 2
                if (subCount == 1) {
                    val h = 16f + nextRand() * 24f
                    val bw = usableHalf * 1.9f
                    val bd = usableHalf * 1.9f
                    val fc = facadePalette[(ix * 3 + iz) % facadePalette.size]
                    val tc = trimPalette[(ix + iz) % trimPalette.size]
                    buildings.add(BuildingBlock(blockCenterX, blockCenterZ, bw, bd, h, fc, tc, true, true))
                    collisionRects.add(
                        BuildingCollisionRect(
                            blockCenterX - bw * 0.5f,
                            blockCenterX + bw * 0.5f,
                            blockCenterZ - bd * 0.5f,
                            blockCenterZ + bd * 0.5f,
                        ),
                    )
                    // Register prime storefront signboard slot facing nearest road
                    storefrontSlots.add(Triple(blockCenterX, blockCenterZ + bd * 0.5f + 0.35f, 0f))
                    storefrontSlots.add(Triple(blockCenterX, blockCenterZ - bd * 0.5f - 0.35f, 180f))
                } else {
                    for (sub in 0..1) {
                        val sign = if (sub == 0) -1f else 1f
                        val bx = if (splitX) blockCenterX + sign * (usableHalf * 0.54f) else blockCenterX
                        val bz = if (splitX) blockCenterZ else blockCenterZ + sign * (usableHalf * 0.54f)
                        val bw = if (splitX) usableHalf * 0.88f else usableHalf * 1.92f
                        val bd = if (splitX) usableHalf * 1.92f else usableHalf * 0.88f
                        val h = 12f + nextRand() * 30f
                        val fc = facadePalette[(ix * 5 + iz * 2 + sub) % facadePalette.size]
                        val tc = trimPalette[(ix + iz + sub) % trimPalette.size]
                        buildings.add(BuildingBlock(bx, bz, bw, bd, h, fc, tc, nextRand() > 0.3f, nextRand() > 0.2f))
                        collisionRects.add(
                            BuildingCollisionRect(
                                bx - bw * 0.5f,
                                bx + bw * 0.5f,
                                bz - bd * 0.5f,
                                bz + bd * 0.5f,
                            ),
                        )
                        if (splitX) {
                            storefrontSlots.add(Triple(bx + sign * (bw * 0.5f + 0.35f), bz, if (sign > 0f) 90f else -90f))
                        } else {
                            storefrontSlots.add(Triple(bx, bz + sign * (bd * 0.5f + 0.35f), if (sign > 0f) 0f else 180f))
                        }
                    }
                }

                // Sidewalk corner streetlamps and trees
                val corner = (blockPitch - roadWidth) * 0.5f + 1.0f
                streetLamps.add(StreetLamp(blockCenterX - corner + 6f, blockCenterZ - corner, 0f))
                streetLamps.add(StreetLamp(blockCenterX + corner - 6f, blockCenterZ + corner, 180f))
                trees.add(TreeProp(blockCenterX - corner, blockCenterZ - corner + 12f, 0.85f + nextRand() * 0.35f))
                trees.add(TreeProp(blockCenterX + corner, blockCenterZ + corner - 12f, 0.85f + nextRand() * 0.35f))
            }
        }

        // Traffic signal posts at major inner intersections
        for (rx in roadCenters) {
            for (rz in roadCenters) {
                if (abs(rx) <= 56f && abs(rz) <= 56f) {
                    val off = roadWidth * 0.5f + 1.1f
                    signalPosts.add(SignalPost(rx + off, rz + off, facesNorthSouth = true))
                    signalPosts.add(SignalPost(rx - off, rz - off, facesNorthSouth = false))
                }
            }
        }

        // Subtle potholes placed inside road lanes for realistic suspension feedback
        for (r in roadCenters) {
            potholes.add(PotholeSpot(r + 3.2f, 22f, 1.0f))
            potholes.add(PotholeSpot(r - 3.0f, -31f, 0.9f))
            potholes.add(PotholeSpot(28f, r + 3.4f, 0.95f))
        }
    }

    fun updateSignals(dt: Float) {
        signalTimer += dt
        when (signalPhase) {
            TrafficSignalPhase.GREEN_NS -> if (signalTimer > 9f) { signalPhase = TrafficSignalPhase.YELLOW_NS; signalTimer = 0f }
            TrafficSignalPhase.YELLOW_NS -> if (signalTimer > 2.2f) { signalPhase = TrafficSignalPhase.GREEN_EW; signalTimer = 0f }
            TrafficSignalPhase.GREEN_EW -> if (signalTimer > 9f) { signalPhase = TrafficSignalPhase.YELLOW_EW; signalTimer = 0f }
            TrafficSignalPhase.YELLOW_EW -> if (signalTimer > 2.2f) { signalPhase = TrafficSignalPhase.GREEN_NS; signalTimer = 0f }
        }
    }

    fun isOnRoadX(x: Float): Boolean {
        for (rc in roadCenters) {
            if (abs(x - rc) <= roadWidth * 0.5f) return true
        }
        return false
    }

    fun isOnRoadZ(z: Float): Boolean {
        for (rc in roadCenters) {
            if (abs(z - rc) <= roadWidth * 0.5f) return true
        }
        return false
    }

    fun isOnRoad(x: Float, z: Float): Boolean = isOnRoadX(x) || isOnRoadZ(z)

    /**
     * Exact ground elevation query used by Foot Ground IK & Vehicle Suspension:
     * - Asphalt roads sit near y = 0.0 with gentle crown camber and subtle pothole dips
     * - Raised concrete sidewalks sit at y = +0.18m
     */
    fun sampleGroundHeight(x: Float, z: Float): Float {
        if (isOnRoad(x, z)) {
            var y = 0f
            for (p in potholes) {
                val dx = x - p.x
                val dz = z - p.z
                val d2 = dx * dx + dz * dz
                if (d2 < p.radius * p.radius) {
                    val t = 1f - d2 / (p.radius * p.radius)
                    y -= 0.06f * t
                }
            }
            // Subtle road crown camber
            y += 0.02f * sin((x + z) * 0.12f)
            return y
        }
        return 0.18f
    }

    fun resolveBuildingCollision(x: Float, z: Float, radius: Float): Pair<Float, Float>? {
        for (rect in collisionRects) {
            val closestX = x.coerceIn(rect.minX, rect.maxX)
            val closestZ = z.coerceIn(rect.minZ, rect.maxZ)
            val dx = x - closestX
            val dz = z - closestZ
            val d2 = dx * dx + dz * dz
            if (d2 < radius * radius) {
                if (d2 > 1e-5f) {
                    val d = kotlin.math.sqrt(d2)
                    val push = radius - d
                    return Pair(dx / d * push, dz / d * push)
                }
                return Pair(radius, 0f)
            }
        }
        return null
    }

    /**
     * Sweeps along the camera boom from look-target (ox, oz) toward desired camera (tx, tz)
     * and returns the safe fraction (0.18..1.0) so the camera never clips inside buildings.
     */
    fun raycastCameraClearance(ox: Float, oz: Float, tx: Float, tz: Float, margin: Float = 0.75f): Float {
        val dx = tx - ox
        val dz = tz - oz
        val steps = 14
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val sx = ox + dx * t
            val sz = oz + dz * t
            for (rect in collisionRects) {
                if (sx >= rect.minX - margin && sx <= rect.maxX + margin &&
                    sz >= rect.minZ - margin && sz <= rect.maxZ + margin
                ) {
                    return ((i - 1).toFloat() / steps).coerceAtLeast(0.18f)
                }
            }
        }
        return 1f
    }

    fun nearestRoadCenter(v: Float): Float {
        var best = roadCenters[0]
        var bestD = abs(v - best)
        for (rc in roadCenters) {
            val d = abs(v - rc)
            if (d < bestD) { best = rc; bestD = d }
        }
        return best
    }

    fun nearestRoadIndex(v: Float): Int {
        var idx = 0
        var bestD = abs(v - roadCenters[0])
        for (i in roadCenters.indices) {
            val d = abs(v - roadCenters[i])
            if (d < bestD) { idx = i; bestD = d }
        }
        return idx
    }

    fun isInsideIntersection(x: Float, z: Float): Boolean {
        return isOnRoadX(x) && isOnRoadZ(z)
    }

    fun isRedLightForDirection(facingNorthSouth: Boolean): Boolean = when (signalPhase) {
        TrafficSignalPhase.GREEN_NS -> !facingNorthSouth
        TrafficSignalPhase.YELLOW_NS -> !facingNorthSouth
        TrafficSignalPhase.GREEN_EW -> facingNorthSouth
        TrafficSignalPhase.YELLOW_EW -> facingNorthSouth
    }

    fun clampToWorld(v: Float): Float = v.coerceIn(-worldHalfExtent, worldHalfExtent)

    fun gridCellKey(x: Float, z: Float): Long {
        val cx = floor(x / blockPitch).toInt()
        val cz = floor(z / blockPitch).toInt()
        return (cx.toLong() shl 32) or (cz.toLong() and 0xFFFFFFFFL)
    }
}
