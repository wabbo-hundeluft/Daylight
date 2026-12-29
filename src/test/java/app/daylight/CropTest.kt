package app.daylight

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CropTest {
    @Test fun boundedAfterFiftyThousandGestures() {
        val rng = Random(42)
        var crop = Crop()
        repeat(50000) {
            val w = rng.nextInt(1,8000)
            val h = rng.nextInt(1,8000)
            val target = .35f + rng.nextFloat()*2.5f
            val source = w.toFloat()/h
            crop = crop.move(source,target,rng.nextFloat()*6f,
                rng.nextFloat()-.5f,rng.nextFloat()-.5f,rng.nextFloat(),rng.nextFloat())
            assertTrue(crop.zoom in 1f..4f)
            val rect = crop.window(source,target).pixels(w,h)
            assertTrue(rect.width>0 && rect.height>0)
            assertTrue(rect.left>=0 && rect.top>=0)
            assertTrue(rect.left+rect.width<=w && rect.top+rect.height<=h)
        }
    }

    @Test fun edgesAndReset() {
        val crop = Crop()
        val left = crop.move(2f,.5f,1f,5f,0f)
        val right = crop.move(2f,.5f,1f,-5f,0f)
        assertEquals(0,left.window(2f,.5f).pixels(4000,2000).left)
        assertEquals(3000,right.window(2f,.5f).pixels(4000,2000).left)
        assertEquals(Crop.Region(1500,0,1000,2000),crop.window(2f,.5f).pixels(4000,2000))
    }

    @Test fun pinchKeepsFocus() {
        val before = Crop()
        val after = before.move(1.7f,.45f,2.4f,focusX=.72f,focusY=.37f)
        val a = before.window(1.7f,.45f)
        val b = after.window(1.7f,.45f)
        assertEquals(a.left+a.width*.72f,b.left+b.width*.72f,.00001f)
        assertEquals(a.top+a.height*.37f,b.top+b.height*.37f,.00001f)
    }

    @Test fun sameCenterAcrossResolutions() {
        val crop = Crop(2.5f,.28f,.61f)
        val small = crop.window(2f,.45f).pixels(2000,1000)
        val large = crop.window(2f,.45f).pixels(6000,3000)
        assertEquals(small.left*3,large.left)
        assertEquals(small.top*3,large.top)
        assertEquals(small.width*3,large.width)
        assertEquals(small.height*3,large.height)
    }
}
