package app.daylight

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CodecTest {
    @Test fun importRealHeifWithPlatformCodec() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext
        val storage = Storage(app)
        for (name in listOf("sun.heic","time.heic")) {
            val src = File(app.cacheDir,name)
            instrumentation.context.assets.open(name).use { input ->
                src.outputStream().use { input.copyTo(it) }
            }
            val original = src.readBytes()
            try {
                val p = runBlocking { storage.prepare(Uri.fromFile(src)) }
                try {
                    assertArrayEquals(original,src.readBytes())
                    assertEquals(2,p.schedule.indices.size)
                    val day = BitmapFactory.decodeFile(p.image(0).path)
                    val night = BitmapFactory.decodeFile(p.image(1).path)
                    assertNotNull(day)
                    assertNotNull(night)
                    assertFalse(day.sameAs(night))
                    day.recycle()
                    night.recycle()
                    assertFalse(File(p.folder,"source.heic").exists())
                } finally { p.folder.deleteRecursively() }
            } finally { src.delete() }
        }
    }
}
