package com.anonamit.emptyjar.jar3d.math

import com.anonamit.emptyjar.jar3d.Float3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Small vector / quaternion math used by the jar physics and scene code.
 * Pure Kotlin, no Android or Filament types, so the physics stays testable.
 */

operator fun Float3.plus(o: Float3): Float3 = Float3(x + o.x, y + o.y, z + o.z)

operator fun Float3.minus(o: Float3): Float3 = Float3(x - o.x, y - o.y, z - o.z)

operator fun Float3.times(s: Float): Float3 = Float3(x * s, y * s, z * s)

operator fun Float3.unaryMinus(): Float3 = Float3(-x, -y, -z)

fun Float3.dot(o: Float3): Float = x * o.x + y * o.y + z * o.z

fun Float3.cross(o: Float3): Float3 = Float3(
    y * o.z - z * o.y,
    z * o.x - x * o.z,
    x * o.y - y * o.x
)

fun Float3.length(): Float = sqrt(x * x + y * y + z * z)

fun Float3.lengthSquared(): Float = x * x + y * y + z * z

fun Float3.normalized(): Float3 {
    val len = length()
    return if (len < 1e-8f) Float3.ZERO else Float3(x / len, y / len, z / len)
}

fun Float3.lerp(o: Float3, t: Float): Float3 =
    Float3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t)

fun Float3.clampLength(maxLength: Float): Float3 {
    val len = length()
    return if (len <= maxLength || len < 1e-8f) this else this * (maxLength / len)
}

/** Horizontal (XZ plane) length, i.e. radial distance from the jar axis. */
fun Float3.radialLength(): Float = sqrt(x * x + z * z)

/** Unit quaternion (x, y, z, w). */
data class Quat(val x: Float, val y: Float, val z: Float, val w: Float) {

    fun normalized(): Quat {
        val len = sqrt(x * x + y * y + z * z + w * w)
        return if (len < 1e-8f) IDENTITY else Quat(x / len, y / len, z / len, w / len)
    }

    /** Hamilton product: applies [o] first, then this rotation. */
    operator fun times(o: Quat): Quat = Quat(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z
    )

    fun conjugate(): Quat = Quat(-x, -y, -z, w)

    fun rotate(v: Float3): Float3 {
        val qv = Float3(x, y, z)
        val t = qv.cross(v) * 2f
        return v + t * w + qv.cross(t)
    }

    fun slerp(o: Quat, t: Float): Quat {
        var ox = o.x
        var oy = o.y
        var oz = o.z
        var ow = o.w
        var dot = x * ox + y * oy + z * oz + w * ow
        if (dot < 0f) {
            dot = -dot
            ox = -ox
            oy = -oy
            oz = -oz
            ow = -ow
        }
        if (dot > 0.9995f) {
            return Quat(
                x + (ox - x) * t,
                y + (oy - y) * t,
                z + (oz - z) * t,
                w + (ow - w) * t
            ).normalized()
        }
        val theta = acos(min(1f, dot))
        val sinTheta = sin(theta)
        val a = sin((1f - t) * theta) / sinTheta
        val b = sin(t * theta) / sinTheta
        return Quat(x * a + ox * b, y * a + oy * b, z * a + oz * b, w * a + ow * b)
    }

    /**
     * Half-height of an oriented box along world Y:
     * how far the box extends above/below its centre on the Y axis.
     */
    fun supportY(half: Float3): Float {
        val r10 = 2f * (x * y + w * z)
        val r11 = 1f - 2f * (x * x + z * z)
        val r12 = 2f * (y * z - w * x)
        return half.x * abs(r10) + half.y * abs(r11) + half.z * abs(r12)
    }

    /** Half-extent of an oriented box along an arbitrary world direction. */
    fun supportAlong(direction: Float3, half: Float3): Float {
        val xAxis = rotate(Float3(1f, 0f, 0f))
        val yAxis = rotate(Float3(0f, 1f, 0f))
        val zAxis = rotate(Float3(0f, 0f, 1f))
        return half.x * abs(xAxis.dot(direction)) +
            half.y * abs(yAxis.dot(direction)) +
            half.z * abs(zAxis.dot(direction))
    }

    /** Yaw (rotation about world Y) of the local X axis, in radians. */
    fun yaw(): Float {
        val xAxis = rotate(Float3(1f, 0f, 0f))
        return kotlin.math.atan2(xAxis.z, xAxis.x)
    }

    companion object {
        val IDENTITY = Quat(0f, 0f, 0f, 1f)

        fun fromAxisAngle(axis: Float3, angleRad: Float): Quat {
            val a = axis.normalized()
            val half = angleRad * 0.5f
            val s = sin(half)
            return Quat(a.x * s, a.y * s, a.z * s, cos(half))
        }

        /** Builds a quaternion from an orthonormal basis (columns = local axes in world space). */
        fun fromBasis(xAxis: Float3, yAxis: Float3, zAxis: Float3): Quat {
            val m00 = xAxis.x
            val m01 = yAxis.x
            val m02 = zAxis.x
            val m10 = xAxis.y
            val m11 = yAxis.y
            val m12 = zAxis.y
            val m20 = xAxis.z
            val m21 = yAxis.z
            val m22 = zAxis.z
            val trace = m00 + m11 + m22
            return when {
                trace > 0f -> {
                    val s = sqrt(trace + 1f) * 2f
                    Quat((m21 - m12) / s, (m02 - m20) / s, (m10 - m01) / s, 0.25f * s)
                }
                m00 > m11 && m00 > m22 -> {
                    val s = sqrt(1f + m00 - m11 - m22) * 2f
                    Quat(0.25f * s, (m01 + m10) / s, (m02 + m20) / s, (m21 - m12) / s)
                }
                m11 > m22 -> {
                    val s = sqrt(1f + m11 - m00 - m22) * 2f
                    Quat((m01 + m10) / s, 0.25f * s, (m12 + m21) / s, (m02 - m20) / s)
                }
                else -> {
                    val s = sqrt(1f + m22 - m00 - m11) * 2f
                    Quat((m02 + m20) / s, (m12 + m21) / s, 0.25f * s, (m10 - m01) / s)
                }
            }.normalized()
        }

        /** Basis quaternion whose local +Z axis is [normal] (for tangent frames / billboards). */
        fun fromNormalAndTangent(normal: Float3, tangent: Float3): Quat {
            val n = normal.normalized()
            var t = tangent - n * tangent.dot(n)
            if (t.lengthSquared() < 1e-8f) {
                t = if (abs(n.y) < 0.9f) Float3.UP.cross(n) else Float3(1f, 0f, 0f).cross(n)
            }
            t = t.normalized()
            val b = n.cross(t)
            return fromBasis(t, b, n)
        }
    }
}

/** Integrates angular velocity (rad/s, world space) into [q] over [dt]. */
fun Quat.integrateAngularVelocity(omega: Float3, dt: Float): Quat {
    val wq = Quat(omega.x, omega.y, omega.z, 0f)
    val dq = wq * this
    return Quat(
        x + dq.x * 0.5f * dt,
        y + dq.y * 0.5f * dt,
        z + dq.z * 0.5f * dt,
        w + dq.w * 0.5f * dt
    ).normalized()
}

fun Float.clamp(minValue: Float, maxValue: Float): Float = max(minValue, min(maxValue, this))

fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).clamp(0f, 1f)
    return t * t * (3f - 2f * t)
}

fun easeInOutCubic(t: Float): Float {
    val x = t.clamp(0f, 1f)
    return if (x < 0.5f) 4f * x * x * x else 1f - ((-2f * x + 2f).let { it * it * it }) / 2f
}

fun easeOutCubic(t: Float): Float {
    val x = 1f - t.clamp(0f, 1f)
    return 1f - x * x * x
}

const val TWO_PI: Float = (2.0 * PI).toFloat()
const val DEG_TO_RAD: Float = (PI / 180.0).toFloat()
