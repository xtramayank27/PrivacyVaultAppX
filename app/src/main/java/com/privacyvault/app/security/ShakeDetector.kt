package com.privacyvault.app.security

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.privacyvault.app.logic.ShakeLogic
import com.privacyvault.app.logic.ShakeSensitivity
import kotlin.math.sqrt

/** Thin Android wrapper around [ShakeLogic] (which is unit-tested). Samples at ~50 Hz. */
class ShakeDetector(context: Context, private val onShake: () -> Unit) : SensorEventListener {
    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accel: Sensor? = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val logic = ShakeLogic()

    val isAvailable: Boolean get() = accel != null

    var sensitivity: ShakeSensitivity
        get() = logic.sensitivity
        set(value) {
            logic.sensitivity = value
        }

    fun start() {
        logic.reset()
        accel?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sm.unregisterListener(this)
    }

    override fun onSensorChanged(e: SensorEvent) {
        val gx = e.values[0] / SensorManager.GRAVITY_EARTH
        val gy = e.values[1] / SensorManager.GRAVITY_EARTH
        val gz = e.values[2] / SensorManager.GRAVITY_EARTH
        val g = sqrt(gx * gx + gy * gy + gz * gz)
        if (logic.onSample(g, SystemClock.elapsedRealtime())) onShake()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
