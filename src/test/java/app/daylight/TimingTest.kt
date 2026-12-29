package app.daylight

import java.time.*
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
import org.shredzone.commons.suncalc.SunPosition

class TimingTest {
    private val clock = Schedule(Mode.CLOCK,listOf(Key(1,.75),Key(0,.25)))
    private val classic = Schedule(Mode.SOLAR, listOf(-87.6,-17.1,-11.1,-5.36,.19,6.04,
        11.98,18.45,88.42,18.36,12.14,6.45,.75,-5.45,-11.2,-17.7).mapIndexed { i,a ->
        Key(i,a,if(i in 1..8) 90.2 else 270.0)
    })
    private val dense = Schedule(Mode.SOLAR,(0..47).map {
        Key(it, -40*cos(2*PI*it/48), it * 7.5)
    })

    @Test fun noAppearanceTimer() {
        val theme = Schedule(Mode.APPEARANCE,emptyList(),0,1)
        for (night in listOf(false,true)) {
            val result = theme.plan(ZonedDateTime.now(),night,null)
            assertNull(result.nextMillis)
            assertEquals(if (night) 1 else 0,result.index)
        }
    }

    @Test fun nextChangeIncludesSeconds() {
        val noon = ZonedDateTime.parse("2026-03-15T12:00Z")
        val precise = Schedule(Mode.CLOCK,listOf(Key(0,0.0),Key(1,43217.0/86400)))
        val at = precise.plan(noon.plusNanos(900000000),false,null).nextMillis!!
        assertEquals(noon.plusSeconds(17).toInstant().toEpochMilli(),at)
        assertEquals(1,precise.select(noon.plusSeconds(17),false,null))
    }

    @Test fun daylightSavingAndMidnight() {
        val zone = ZoneId.of("Europe/Berlin")
        val change = Schedule(Mode.CLOCK,listOf(Key(0,0.0),Key(1,2.5/24),Key(2,3.5/24)))
        val spring = LocalDateTime.parse("2026-03-29T01:59:59").atZone(zone)
        val autumn = LocalDateTime.parse("2026-10-25T02:59:59").atZone(zone).withEarlierOffsetAtOverlap()
        for (date in listOf(spring,autumn)) {
            val recheck = change.plan(date,false,null).nextMillis!!
            assertEquals(date.toInstant().plusSeconds(1).toEpochMilli(),recheck)
        }
        assertEquals(1,change.select(spring.plusSeconds(1),false,null))
        assertEquals(0,change.select(autumn.plusSeconds(1),false,null))
        val evening = LocalDateTime.parse("2026-10-26T23:59:59").atZone(zone)
        assertEquals(evening.plusSeconds(1).toInstant().toEpochMilli(),change.plan(evening,false,null).nextMillis!!)
    }

    @Test fun clockTimingAcrossZones() {
        var checked = 0
        for (zone in listOf("Europe/Berlin","Australia/Lord_Howe","America/New_York","Asia/Kathmandu")) {
            for (day in listOf("2026-03-29","2026-10-25","2026-04-05","2026-03-08","2026-11-01")) {
                var t = LocalDate.parse(day).atStartOfDay(ZoneId.of(zone))
                val end = t.plusDays(1)
                var p = clock.plan(t,false,null)
                while(t < end) {
                    if (t.toInstant().toEpochMilli() >= p.nextMillis!!) p = clock.plan(t,false,null)
                    assertEquals(if (t.hour in 6..17) 0 else 1,p.index)
                    checked++
                    t = t.plusMinutes(1)
                }
            }
        }
        println("CLOCK minutes=$checked ordinary daily checks=2")
    }

    // Independent copy of the v1.0 decision rule for minute-by-minute comparison.
    private fun original(keys: List<Key>, sun: SunPosition): Int {
        val low = keys.minBy { it.value }
        val high = keys.maxBy { it.value }
        return keys.filter {
            it == low || it == high || (((it.azimuth + 360) % 360 < 180) == (sun.azimuth < 180))
        }.minBy { abs(it.value - sun.altitude) +
            0.001 * abs((it.azimuth - sun.azimuth + 540) % 360 - 180) }.index
    }

    @Test fun solarSeasonSweep() {
        val places = listOf(Place(52.52,13.4),Place(-33.87,151.21),Place(0.0,0.0),
            Place(69.65,18.96),Place(-80.0,-120.0),Place(89.9,179.6))
        for (schedule in listOf(classic,dense)) {
            var scheduled = 0
            var compared = 0
            var switches = 0
            for (place in places) for (day in listOf("2026-03-20","2026-06-21","2026-09-23","2026-12-21")) {
                val start = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC)
                var plan: FramePlan? = null
                for (minute in 0..1439) {
                    val t = start.plusMinutes(minute.toLong())
                    val ms = t.toInstant().toEpochMilli()
                    if (plan == null || ms >= plan.nextMillis!!) {
                        val update = schedule.plan(t,false,place)
                        if (plan != null && update.index != plan.index) switches++
                        plan = update
                        assertTrue(plan.nextMillis!! > ms)
                        scheduled++
                    }
                    val sun = SunPosition.compute().on(t).at(place.lat,place.lon).execute()
                    val expected = original(schedule.keys,sun)
                    if (expected != plan.index) fail("Mismatch at $t $place expected $expected got $plan")
                    compared++
                }
            }
            println("SOLAR frames="+schedule.keys.size+" old="+compared+" new="+scheduled+" switches="+switches)
            assertTrue(scheduled < compared / 2)
        }
    }
}
