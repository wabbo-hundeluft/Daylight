package app.daylight

import java.time.ZonedDateTime
import org.shredzone.commons.suncalc.SunPosition
import kotlin.math.*

data class Place(val lat: Double, val lon: Double) {
    init { require(lat in -90.0..90.0 && lon in -180.0..180.0) }
}

data class Key(val index: Int, val value: Double, val azimuth: Double = 0.0, val legacyAppearance: Int? = null)

enum class Mode { CLOCK, SOLAR, APPEARANCE }

data class Schedule(val mode: Mode, val keys: List<Key>, val light: Int? = null, val dark: Int? = null) {
    val indices get() = (keys.map { it.index } + listOfNotNull(light, dark)).distinct()
    init {
        require(indices.size in 2..96 && indices.all { it in 0..255 })
        require((light == null) == (dark == null))
        when (mode) {
            Mode.APPEARANCE -> require(light != null && keys.isEmpty())
            Mode.CLOCK -> require(keys.size in 2..512 && keys.all { it.value in 0.0..1.0 })
            Mode.SOLAR -> require(keys.size in 2..512 && keys.all {
                it.value in -90.0..90.0 && it.azimuth in -360.0..360.0
            })
        }
    }

    fun select(now: ZonedDateTime, night: Boolean, place: Place?): Int = when (mode) {
        Mode.APPEARANCE -> (if (night) dark else light)!!
        Mode.CLOCK -> {
            val fraction = now.toLocalTime().toSecondOfDay() / 86400.0
            (keys.filter { it.value <= fraction }.maxByOrNull { it.value } ?: keys.maxBy { it.value }).index
        }
        Mode.SOLAR -> {
            // Before permission, simulate the day at the time zone's central meridian.
            val location = place ?: Place(40.0, (now.offset.totalSeconds / 240.0 + 540) % 360 - 180)
            val sun = SunPosition.compute().on(now).at(location.lat, location.lon).execute()
            solar(sun.altitude, sun.azimuth)
        }
    }

    fun solar(altitude: Double, azimuth: Double): Int {
        val low = keys.minBy { it.value }
        val high = keys.maxBy { it.value }
        val rising = azimuth < 180
        return keys.filter {
            it == low || it == high || (((it.azimuth + 360) % 360 < 180) == rising)
        }.minBy { abs(it.value - altitude) + 0.001 * abs((it.azimuth - azimuth + 540) % 360 - 180) }.index
    }
}
