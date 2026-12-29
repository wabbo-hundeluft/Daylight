package app.daylight

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import java.io.File
import java.time.Duration
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import org.robolectric.shadows.ShadowChoreographer

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="de-rDE-w360dp-h800dp-normal-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoadingTest {
    @Test fun importSequence() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val controller=Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity=controller.get()
        val root=activity.window.decorView
        val vm=ViewModelProvider(activity)[Model::class.java]
        val frames=File("build/loading").apply { mkdirs() }
        val bitmap=Bitmap.createBitmap(360,800,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val sky=mutableSetOf<Int>()
        repeat(116) { n ->
            if(n==10) vm.busy=true
            if(n>=16) vm.progress=((n-16)*16/99) to 16
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64))
            root.draw(canvas)
            if(n>28) sky.add(bitmap.getPixel(180,245))
            File(frames,"%03d.png".format(n)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        Assert.assertTrue("Sky should change throughout the cycle: "+sky.size,sky.size>10)
        bitmap.recycle()
        controller.pause().stop().destroy()
    }
}
