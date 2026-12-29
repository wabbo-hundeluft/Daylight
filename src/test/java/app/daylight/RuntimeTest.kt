package app.daylight

import android.graphics.*
import android.graphics.drawable.AdaptiveIconDrawable
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w412dp-h915dp-normal-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RuntimeTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun launcherMasks() {
        val icon = app.getDrawable(app.applicationInfo.icon) as AdaptiveIconDrawable
        val out = Bitmap.createBitmap(800,200,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.LTGRAY)
        val mark = icon.foreground
        val bg = icon.background
        assertNotNull(icon.monochrome)
        for (i in 0..3) {
            canvas.save()
            canvas.translate(i*200f+16,16f)
            val mask = Path().apply {
                when(i) {
                    0 -> addCircle(84f,84f,84f,Path.Direction.CW)
                    1 -> addRoundRect(0f,0f,168f,168f,42f,42f,Path.Direction.CW)
                    2 -> addRoundRect(RectF(0f,0f,168f,168f),floatArrayOf(84f,84f,84f,84f,8f,8f,84f,84f),Path.Direction.CW)
                    else -> addRect(0f,0f,168f,168f,Path.Direction.CW)
                }
            }
            canvas.clipPath(mask)
            // Android's 108 dp adaptive layer extends past the 72 dp visible viewport.
            for (layer in listOf(bg,mark)) {
                layer.setBounds(-42,-42,210,210)
                layer.draw(canvas)
            }
            canvas.restore()
            val x = i*200+100
            assertEquals(Color.BLACK,out.getPixel(x,19))
            assertEquals(Color.BLACK,out.getPixel(x,180))
            assertEquals(Color.BLACK,out.getPixel(x-80,100))
            assertEquals(Color.BLACK,out.getPixel(x+80,100))
            assertEquals(Color.WHITE,out.getPixel(x,85))
            if(i<3) assertEquals(Color.LTGRAY,out.getPixel(x-82,18))
        }
        val file = File("build/screens/icon-masks.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG,100,it) }
        out.recycle()
    }

    @Test fun boundedDecode() {
        val src = File(app.cacheDir,"test.jpg")
        val photo = Bitmap.createBitmap(2040,3000,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        canvas.drawColor(Color.WHITE)
        canvas.drawRect(800f,500f,1240f,2500f,Paint().apply { color=Color.RED })
        src.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG,94,it) }
        photo.recycle()
        val full = BitmapFactory.decodeFile(src.path)
        val before = full.allocationByteCount
        full.recycle()
        for ((w,h) in listOf(1080 to 2400,1440 to 3120,720 to 1600,2400 to 1080,360 to 480)) {
            val bitmap = FrameDecoder.load(src,w,h,4_600_000)!!
            println("FRAME "+w+"x"+h+" original="+before+" actual="+bitmap.allocationByteCount)
            assertTrue(bitmap.allocationByteCount < before)
            assertTrue(kotlin.math.abs(bitmap.width.toFloat()/bitmap.height-w.toFloat()/h)<0.004)
            assertTrue(Color.green(bitmap.getPixel(bitmap.width/2,bitmap.height/2))<20)
            bitmap.recycle()
        }
        src.delete()
        assertNull(FrameDecoder.load(src,1080,2400,4_600_000))
    }

    @Test fun metadataReuseAndInvalidation() {
        val storage = Storage(app)
        val first = Paper(File(app.filesDir,"pictures/first"),"First",Schedule(Mode.APPEARANCE,emptyList(),0,1))
        storage.stage(first)
        val original = storage.get("preview")
        repeat(10000) { assertSame(original,storage.get("preview")) }
        val next = first.copy(title="New",folder=File(app.filesDir,"pictures/next"))
        storage.stage(next)
        assertEquals(next,storage.get("preview"))
        storage.discard()
        assertNull(storage.get("preview"))
    }
}
