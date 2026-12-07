package com.example.game.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Simple static indexed VBO mesh holding interleaved (pos.xyz, normal.xyz) vertices.
 */
class StaticMesh(vertices: FloatArray, indices: ShortArray) {
    val indexCount: Int = indices.size
    private val vbo = IntArray(1)
    private val ibo = IntArray(1)

    init {
        GLES30.glGenBuffers(1, vbo, 0)
        GLES30.glGenBuffers(1, ibo, 0)

        val vb: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().put(vertices)
        vb.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        val ib: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().put(indices)
        ib.position(0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo[0])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, ib, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun bindAndDraw(posLoc: Int = 0, normLoc: Int = 1) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo[0])
        GLES30.glEnableVertexAttribArray(posLoc)
        GLES30.glVertexAttribPointer(posLoc, 3, GLES30.GL_FLOAT, false, 24, 0)
        if (normLoc >= 0) {
            GLES30.glEnableVertexAttribArray(normLoc)
            GLES30.glVertexAttribPointer(normLoc, 3, GLES30.GL_FLOAT, false, 24, 12)
        }
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }
}

object GlMeshFactory {

    /** Unit cube centered at origin (-0.5..+0.5) with flat crisp face normals */
    fun createCube(): StaticMesh {
        val v = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f,  0f, 0f, 1f,
             0.5f, -0.5f,  0.5f,  0f, 0f, 1f,
             0.5f,  0.5f,  0.5f,  0f, 0f, 1f,
            -0.5f,  0.5f,  0.5f,  0f, 0f, 1f,
            // Back (-Z)
             0.5f, -0.5f, -0.5f,  0f, 0f, -1f,
            -0.5f, -0.5f, -0.5f,  0f, 0f, -1f,
            -0.5f,  0.5f, -0.5f,  0f, 0f, -1f,
             0.5f,  0.5f, -0.5f,  0f, 0f, -1f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f,
            -0.5f, -0.5f,  0.5f, -1f, 0f, 0f,
            -0.5f,  0.5f,  0.5f, -1f, 0f, 0f,
            -0.5f,  0.5f, -0.5f, -1f, 0f, 0f,
            // Right (+X)
             0.5f, -0.5f,  0.5f,  1f, 0f, 0f,
             0.5f, -0.5f, -0.5f,  1f, 0f, 0f,
             0.5f,  0.5f, -0.5f,  1f, 0f, 0f,
             0.5f,  0.5f,  0.5f,  1f, 0f, 0f,
            // Top (+Y)
            -0.5f,  0.5f,  0.5f,  0f, 1f, 0f,
             0.5f,  0.5f,  0.5f,  0f, 1f, 0f,
             0.5f,  0.5f, -0.5f,  0f, 1f, 0f,
            -0.5f,  0.5f, -0.5f,  0f, 1f, 0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f,  0f, -1f, 0f,
             0.5f, -0.5f, -0.5f,  0f, -1f, 0f,
             0.5f, -0.5f,  0.5f,  0f, -1f, 0f,
            -0.5f, -0.5f,  0.5f,  0f, -1f, 0f
        )
        val idx = ShortArray(36)
        for (f in 0 until 6) {
            val base = (f * 4).toShort()
            idx[f * 6 + 0] = base
            idx[f * 6 + 1] = (base + 1).toShort()
            idx[f * 6 + 2] = (base + 2).toShort()
            idx[f * 6 + 3] = base
            idx[f * 6 + 4] = (base + 2).toShort()
            idx[f * 6 + 5] = (base + 3).toShort()
        }
        return StaticMesh(v, idx)
    }

    /** UV low-poly sphere (radius 0.5) for fireballs, canopies, singularity core, crystal orbs */
    fun createSphere(stacks: Int = 8, slices: Int = 12): StaticMesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..stacks) {
            val phi = PI.toFloat() * i / stacks
            val sinP = sin(phi)
            val cosP = cos(phi)
            for (j in 0..slices) {
                val theta = 2f * PI.toFloat() * j / slices
                val nx = sinP * cos(theta)
                val ny = cosP
                val nz = sinP * sin(theta)
                verts.add(nx * 0.5f); verts.add(ny * 0.5f); verts.add(nz * 0.5f)
                verts.add(nx); verts.add(ny); verts.add(nz)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = (i * stride + j + 1).toShort()
                val d = ((i + 1) * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(c)
                inds.add(c); inds.add(b); inds.add(d)
            }
        }
        return StaticMesh(verts.toFloatArray(), inds.toShortArray())
    }

    /** Unit cone (base y = -0.5, tip y = +0.5, radius 0.5) for wizard hats, pines, spikes */
    fun createCone(segments: Int = 10): StaticMesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        // Tip vertex
        verts.add(0f); verts.add(0.5f); verts.add(0f)
        verts.add(0f); verts.add(1f); verts.add(0f)
        // Base ring
        for (i in 0..segments) {
            val a = 2f * PI.toFloat() * i / segments
            val cx = cos(a)
            val cz = sin(a)
            verts.add(cx * 0.5f); verts.add(-0.5f); verts.add(cz * 0.5f)
            verts.add(cx * 0.89f); verts.add(0.45f); verts.add(cz * 0.89f)
        }
        for (i in 0 until segments) {
            inds.add(0)
            inds.add((1 + i + 1).toShort())
            inds.add((1 + i).toShort())
        }
        return StaticMesh(verts.toFloatArray(), inds.toShortArray())
    }

    /** Flat glowing ring in XZ plane (outer 0.5, inner 0.36) for runic casting circles, fuses, tornado rings */
    fun createRing(segments: Int = 24, innerRatio: Float = 0.74f): StaticMesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..segments) {
            val a = 2f * PI.toFloat() * i / segments
            val cx = cos(a)
            val cz = sin(a)
            // Outer
            verts.add(cx * 0.5f); verts.add(0f); verts.add(cz * 0.5f)
            verts.add(0f); verts.add(1f); verts.add(0f)
            // Inner
            verts.add(cx * 0.5f * innerRatio); verts.add(0f); verts.add(cz * 0.5f * innerRatio)
            verts.add(0f); verts.add(1f); verts.add(0f)
        }
        for (i in 0 until segments) {
            val b = (i * 2).toShort()
            inds.add(b); inds.add((b + 1).toShort()); inds.add((b + 2).toShort())
            inds.add((b + 2).toShort()); inds.add((b + 1).toShort()); inds.add((b + 3).toShort())
            // Double-sided so visible from above or below
            inds.add(b); inds.add((b + 2).toShort()); inds.add((b + 1).toShort())
            inds.add((b + 2).toShort()); inds.add((b + 3).toShort()); inds.add((b + 1).toShort())
        }
        return StaticMesh(verts.toFloatArray(), inds.toShortArray())
    }

    /** Distant pale lavender-blue mountain range ring surrounding the sunlit meadow */
    fun createMountainRing(segments: Int = 56, radius: Float = 72f): StaticMesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..segments) {
            val a = 2f * PI.toFloat() * i / segments
            val cx = cos(a)
            val cz = sin(a)
            // Organic jagged alpine silhouette
            val peakH = 11f +
                sin(a * 5f) * 6.5f +
                cos(a * 11f + 1.3f) * 4.2f +
                sin(a * 19f + 0.5f) * 2.1f
            val h = if (peakH < 4f) 4f else peakH

            // Inward-facing normal
            val nx = -cx
            val nz = -cz
            val len = sqrt(nx * nx + 0.16f + nz * nz)

            // Base vertex
            verts.add(cx * radius); verts.add(-3f); verts.add(cz * radius)
            verts.add(nx / len); verts.add(0.4f / len); verts.add(nz / len)
            // Ridge vertex
            verts.add(cx * (radius + 4f)); verts.add(h); verts.add(cz * (radius + 4f))
            verts.add(nx / len); verts.add(0.4f / len); verts.add(nz / len)
        }
        for (i in 0 until segments) {
            val b = (i * 2).toShort()
            inds.add(b); inds.add((b + 2).toShort()); inds.add((b + 1).toShort())
            inds.add((b + 1).toShort()); inds.add((b + 2).toShort()); inds.add((b + 3).toShort())
        }
        return StaticMesh(verts.toFloatArray(), inds.toShortArray())
    }
}
