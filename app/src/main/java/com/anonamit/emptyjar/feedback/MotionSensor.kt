package com.anonamit.emptyjar.feedback

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.anonamit.emptyjar.jar3d.Float3
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.sqrt

/**
 * Live motion state for the jar.
 *
 * [gravity] is the gravity vector in jar-local space, in m/s² (see the
 * axis mapping in [MotionSensorEngine]). [shakeEvents] emits once per
 * detected shake (700 ms cooldown); the jar engine wires it to
 * `JarFeedbackSink.onShake()`.
 */
class MotionState(
    val gravity: StateFlow<Float3>,
    val shakeEvents: SharedFlow<Unit>
)

/**
 * Remembers a [MotionState] backed by the accelerometer + gyroscope.
 * Sensors are registered while the composition is present and the
 * lifecycle is at least RESUMED, and unregistered on pause/dispose.
 * On a device without an accelerometer, gravity simply stays at
 * (0, -9.8, 0) and no shake events fire.
 */
@Composable
fun rememberMotionState(): MotionState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val engine = remember { MotionSensorEngine(context.applicationContext) }

    DisposableEffect(engine, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> engine.register()
                Lifecycle.Event.ON_PAUSE -> engine.unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            engine.register()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            engine.unregister()
        }
    }

    return remember(engine) { MotionState(engine.gravity, engine.shakeEvents) }
}

/**
 * Accelerometer + gyroscope complementary filter producing the gravity
 * vector in jar-local space.
 *
 * ## Axis mapping
 *
 * Android device axes (natural/portrait orientation): +X to the right
 * along the screen width, +Y up along the screen height, +Z out of the
 * screen toward the user. The jar sits upright on the screen, so
 * jar-local axes are defined to match the screen: +X right, +Y up
 * (the jar's axis), +Z toward the viewer (front of the jar). For
 * non-portrait display rotations the vector is remapped into screen
 * coordinates (see [remapToScreen]).
 *
 * An accelerometer reports proper acceleration, i.e. `-g` at rest, so
 * jar gravity is the negation of the (filtered) accelerometer reading:
 *
 * - Phone upright: accel ≈ (0, +9.81, 0) → gravity (0, -9.81, 0):
 *   slips pile at the bottom. ✔
 * - Tilt the phone left (left edge drops): gravity gains a -X
 *   component: slips slide left. ✔
 * - Tilt the top of the phone away from you: gravity gains a -Z
 *   component (the front of the jar is raised): slips slide toward
 *   the back glass. Tilt the top toward you and they slide to the
 *   front (+Z). ✔
 *
 * ## Fusion
 *
 * The gyroscope predicts how the (world-fixed) gravity vector rotates
 * inside the device frame between accelerometer samples
 * (`dg/dt = -ω × g`, small-angle integration, renormalised to
 * 9.81 m/s²); each accelerometer sample then corrects the prediction
 * with a low-pass blend (alpha = 0.15). Without a gyroscope this
 * degrades gracefully to a plain low-pass of the accelerometer.
 *
 * ## Shake
 *
 * Linear acceleration (accelerometer minus its gravity component)
 * with magnitude above 12 m/s² counts as a shake, rate-limited to one
 * event per 700 ms.
 */
internal class MotionSensorEngine(private val context: Context) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val _gravity = MutableStateFlow(Float3(0f, -9.8f, 0f))
    val gravity: StateFlow<Float3> = _gravity

    private val _shakeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val shakeEvents: SharedFlow<Unit> = _shakeEvents

    // Gravity estimate in *device* axes (jar gravity = -proper accel).
    private var estX = 0f
    private var estY = -GRAVITY_MS2
    private var estZ = 0f
    private var hasEstimate = false

    private var lastGyroTimestampNs = 0L
    private var lastShakeAtMs = 0L
    private var lastEmitted = Float3(0f, -9.8f, 0f)
    private var registered = false

    fun register() {
        if (registered) return
        val manager = sensorManager ?: return
        val accel = accelerometer ?: return // No accelerometer: gravity stays (0,-9.8,0).
        manager.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME)
        gyroscope?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        lastGyroTimestampNs = 0L
        registered = true
    }

    fun unregister() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> onGyroscope(event)
            Sensor.TYPE_ACCELEROMETER -> onAccelerometer(event)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun onGyroscope(event: SensorEvent) {
        if (!hasEstimate) return
        val last = lastGyroTimestampNs
        lastGyroTimestampNs = event.timestamp
        if (last == 0L) return
        val dt = ((event.timestamp - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
        if (dt <= 0f) return

        val wx = event.values[0]
        val wy = event.values[1]
        val wz = event.values[2]
        // d(g)/dt in the rotating device frame is -ω × g.
        val cx = wy * estZ - wz * estY
        val cy = wz * estX - wx * estZ
        val cz = wx * estY - wy * estX
        estX -= cx * dt
        estY -= cy * dt
        estZ -= cz * dt
        // Keep the prediction on the gravity sphere; magnitude comes
        // from the accelerometer blend, direction from the gyro.
        val mag = sqrt(estX * estX + estY * estY + estZ * estZ)
        if (mag > 0.1f) {
            val scale = GRAVITY_MS2 / mag
            estX *= scale
            estY *= scale
            estZ *= scale
        }
    }

    private fun onAccelerometer(event: SensorEvent) {
        val ax = event.values[0]
        val ay = event.values[1]
        val az = event.values[2]

        // Measured jar gravity in device axes.
        val gx = -ax
        val gy = -ay
        val gz = -az
        if (!hasEstimate) {
            estX = gx
            estY = gy
            estZ = gz
            hasEstimate = true
        } else {
            estX += ALPHA * (gx - estX)
            estY += ALPHA * (gy - estY)
            estZ += ALPHA * (gz - estZ)
        }

        detectShake(ax, ay, az)
        emitGravity()
    }

    private fun detectShake(ax: Float, ay: Float, az: Float) {
        // Linear acceleration = proper accel minus its gravity part
        // (gravity part of proper accel is -est).
        val lx = ax + estX
        val ly = ay + estY
        val lz = az + estZ
        val magnitude = sqrt(lx * lx + ly * ly + lz * lz)
        if (magnitude <= SHAKE_THRESHOLD_MS2) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastShakeAtMs < SHAKE_COOLDOWN_MS) return
        lastShakeAtMs = now
        _shakeEvents.tryEmit(Unit)
    }

    private fun emitGravity() {
        val mapped = remapToScreen(estX, estY, estZ)
        val dx = mapped.x - lastEmitted.x
        val dy = mapped.y - lastEmitted.y
        val dz = mapped.z - lastEmitted.z
        // Deadband so a resting phone doesn't spam collectors.
        if (dx * dx + dy * dy + dz * dz < EMIT_DEADBAND_SQ) return
        lastEmitted = mapped
        _gravity.value = mapped
    }

    /** Device axes → screen axes for the current display rotation. */
    private fun remapToScreen(x: Float, y: Float, z: Float): Float3 =
        when (displayRotation()) {
            Surface.ROTATION_90 -> Float3(-y, x, z)
            Surface.ROTATION_180 -> Float3(-x, -y, z)
            Surface.ROTATION_270 -> Float3(y, -x, z)
            else -> Float3(x, y, z) // ROTATION_0
        }

    private fun displayRotation(): Int = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // The application context is not associated with a display, so
            // getDisplay() can throw; fall back to the window manager.
            context.display?.rotation ?: windowManagerRotation()
        } else {
            windowManagerRotation()
        }
    } catch (e: Exception) {
        windowManagerRotation()
    }

    @Suppress("DEPRECATION")
    private fun windowManagerRotation(): Int = try {
        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    } catch (e: Exception) {
        Surface.ROTATION_0
    }

    private companion object {
        const val GRAVITY_MS2 = 9.81f
        const val ALPHA = 0.15f
        const val SHAKE_THRESHOLD_MS2 = 12f
        const val SHAKE_COOLDOWN_MS = 700L
        const val EMIT_DEADBAND_SQ = 0.02f * 0.02f
    }
}
