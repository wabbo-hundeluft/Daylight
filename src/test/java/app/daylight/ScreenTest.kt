package app.daylight

import android.graphics.*
import android.os.Looper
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
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val vm = ViewModelProvider(activity)[Model::class.java]
        val root = activity.window.decorView
        fun screenshot(name: String) {
            // The codec runs on Dispatchers.IO. Let both the real pool and the
            // virtual Android frame clock advance before checking the photograph.
            repeat(10) {
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(120))
                Thread.sleep(65)
            }
            val bitmap = Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            val file = File("build/screens/$name$suffix.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            Assert.assertTrue(bitmap.width >= 360)
            Assert.assertNotEquals(bitmap.getPixel(10,100),bitmap.getPixel(bitmap.width/2,bitmap.height/3))
            if(name != "welcome") {
                Assert.assertNotEquals("View still shows welcome", bitmap.getPixel(8,108),bitmap.getPixel(48,108))
                val sky = bitmap.getPixel(48,180)
                val sand = bitmap.getPixel(48,bitmap.height/2)
                Assert.assertNotEquals("Expected a visible photo on $name$suffix",sky,sand)
            }
        }
        screenshot("welcome")
        val dir = File(activity.filesDir,"pictures/test").apply { mkdirs() }
        val s = Heif.inspect(File("src/test/resources/time.heic")).schedule
        val testPaper = Paper(dir,"Sahara",s)
        for(i in s.indices) activity.resources.openRawResource(R.drawable.dunes).use { input ->
            testPaper.image(i).outputStream().use { input.copyTo(it) }
        }
        vm.preview = testPaper
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        Thread.sleep(250)
        screenshot("preview")
        vm.current = testPaper
        vm.preview = null
        vm.active = true
        screenshot("active")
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
        Assert.assertFalse(old.folder.exists())
        Assert.assertNull(store.get("preview"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="de-rDE-w360dp-h800dp-normal-port-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompactTest {
    @Test fun compactDark() = ScreenTest().render("-dark-de")
}
