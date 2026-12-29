package app.daylight

import java.io.File
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class ImportTest {
    private fun file(name: String) = File("src/test/resources/$name.heic")
    @Test fun clockWrap() {
        val c = Heif.inspect(file("time"))
        assertEquals(Mode.CLOCK,c.schedule.mode)
        assertEquals(listOf(1,3),c.images)
        val noon = ZonedDateTime.parse("2026-03-29T12:00:00+02:00[Europe/Berlin]")
        assertEquals(0,c.schedule.select(noon,false,null))
        assertEquals(1,c.schedule.select(noon.minusSeconds(1),true,null))
        assertEquals(1,c.schedule.select(noon.plusHours(12),false,null))
    }
    @Test fun solar() {
        val s = Heif.inspect(file("sun")).schedule
        assertEquals(Mode.SOLAR,s.mode)
        assertEquals(0,s.light)
        assertEquals(1,s.dark)
        val noon = ZonedDateTime.parse("2026-03-20T12:00Z")
        val place = Place(51.5,0.0)
        assertEquals(0,s.select(noon,false,place))
        assertEquals(1,s.select(noon.plusHours(12),false,place))
    }
    @Test fun appearance() {
        val encoded = "YnBsaXN0MDDSAQIDBFFkUWwQARAACA0PERMAAAAAAAABAQAAAAAAAAAFAAAAAAAAAAAAAAAAAAAAFQ=="
        val s = Metadata.read("<apple_desktop:apr>\n$encoded</apple_desktop:apr>")!!
        assertEquals(0,s.select(ZonedDateTime.now(),false,null))
        assertEquals(1,s.select(ZonedDateTime.now(),true,null))
        assertEquals(s, Metadata.read("apple_desktop:apr='$encoded'"))
        assertNull(Metadata.read("<rdf:Description/>"))
    }
    @Test fun malformed() {
        val tmp = File.createTempFile("bad",".heic")
        try {
            for (size in listOf(0,10,113,1024,5000)) {
                tmp.writeBytes(file("sun").readBytes().copyOf(size))
                assertThrows(Problem::class.java) { Heif.inspect(tmp) }
            }
            assertThrows(Exception::class.java) { Metadata.read("apple_desktop:solar='QQ=='") }
        } finally { tmp.delete() }
    }
    @Test fun primaryItem() {
        val tmp = File.createTempFile("copy",".heic")
        try {
            file("sun").copyTo(tmp,true)
            val c = Heif.inspect(tmp)
            c.pointAt(tmp,1)
            assertEquals(3,tmp.readBytes()[c.primaryOffset.toInt()+1].toInt())
            assertEquals(c,Heif.inspect(tmp))
            c.pointAt(tmp,0)
            assertArrayEquals(file("sun").readBytes(),tmp.readBytes())
        } finally { tmp.delete() }
    }

    @Test fun oldSolarFlags() {
        val xmp = "apple_desktop:solar='YnBsaXN0MDDRAQJSc2miAwzUBAUGBwgJCgtRYVFpUW9ReiPAFAAAAAAAABAAEAEjQFaAAAAAAADUBAUGBw0KCQ4jwD4AAAAAAAAjQHSwAAAAAAAICw4RGhweICIrLS84QUoAAAAAAAABAQAAAAAAAAAPAAAAAAAAAAAAAAAAAAAAUw=='"
        val s = Metadata.read(xmp)!!
        assertEquals(listOf(1,0),s.keys.map { it.legacyAppearance })
        assertNull(s.light)
    }
    @Test fun noMidnightKey() {
        val s = Metadata.read("apple_desktop:h24='YnBsaXN0MDDRAQJSdGmiAwjSBAUGB1FpUXQQASM/0AAAAAAAANIEBQkKEAAjP+gAAAAAAAAICw4RFhgaHCUqLAAAAAAAAAEBAAAAAAAAAAsAAAAAAAAAAAAAAAAAAAA1'")!!
        val local = ZonedDateTime.parse("2026-10-25T02:30:00+02:00[Europe/Berlin]")
        assertEquals(0,s.select(local,false,null))
        assertEquals(1,s.select(local.withHour(6),false,null))
    }
    @Test fun solarDirection() {
        val s = Schedule(Mode.SOLAR,listOf(Key(0,-20.0),Key(1,2.0,85.0),Key(2,55.0,180.0),Key(3,2.0,265.0)))
        assertEquals(1,s.solar(3.0,96.0))
        assertEquals(3,s.solar(3.0,241.0))
        assertEquals(0,s.solar(-50.0,359.0))
        assertEquals(2,s.solar(80.0,0.0))
    }
}
