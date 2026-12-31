package com.example.game.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface

/**
 * Hardware accelerometer tilt steering listener using DisplayManager rotation
 * remapping so steering axis aligns consistently across portrait & landscape.
 */
class TiltSteeringController(
    private val context: Context,
    private val onSteerAxis: (Float) -> Unit,
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private var active = false
    private var smoothed = 0f

    fun start() {
        if (active || accel == null) return
        sensorManager?.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME)
        active = true
    }

    fun stop() {
        if (!active) return
        sensorManager?.unregisterListener(this)
        active = false
        smoothed = 0f
        onSteerAxis(0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rot = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val raw = when (rot) {
            Surface.ROTATION_90 -> -event.values[1]
            Surface.ROTATION_270 -> event.values[1]
            Surface.ROTATION_180 -> -event.values[0]
            else -> event.values[0]
        }
        // Normalize tilt (-4.5..4.5 m/s^2 -> -1..1) with small deadzone
        val norm = (raw / 4.2f).coerceIn(-1f, 1f)
        val dead = if (kotlin.math.abs(norm) < 0.08f) 0f else norm
        smoothed += (dead - smoothed) * 0.25f
        onSteerAxis(smoothed)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
