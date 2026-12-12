package com.lumen.vr

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.Matrix
import android.view.Surface
import kotlin.math.atan2

/** 3DoF head orientation from Android's fused rotation sensor. */
class HeadTracker(private val activity: Activity) : SensorEventListener {
    private val manager = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    val available get() = sensor != null

    private val raw = FloatArray(16)
    private val screen = FloatArray(16)
    private val latest = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val worldFix = FloatArray(16).also { Matrix.setRotateM(it, 0, 90f, 1f, 0f, 0f) }
    @Volatile private var needsRecenter = true
    private var yawOffset = 0f
    private var hasData = false

    fun start() { sensor?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) } }
    fun stop() = manager.unregisterListener(this)
    fun recenter() { needsRecenter = true }

    @Suppress("DEPRECATION")
    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(raw, event.values)
        val flipped = activity.windowManager.defaultDisplay.rotation == Surface.ROTATION_270
        SensorManager.remapCoordinateSystem(raw,
            if (flipped) SensorManager.AXIS_MINUS_Y else SensorManager.AXIS_Y,
            if (flipped) SensorManager.AXIS_X else SensorManager.AXIS_MINUS_X, screen)
        synchronized(this) {
            // Android's row-major matrix, read by GL as column-major, is already the inverse.
            Matrix.multiplyMM(latest, 0, screen, 0, worldFix, 0)
            hasData = true
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun view(out: FloatArray) = synchronized(this) {
        if (needsRecenter && hasData) {
            yawOffset = Math.toDegrees(atan2(-latest[2], latest[10]).toDouble()).toFloat()
            needsRecenter = false
        }
        System.arraycopy(latest, 0, out, 0, 16)
        Matrix.rotateM(out, 0, -yawOffset, 0f, 1f, 0f)
    }
}
