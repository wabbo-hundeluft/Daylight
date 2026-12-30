package app.daylight

import android.graphics.BitmapFactory
import android.net.Uri
import java.io.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w412dp-h915dp-normal-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GridTest {
    @Test fun dimensionsAndPadding() {
        val temp=File.createTempFile("grid",".bin")
        try {
            RandomAccessFile(temp,"rw").use { f ->
                fun grid(w:Int,h:Int,count:Int=80):TileGrid {
                    f.seek(0)
                    f.write(byteArrayOf(0,0,7,9))
                    f.writeShort(w)
                    f.writeShort(h)
                    return TileGrid.read(f,Extent(0,8),1024,768,ByteArray(23),List(count){Extent(0,1)})
                }
                assertEquals(10240,grid(10240,5760).width)
                assertThrows(IllegalArgumentException::class.java) { grid(10241,5760) }
                assertThrows(IllegalArgumentException::class.java) { grid(10240,5760,79) }
                assertThrows(IllegalArgumentException::class.java) { grid(10240,5000) }
            }
        } finally { temp.delete() }
    }

    // Private regression fixtures are provided locally, never packaged with Daylight.
    @Test fun actualImport() {
        val samples=System.getenv("DAYLIGHT_SAMPLES")
        assumeTrue(samples!=null)
        val storage=Storage(RuntimeEnvironment.getApplication())
        for ((name,width) in listOf("block" to 6000,"large" to 10240)) {
            val file=File(samples,"$name.heic")
            val c=Heif.inspect(file)
            assertEquals(Mode.SOLAR,c.schedule.mode)
            assertEquals(8,c.grids.size)
            assertTrue(c.grids.values.all { it.width==width && it.preferSoftware })
            val paper=runBlocking { storage.prepare(Uri.fromFile(file)) }
            try {
                val hashes=mutableSetOf<Int>()
                for (i in 0..7) {
                    val jpg=paper.image(i)
                    val bitmap=requireNotNull(BitmapFactory.decodeFile(jpg.path))
                    assertEquals(1920,bitmap.height)
                    assertEquals(if(width==6000) 2513 else 3413,bitmap.width)
                    assertTrue(hashes.add(jpg.readBytes().contentHashCode()))
                    bitmap.recycle()
                    jpg.copyTo(File("build/$name-$i.jpg"),overwrite=true)
                }
                val original=File(paper.folder,"original.heic")
                fun digest(f:File):ByteArray {
                    val hash=java.security.MessageDigest.getInstance("SHA-256")
                    f.inputStream().use { input ->
                        val buffer=ByteArray(65536)
                        while(true) {
                            val n=input.read(buffer)
                            if(n<0) break
                            hash.update(buffer,0,n)
                        }
                    }
                    return hash.digest()
                }
                assertArrayEquals(digest(file),digest(original))
                assertTrue(paper.image(0).delete()) // Force the high-detail path, no preview available.
                val cropped=paper.copy(crop=Crop(4f,.82f,.24f))
                var checks=0
                val result=requireNotNull(OriginalFrame.load(cropped,0,1440,3200) { checks++; true })
                assertEquals(if(width==6000) 1146 else 1440,result.height)
                assertEquals(if(width==6000) 516 else 648,result.width)
                assertTrue(checks in 2..10)
                result.recycle()
                assertNull(OriginalFrame.load(cropped,0,1440,3200) { false })
                val full=requireNotNull(OriginalFrame.load(paper,0,1440,3200) { true })
                assertEquals(3200,full.height)
                assertEquals(1440,full.width)
                full.recycle()
            } finally { paper.folder.deleteRecursively() }
        }
    }
}
