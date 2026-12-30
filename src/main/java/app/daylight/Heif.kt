package app.daylight

import java.io.File
import java.io.RandomAccessFile
import java.io.IOException

enum class Issue { FORMAT, STATIC, DAMAGED, METADATA, DECODE, STORAGE, CANCELED, LOCATION, UNSUPPORTED, ACTIVATION }
class Problem(val issue: Issue) : IOException(issue.name)

data class Container(val schedule: Schedule, val images: List<Int>, val primaryOffset: Long, val wide: Boolean) {
    internal var grids: Map<Int,TileGrid> = emptyMap()
    // Change only the disposable SAF copy. No rewriting offsets or duplicating the image payload.
    fun pointAt(file: File, index: Int) = RandomAccessFile(file, "rw").use {
        it.seek(primaryOffset)
        if (wide) it.writeInt(images[index]) else it.writeShort(images[index])
    }
}

object Heif {
    private data class Box(val tag: String, val data: Long, val end: Long)
    private fun RandomAccessFile.tag() = String(ByteArray(4).also { readFully(it) }, Charsets.US_ASCII)
    private fun RandomAccessFile.boxes(start: Long, end: Long): List<Box> {
        val result = mutableListOf<Box>()
        var pos = start
        while (pos < end) {
            require(end - pos >= 8 && result.size < 32000)
            seek(pos)
            val size = readInt().toLong() and 0xffffffffL
            val tag = tag()
            val length = when (size) { 0L -> end - pos; 1L -> readLong(); else -> size }
            require(length in (filePointer - pos)..(end - pos))
            pos += length
            result.add(Box(tag, filePointer, pos))
        }
        return result
    }
    private fun RandomAccessFile.id(wide: Boolean) = if (wide) readInt() else readUnsignedShort()

    fun inspect(file: File): Container = RandomAccessFile(file, "r").use {
        try { it.parse() }
        catch (e: Problem) { throw e }
        catch (e: Exception) { throw Problem(Issue.DAMAGED) }
    }
    private fun RandomAccessFile.parse(): Container {
        if (length() < 12) throw Problem(Issue.FORMAT)
        seek(4)
        if (tag() != "ftyp") throw Problem(Issue.FORMAT)
        val top = boxes(0, length())
        val ftyp = top.first()
        require(ftyp.end - ftyp.data in 8..4096)
        seek(ftyp.data)
        val brands = List(((ftyp.end-ftyp.data)/4).toInt()) { tag() }
        if (brands.none { it in listOf("heic","heix","mif1","hevc","hevx","heim","heis") })
            throw Problem(Issue.FORMAT)
        val meta = top.first { it.tag == "meta" }
        val fields = boxes(meta.data + 4, meta.end)
        val info = fields.first { it.tag == "iinf" }
        seek(info.data)
        val entries = boxes(info.data + if (readUnsignedByte() == 0) 6 else 8, info.end)
        val photos = mutableListOf<Int>()
        val xmp = mutableSetOf<Int>()
        for (box in entries.filter { it.tag == "infe" }) {
            seek(box.data)
            val flags = readInt()
            val version = flags ushr 24
            if (version !in 2..3) continue
            val id = id(version == 3)
            readUnsignedShort()
            val type = tag()
            require(filePointer <= box.end)
            if (type in listOf("hvc1","grid","iden","iovl","hev1","jpeg") && flags and 1 == 0) photos += id
            if (type == "mime") {
                val name = ByteArray(minOf(1024L,box.end-filePointer).toInt())
                readFully(name)
                if (String(name).contains("rdf+xml")) xmp += id
            }
        }
        val links = mutableMapOf<Int,List<Int>>()
        fields.firstOrNull { it.tag == "iref" }?.let { refs ->
            seek(refs.data)
            val large = readUnsignedByte() != 0
            val skip = mutableSetOf<Int>()
            for (ref in boxes(refs.data+4,refs.end)) {
                seek(ref.data)
                val from = id(large)
                if (ref.tag == "thmb" || ref.tag == "auxl") skip += from
                if (ref.tag == "dimg") {
                    val count = readUnsignedShort()
                    require(count * (if (large) 4 else 2) <= ref.end-filePointer)
                    val children = List(count) { id(large) }
                    skip.addAll(children)
                    if (count in 1..1024) links[from] = children
                }
            }
            photos.removeAll(skip)
        }
        if (xmp.isEmpty()) throw Problem(Issue.STATIC)
        val loc = fields.first { it.tag == "iloc" }
        seek(loc.data)
        val version = readInt() ushr 24
        require(version <= 2)
        val sizes = readUnsignedByte()
        val base = readUnsignedByte()
        fun number(n: Int): Long {
            require(n in 0..8)
            var value = 0L
            repeat(n) { value = Math.addExact(Math.multiplyExact(value,256L),readUnsignedByte().toLong()) }
            return value
        }
        val count = id(version == 2)
        require(count in 1..32000)
        val extents = mutableMapOf<Int,Extent>()
        val inline = fields.firstOrNull { it.tag=="idat" }
        var schedule: Schedule? = null
        var left = 2_000_000L
        repeat(count) {
            val item = id(version == 2)
            val method = if (version == 0) 0 else readUnsignedShort() and 15
            val source = readUnsignedShort()
            val start = number(base shr 4)
            val n = readUnsignedShort()
            val indexSize = if (version == 0) 0 else base and 15
            if (item !in xmp && links.isNotEmpty() && n==1 && source==0 && method in 0..1) {
                number(indexSize)
                val origin = if (method==0) 0L else inline?.data ?: -1L
                val at = Math.addExact(Math.addExact(start,origin),number(sizes shr 4))
                val len = number(sizes and 15)
                val end = if (method==0) length() else inline?.end ?: 0L
                if (origin>=0 && len in 1..16777216L && at<=end-len)
                    extents[item] = Extent(at,len.toInt())
            } else if (item !in xmp || schedule != null) {
                seek(filePointer + n * (indexSize + (sizes shr 4) + (sizes and 15)))
            } else {
                require(source == 0 && method in 0..1)
                val origin = if (method == 1) fields.first { it.tag == "idat" }.data else 0L
                val out = java.io.ByteArrayOutputStream()
                repeat(n) {
                    number(indexSize)
                    val at = Math.addExact(Math.addExact(start,origin),number(sizes shr 4))
                    val len = number(sizes and 15)
                    require(len in 1..left && at <= length()-len)
                    left -= len
                    val next = filePointer
                    seek(at)
                    out.write(ByteArray(len.toInt()).also { readFully(it) })
                    seek(next)
                }
                schedule = try { Metadata.read(out.toString("UTF-8")) }
                    catch (e: Exception) { throw Problem(Issue.METADATA) }
            }
            require(filePointer <= loc.end)
        }
        val times = schedule ?: throw Problem(Issue.STATIC)
        if (!times.indices.all { it in photos.indices }) throw Problem(Issue.METADATA)
        val primary = fields.first { it.tag == "pitm" }
        seek(primary.data)
        val wide = readInt() ushr 24 != 0
        require(id(wide) in photos && filePointer <= primary.end)
        val container = Container(times, photos, primary.data+4, wide)
        // Optional fast path. Unknown transforms and property layouts stay with Android.
        if (links.isNotEmpty()) container.grids = runCatching {
            val iprp = fields.first { it.tag=="iprp" }
            val props = boxes(iprp.data,iprp.end)
            val ipco = props.single { it.tag=="ipco" }
            val items = boxes(ipco.data,ipco.end)
            val ipma = props.single { it.tag=="ipma" }
            seek(ipma.data)
            val flags = readInt()
            val associations = mutableMapOf<Int,List<Box>>()
            repeat(readInt().also { require(it in 1..32000) }) {
                val key = id(flags ushr 24 != 0)
                val n = readUnsignedByte()
                require(n<=32)
                associations[key] = List(n) {
                    val idx = if (flags and 1 == 0) readUnsignedByte() and 127 else readUnsignedShort() and 32767
                    items.getOrNull(idx-1)
                }.filterNotNull()
                require(filePointer<=ipma.end)
            }
            val configs = mutableMapOf<Box,ByteArray>()
            fun properties(key:Int):List<Box> = associations.getValue(key).also { list ->
                require(list.none { it.tag=="imir" || it.tag=="clap" ||
                    (it.tag=="irot" && run { seek(it.data); readUnsignedByte()!=0 }) })
            }
            times.indices.associate { index ->
                val key = photos[index]
                properties(key)
                val ids = links.getValue(key)
                val first = properties(ids.first())
                val hvcc = first.single { it.tag=="hvcC" }
                val ispe = first.single { it.tag=="ispe" }
                require(ids.all { val p=properties(it); hvcc in p && ispe in p })
                val config = configs.getOrPut(hvcc) {
                    require(hvcc.end-hvcc.data in 23..65536)
                    seek(hvcc.data)
                    ByteArray((hvcc.end-hvcc.data).toInt()).also { readFully(it) }
                }
                require(ispe.end-ispe.data>=12)
                seek(ispe.data+4)
                val tw = readInt()
                val th = readInt()
                index to TileGrid.read(this,extents.getValue(key),tw,th,config,ids.map { extents.getValue(it) })
            }
        }.getOrDefault(emptyMap())
        return container
    }
}
