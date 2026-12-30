package app.daylight

import android.graphics.*
import java.io.*
import kotlin.math.*
import kotlinx.coroutines.*

internal data class Extent(val offset:Long, val size:Int)

internal object TileCodec {
    init { System.loadLibrary("daytile") }
    external fun decodeInto(header:ByteArray,data:ByteArray,size:Int,width:Int,height:Int,pixels:IntArray):IntArray?
}

internal class TileGrid private constructor(
    val width:Int, val height:Int, val columns:Int, val tw:Int, val th:Int,
    val header:ByteArray, val tiles:List<Extent>
) {
    companion object {
        fun read(input:RandomAccessFile, grid:Extent, tw:Int, th:Int, header:ByteArray, tiles:List<Extent>):TileGrid {
            require(tw in 1..4096 && th in 1..4096 && tw*th<=4194304)
            input.seek(grid.offset)
            require(input.readUnsignedByte()==0)
            val flags=input.readUnsignedByte()
            require(flags in 0..1 && grid.size==8+4*flags)
            val rows=input.readUnsignedByte()+1
            val cols=input.readUnsignedByte()+1
            require(rows*cols==tiles.size)
            fun dimension()=if(flags==0) input.readUnsignedShort() else input.readInt()
            val w=dimension()
            val h=dimension()
            require(w in 1..10240 && h in 1..10240)
            require(w in (cols-1)*tw+1..cols*tw && h in (rows-1)*th+1..rows*th)
            return TileGrid(w,h,cols,tw,th,header,tiles)
        }
    }

    // Use software for Range Extensions and large grids before allocating a full source frame.
    val preferSoftware get() = width.toLong()*height>18_000_000L || header[16].toInt() and 3 >= 2

    suspend fun render(file:File, limit:Int):Bitmap {
        val scale = minOf(1.0,limit.toDouble()/height,sqrt(12_000_000.0/width/height))
        val w = (width*scale).roundToInt().coerceAtLeast(1)
        val h = (height*scale).roundToInt().coerceAtLeast(1)
        val context=currentCoroutineContext()
        return region(file,Crop.Region(0,0,width,height),w,h) { context.ensureActive() }
    }

    fun region(file:File, area:Crop.Region, w:Int, h:Int, check:()->Unit):Bitmap {
        val output=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        var success=false
        try {
            val canvas=Canvas(output)
            val paint=Paint(Paint.FILTER_BITMAP_FLAG)
            val tile=Bitmap.createBitmap(tw,th,Bitmap.Config.ARGB_8888)
            try {
                val pixels=IntArray(tw*th)
                val packet=ByteArray(tiles.maxOf { it.size })
                RandomAccessFile(file,"r").use { input ->
                    tiles.forEachIndexed { i, part ->
                        val x=i%columns*tw
                        val y=i/columns*th
                        if (x>=area.left+area.width || y>=area.top+area.height ||
                            x+tw<=area.left || y+th<=area.top) return@forEachIndexed
                        check()
                        input.seek(part.offset)
                        input.readFully(packet,0,part.size)
                        requireNotNull(TileCodec.decodeInto(header,packet,part.size,tw,th,pixels))
                        tile.setPixels(pixels,0,tw,0,0,tw,th)
                        // Use the same rounded boundary on both sides of each seam.
                        fun dx(v:Int)=((v-area.left).toDouble()*w/area.width).roundToInt()
                        fun dy(v:Int)=((v-area.top).toDouble()*h/area.height).roundToInt()
                        canvas.drawBitmap(tile,null,Rect(dx(x),dy(y),dx(x+tw),dy(y+th)),paint)
                    }
                }
            } finally { tile.recycle() }
            success=true
            return output
        } finally { if(!success) output.recycle() }
    }
}
