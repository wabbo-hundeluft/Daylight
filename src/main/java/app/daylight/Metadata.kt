package app.daylight

import java.nio.ByteBuffer
import java.util.Base64

// A bounded reader for the binary plist object types used by Apple desktop XMP.
// Reject cycles and oversized collections before allocating. Never resolve XML entities.
private class BinaryPlist(private val bytes: ByteArray) {
    private val buf = ByteBuffer.wrap(bytes)
    private val trailer = bytes.size - 32
    private fun u(position: Int, width: Int): Int {
        require(width in 1..8)
        var v = 0L
        repeat(width) {
            v = v * 256 + (buf.get(position + it).toInt() and 255)
            require(v <= Int.MAX_VALUE)
        }
        return v.toInt()
    }
    private val offsetSize = u(trailer + 6, 1)
    private val refSize = u(trailer + 7, 1)
    private val count = u(trailer + 8, 8)
    private val table = u(trailer + 24, 8)
    private var budget = 24000

    fun root(): Map<*, *> {
        require(String(bytes, 0, 8, Charsets.US_ASCII) == "bplist00")
        require(count in 1..12000 && table in 8..trailer && count * offsetSize <= trailer - table)
        return read(u(trailer + 16, 8), 0) as Map<*, *>
    }
    private fun read(id: Int, depth: Int): Any {
        require(depth <= 12 && --budget >= 0 && id in 0 until count)
        var p = u(table + id * offsetSize, offsetSize)
        require(p in 8 until table)
        val marker = u(p++, 1)
        val type = marker shr 4
        var n = marker and 15
        if (type >= 4 && n == 15) {
            val tag = u(p++, 1)
            require(tag in 16..19)
            val width = 1 shl (tag and 15)
            n = u(p, width)
            p += width
        }
        require(n in 0..4096)
        fun child(i: Int) = read(u(p + i * refSize, refSize), depth + 1)
        return when (type) {
            0 -> marker == 9
            1 -> u(p, 1 shl n)
            2 -> when (n) {
                2 -> buf.getFloat(p).toDouble()
                3 -> buf.getDouble(p)
                else -> error("real")
            }
            5 -> String(bytes, p, n, Charsets.US_ASCII)
            6 -> String(bytes, p, n * 2, Charsets.UTF_16BE)
            10 -> List(n) { child(it) }
            13 -> (0 until n).associate { child(it) as String to child(it + n) }
            else -> error("unknown plist type")
        }
    }
}

object Metadata {
    private val field = Regex("""(?:apple_desktop|[A-Za-z_][\w.-]*):(solar|apr|h24)\s*(?:=\s*["']|>\s*(?:<!\[CDATA\[)?)([A-Za-z0-9+/=\s]+)""")
    fun read(xmp: String): Schedule? {
        val fields = field.findAll(xmp).associate { it.groupValues[1] to it.groupValues[2] }
        val name = listOf("solar","h24","apr").firstOrNull { it in fields } ?: return null
        fun parse(key: String) = BinaryPlist(Base64.getDecoder().decode(
            fields.getValue(key).filterNot { it.isWhitespace() }
        )).root()
        val root = parse(name)
        val appearance = root["ap"] as? Map<*, *> ?: when {
            name == "apr" -> root
            "apr" in fields -> parse("apr")
            else -> null
        }
        fun Map<*, *>.number(k: String) = (get(k) as Number).toDouble()
        fun Map<*, *>.index(k: String): Int {
            val v = number(k)
            require(v in 0.0..255.0 && v == v.toInt().toDouble())
            return v.toInt()
        }
        val mode = when(name) {
            "solar" -> Mode.SOLAR
            "h24" -> Mode.CLOCK
            else -> Mode.APPEARANCE
        }
        val keys = if (mode == Mode.APPEARANCE) emptyList() else {
            val solar = mode == Mode.SOLAR
            (root[if (solar) "si" else "ti"] as List<*>).map {
                val m = it as Map<*, *>
                if (solar) Key(m.index("i"), m.number("a"), m.number("z"), (m["o"] as? Number)?.toInt())
                else Key(m.index("i"), m.number("t"))
            }
        }
        return Schedule(mode, keys, appearance?.index("l"), appearance?.index("d"))
    }
}
