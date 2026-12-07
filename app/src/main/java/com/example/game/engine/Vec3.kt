package com.example.game.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f) {
    fun set(nx: Float, ny: Float, nz: Float): Vec3 {
        x = nx; y = ny; z = nz
        return this
    }

    fun set(other: Vec3): Vec3 {
        x = other.x; y = other.y; z = other.z
        return this
    }

    fun copyVec(): Vec3 = Vec3(x, y, z)

    fun lengthSq(): Float = x * x + y * y + z * z

    fun length(): Float = sqrt(lengthSq())

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
    }

    fun normalizeInPlace(): Vec3 {
        val len = length()
        if (len > 1e-5f) {
            x /= len; y /= len; z /= len
        }
        return this
    }

    operator fun plus(o: Vec3): Vec3 = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3): Vec3 = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float): Vec3 = Vec3(x * s, y * s, z * s)

    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z

    fun cross(o: Vec3): Vec3 = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun distTo(o: Vec3): Float {
        val dx = x - o.x
        val dy = y - o.y
        val dz = z - o.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun distSqTo(o: Vec3): Float {
        val dx = x - o.x
        val dy = y - o.y
        val dz = z - o.z
        return dx * dx + dy * dy + dz * dz
    }
}

fun forwardFromYawPitch(yaw: Float, pitch: Float): Vec3 {
    val cp = cos(pitch)
    return Vec3(
        x = sin(yaw) * cp,
        y = sin(pitch),
        z = -cos(yaw) * cp
    ).normalizeInPlace()
}

fun rightFromYaw(yaw: Float): Vec3 = Vec3(cos(yaw), 0f, sin(yaw))

fun clampf(v: Float, minV: Float, maxV: Float): Float =
    if (v < minV) minV else if (v > maxV) maxV else v

fun lerpf(a: Float, b: Float, t: Float): Float = a + (b - a) * t
