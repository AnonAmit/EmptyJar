package com.anonamit.emptyjar.jar3d.mesh

import com.anonamit.emptyjar.jar3d.Float3
import com.anonamit.emptyjar.jar3d.math.Quat
import com.anonamit.emptyjar.jar3d.math.TWO_PI
import com.anonamit.emptyjar.jar3d.math.clamp
import com.anonamit.emptyjar.jar3d.math.cross
import com.anonamit.emptyjar.jar3d.math.lengthSquared
import com.anonamit.emptyjar.jar3d.math.minus
import com.anonamit.emptyjar.jar3d.math.normalized
import com.anonamit.emptyjar.jar3d.math.plus
import com.anonamit.emptyjar.jar3d.math.smoothstep
import com.anonamit.emptyjar.jar3d.math.times
import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.IndexBuffer
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.VertexBuffer
import io.github.sceneview.node.Node
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural geometry for the jar scene: lathe-turned glass jar with screw
 * threads, a knurled metal lid, bent paper slips, a ground disc, dust-mote
 * quads and glass shards. Everything is generated in code — no model files.
 *
 * Vertex layout is interleaved: position (3f), tangents quaternion (4f), uv (2f).
 */

/** Raw geometry before upload to Filament. */
class GeometryData(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val indices: IntArray
) {
    val vertexCount: Int get() = positions.size / 3

    /** Interleaved position+tangents+uv buffer contents (9 floats per vertex). */
    fun interleaved(): FloatArray {
        val tangents = computeTangents()
        val out = FloatArray(vertexCount * 9)
        for (i in 0 until vertexCount) {
            val p = i * 3
            val o = i * 9
            out[o] = positions[p]
            out[o + 1] = positions[p + 1]
            out[o + 2] = positions[p + 2]
            val normal = Float3(normals[p], normals[p + 1], normals[p + 2])
            val tangent = Float3(tangents[p], tangents[p + 1], tangents[p + 2])
            val quat = Quat.fromNormalAndTangent(normal, tangent)
            out[o + 3] = quat.x
            out[o + 4] = quat.y
            out[o + 5] = quat.z
            out[o + 6] = quat.w
            out[o + 7] = uvs[i * 2]
            out[o + 8] = uvs[i * 2 + 1]
        }
        return out
    }

    /** Per-vertex U-direction tangents accumulated from triangles in one pass. */
    private fun computeTangents(): FloatArray {
        val tangents = FloatArray(vertexCount * 3)
        var t = 0
        while (t + 2 < indices.size) {
            val a = indices[t]
            val b = indices[t + 1]
            val c = indices[t + 2]
            val pa = vertexPos(a)
            val pb = vertexPos(b)
            val pc = vertexPos(c)
            val uva = vertexUv(a)
            val uvb = vertexUv(b)
            val uvc = vertexUv(c)
            val e1 = pb - pa
            val e2 = pc - pa
            val du1 = uvb.first - uva.first
            val dv1 = uvb.second - uva.second
            val du2 = uvc.first - uva.first
            val dv2 = uvc.second - uva.second
            val det = du1 * dv2 - du2 * dv1
            if (abs(det) > 1e-8f) {
                val tangent = (e1 * dv2 - e2 * dv1) * (1f / det)
                for (v in intArrayOf(a, b, c)) {
                    tangents[v * 3] += tangent.x
                    tangents[v * 3 + 1] += tangent.y
                    tangents[v * 3 + 2] += tangent.z
                }
            }
            t += 3
        }
        return tangents
    }

    private fun vertexPos(i: Int): Float3 =
        Float3(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2])

    private fun vertexUv(i: Int): Pair<Float, Float> = Pair(uvs[i * 2], uvs[i * 2 + 1])

    fun boundingBox(): Box {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var maxZ = -Float.MAX_VALUE
        var i = 0
        while (i < positions.size) {
            minX = minOf(minX, positions[i])
            maxX = maxOf(maxX, positions[i])
            minY = minOf(minY, positions[i + 1])
            maxY = maxOf(maxY, positions[i + 1])
            minZ = minOf(minZ, positions[i + 2])
            maxZ = maxOf(maxZ, positions[i + 2])
            i += 3
        }
        return Box(
            (minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (minZ + maxZ) * 0.5f,
            max((maxX - minX) * 0.5f, 0.001f),
            max((maxY - minY) * 0.5f, 0.001f),
            max((maxZ - minZ) * 0.5f, 0.001f)
        )
    }
}

/** A Filament vertex/index buffer pair with its bounding box. */
class FilamentGeometry(
    val vertexBuffer: VertexBuffer,
    val indexBuffer: IndexBuffer,
    val boundingBox: Box,
    val vertexCount: Int
) {
    fun destroy(engine: Engine) {
        engine.destroyVertexBuffer(vertexBuffer)
        engine.destroyIndexBuffer(indexBuffer)
    }
}

private fun floatBuffer(data: FloatArray): ByteBuffer {
    val buffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
    buffer.asFloatBuffer().put(data)
    buffer.rewind()
    return buffer
}

private fun intBuffer(data: IntArray): ByteBuffer {
    val buffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
    buffer.asIntBuffer().put(data)
    buffer.rewind()
    return buffer
}

fun createFilamentGeometry(engine: Engine, data: GeometryData): FilamentGeometry {
    val vertexBuffer = VertexBuffer.Builder()
        .vertexCount(data.vertexCount)
        .bufferCount(1)
        .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 36)
        .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, 36)
        .attribute(VertexBuffer.VertexAttribute.UV0, 0, VertexBuffer.AttributeType.FLOAT2, 28, 36)
        .build(engine)
    vertexBuffer.setBufferAt(engine, 0, floatBuffer(data.interleaved()))

    val indexBuffer = IndexBuffer.Builder()
        .indexCount(data.indices.size)
        .bufferType(IndexBuffer.Builder.IndexType.UINT)
        .build(engine)
    indexBuffer.setBuffer(engine, intBuffer(data.indices))

    return FilamentGeometry(vertexBuffer, indexBuffer, data.boundingBox(), data.vertexCount)
}

/** Re-uploads vertex data into an existing buffer (used by the unfolding slip). */
fun updateFilamentGeometry(engine: Engine, geometry: FilamentGeometry, data: GeometryData) {
    if (data.vertexCount != geometry.vertexCount) return
    geometry.vertexBuffer.setBufferAt(engine, 0, floatBuffer(data.interleaved()))
}

/** Creates a SceneView node carrying one procedural renderable. */
fun createMeshNode(
    engine: Engine,
    geometry: FilamentGeometry,
    materialInstance: MaterialInstance,
    castShadows: Boolean,
    receiveShadows: Boolean
): Node {
    val node = Node(engine)
    RenderableManager.Builder(1)
        .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, geometry.vertexBuffer, geometry.indexBuffer)
        .material(0, materialInstance)
        .boundingBox(geometry.boundingBox)
        .castShadows(castShadows)
        .receiveShadows(receiveShadows)
        .culling(true)
        .build(engine, node.entity)
    return node
}

/** Destroys a node's renderable and entity. The node must already be out of the scene list. */
fun destroyMeshNode(engine: Engine, node: Node) {
    engine.renderableManager.destroy(node.entity)
    com.google.android.filament.EntityManager.get().destroy(node.entity)
}

// ---------------------------------------------------------------------------
// Lathe (revolved profile) geometry
// ---------------------------------------------------------------------------

private data class ProfilePoint(val radius: Float, val y: Float)

/** Catmull-Rom smoothing of a lathe profile, sampled into [samples] points. */
private fun smoothProfile(control: List<ProfilePoint>, samples: Int): List<ProfilePoint> {
    if (control.size < 3) return control
    val out = ArrayList<ProfilePoint>(samples)
    val segments = control.size - 1
    for (s in 0 until samples) {
        val t = s.toFloat() / (samples - 1).toFloat() * segments
        val i = minOf(t.toInt(), segments - 1)
        val local = t - i
        val p0 = control[maxOf(i - 1, 0)]
        val p1 = control[i]
        val p2 = control[i + 1]
        val p3 = control[minOf(i + 2, control.size - 1)]
        out.add(
            ProfilePoint(
                catmull(p0.radius, p1.radius, p2.radius, p3.radius, local).coerceAtLeast(0f),
                catmull(p0.y, p1.y, p2.y, p3.y, local)
            )
        )
    }
    return out
}

private fun catmull(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val t2 = t * t
    val t3 = t2 * t
    return 0.5f * (
        2f * p1 +
            (-p0 + p2) * t +
            (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
            (-p0 + 3f * p1 - 3f * p2 + p3) * t3
        )
}

/**
 * Revolves [controlProfile] around the Y axis.
 * [radiusModifier] may displace the radius per (theta, y) — used for screw
 * threads on the jar neck and knurling on the lid skirt. [vScale] maps
 * profile Y to V coordinates.
 */
fun latheGeometry(
    controlProfile: List<Pair<Float, Float>>,
    segments: Int,
    profileSamples: Int,
    vScale: Float,
    radiusModifier: (theta: Float, y: Float, radius: Float) -> Float = { _, _, r -> r }
): GeometryData {
    val profile = smoothProfile(controlProfile.map { ProfilePoint(it.first, it.second) }, profileSamples)
    val rows = profile.size
    val cols = segments + 1
    val positions = FloatArray(rows * cols * 3)
    val normals = FloatArray(rows * cols * 3)
    val uvs = FloatArray(rows * cols * 2)

    fun posAt(row: Int, col: Int): Float3 {
        val p = profile[row]
        val theta = (col % segments).toFloat() / segments.toFloat() * TWO_PI
        val r = radiusModifier(theta, p.y, p.radius)
        return Float3(cos(theta) * r, p.y, sin(theta) * r)
    }

    for (row in 0 until rows) {
        for (col in 0 until cols) {
            val idx = row * cols + col
            val pos = posAt(row, col)
            positions[idx * 3] = pos.x
            positions[idx * 3 + 1] = pos.y
            positions[idx * 3 + 2] = pos.z
            uvs[idx * 2] = col.toFloat() / segments.toFloat()
            uvs[idx * 2 + 1] = (profile[row].y * vScale).clamp(0f, 1f)

            // Central-difference normal: cross(profileDir, thetaDir) points
            // away from the glass solid on both the outer and inner walls.
            val rowPrev = maxOf(row - 1, 0)
            val rowNext = minOf(row + 1, rows - 1)
            val colPrev = col - 1
            val colNext = col + 1
            val profileDir = posAt(rowNext, col) - posAt(rowPrev, col)
            val thetaDir = posAt(row, colNext) - posAt(row, colPrev)
            var n = profileDir.cross(thetaDir)
            if (n.lengthSquared() < 1e-10f) {
                n = Float3(pos.x, 0f, pos.z)
                if (n.lengthSquared() < 1e-10f) n = Float3.UP
            }
            n = n.normalized()
            normals[idx * 3] = n.x
            normals[idx * 3 + 1] = n.y
            normals[idx * 3 + 2] = n.z
        }
    }

    val indices = IntArray((rows - 1) * segments * 6)
    var w = 0
    for (row in 0 until rows - 1) {
        for (col in 0 until segments) {
            val a = row * cols + col
            val b = row * cols + col + 1
            val c = (row + 1) * cols + col + 1
            val d = (row + 1) * cols + col
            indices[w++] = a
            indices[w++] = d
            indices[w++] = b
            indices[w++] = b
            indices[w++] = d
            indices[w++] = c
        }
    }
    return GeometryData(positions, normals, uvs, indices)
}

/** The glass jar: thick base, curved walls, shoulder, rim and screw threads. */
fun jarGeometry(segments: Int): GeometryData {
    val profile = listOf(
        0.000f to 0.000f,
        0.200f to 0.000f,
        0.320f to 0.004f,
        0.400f to 0.020f,
        0.445f to 0.060f,
        0.462f to 0.140f,
        0.468f to 0.300f,
        0.468f to 0.500f,
        0.460f to 0.660f,
        0.440f to 0.780f,
        0.405f to 0.870f,
        0.355f to 0.940f,
        0.318f to 0.985f,
        0.310f to 1.020f,
        0.310f to 1.050f,
        0.315f to 1.065f,
        0.300f to 1.075f,
        0.272f to 1.075f,
        0.265f to 1.050f,
        0.265f to 1.000f,
        0.280f to 0.950f,
        0.320f to 0.885f,
        0.365f to 0.810f,
        0.400f to 0.700f,
        0.415f to 0.550f,
        0.418f to 0.380f,
        0.412f to 0.220f,
        0.395f to 0.130f,
        0.350f to 0.095f,
        0.200f to 0.085f,
        0.000f to 0.085f
    )
    return latheGeometry(profile, segments, profileSamples = 120, vScale = 1f / 1.075f) { theta, y, r ->
        // Helical screw thread on the outer neck band.
        if (y in 0.982f..1.052f && r > 0.29f) {
            val band = smoothstep(0.982f, 0.995f, y) * (1f - smoothstep(1.040f, 1.052f, y))
            val phase = theta / TWO_PI + (y - 0.982f) / 0.070f * 2.2f
            val ridge = (0.5f + 0.5f * sin(phase * TWO_PI)).pow(1.6f)
            r + ridge * 0.0075f * band
        } else {
            r
        }
    }
}

/** The screw lid: domed top, knurled skirt, hollow underside. Local origin at lid centre. */
fun lidGeometry(segments: Int): GeometryData {
    val profile = listOf(
        0.000f to 0.055f,
        0.120f to 0.058f,
        0.240f to 0.055f,
        0.310f to 0.045f,
        0.340f to 0.030f,
        0.350f to 0.010f,
        0.350f to -0.035f,
        0.342f to -0.045f,
        0.325f to -0.045f,
        0.325f to 0.000f,
        0.300f to 0.020f,
        0.000f to 0.022f
    )
    return latheGeometry(profile, segments, profileSamples = 48, vScale = 1f) { theta, y, r ->
        // Knurling on the skirt.
        if (y in -0.038f..0.012f && r > 0.34f) {
            r + sin(theta * 72f) * 0.0022f
        } else {
            r
        }
    }
}

// ---------------------------------------------------------------------------
// Paper slip (bent quad, double-sided)
// ---------------------------------------------------------------------------

const val SLIP_WIDTH = 0.27f
const val SLIP_HEIGHT = 0.17f

/**
 * A bent paper slip: 3x2 segment grid curled by [curl] (0 = flat, 1 = resting
 * curl) with a slight [twist]. Built double-sided so it reads from any angle.
 * Local space: X = width, Z = height, +Y = paper normal.
 */
fun slipGeometry(curl: Float, twist: Float): GeometryData {
    val cols = 4
    val rows = 3
    val frontVerts = cols * rows
    val positions = FloatArray(frontVerts * 2 * 3)
    val normals = FloatArray(frontVerts * 2 * 3)
    val uvs = FloatArray(frontVerts * 2 * 2)

    fun bendY(x: Float, z: Float): Float {
        val nx = x / (SLIP_WIDTH * 0.5f)
        val nz = z / (SLIP_HEIGHT * 0.5f)
        val arch = (1f - nx * nx) * 0.020f
        val edgeLift = (nz * nz) * 0.006f
        val twistLift = nx * nz * 0.008f * twist
        return (arch + edgeLift + twistLift) * curl
    }

    fun fillVertex(index: Int, col: Int, row: Int, back: Boolean) {
        val x = -SLIP_WIDTH * 0.5f + SLIP_WIDTH * col.toFloat() / (cols - 1).toFloat()
        val z = -SLIP_HEIGHT * 0.5f + SLIP_HEIGHT * row.toFloat() / (rows - 1).toFloat()
        val y = bendY(x, z) + if (back) -0.0016f else 0f
        positions[index * 3] = x
        positions[index * 3 + 1] = y
        positions[index * 3 + 2] = z
        uvs[index * 2] = col.toFloat() / (cols - 1).toFloat()
        uvs[index * 2 + 1] = row.toFloat() / (rows - 1).toFloat()

        val e = 0.01f
        val dx = (bendY(x + e, z) - bendY(x - e, z)) / (2f * e)
        val dz = (bendY(x, z + e) - bendY(x, z - e)) / (2f * e)
        var n = Float3(-dx, 1f, -dz).normalized()
        if (back) n = n * -1f
        normals[index * 3] = n.x
        normals[index * 3 + 1] = n.y
        normals[index * 3 + 2] = n.z
    }

    for (row in 0 until rows) {
        for (col in 0 until cols) {
            fillVertex(row * cols + col, col, row, back = false)
            fillVertex(frontVerts + row * cols + col, col, row, back = true)
        }
    }

    val quadCount = (cols - 1) * (rows - 1)
    val indices = IntArray(quadCount * 12)
    var w = 0
    for (row in 0 until rows - 1) {
        for (col in 0 until cols - 1) {
            val a = row * cols + col
            val b = a + 1
            val c = a + cols + 1
            val d = a + cols
            // Front (+Y normal): CCW seen from above.
            indices[w++] = a
            indices[w++] = d
            indices[w++] = b
            indices[w++] = b
            indices[w++] = d
            indices[w++] = c
            // Back: reversed winding.
            val ba = frontVerts + a
            val bb = frontVerts + b
            val bc = frontVerts + c
            val bd = frontVerts + d
            indices[w++] = ba
            indices[w++] = bb
            indices[w++] = bd
            indices[w++] = bb
            indices[w++] = bc
            indices[w++] = bd
        }
    }
    return GeometryData(positions, normals, uvs, indices)
}

// ---------------------------------------------------------------------------
// Ground disc, mote quad, shard
// ---------------------------------------------------------------------------

/** Flat ground disc with planar UVs (radial-gradient shadow texture). */
fun groundGeometry(radius: Float, segments: Int = 48): GeometryData {
    val vertexCount = segments + 2
    val positions = FloatArray(vertexCount * 3)
    val normals = FloatArray(vertexCount * 3)
    val uvs = FloatArray(vertexCount * 2)
    // Centre vertex.
    positions[0] = 0f
    positions[1] = 0f
    positions[2] = 0f
    normals[1] = 1f
    uvs[0] = 0.5f
    uvs[1] = 0.5f
    for (i in 0..segments) {
        val theta = i.toFloat() / segments.toFloat() * TWO_PI
        val idx = i + 1
        val x = cos(theta) * radius
        val z = sin(theta) * radius
        positions[idx * 3] = x
        positions[idx * 3 + 1] = 0f
        positions[idx * 3 + 2] = z
        normals[idx * 3 + 1] = 1f
        uvs[idx * 2] = 0.5f + x / (radius * 2f)
        uvs[idx * 2 + 1] = 0.5f + z / (radius * 2f)
    }
    val indices = IntArray(segments * 3)
    var w = 0
    for (i in 0 until segments) {
        indices[w++] = 0
        indices[w++] = i + 2
        indices[w++] = i + 1
    }
    return GeometryData(positions, normals, uvs, indices)
}

/** Small camera-facing quad for dust motes (billboarded by the controller). */
fun quadGeometry(size: Float): GeometryData {
    val h = size * 0.5f
    val positions = floatArrayOf(
        -h, -h, 0f,
        h, -h, 0f,
        h, h, 0f,
        -h, h, 0f
    )
    val normals = floatArrayOf(
        0f, 0f, 1f,
        0f, 0f, 1f,
        0f, 0f, 1f,
        0f, 0f, 1f
    )
    val uvs = floatArrayOf(0f, 1f, 1f, 1f, 1f, 0f, 0f, 0f)
    val indices = intArrayOf(0, 1, 2, 0, 2, 3)
    return GeometryData(positions, normals, uvs, indices)
}

/** A curved triangular glass shard (double-sided), sized around [size]. */
fun shardGeometry(size: Float, bend: Float): GeometryData {
    // Triangle corners + raised centre, fanned into 3 triangles per side.
    val corners = listOf(
        Float3(-0.5f, 0f, -0.35f),
        Float3(0.55f, 0f, -0.25f),
        Float3(0.05f, 0f, 0.55f)
    )
    val centre = Float3(0.03f, bend, 0.0f)
    val front = corners + centre
    val positions = FloatArray(8 * 3)
    val normals = FloatArray(8 * 3)
    val uvs = FloatArray(8 * 2)
    for (i in 0 until 4) {
        val p = front[i] * size
        positions[i * 3] = p.x
        positions[i * 3 + 1] = p.y
        positions[i * 3 + 2] = p.z
        normals[i * 3 + 1] = 1f
        uvs[i * 2] = 0.5f + front[i].x
        uvs[i * 2 + 1] = 0.5f + front[i].z
        val bi = i + 4
        positions[bi * 3] = p.x
        positions[bi * 3 + 1] = p.y - 0.002f
        positions[bi * 3 + 2] = p.z
        normals[bi * 3 + 1] = -1f
        uvs[bi * 2] = uvs[i * 2]
        uvs[bi * 2 + 1] = uvs[i * 2 + 1]
    }
    val indices = intArrayOf(
        0, 3, 1, 1, 3, 2, 2, 3, 0,
        4, 5, 7, 5, 6, 7, 6, 4, 7
    )
    return GeometryData(positions, normals, uvs, indices)
}

/** Radius helper kept here so shard placement matches the lathe profile. */
fun jarOuterRadius(y: Float): Float {
    val t = smoothstep(0.86f, 1.0f, y)
    val belly = 0.468f
    val neck = 0.318f
    val base = belly + (neck - belly) * t
    return if (y < 0.14f) base - (0.14f - y) * 0.25f else base
}

fun sqrtSafe(value: Float): Float = sqrt(max(value, 0f))
