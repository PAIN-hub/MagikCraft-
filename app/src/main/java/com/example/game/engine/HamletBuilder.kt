package com.example.game.engine

import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedurally assembles the sunlit Small Magic hamlet across the painted meadow:
 *  - Timber & Stone Cottage with golden thatched roof and brick chimney
 *  - Turning-Sail Windmill with stone base, oak tower, and 4 rotating sails
 *  - Old Stone Abbey & Bell Tower with crenellations and hanging bronze bell
 *  - Meadow stone walls, wooden brook bridge, and painted sunlit trees
 */
object HamletBuilder {

    fun buildHamlet(terrain: TerrainField, duelArenaLayout: Boolean): MutableList<DestructibleBlock> {
        val blocks = ArrayList<DestructibleBlock>(240)

        // 1. Timber & Stone Cottage (West Meadow)
        buildCottage(blocks, terrain, cx = -11.5f, cz = 4.5f)

        // 2. Sunlit Rotating-Sail Windmill (North-East Ridge)
        buildWindmill(blocks, terrain, cx = 7.5f, cz = -12.0f)

        // 3. Old Stone Abbey & Bell Tower (North-West Hill)
        buildAbbey(blocks, terrain, cx = -12.0f, cz = -14.0f)

        // 4. Low Stone Meadow Walls (provide scenic charm in Sandbox & tactical cover in Duel)
        buildStoneWallSegment(blocks, terrain, -4.5f, -3.5f, count = 4, alongX = true)
        buildStoneWallSegment(blocks, terrain, 4.5f, -6.5f, count = 4, alongX = true)
        if (duelArenaLayout) {
            // Extra symmetrical duel cover pillars near center arena
            buildCoverPillar(blocks, terrain, -5.5f, -9.0f)
            buildCoverPillar(blocks, terrain, 5.5f, -9.0f)
            buildCoverPillar(blocks, terrain, -4.0f, 1.5f)
            buildCoverPillar(blocks, terrain, 4.0f, 1.5f)
        } else {
            // Scenic wooden footbridge over the meadow brook
            buildFootbridge(blocks, terrain, cx = 11.5f, cz = 2.0f)
        }

        // 5. Painted Meadow Trees scattered around the valley
        val treeCoords = arrayOf(
            floatArrayOf(-18.5f, -4.0f, 1.15f),
            floatArrayOf(-16.0f, 11.0f, 1.0f),
            floatArrayOf(-5.5f, 13.5f, 1.1f),
            floatArrayOf(14.5f, -5.0f, 1.2f),
            floatArrayOf(17.0f, 7.5f, 1.05f),
            floatArrayOf(1.5f, -23.0f, 1.25f),
            floatArrayOf(-20.0f, -19.0f, 1.15f),
            floatArrayOf(14.0f, -19.5f, 1.05f)
        )
        for ((i, tc) in treeCoords.withIndex()) {
            addTree(blocks, terrain, tc[0], tc[1], tc[2], isPine = (i % 3 == 0), isGrown = false)
        }

        return blocks
    }

    private fun buildCottage(
        out: MutableList<DestructibleBlock>,
        terrain: TerrainField,
        cx: Float,
        cz: Float
    ) {
        val baseY = terrain.sampleHeight(cx, cz)
        val stoneR = 0.72f; val stoneG = 0.69f; val stoneB = 0.63f
        val plasterR = 0.91f; val plasterG = 0.87f; val plasterB = 0.77f
        val thatchR = 0.80f; val thatchG = 0.66f; val thatchB = 0.34f
        val timberR = 0.45f; val timberG = 0.31f; val timberB = 0.20f

        // Foundation & two wall layers (front leaves a charming doorway gap)
        for (layer in 0 until 2) {
            val y = baseY + 0.55f + layer * 1.1f
            val r = if (layer == 0) stoneR else plasterR
            val g = if (layer == 0) stoneG else plasterG
            val b = if (layer == 0) stoneB else plasterB

            for (ix in -2..2) {
                val wx = cx + ix * 1.12f
                // Back wall
                out.add(DestructibleBlock(Vec3(wx, y, cz - 2.1f), Vec3(1.1f, 1.08f, 0.7f), r, g, b, mass = 1.3f))
                // Front wall (leave doorway at ix == 0)
                if (ix != 0) {
                    out.add(DestructibleBlock(Vec3(wx, y, cz + 2.1f), Vec3(1.1f, 1.08f, 0.7f), r, g, b, mass = 1.3f))
                }
            }
            // Side walls
            for (iz in -1..1) {
                val wz = cz + iz * 1.15f
                out.add(DestructibleBlock(Vec3(cx - 2.35f, y, wz), Vec3(0.7f, 1.08f, 1.12f), r, g, b, mass = 1.3f))
                out.add(DestructibleBlock(Vec3(cx + 2.35f, y, wz), Vec3(0.7f, 1.08f, 1.12f), r, g, b, mass = 1.3f))
            }
        }

        // Timber doorway lintel
        out.add(DestructibleBlock(Vec3(cx, baseY + 2.55f, cz + 2.15f), Vec3(1.5f, 0.42f, 0.75f), timberR, timberG, timberB, mass = 0.9f))

        // Pitched golden thatched roof tiers
        for (tier in 0 until 3) {
            val y = baseY + 2.85f + tier * 0.75f
            val spanZ = 2.35f - tier * 0.78f
            val widthX = 5.6f - tier * 0.35f
            if (tier < 2) {
                out.add(DestructibleBlock(Vec3(cx - 1.35f, y, cz - spanZ * 0.55f), Vec3(widthX * 0.5f, 0.72f, 1.45f), thatchR, thatchG, thatchB, mass = 0.85f))
                out.add(DestructibleBlock(Vec3(cx + 1.35f, y, cz - spanZ * 0.55f), Vec3(widthX * 0.5f, 0.72f, 1.45f), thatchR, thatchG, thatchB, mass = 0.85f))
                out.add(DestructibleBlock(Vec3(cx - 1.35f, y, cz + spanZ * 0.55f), Vec3(widthX * 0.5f, 0.72f, 1.45f), thatchR, thatchG, thatchB, mass = 0.85f))
                out.add(DestructibleBlock(Vec3(cx + 1.35f, y, cz + spanZ * 0.55f), Vec3(widthX * 0.5f, 0.72f, 1.45f), thatchR, thatchG, thatchB, mass = 0.85f))
            } else {
                // Roof ridge beam
                out.add(DestructibleBlock(Vec3(cx, y, cz), Vec3(4.9f, 0.68f, 1.2f), thatchR * 0.92f, thatchG * 0.92f, thatchB * 0.9f, mass = 0.8f))
            }
        }

        // Stone chimney stack
        out.add(DestructibleBlock(Vec3(cx - 1.8f, baseY + 4.35f, cz - 0.8f), Vec3(0.85f, 1.55f, 0.85f), 0.65f, 0.50f, 0.42f, mass = 1.4f))
    }

    private fun buildWindmill(
        out: MutableList<DestructibleBlock>,
        terrain: TerrainField,
        cx: Float,
        cz: Float
    ) {
        val baseY = terrain.sampleHeight(cx, cz)
        val stoneR = 0.74f; val stoneG = 0.70f; val stoneB = 0.62f
        val woodR = 0.56f; val woodG = 0.40f; val woodB = 0.25f
        val sailR = 0.94f; val sailG = 0.90f; val sailB = 0.79f

        // 5 stacked octagonal-feel stone & timber courses
        for (tier in 0 until 5) {
            val y = baseY + 0.6f + tier * 1.18f
            val rad = 1.55f - tier * 0.14f
            val r = if (tier < 2) stoneR else woodR
            val g = if (tier < 2) stoneG else woodG
            val b = if (tier < 2) stoneB else woodB

            for (side in 0 until 4) {
                val angle = side * (Math.PI.toFloat() / 2f)
                val bx = cx + cos(angle) * rad
                val bz = cz + sin(angle) * rad
                val sx = if (side % 2 == 0) 0.88f else rad * 1.55f
                val sz = if (side % 2 == 0) rad * 1.55f else 0.88f
                out.add(DestructibleBlock(Vec3(bx, y, bz), Vec3(sx, 1.15f, sz), r, g, b, mass = 1.35f))
            }
        }

        // Conical timber cap
        out.add(
            DestructibleBlock(
                homePos = Vec3(cx, baseY + 6.9f, cz),
                scale = Vec3(2.8f, 2.0f, 2.8f),
                baseR = 0.42f, baseG = 0.29f, baseB = 0.20f,
                shape = BlockShape.CONE,
                mass = 1.1f
            )
        )

        // 4 Rotating Windmill Sails facing south (+Z toward meadow center)
        val hub = Vec3(cx, baseY + 5.1f, cz + 1.85f)
        out.add(DestructibleBlock(hub.copyVec(), Vec3(0.65f, 0.65f, 0.7f), 0.36f, 0.25f, 0.16f, mass = 0.8f))
        for (i in 0 until 4) {
            val angleOffset = i * (Math.PI.toFloat() / 2f)
            val sailPos = Vec3(
                hub.x + cos(angleOffset) * 2.15f,
                hub.y + sin(angleOffset) * 2.15f,
                hub.z + 0.22f
            )
            out.add(
                DestructibleBlock(
                    homePos = sailPos,
                    scale = Vec3(3.4f, 0.72f, 0.16f),
                    baseR = sailR, baseG = sailG, baseB = sailB,
                    mass = 0.55f,
                    isWindmillSail = true,
                    sailHubPos = hub.copyVec(),
                    sailAngleOffset = angleOffset
                )
            )
        }
    }

    private fun buildAbbey(
        out: MutableList<DestructibleBlock>,
        terrain: TerrainField,
        cx: Float,
        cz: Float
    ) {
        val baseY = terrain.sampleHeight(cx, cz)
        val stoneA = floatArrayOf(0.77f, 0.74f, 0.67f)
        val stoneB = floatArrayOf(0.69f, 0.66f, 0.60f)
        val slateR = 0.44f; val slateG = 0.48f; val slateB = 0.55f

        // Tall 6-level Stone Bell Tower (4 corner columns + connecting stones)
        for (tier in 0 until 6) {
            val y = baseY + 0.65f + tier * 1.25f
            val col = if (tier % 2 == 0) stoneA else stoneB
            for (sx in intArrayOf(-1, 1)) {
                for (sz in intArrayOf(-1, 1)) {
                    out.add(
                        DestructibleBlock(
                            Vec3(cx + sx * 1.45f, y, cz + sz * 1.45f),
                            Vec3(1.18f, 1.22f, 1.18f),
                            col[0], col[1], col[2],
                            mass = 1.6f
                        )
                    )
                }
            }
            // Add bridge wall blocks on lower tiers and belfry floor
            if (tier == 0 || tier == 1 || tier == 3 || tier == 5) {
                out.add(DestructibleBlock(Vec3(cx, y, cz - 1.45f), Vec3(1.65f, 1.2f, 0.95f), col[0], col[1], col[2], mass = 1.5f))
                if (tier != 0) {
                    out.add(DestructibleBlock(Vec3(cx, y, cz + 1.45f), Vec3(1.65f, 1.2f, 0.95f), col[0], col[1], col[2], mass = 1.5f))
                }
                out.add(DestructibleBlock(Vec3(cx - 1.45f, y, cz), Vec3(0.95f, 1.2f, 1.65f), col[0], col[1], col[2], mass = 1.5f))
                out.add(DestructibleBlock(Vec3(cx + 1.45f, y, cz), Vec3(0.95f, 1.2f, 1.65f), col[0], col[1], col[2], mass = 1.5f))
            }
        }

        // Hanging golden-bronze abbey bell in the open belfry!
        out.add(
            DestructibleBlock(
                homePos = Vec3(cx, baseY + 5.75f, cz),
                scale = Vec3(0.95f, 1.1f, 0.95f),
                baseR = 0.84f, baseG = 0.67f, baseB = 0.28f,
                shape = BlockShape.CONE,
                mass = 1.2f
            )
        )

        // Battlement merlons crowning the tower
        val topY = baseY + 8.3f
        for (sx in intArrayOf(-1, 1)) {
            for (sz in intArrayOf(-1, 1)) {
                out.add(DestructibleBlock(Vec3(cx + sx * 1.55f, topY, cz + sz * 1.55f), Vec3(0.85f, 0.85f, 0.85f), stoneA[0], stoneA[1], stoneA[2], mass = 1.1f))
            }
        }

        // Adjacent stone chapel nave wing (+X side)
        for (ix in 0 until 3) {
            val wx = cx + 3.2f + ix * 1.35f
            for (layer in 0 until 2) {
                val y = baseY + 0.65f + layer * 1.22f
                out.add(DestructibleBlock(Vec3(wx, y, cz - 1.5f), Vec3(1.3f, 1.2f, 0.85f), stoneB[0], stoneB[1], stoneB[2], mass = 1.45f))
                out.add(DestructibleBlock(Vec3(wx, y, cz + 1.5f), Vec3(1.3f, 1.2f, 0.85f), stoneB[0], stoneB[1], stoneB[2], mass = 1.45f))
            }
            // Slate chapel roof slab
            out.add(DestructibleBlock(Vec3(wx, baseY + 3.0f, cz), Vec3(1.35f, 0.72f, 3.8f), slateR, slateG, slateB, mass = 1.1f))
        }
    }

    private fun buildStoneWallSegment(
        out: MutableList<DestructibleBlock>,
        terrain: TerrainField,
        cx: Float,
        cz: Float,
        count: Int,
        alongX: Boolean
    ) {
        val half = (count - 1) * 0.5f
        for (i in 0 until count) {
            val offset = (i - half) * 1.25f
            val x = if (alongX) cx + offset else cx
            val z = if (alongX) cz else cz + offset
            val y = terrain.sampleHeight(x, z)
            out.add(DestructibleBlock(Vec3(x, y + 0.52f, z), Vec3(1.18f, 1.0f, 0.65f), 0.72f, 0.70f, 0.64f, mass = 1.3f))
            if (i == 0 || i == count - 1) {
                out.add(DestructibleBlock(Vec3(x, y + 1.45f, z), Vec3(0.9f, 0.88f, 0.72f), 0.76f, 0.74f, 0.68f, mass = 1.1f))
            }
        }
    }

    private fun buildCoverPillar(
        out: MutableList<DestructibleBlock>,
        terrain: TerrainField,
        cx: Float,
        cz: Float
    ) {
        val y = terrain.sampleHeight(cx, cz)
        out.add(DestructibleBlock(Vec3(cx, y + 0.65f, cz), Vec3(1.5f, 1.28f, 1.5f), 0.75f, 0.72f, 0.66f, mass = 1.6f))
        out.add(DestructibleBlock(Vec3(cx, y + 1.92f, cz), Vec3(1.38f, 1.22f, 1.38f), 0.71f, 0.68f, 0.62f, mass = 1.4f))
        out.add(DestructibleBlock(Vec3(cx, y + 2.85f, cz), Vec3(1.62f, 0.55f, 1.62f), 0.78f, 0.75f, 0.69f, mass = 1.2f))
    }

    private fun buildFootbridge(
        out: MutableList<DestructibleBlock>,
        terrain: TerrainField,
        cx: Float,
        cz: Float
    ) {
        val baseY = terrain.sampleHeight(cx, cz) + 0.72f
        for (i in -2..2) {
            val arch = (2 - kotlin.math.abs(i)) * 0.14f
            out.add(
                DestructibleBlock(
                    Vec3(cx + i * 1.05f, baseY + arch, cz),
                    Vec3(1.0f, 0.28f, 2.5f),
                    0.57f, 0.42f, 0.26f,
                    mass = 0.75f
                )
            )
        }
    }

    fun addTree(
        out: MutableList<DestructibleBlock>,
        terrain: TerrainField,
        wx: Float,
        wz: Float,
        scaleFactor: Float = 1f,
        isPine: Boolean = false,
        isGrown: Boolean = false
    ) {
        val y = terrain.sampleHeight(wx, wz)
        // Bark trunk
        out.add(
            DestructibleBlock(
                homePos = Vec3(wx, y + 1.3f * scaleFactor, wz),
                scale = Vec3(0.55f * scaleFactor, 2.7f * scaleFactor, 0.55f * scaleFactor),
                baseR = 0.43f, baseG = 0.29f, baseB = 0.18f,
                shape = BlockShape.CUBE,
                mass = 1.0f,
                isGrown = isGrown
            )
        )
        if (isPine) {
            out.add(
                DestructibleBlock(
                    homePos = Vec3(wx, y + 3.4f * scaleFactor, wz),
                    scale = Vec3(2.8f * scaleFactor, 3.0f * scaleFactor, 2.8f * scaleFactor),
                    baseR = 0.22f, baseG = 0.50f, baseB = 0.27f,
                    shape = BlockShape.CONE,
                    mass = 0.65f,
                    isGrown = isGrown
                )
            )
            out.add(
                DestructibleBlock(
                    homePos = Vec3(wx, y + 5.1f * scaleFactor, wz),
                    scale = Vec3(2.0f * scaleFactor, 2.4f * scaleFactor, 2.0f * scaleFactor),
                    baseR = 0.28f, baseG = 0.59f, baseB = 0.31f,
                    shape = BlockShape.CONE,
                    mass = 0.55f,
                    isGrown = isGrown
                )
            )
        } else {
            // Painterly sunlit oak canopy puffs
            out.add(
                DestructibleBlock(
                    homePos = Vec3(wx, y + 3.35f * scaleFactor, wz),
                    scale = Vec3(2.9f * scaleFactor, 2.3f * scaleFactor, 2.9f * scaleFactor),
                    baseR = 0.34f, baseG = 0.62f, baseB = 0.24f,
                    shape = BlockShape.SPHERE,
                    mass = 0.65f,
                    isGrown = isGrown
                )
            )
            out.add(
                DestructibleBlock(
                    homePos = Vec3(wx + 0.7f * scaleFactor, y + 3.9f * scaleFactor, wz - 0.5f * scaleFactor),
                    scale = Vec3(1.9f * scaleFactor, 1.7f * scaleFactor, 1.9f * scaleFactor),
                    baseR = 0.47f, baseG = 0.72f, baseB = 0.26f,
                    shape = BlockShape.SPHERE,
                    mass = 0.5f,
                    isGrown = isGrown
                )
            )
        }
    }
}
