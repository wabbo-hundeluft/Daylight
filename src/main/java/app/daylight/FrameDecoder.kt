package app.daylight

import android.graphics.*
import java.io.File
import kotlin.math.*

/** Decode only the center-cropped region we actually display. The source is a local JPEG. */
internal object FrameDecoder {
    data class Size(val width: Int, val height: Int, val crop: Rect)
    fun size(sw: Int, sh: Int, width: Int, height: Int, budget: Int): Size {
        require(minOf(sw,sh,width,height,budget) > 0)
        val scale = min(1.0, max(width.toDouble()/sw, height.toDouble()/sh))
        val factor = min(1.0, sqrt(budget.toDouble()/width/height))
        val w = ceil(sw*scale*factor).toInt().coerceAtLeast(1)
        val h = ceil(sh*scale*factor).toInt().coerceAtLeast(1)
        val cw = minOf(w, (h.toDouble()*width/height).roundToInt().coerceAtLeast(1))
        val ch = minOf(h, (w.toDouble()*height/width).roundToInt().coerceAtLeast(1))
        val left = (w-cw)/2
        val top = (h-ch)/2
        return Size(w,h,Rect(left,top,left+cw,top+ch))
    }

    fun load(file: File, width: Int, height: Int, budget: Int): Bitmap? {
        return try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val out = size(info.size.width,info.size.height,width,height,budget)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(out.width,out.height)
                decoder.setCrop(out.crop)
            }
        } catch (_: OutOfMemoryError) {
            fallback(file)
        } catch (_: Exception) {
            fallback(file)
        }
    }

    private fun fallback(file: File): Bitmap? = try {
        BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply {
            inSampleSize = 2
            inPreferredConfig = Bitmap.Config.RGB_565
        })
    } catch (_: OutOfMemoryError) { null } catch (_: RuntimeException) { null }
}
