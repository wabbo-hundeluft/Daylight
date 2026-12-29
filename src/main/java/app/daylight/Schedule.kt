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

    private val low = keys.minByOrNull { it.value }
    private val high = keys.maxByOrNull { it.value }
    private val clock = if (mode == Mode.CLOCK) keys.sortedBy { it.value }
        .distinctBy { it.value }.map {
            // First whole wall-clock second satisfying the original fraction comparison.
            val s = (it.value * 86400).toInt()
            (if (s / 86400.0 < it.value) s + 1 else s) to it.index
        } else emptyList()

    fun select(now: ZonedDateTime, night: Boolean, place: Place?) = plan(now,night,place).index

    fun plan(now: ZonedDateTime, night: Boolean, place: Place?): FramePlan = when (mode) {
        Mode.APPEARANCE -> FramePlan((if (night) dark else light)!!, null)
        Mode.CLOCK -> {
            val sec = now.toLocalTime().toSecondOfDay()
            val next = clock.indexOfFirst { it.first > sec }
            val chosen = if (next <= 0) clock.last() else clock[next - 1]
            val target = if (next == -1) 86400 + clock.first().first else clock[next].first
            val change = (now.toEpochSecond() + target - sec) * 1000
            // Stop at offset transitions before applying a local-time delay.
            val offsetChange = now.zone.rules.nextTransition(now.toInstant())?.instant?.toEpochMilli()
            FramePlan(chosen.second, min(change, offsetChange ?: Long.MAX_VALUE))
        }
        Mode.SOLAR -> {
            val location = place ?: Place(40.0, (now.offset.totalSeconds / 240.0 + 540) % 360 - 180)
            val sun = SunPosition.compute().on(now).at(location.lat, location.lon).execute()
            val result = evaluate(sun.altitude,sun.azimuth)
            // Daily rotation projects onto altitude with cos(latitude). Allow
            // 0.27 deg/min plus seasonal drift. Never jump across the horizon
            // (refraction discontinuity) or a change of rising/setting branch.
            val alt = abs(sun.trueAltitude)
            val vertical = 0.27 * cos(Math.toRadians(location.lat)) + 0.001
            val meridian = Math.toDegrees(asin(abs(cos(Math.toRadians(alt)) *
                sin(Math.toRadians(sun.azimuth))).coerceAtMost(1.0)))
            // Bound change of the 0.001-weighted azimuth term over 30 minutes.
            // Close to zenith/nadir use the entire 180° range instead.
            val limit = alt + 30 * vertical
            val scoreTime = if (limit >= 89.0) (result.margin - 0.36) / (2 * vertical)
                else result.margin / (2 * (vertical + 0.00027 / cos(Math.toRadians(limit))))
            val minutes = minOf(scoreTime, alt / vertical, meridian / 0.27)
                .toInt().coerceIn(1,30)
            FramePlan(result.index, (Math.floorDiv(now.toEpochSecond(),60L) + minutes) * 60000L)
        }
    }

    private data class Match(val index: Int, val margin: Double)
    fun solar(altitude: Double, azimuth: Double) = evaluate(altitude,azimuth).index
    private fun evaluate(altitude: Double, azimuth: Double): Match {
        val rising = azimuth < 180
        var best = Double.POSITIVE_INFINITY
        var second = Double.POSITIVE_INFINITY
        var index = -1
        for (k in keys) {
            if (k != low && k != high && ((k.azimuth + 360) % 360 < 180) != rising) continue
            val distance = abs(k.value - altitude) + 0.001 * abs((k.azimuth - azimuth + 540) % 360 - 180)
            if (distance < best) {
                second = best
                best = distance
                index = k.index
            } else if (distance < second) second = distance
        }
        check(index >= 0)
        return Match(index, second - best)
    }
}

data class FramePlan(val index: Int, val nextMillis: Long?)
