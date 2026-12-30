package app.daylight

import android.graphics.*
import java.io.*
import java.nio.channels.FileChannel
import kotlin.math.*

/** Called on the wallpaper worker only, after Android confirms the crop. */
internal object OriginalFrame {
    private const val BUDGET=12_000_000

    fun load(paper:Paper,index:Int,w:Int,h:Int,current:()->Boolean):Bitmap? {
        val file=File(paper.folder,"original.heic")
        if (!file.isFile || !current()) return null
        return try {
            val container=Heif.inspect(file)
            val grid=container.grids[index]
            if (grid!=null) {
                val area=paper.crop.window(grid.width.toFloat()/grid.height,w.toFloat()/h)
                    .pixels(grid.width,grid.height)
                val scale=minOf(1.0,w.toDouble()/area.width,h.toDouble()/area.height,
                    sqrt(BUDGET.toDouble()/area.width/area.height))
                grid.region(file,area,max(1,(area.width*scale).roundToInt()),
                    max(1,(area.height*scale).roundToInt())) { check(current()) }
            } else {
                // A private mapping patches only the page containing pitm. Disk stays unchanged.
                RandomAccessFile(file,"rw").use { input ->
                    val bytes=input.channel.map(FileChannel.MapMode.PRIVATE,0,input.length())
                    val pos=Math.toIntExact(container.primaryOffset)
                    val id=container.images[index]
                    if (container.wide) bytes.putInt(pos,id) else bytes.putShort(pos,id.toShort())
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(bytes)) { decoder,info,_ ->
                        check(current())
                        val size=FrameDecoder.size(info.size.width,info.size.height,w,h,BUDGET,paper.crop)
                        decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.setTargetSize(size.width,size.height)
                        decoder.setCrop(size.crop)
                    }
                }
            }
        } catch (_:Exception) { null }
          catch (_:LinkageError) { null }
          catch (_:OutOfMemoryError) { null }
    }
}
