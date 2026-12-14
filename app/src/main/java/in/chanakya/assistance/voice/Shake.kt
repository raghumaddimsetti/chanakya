package `in`.chanakya.assistance.voice

import android.hardware.*
import kotlin.math.sqrt

class Shake(private val trigger: () -> Unit) : SensorEventListener {
    private var armed = true
    private var last = -10000L
    private var cooldown = 0L
    fun reset() { armed = true; last = -10000L; cooldown = 0L }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onSensorChanged(event: SensorEvent) {
        val (x,y,z) = event.values
        val g = sqrt(x*x + y*y + z*z) / SensorManager.GRAVITY_EARTH
        val now = event.timestamp / 1000000
        if (g < 1.5f) armed = true
        if (!armed || g < 2.8f || now < cooldown) return
        armed = false
        if (now - last in 100L..650L) {
            last = -10000L
            cooldown = now + 2500
            trigger()
        } else if (now - last > 650) last = now
    }
}
