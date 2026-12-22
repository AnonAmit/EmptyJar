package com.anonamit.emptyjar.jar3d.physics

import com.anonamit.emptyjar.jar3d.Float3
import com.anonamit.emptyjar.jar3d.math.Quat
import com.anonamit.emptyjar.jar3d.math.TWO_PI
import com.anonamit.emptyjar.jar3d.math.clamp
import com.anonamit.emptyjar.jar3d.math.clampLength
import com.anonamit.emptyjar.jar3d.math.cross
import com.anonamit.emptyjar.jar3d.math.dot
import com.anonamit.emptyjar.jar3d.math.integrateAngularVelocity
import com.anonamit.emptyjar.jar3d.math.length
import com.anonamit.emptyjar.jar3d.math.lengthSquared
import com.anonamit.emptyjar.jar3d.math.minus
import com.anonamit.emptyjar.jar3d.math.normalized
import com.anonamit.emptyjar.jar3d.math.plus
import com.anonamit.emptyjar.jar3d.math.radialLength
import com.anonamit.emptyjar.jar3d.math.smoothstep
import com.anonamit.emptyjar.jar3d.math.times
import com.anonamit.emptyjar.jar3d.math.unaryMinus
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Paper-slip physics for the EmptyJar 3D engine.
 *
 * Pure Kotlin, no Android/Filament types. The world is jar-local space:
 * Y is up the jar axis, the jar interior is a cylinder with a shoulder that
 * narrows to the neck. Bodies are thin boxes approximated by a bounding
 * sphere for slip-vs-slip contacts (paper is forgiving) and by their true
 * oriented support height for floor contacts, so slips settle flat in a pile.
 *
 * Integration uses a fixed 120 Hz timestep driven by an accumulator in the
 * controller; [step] performs exactly one fixed step.
 */

/** Jar interior dimensions shared by physics, meshes and picking. */
object JarDims {
    /** Inner floor surface height (top of the thick glass base). */
    const val FLOOR_Y = 0.100f

    /** Inner belly radius. */
    const val BELLY_R = 0.415f

    /** Height where the shoulder starts narrowing. */
    const val SHOULDER_Y = 0.80f

    /** Height where the shoulder reaches neck radius. */
    const val NECK_Y = 0.98f

    /** Inner neck radius. */
    const val NECK_R = 0.265f

    /** Rim top height. */
    const val RIM_Y = 1.075f

    /** Ceiling for slips while the lid is closed. */
    const val LID_CEIL_Y = 1.00f

    /** Outer belly radius (for shards / picking). */
    const val OUTER_R = 0.468f

    /** Outer neck radius including threads. */
    const val OUTER_NECK_R = 0.318f

    /** Allowed centre radius at height [y] before wall margin is applied. */
    fun maxRadiusAt(y: Float): Float {
        val t = smoothstep(SHOULDER_Y, NECK_Y, y)
        return BELLY_R + (NECK_R - BELLY_R) * t
    }

    /** Outer jar radius at height [y] (approximate, for shard placement). */
    fun outerRadiusAt(y: Float): Float {
        val t = smoothstep(0.86f, 1.0f, y)
        return OUTER_R + (OUTER_NECK_R - OUTER_R) * t
    }
}

/** One paper slip body. */
class SlipBody(val noteId: Long) {
    var position: Float3 = Float3.ZERO
    var velocity: Float3 = Float3.ZERO
    var orientation: Quat = Quat.IDENTITY
    var angularVelocity: Float3 = Float3.ZERO
    var sleeping: Boolean = true
    var sleepTimer: Float = 0f

    /** True once the slip flew out of the mouth (or after the jar broke). */
    var escaped: Boolean = false

    /** True while the extraction animation owns this body; physics skips it. */
    var extracting: Boolean = false

    /** Visual variant (paper texture / bend) chosen deterministically from the id. */
    val variant: Int = ((noteId * 2654435761L) ushr 16).toInt().mod(4)

    val halfExtents: Float3 = Float3(0.135f, 0.006f, 0.085f)

    /** Bounding-sphere radius for slip-vs-slip contacts. */
    val radius: Float = 0.115f

    fun supportY(): Float = orientation.supportY(halfExtents)

    fun wake() {
        sleeping = false
        sleepTimer = 0f
    }
}

/**
 * The slip simulation. Owns bodies, containment, contacts and sleeping.
 * Collision strength is reported through [maxImpulse] after each [step];
 * the controller turns that into feedback events.
 */
class PhysicsWorld {
    val bodies: MutableList<SlipBody> = mutableListOf()

    /** Jar-local gravity, m/s^2. Updated from the sensor workstream. */
    var gravity: Float3 = Float3.EARTH_GRAVITY

    /** While true, slips are capped below the rim. */
    var lidClosed: Boolean = false

    /** False after the jar breaks: slips spill onto the ground plane. */
    var containmentEnabled: Boolean = true

    /** Strongest contact impulse seen during the last [step] (0 = quiet). */
    var maxImpulse: Float = 0f
        private set

    private val random = Random(20261222)

    fun bodyById(noteId: Long): SlipBody? = bodies.firstOrNull { it.noteId == noteId }

    fun addBody(body: SlipBody) {
        bodies.add(body)
    }

    fun removeBody(noteId: Long) {
        bodies.removeAll { it.noteId == noteId }
    }

    /** Places [body] into the resting pile at slot [index] (deterministic, sleeping). */
    fun placeInPile(body: SlipBody, index: Int) {
        val r = Random(9001 + index * 37)
        val perLayer = 7
        val layer = index / perLayer
        val angle = index * 2.39996f + r.nextFloat() * 0.6f
        val radial = 0.30f * sqrt(((index % perLayer) + 0.5f) / perLayer.toFloat())
        body.position = Float3(
            cos(angle) * radial,
            // v3: taller pile per note so the jar visibly fills with count
            // (7/layer x 0.026 => ~140 slips reach y~0.62, near the shoulder).
            JarDims.FLOOR_Y + 0.012f + layer * 0.026f + r.nextFloat() * 0.007f,
            sin(angle) * radial
        )
        val yaw = Quat.fromAxisAngle(Float3.UP, r.nextFloat() * TWO_PI)
        val tilt = Quat.fromAxisAngle(
            Float3(cos(angle), 0f, sin(angle)),
            (r.nextFloat() - 0.5f) * 0.22f
        )
        body.orientation = (yaw * tilt).normalized()
        body.velocity = Float3.ZERO
        body.angularVelocity = Float3.ZERO
        body.sleeping = true
        body.sleepTimer = 0f
        body.escaped = false
    }

    /** Spawns [body] falling through the mouth (new-note drop). */
    fun spawnFalling(body: SlipBody) {
        val r = Random((body.noteId * 7919L).toInt())
        // Spawn well above the rim so the add ritual reads clearly:
        // slip appears over the mouth, tumbles, drops through, settles.
        body.position = Float3(
            (r.nextFloat() - 0.5f) * 0.08f,
            JarDims.RIM_Y + 0.34f,
            (r.nextFloat() - 0.5f) * 0.08f
        )
        body.velocity = Float3(0f, -0.15f, 0f)
        val yaw = Quat.fromAxisAngle(Float3.UP, r.nextFloat() * TWO_PI)
        val tilt = Quat.fromAxisAngle(
            Float3(r.nextFloat() - 0.5f, 0f, r.nextFloat() - 0.5f).normalized(),
            0.5f + r.nextFloat() * 0.6f
        )
        body.orientation = (yaw * tilt).normalized()
        body.angularVelocity = Float3(
            (r.nextFloat() - 0.5f) * 4.5f,
            (r.nextFloat() - 0.5f) * 2.5f,
            (r.nextFloat() - 0.5f) * 4.5f
        )
        body.escaped = false
        body.wake()
    }

    /** Impulse burst applied to every slip (device shake). */
    fun shake(strength: Float) {
        for (body in bodies) {
            if (body.extracting) continue
            body.wake()
            body.velocity = body.velocity + Float3(
                (random.nextFloat() - 0.5f) * 3.2f * strength,
                (1.1f + random.nextFloat() * 1.6f) * strength,
                (random.nextFloat() - 0.5f) * 3.2f * strength
            )
            body.angularVelocity = body.angularVelocity + Float3(
                (random.nextFloat() - 0.5f) * 9f * strength,
                (random.nextFloat() - 0.5f) * 6f * strength,
                (random.nextFloat() - 0.5f) * 9f * strength
            )
        }
    }

    /** Outward burst used when the glass shatters. */
    fun spillImpulse() {
        for (body in bodies) {
            if (body.extracting) continue
            body.wake()
            body.escaped = true
            val radial = Float3(body.position.x, 0f, body.position.z)
            val dir = if (radial.lengthSquared() < 1e-6f) {
                Float3(cos(body.noteId.toFloat()), 0f, sin(body.noteId.toFloat()))
            } else {
                radial.normalized()
            }
            body.velocity = body.velocity + dir * (0.7f + random.nextFloat() * 1.1f) +
                Float3(0f, 0.4f + random.nextFloat() * 0.8f, 0f)
            body.angularVelocity = body.angularVelocity + Float3(
                (random.nextFloat() - 0.5f) * 7f,
                (random.nextFloat() - 0.5f) * 5f,
                (random.nextFloat() - 0.5f) * 7f
            )
        }
    }

    fun wakeAll() {
        for (body in bodies) body.wake()
    }

    /** One fixed physics step. [dt] is expected to be 1/120. */
    fun step(dt: Float) {
        maxImpulse = 0f
        integrate(dt)
        // Two contact iterations keep the pile stable without a full solver.
        repeat(2) {
            for (body in bodies) {
                if (body.extracting || body.sleeping) continue
                if (containmentEnabled && !body.escaped) {
                    collideJar(body)
                } else {
                    collideGround(body)
                }
            }
            collidePairs()
        }
        updateSleeping(dt)
    }

    private fun integrate(dt: Float) {
        val linearDamp = exp(-0.22f * dt)
        val angularDamp = exp(-0.55f * dt)
        for (body in bodies) {
            if (body.extracting || body.sleeping) continue
            body.velocity = (body.velocity + gravity * dt) * linearDamp
            body.velocity = body.velocity.clampLength(6f)
            body.position = body.position + body.velocity * dt
            body.angularVelocity = body.angularVelocity * angularDamp
            body.orientation = body.orientation.integrateAngularVelocity(body.angularVelocity, dt)
        }
    }

    private fun collideJar(body: SlipBody) {
        val support = body.supportY()
        var p = body.position
        var v = body.velocity

        // Cylindrical wall (radius narrows through the shoulder). The margin
        // uses the slip's true oriented radial extent (paper flexes a little,
        // hence the 0.82 factor) so corners stay inside the glass.
        val radialDist = p.radialLength()
        val radialDir = if (radialDist > 1e-6f) {
            Float3(p.x / radialDist, 0f, p.z / radialDist)
        } else {
            Float3(1f, 0f, 0f)
        }
        val radialSupport = body.orientation.supportAlong(radialDir, body.halfExtents)
        val limit = JarDims.maxRadiusAt(p.y) - radialSupport * 0.82f
        if (radialDist > limit && radialDist > 1e-6f) {
            val dir = radialDir
            p = Float3(dir.x * limit, p.y, dir.z * limit)
            val vr = v.dot(dir)
            if (vr > 0f) {
                v = v - dir * (vr * (1f + WALL_RESTITUTION))
                recordImpulse(vr)
                // Friction: bleed tangential + vertical speed, damp spin.
                val tangential = v - dir * v.dot(dir)
                v = dir * v.dot(dir) + tangential * 0.90f
                body.angularVelocity = body.angularVelocity * 0.85f
            }
        }

        // Floor.
        val floorY = JarDims.FLOOR_Y + support
        if (p.y < floorY) {
            p = Float3(p.x, floorY, p.z)
            if (v.y < 0f) {
                recordImpulse(-v.y)
                v = Float3(v.x * 0.78f, -v.y * FLOOR_RESTITUTION, v.z * 0.78f)
                if (abs(v.y) < 0.25f) v = Float3(v.x, 0f, v.z)
                body.angularVelocity = body.angularVelocity * 0.78f
            }
            alignFlat(body, 7f)
        }

        // Lid ceiling / mouth exit.
        if (lidClosed) {
            val ceilY = JarDims.LID_CEIL_Y - support
            if (p.y > ceilY) {
                p = Float3(p.x, ceilY, p.z)
                if (v.y > 0f) {
                    recordImpulse(v.y)
                    v = Float3(v.x, -v.y * 0.2f, v.z)
                }
            }
        } else if (p.y > JarDims.RIM_Y) {
            if (radialDist < 0.20f && v.y > 0f) {
                body.escaped = true
            } else {
                p = Float3(p.x, JarDims.RIM_Y, p.z)
                if (v.y > 0f) v = Float3(v.x, 0f, v.z)
            }
        }

        body.position = p
        body.velocity = v
    }

    private fun collideGround(body: SlipBody) {
        val support = body.supportY()
        var p = body.position
        var v = body.velocity
        if (p.y < support) {
            p = Float3(p.x, support, p.z)
            if (v.y < 0f) {
                recordImpulse(-v.y)
                v = Float3(v.x * 0.80f, -v.y * 0.22f, v.z * 0.80f)
                if (abs(v.y) < 0.3f) v = Float3(v.x, 0f, v.z)
                body.angularVelocity = body.angularVelocity * 0.75f
            }
            alignFlat(body, 7f)
        }
        // Keep spilled slips near the jar base disc.
        val radialDist = p.radialLength()
        if (radialDist > 1.45f && radialDist > 1e-6f) {
            val dir = Float3(p.x / radialDist, 0f, p.z / radialDist)
            p = Float3(dir.x * 1.45f, p.y, dir.z * 1.45f)
            val vr = v.dot(dir)
            if (vr > 0f) v = v - dir * vr
        }
        body.position = p
        body.velocity = v
    }

    private fun collidePairs() {
        val count = bodies.size
        for (i in 0 until count) {
            val a = bodies[i]
            if (a.extracting) continue
            for (j in i + 1 until count) {
                val b = bodies[j]
                if (b.extracting) continue
                if (a.sleeping && b.sleeping) continue
                val delta = b.position - a.position
                val minDist = a.radius + b.radius
                val distSq = delta.lengthSquared()
                if (distSq >= minDist * minDist || distSq < 1e-10f) continue
                val dist = sqrt(distSq)
                val normal = delta * (1f / dist)
                val overlap = minDist - dist

                // Positional correction (sleeping bodies act immovable).
                val correction = overlap * 0.65f
                when {
                    a.sleeping -> b.position = b.position + normal * correction
                    b.sleeping -> a.position = a.position - normal * correction
                    else -> {
                        a.position = a.position - normal * (correction * 0.5f)
                        b.position = b.position + normal * (correction * 0.5f)
                    }
                }

                val relVel = b.velocity - a.velocity
                val vn = relVel.dot(normal)
                if (vn < 0f) {
                    val impulse = -vn * (1f + PAIR_RESTITUTION) * 0.5f
                    recordImpulse(impulse * 2f)
                    if (impulse > WAKE_IMPULSE) {
                        a.wake()
                        b.wake()
                    }
                    if (!a.sleeping) a.velocity = a.velocity - normal * impulse
                    if (!b.sleeping) b.velocity = b.velocity + normal * impulse
                    // Tangential friction.
                    val tangentVel = relVel - normal * vn
                    val friction = tangentVel * 0.18f
                    if (!a.sleeping) a.velocity = a.velocity + friction * 0.5f
                    if (!b.sleeping) b.velocity = b.velocity - friction * 0.5f
                    a.angularVelocity = a.angularVelocity * 0.94f
                    b.angularVelocity = b.angularVelocity * 0.94f
                }
            }
        }
    }

    /** Gently rotates a resting slip flat (paper normal toward world Y), keeping its yaw. */
    private fun alignFlat(body: SlipBody, rate: Float) {
        val normal = body.orientation.rotate(Float3.UP)
        if (abs(normal.y) > 0.985f) return
        val yaw = body.orientation.yaw()
        val flat = if (normal.y >= 0f) {
            Quat.fromAxisAngle(Float3.UP, -yaw)
        } else {
            Quat.fromAxisAngle(Float3.UP, -yaw) * Quat.fromAxisAngle(Float3(1f, 0f, 0f), kotlin.math.PI.toFloat())
        }
        val t = (rate * FIXED_DT).clamp(0f, 1f)
        body.orientation = body.orientation.slerp(flat.normalized(), t)
    }

    private fun updateSleeping(dt: Float) {
        for (body in bodies) {
            if (body.extracting || body.sleeping) continue
            val speedSq = body.velocity.lengthSquared()
            val angSq = body.angularVelocity.lengthSquared()
            if (speedSq < SLEEP_SPEED_SQ && angSq < SLEEP_ANG_SQ) {
                body.sleepTimer += dt
                if (body.sleepTimer > SLEEP_DELAY) {
                    body.sleeping = true
                    body.velocity = Float3.ZERO
                    body.angularVelocity = Float3.ZERO
                }
            } else {
                body.sleepTimer = 0f
            }
        }
    }

    private fun recordImpulse(value: Float) {
        if (value > maxImpulse) maxImpulse = value
    }

    companion object {
        const val FIXED_DT = 1f / 120f
        private const val WALL_RESTITUTION = 0.25f
        private const val FLOOR_RESTITUTION = 0.20f
        private const val PAIR_RESTITUTION = 0.08f
        private const val WAKE_IMPULSE = 0.16f
        private const val SLEEP_SPEED_SQ = 0.0009f
        private const val SLEEP_ANG_SQ = 0.0064f
        private const val SLEEP_DELAY = 0.4f
    }
}

/** Accumulates frame time and runs fixed physics steps. */
class PhysicsStepper(private val world: PhysicsWorld) {
    private var accumulator: Float = 0f

    /** Returns the strongest impulse seen across the steps run for this frame. */
    fun advance(frameDt: Float): Float {
        accumulator += frameDt.clamp(0f, 0.05f)
        var strongest = 0f
        var steps = 0
        while (accumulator >= PhysicsWorld.FIXED_DT && steps < 6) {
            world.step(PhysicsWorld.FIXED_DT)
            if (world.maxImpulse > strongest) strongest = world.maxImpulse
            accumulator -= PhysicsWorld.FIXED_DT
            steps++
        }
        if (steps == 6) accumulator = 0f
        return strongest
    }
}
