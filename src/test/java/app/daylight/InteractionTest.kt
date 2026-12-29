package app.daylight

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class InteractionTest {
    @Test fun gateLimitsRepeatedFeedback() {
        val gate=TickGate()
        assertFalse(gate.allow(0,0,0))
        assertTrue(gate.allow(0,1,1))
        assertFalse(gate.allow(1,2,95))
        assertTrue(gate.allow(2,3,96))
        assertFalse(gate.allow(3,3,300))
    }

    @Test fun promptOnlyOnExplicitRestriction() {
        for(r in listOf(false,true)) for(e in listOf(false,true)) for(s in listOf(false,true))
            assertEquals(r && !e && !s,batteryNoticeNeeded(r,e,s))
    }

    @Test fun countdownUnits() {
        assertEquals("1 Sek.",remaining(300,true))
        assertEquals("59 sec",remaining(59000,false))
        assertEquals("1 Min.",remaining(60000,true))
        assertEquals("1 Std. 5 Min.",remaining(3900000,true))
    }

    @Test fun repeatedKeyAndDaylightSavingsAreNotChanges() {
        val plan=Schedule(Mode.CLOCK,listOf(Key(0,0.0),Key(0,.25),Key(1,.5)))
        val zone=ZoneId.of("Europe/Berlin")
        for(date in listOf("2026-03-29","2026-10-25")) {
            val start=LocalDate.parse(date).atStartOfDay(zone)
            assertEquals(start.withHour(12).toInstant().toEpochMilli(),plan.nextSwitch(start,null))
            assertEquals(start.plusDays(1).toInstant().toEpochMilli(),plan.nextSwitch(start.withHour(14),null))
        }
        assertNull(Schedule(Mode.APPEARANCE,emptyList(),0,1).nextSwitch(ZonedDateTime.now(),null))
    }

    @Test fun solarCountdownFindsFirstChangedImage() {
        val plan=Schedule(Mode.SOLAR,listOf(Key(0,-15.0),Key(1,15.0)))
        val location=Place(52.5,13.4)
        val start=ZonedDateTime.parse("2026-05-01T00:00:00Z")
        val expected=(1L..1440L).map { start.plusMinutes(it) }.first {
            plan.select(it,false,location)!=plan.select(start,false,location)
        }
        assertEquals(expected.toInstant().toEpochMilli(),plan.nextSwitch(start,location))
        assertNull(plan.nextSwitch(ZonedDateTime.parse("2026-06-21T00:00:00Z"),Place(89.9,0.0)))
    }
}
