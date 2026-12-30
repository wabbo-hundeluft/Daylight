package app.daylight

import android.graphics.*
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.lifecycle.ViewModelProvider
import java.io.File
import java.time.Duration
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w412dp-h915dp-normal-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    @Test fun startAndPreview() = render("")

    internal fun render(suffix: String) {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        Updates(RuntimeEnvironment.getApplication()).prefs.edit()
            .putLong("last", System.currentTimeMillis()).apply()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val vm = ViewModelProvider(activity)[Model::class.java]
        val root = activity.window.decorView
        fun screenshot(name: String) {
            // The codec runs on Dispatchers.IO. Let both the real pool and the
            // virtual Android frame clock advance before checking the photograph.
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(70))
            val bitmap = Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            repeat(14) {
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(120))
                root.draw(canvas)
                Thread.sleep(70)
            }
            root.draw(canvas)
            val file = File("build/screens/$name$suffix.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            Assert.assertTrue(bitmap.width >= 360)
            if(name in setOf("welcome","active","collection","preview","appearance")) {
                val fill=Color.rgb(236,192,15)
                Assert.assertTrue("Black button text on $name",(bitmap.height-62..bitmap.height-34).any { y ->
                    (80 until bitmap.width-80).any { x -> bitmap.getPixel(x,y)==Color.BLACK }
                })
                for(y in bitmap.height-75 until bitmap.height-20)
                    Assert.assertEquals("Flat button fill on $name",fill,bitmap.getPixel(55,y))
            }
            if(name=="collection") {
                // Each item has a separate row, with the primary action fixed below.
                for (y in listOf(146,266,386,506))
                    Assert.assertNotEquals(bitmap.getPixel(10,y),bitmap.getPixel(54,y))
            } else Assert.assertNotEquals(bitmap.getPixel(10,100),bitmap.getPixel(bitmap.width/2,bitmap.height/3))
            if(name == "preview" || name == "active") {
                val sky = bitmap.getPixel(bitmap.width/2,135)
                val sand = bitmap.getPixel(bitmap.width/2,bitmap.height/2)
                Assert.assertNotEquals("Expected a visible photo on $name$suffix",sky,sand)
            }
        }
        screenshot("welcome")
        vm.busy=true
        vm.progress=5 to 16
        screenshot("loading")
        screenshot("loading-later")
        vm.busy=false
        val dir = File(activity.filesDir,"pictures/test").apply { mkdirs() }
        val s = Heif.inspect(File("src/test/resources/time.heic")).schedule
        val testPaper = Paper(dir,"Sahara",s)
        for(i in s.indices) activity.resources.openRawResource(R.drawable.dunes).use { input ->
            testPaper.image(i).outputStream().use { input.copyTo(it) }
        }
        vm.open(testPaper)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        Thread.sleep(250)
        screenshot("preview")
        fun drag(x: Float, y: Float, endX: Float, endY: Float) {
            val t = SystemClock.uptimeMillis()
            fun event(action: Int, f: Float) {
                val e = MotionEvent.obtain(t,t+(f*180).toLong(),action,x+(endX-x)*f,y+(endY-y)*f,0)
                root.dispatchTouchEvent(e)
                e.recycle()
            }
            event(MotionEvent.ACTION_DOWN,0f)
            if (x != endX || y != endY) for(i in 1..8) event(MotionEvent.ACTION_MOVE,i/8f)
            event(MotionEvent.ACTION_UP,1f)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(120))
        }
        val w = root.width.toFloat()
        val h = root.height.toFloat()
        fun feedback(view:android.view.View):List<Int> {
            val effect = Shadows.shadowOf(view).lastHapticFeedbackPerformed()
            return listOf(effect) + if(view is android.view.ViewGroup)
                (0 until view.childCount).flatMap { feedback(view.getChildAt(it)) } else emptyList()
        }
        drag(w*.28f,h-132f,w*.72f,h-132f)
        Assert.assertTrue("Expected a soft tick "+feedback(root),
            android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK in feedback(root))
        drag(w/2,h-36,w/2,h-36)
        Assert.assertEquals("Time scrubbing must preserve framing",testPaper.crop,vm.preview!!.crop)
        Assert.assertEquals(vm.preview,vm.store.get("preview"))
        Assert.assertTrue("Expected button haptic",android.view.HapticFeedbackConstants.VIRTUAL_KEY_RELEASE in feedback(root))
        vm.issue=null
        vm.panel=null
        vm.store.finish(false)
        vm.preview = testPaper.copy(schedule=Schedule(Mode.APPEARANCE,emptyList(),s.indices.first(),s.indices.last()))
        screenshot("appearance")
        vm.store.collect(testPaper)
        for ((i,title) in listOf("Dunes","Sand","Sunset").withIndex()) {
            val folder=File(activity.filesDir,"pictures/other$i").apply { mkdirs() }
            val other=testPaper.copy(folder=folder,title=title,crop=Crop(1.5f+i,.25f+i*.24f,.68f))
            for(j in s.indices) testPaper.image(j).copyTo(other.image(j))
            vm.store.collect(other)
        }
        vm.reload()
        vm.current = testPaper
        vm.preview = null
        vm.active = true
        screenshot("active")
        val updates=Updates(activity)
        updates.prefs.edit().putString("latest","v1.6.0").apply()
        screenshot("update")
        val old=BitmapFactory.decodeFile("build/screens/active$suffix.png")
        val fresh=BitmapFactory.decodeFile("build/screens/update$suffix.png")
        Assert.assertTrue((0 until w.toInt()).any { x ->
            (0 until 48).any { y -> old.getPixel(x,y)!=fresh.getPixel(x,y) }
        })
        old.recycle()
        fresh.recycle()
        updates.prefs.edit().clear().apply()
        Assert.assertFalse(vm.gallery)
        drag(w/2,h-48,w/2,h-48)
        Assert.assertTrue("Switch opens the library",vm.gallery)
        screenshot("collection")
        drag(80f,153f,80f,153f)
        Assert.assertEquals(vm.collection.first(),vm.preview)
        vm.back()
        Assert.assertEquals(4,vm.store.library().size)
        controller.pause().stop().destroy()
    }

    @Test fun transaction() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = Storage(ctx)
        val s = Heif.inspect(File("src/test/resources/sun.heic")).schedule
        fun paper(name:String) = Paper(File(ctx.filesDir,"pictures/$name").apply { mkdirs() },name,s,Place(51.5,0.0))
        val old = paper("old")
        val next = paper("next")
        store.prefs.edit().putString("current",old.encode()).putString("pending",next.encode()).apply()
        store.stage(next)
        store.finish(false)
        Assert.assertEquals(old,store.get("current"))
        Assert.assertTrue(old.folder.exists())
        store.prefs.edit().putString("pending",next.encode()).apply()
        store.finish(true)
        Assert.assertEquals(next,store.get("current"))
        Assert.assertTrue(old.folder.exists())
        Assert.assertEquals(2,store.library().size)
        Assert.assertFalse(store.forget(next))
        Assert.assertTrue(store.forget(old))
        store.clean()
        Assert.assertFalse(old.folder.exists())
        Assert.assertNull(store.get("preview"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="de-rDE-w360dp-h800dp-normal-port-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompactTest {
    @Test fun compactDark() {
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,0f)
        ScreenTest().render("-dark-de")
    }
}
