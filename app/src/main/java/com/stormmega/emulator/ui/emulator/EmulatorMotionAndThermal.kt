package com.stormmega.emulator.ui.emulator

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import ru.stormgames.mega.NativeCore

/**
 * Manages 3D-Depth gyroscope parallax tilt input and API 29+ thermal throttling signals.
 */
class EmulatorMotionAndThermal(
    private val context: Context,
    private val onThermalThrottleChanged: (Boolean) -> Unit,
) : SensorEventListener {

    private var sensorManager: SensorManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var gyroRegistered = false
    private var smoothTiltX = 0f
    private var smoothTiltY = 0f

    private var powerManager: PowerManager? = null
    private var thermalListener: Any? = null

    fun registerSensors(enableDepthGyro: Boolean) {
        if (!enableDepthGyro) {
            unregisterSensors()
            return
        }
        if (gyroRegistered) return
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return
        sensorManager = sm
        gyroRegistered = sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun unregisterSensors() {
        if (!gyroRegistered) return
        runCatching { sensorManager?.unregisterListener(this) }
        gyroRegistered = false
        smoothTiltX = 0f
        smoothTiltY = 0f
    }

    fun registerThermalListener() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (thermalListener != null) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        powerManager = pm
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            val throttled = status >= PowerManager.THERMAL_STATUS_MODERATE
            mainHandler.post { onThermalThrottleChanged(throttled) }
        }
        runCatching {
            pm.addThermalStatusListener(listener)
            thermalListener = listener
            onThermalThrottleChanged(pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE)
        }
    }

    fun unregisterThermalListener() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val listener = thermalListener as? PowerManager.OnThermalStatusChangedListener ?: return
        runCatching { powerManager?.removeThermalStatusListener(listener) }
        thermalListener = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val vals = event?.values ?: return
        if (vals.size < 2) return
        val rawX = (vals[0] / 9.81f).coerceIn(-1f, 1f)
        val rawY = (vals[1] / 9.81f).coerceIn(-1f, 1f)
        smoothTiltX = smoothTiltX * 0.82f + rawX * 0.18f
        smoothTiltY = smoothTiltY * 0.82f + rawY * 0.18f
        runCatching { NativeCore.nativeSetDepth3dTilt(smoothTiltX, smoothTiltY) }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
