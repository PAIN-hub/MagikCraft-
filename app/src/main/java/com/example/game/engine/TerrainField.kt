package com.example.game.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedurally painted deformable meadow heightfield with winding dirt path,
 * shallow stream/pond, wildflower color flecks, and real-time elemental scars
 * (scorch, frost, moss bloom, cratering, cleave trenches) that can be rewound
 * by the Time spell or instantly reconstructed.
 */
class TerrainField(
    val gridRes: Int = 44,
    val halfExtent: Float = 46f
) {
    val cellSize: Float = (halfExtent * 2f) / gridRes
    private val vertCount: Int = (gridRes + 1) * (gridRes + 1)

    val baseHeights = FloatArray(vertCount)
    val heights = FloatArray(vertCount)

    // Elemental vertex modifiers [0..1]
    val scorch = FloatArray(vertCount)
    val frost = FloatArray(vertCount)
    val bloom = FloatArray(vertCount)
    val isWater = BooleanArray(vertCount)

    // Base painterly meadow RGB per vertex
    private val baseR = FloatArray(vertCount)
    private val baseG = FloatArray(vertCount)
    private val baseB = FloatArray(vertCount)

    // Packed vertex buffer for GL: pos(3) + normal(3) + color(3) = 9 floats per vertex
    val vertexData = FloatArray(vertCount * 9)
    val indexData: ShortArray

    @Volatile
    var dirtyMesh: Boolean = true

    init {
        val quadCount = gridRes * gridRes
        indexData = ShortArray(quadCount * 6)
        var ptr = 0
        val rowLen = gridRes + 1
        for (gz in 0 until gridRes) {
            for (gx in 0 until gridRes) {
                val i0 = (gz * rowLen + gx).toShort()
                val i1 = (gz * rowLen + gx + 1).toShort()
                val i2 = ((gz + 1) * rowLen + gx).toShort()
                val i3 = ((gz + 1) * rowLen + gx + 1).toShort()
                indexData[ptr++] = i0
                indexData[ptr++] = i2
                indexData[ptr++] = i1
                indexData[ptr++] = i1
                indexData[ptr++] = i2
                indexData[ptr++] = i3
            }
        }
        generateMeadow()
    }

    private fun idx(gx: Int, gz: Int): Int = gz * (gridRes + 1) + gx

    private fun worldX(gx: Int): Float = -halfExtent + gx * cellSize
    private fun worldZ(gz: Int): Float = -halfExtent + gz * cellSize

    private fun hash2(x: Int, z: Int): Float {
        var n = x * 374761393 + z * 668265263
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0x7fffffff).toFloat() / 0x7fffffff.toFloat()
    }

    /** Distance to the winding pastoral dirt footpath running through the hamlet */
    private fun pathDistance(x: Float, z: Float): Float {
        val centerX = sin(z * 0.085f) * 6.5f - 1.5f
        return abs(x - centerX)
    }

    /** Distance to the gentle meadow brook curving east of the windmill */
    private fun streamDistance(x: Float, z: Float): Float {
        val streamX = 11.5f + cos(z * 0.075f) * 4.2f
        return abs(x - streamX)
    }

    fun generateMeadow() {
        for (gz in 0..gridRes) {
            val wz = worldZ(gz)
            for (gx in 0..gridRes) {
                val wx = worldX(gx)
                val i = idx(gx, gz)

                // Keep central hamlet plaza gently flat so buildings seat cleanly
                val distCenter = sqrt(wx * wx + wz * wz)
                val rimFactor = clampf((distCenter - 19f) / 26f, 0f, 1f)

                var h = sin(wx * 0.09f) * cos(wz * 0.08f) * 0.85f +
                    sin((wx + wz) * 0.05f) * 0.65f
                // Soft surrounding valley hills
                h += rimFactor * rimFactor * (4.8f + 1.8f * sin(wx * 0.14f) * cos(wz * 0.13f))

                // Flatten cottage, windmill, abbey, and central duel meadow pads
                val abbeyPad = exp(-((wx + 12f) * (wx + 12f) + (wz + 14f) * (wz + 14f)) / 42f)
                val cottagePad = exp(-((wx + 11f) * (wx + 11f) + (wz - 5f) * (wz - 5f)) / 36f)
                val windmillPad = exp(-((wx - 7f) * (wx - 7f) + (wz + 12f) * (wz + 12f)) / 32f)
                val arenaPad = exp(-(wx * wx + wz * wz) / 90f)
                val flatten = clampf(abbeyPad + cottagePad + windmillPad + arenaPad * 0.85f, 0f, 1f)
                h *= (1f - flatten * 0.88f)

                // Carve shallow sunlit brook
                val sDist = streamDistance(wx, wz)
                var water = false
                if (sDist < 2.8f) {
                    val t = 1f - sDist / 2.8f
                    h -= t * t * 0.72f
                    if (sDist < 2.0f) water = true
                }

                baseHeights[i] = h
                heights[i] = h
                isWater[i] = water
                scorch[i] = 0f
                frost[i] = 0f
                bloom[i] = 0f

                // Painterly impressionist grass palette with sunlit ochre path & wildflower flecks
                val pDist = pathDistance(wx, wz)
                val noise = hash2(gx, gz)
                val patch = 0.5f + 0.5f * sin(wx * 0.19f + cos(wz * 0.17f))

                var r: Float
                var g: Float
                var b: Float

                if (water) {
                    r = 0.27f + noise * 0.05f
                    g = 0.60f + noise * 0.06f
                    b = 0.74f + noise * 0.07f
                } else if (pDist < 2.1f) {
                    val edge = clampf((pDist - 1.25f) / 0.85f, 0f, 1f)
                    val pathR = 0.79f + noise * 0.06f
                    val pathG = 0.67f + noise * 0.05f
                    val pathB = 0.45f + noise * 0.04f
                    val grassR = lerpf(0.35f, 0.53f, patch)
                    val grassG = lerpf(0.61f, 0.76f, patch)
                    val grassB = lerpf(0.24f, 0.30f, patch)
                    r = lerpf(pathR, grassR, edge)
                    g = lerpf(pathG, grassG, edge)
                    b = lerpf(pathB, grassB, edge)
                } else {
                    // Sunlit painted meadow greens with occasional poppy/daisy/lavender brush dabs
                    r = lerpf(0.31f, 0.55f, patch) + (noise - 0.5f) * 0.06f
                    g = lerpf(0.58f, 0.77f, patch) + (noise - 0.5f) * 0.06f
                    b = lerpf(0.22f, 0.31f, patch) + (noise - 0.5f) * 0.04f

                    if (noise > 0.93f) { // Poppy red-orange dab
                        r = 0.88f; g = 0.36f; b = 0.22f
                    } else if (noise > 0.88f) { // Buttercup / daisy gold dab
                        r = 0.94f; g = 0.86f; b = 0.42f
                    } else if (noise < 0.045f) { // Meadow lavender dab
                        r = 0.60f; g = 0.56f; b = 0.84f
                    }
                }

                // Slightly warmer/brighter hilltops
                val hillGlow = clampf(h * 0.03f, -0.04f, 0.08f)
                baseR[i] = clampf(r + hillGlow, 0.05f, 0.98f)
                baseG[i] = clampf(g + hillGlow * 0.8f, 0.05f, 0.98f)
                baseB[i] = clampf(b + hillGlow * 0.4f, 0.05f, 0.98f)
            }
        }
        rebuildVertexBuffer()
    }

    fun resetInstant() {
        for (i in 0 until vertCount) {
            heights[i] = baseHeights[i]
            scorch[i] = 0f
            frost[i] = 0f
            bloom[i] = 0f
        }
        dirtyMesh = true
    }

    fun sampleHeight(wx: Float, wz: Float): Float {
        val fx = clampf((wx + halfExtent) / cellSize, 0f, gridRes - 0.001f)
        val fz = clampf((wz + halfExtent) / cellSize, 0f, gridRes - 0.001f)
        val x0 = floor(fx).toInt()
        val z0 = floor(fz).toInt()
        val tx = fx - x0
        val tz = fz - z0
        val h00 = heights[idx(x0, z0)]
        val h10 = heights[idx(x0 + 1, z0)]
        val h01 = heights[idx(x0, z0 + 1)]
        val h11 = heights[idx(x0 + 1, z0 + 1)]
        val hx0 = lerpf(h00, h10, tx)
        val hx1 = lerpf(h01, h11, tx)
        return lerpf(hx0, hx1, tz)
    }

    fun isFrozenAt(wx: Float, wz: Float): Boolean {
        val gx = clampf((wx + halfExtent) / cellSize, 0f, gridRes.toFloat()).toInt()
        val gz = clampf((wz + halfExtent) / cellSize, 0f, gridRes.toFloat()).toInt()
        return frost[idx(gx, gz)] > 0.35f
    }

    fun applyCrater(cx: Float, cz: Float, radius: Float, depth: Float, scorchAmount: Float) {
        val rSq = radius * radius
        val minGx = max(1, floor((cx - radius + halfExtent) / cellSize).toInt())
        val maxGx = min(gridRes - 1, floor((cx + radius + halfExtent) / cellSize).toInt() + 1)
        val minGz = max(1, floor((cz - radius + halfExtent) / cellSize).toInt())
        val maxGz = min(gridRes - 1, floor((cz + radius + halfExtent) / cellSize).toInt() + 1)

        var touched = false
        for (gz in minGz..maxGz) {
            val wz = worldZ(gz)
            for (gx in minGx..maxGx) {
                val wx = worldX(gx)
                val dSq = (wx - cx) * (wx - cx) + (wz - cz) * (wz - cz)
                if (dSq < rSq) {
                    val d = sqrt(dSq) / radius
                    val falloff = (1f - d * d)
                    val i = idx(gx, gz)
                    heights[i] = max(baseHeights[i] - 3.6f, heights[i] - depth * falloff * falloff)
                    scorch[i] = min(1f, scorch[i] + scorchAmount * falloff)
                    frost[i] = max(0f, frost[i] - scorchAmount * falloff)
                    touched = true
                }
            }
        }
        if (touched) dirtyMesh = true
    }

    fun applyFrost(cx: Float, cz: Float, radius: Float, amount: Float) {
        val rSq = radius * radius
        val minGx = max(0, floor((cx - radius + halfExtent) / cellSize).toInt())
        val maxGx = min(gridRes, floor((cx + radius + halfExtent) / cellSize).toInt() + 1)
        val minGz = max(0, floor((cz - radius + halfExtent) / cellSize).toInt())
        val maxGz = min(gridRes, floor((cz + radius + halfExtent) / cellSize).toInt() + 1)

        var touched = false
        for (gz in minGz..maxGz) {
            val wz = worldZ(gz)
            for (gx in minGx..maxGx) {
                val wx = worldX(gx)
                val dSq = (wx - cx) * (wx - cx) + (wz - cz) * (wz - cz)
                if (dSq < rSq) {
                    val falloff = 1f - sqrt(dSq) / radius
                    val i = idx(gx, gz)
                    frost[i] = min(1f, frost[i] + amount * falloff)
                    scorch[i] = max(0f, scorch[i] - amount * falloff * 0.8f)
                    touched = true
                }
            }
        }
        if (touched) dirtyMesh = true
    }

    fun applyBloom(cx: Float, cz: Float, radius: Float) {
        val rSq = radius * radius
        val minGx = max(1, floor((cx - radius + halfExtent) / cellSize).toInt())
        val maxGx = min(gridRes - 1, floor((cx + radius + halfExtent) / cellSize).toInt() + 1)
        val minGz = max(1, floor((cz - radius + halfExtent) / cellSize).toInt())
        val maxGz = min(gridRes - 1, floor((cz + radius + halfExtent) / cellSize).toInt() + 1)

        var touched = false
        for (gz in minGz..maxGz) {
            val wz = worldZ(gz)
            for (gx in minGx..maxGx) {
                val wx = worldX(gx)
                val dSq = (wx - cx) * (wx - cx) + (wz - cz) * (wz - cz)
                if (dSq < rSq) {
                    val falloff = 1f - sqrt(dSq) / radius
                    val i = idx(gx, gz)
                    bloom[i] = min(1f, bloom[i] + 0.85f * falloff)
                    scorch[i] = max(0f, scorch[i] - 0.7f * falloff)
                    frost[i] = max(0f, frost[i] - 0.6f * falloff)
                    heights[i] = min(baseHeights[i] + 0.55f, heights[i] + 0.25f * falloff)
                    touched = true
                }
            }
        }
        if (touched) dirtyMesh = true
    }

    fun applyCleaveLine(ox: Float, oz: Float, dx: Float, dz: Float, maxLen: Float) {
        val len = sqrt(dx * dx + dz * dz)
        if (len < 1e-4f) return
        val ndx = dx / len
        val ndz = dz / len
        var touched = false
        for (gz in 1 until gridRes) {
            val wz = worldZ(gz)
            for (gx in 1 until gridRes) {
                val wx = worldX(gx)
                val rx = wx - ox
                val rz = wz - oz
                val along = rx * ndx + rz * ndz
                if (along in 0.5f..maxLen) {
                    val perp = abs(rx * (-ndz) + rz * ndx)
                    if (perp < 1.9f) {
                        val cut = 1f - perp / 1.9f
                        val i = idx(gx, gz)
                        heights[i] = max(baseHeights[i] - 2.6f, heights[i] - 1.35f * cut * cut)
                        scorch[i] = min(1f, scorch[i] + 0.45f * cut)
                        touched = true
                    }
                }
            }
        }
        if (touched) dirtyMesh = true
    }

    fun rewindStep(dt: Float): Boolean {
        val rate = clampf(dt * 3.2f, 0f, 1f)
        var changed = false
        for (i in 0 until vertCount) {
            val dh = baseHeights[i] - heights[i]
            if (abs(dh) > 0.005f) {
                heights[i] += dh * rate
                changed = true
            } else if (heights[i] != baseHeights[i]) {
                heights[i] = baseHeights[i]
                changed = true
            }
            if (scorch[i] > 0.005f) {
                scorch[i] = max(0f, scorch[i] - dt * 1.4f)
                changed = true
            }
            if (frost[i] > 0.005f) {
                frost[i] = max(0f, frost[i] - dt * 1.4f)
                changed = true
            }
            if (bloom[i] > 0.005f) {
                bloom[i] = max(0f, bloom[i] - dt * 1.2f)
                changed = true
            }
        }
        if (changed) dirtyMesh = true
        return changed
    }

    fun rebuildVertexBuffer() {
        var ptr = 0
        for (gz in 0..gridRes) {
            val wz = worldZ(gz)
            for (gx in 0..gridRes) {
                val wx = worldX(gx)
                val i = idx(gx, gz)
                val h = heights[i]

                val hL = heights[idx(max(0, gx - 1), gz)]
                val hR = heights[idx(min(gridRes, gx + 1), gz)]
                val hD = heights[idx(gx, max(0, gz - 1))]
                val hU = heights[idx(gx, min(gridRes, gz + 1))]

                var nx = (hL - hR) / (2f * cellSize)
                var ny = 1f
                var nz = (hD - hU) / (2f * cellSize)
                val invLen = 1f / sqrt(nx * nx + ny * ny + nz * nz)
                nx *= invLen; ny *= invLen; nz *= invLen

                var r = baseR[i]
                var g = baseG[i]
                var b = baseB[i]

                // Apply lush emerald wildflower bloom
                val bl = bloom[i]
                if (bl > 0.01f) {
                    r = lerpf(r, 0.25f, bl * 0.6f)
                    g = lerpf(g, 0.84f, bl * 0.7f)
                    b = lerpf(b, 0.34f, bl * 0.5f)
                }

                // Apply fire scorch char
                val sc = scorch[i]
                if (sc > 0.01f) {
                    r = lerpf(r, 0.16f, sc * 0.85f)
                    g = lerpf(g, 0.14f, sc * 0.85f)
                    b = lerpf(b, 0.13f, sc * 0.82f)
                }

                // Apply frost/ice sheen (bright glacier blue over stream!)
                val fr = frost[i]
                if (fr > 0.01f) {
                    val iceR = if (isWater[i]) 0.76f else 0.72f
                    val iceG = if (isWater[i]) 0.93f else 0.89f
                    val iceB = if (isWater[i]) 0.99f else 0.98f
                    r = lerpf(r, iceR, fr * 0.85f)
                    g = lerpf(g, iceG, fr * 0.85f)
                    b = lerpf(b, iceB, fr * 0.88f)
                }

                vertexData[ptr++] = wx
                vertexData[ptr++] = h
                vertexData[ptr++] = wz
                vertexData[ptr++] = nx
                vertexData[ptr++] = ny
                vertexData[ptr++] = nz
                vertexData[ptr++] = r
                vertexData[ptr++] = g
                vertexData[ptr++] = b
            }
        }
        dirtyMesh = false
    }
}
