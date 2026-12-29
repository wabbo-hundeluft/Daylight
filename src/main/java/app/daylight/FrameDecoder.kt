package app.daylight

import android.graphics.*
import java.io.File
import kotlin.math.*

/** Frame, system preview and editor use the same normalized source rectangle. */
internal object FrameDecoder {
    data class Size(val width: Int, val height: Int, val crop: Rect)
    fun size(sw: Int, sh: Int, width: Int, height: Int, budget: Int, framing: Crop = Crop()): Size {
        require(minOf(sw,sh,width,height,budget) > 0)
        val window = framing.window(sw.toFloat()/sh,width.toFloat()/height)
        val factor = min(1.0, sqrt(budget.toDouble()/width/height))
        val scale = min(1.0, max(width.toDouble()/sw, height.toDouble()/sh)*framing.zoom*factor)
        val w = ceil(sw*scale).toInt().coerceAtLeast(1)
        val h = ceil(sh*scale).toInt().coerceAtLeast(1)
        return Size(w,h,window.pixels(w,h).rect())
    }

    private fun Crop.Region.rect() = Rect(left,top,left+width,top+height)

    fun load(file: File, width: Int, height: Int, budget: Int, framing: Crop = Crop()): Bitmap? {
        return try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val out = size(info.size.width,info.size.height,width,height,budget,framing)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(out.width,out.height)
                decoder.setCrop(out.crop)
            }
        } catch (_: OutOfMemoryError) {
            fallback(file,width,height,budget,framing)
        } catch (_: Exception) {
            fallback(file,width,height,budget,framing)
        }
    }

    // Decode the entire field of view only while editing. No disk work during gestures.
    fun overview(file: File): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder,info,_ ->
            val w = info.size.width
            val h = info.size.height
            val scale = min(1.0,sqrt(4_000_000.0/w/h))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(max(1,(w*scale).roundToInt()),max(1,(h*scale).roundToInt()))
        }
    } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }

    @Suppress("DEPRECATION")
    private fun fallback(file: File, width: Int, height: Int, budget: Int, framing: Crop): Bitmap? = try {
        val region = requireNotNull(BitmapRegionDecoder.newInstance(file.path,false))
        try {
            val rect = framing.window(region.width.toFloat()/region.height,width.toFloat()/height)
                .pixels(region.width,region.height).rect()
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 1
                while (rect.width().toLong()*rect.height()/inSampleSize/inSampleSize > budget/2)
                    inSampleSize *= 2
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            region.decodeRegion(rect,opts)
        } finally { region.recycle() }
    } catch (_: OutOfMemoryError) { null } catch (_: Exception) { null }
}
