package app.daylight

import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.os.*
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.time.ZonedDateTime
import kotlin.math.max

class DayService : WallpaperService() {
    companion object {
        internal var bound = 0
            private set
    }
    private val engines = mutableSetOf<DayEngine>()
    override fun onCreateEngine(): Engine = DayEngine()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        engines.forEach { it.refresh() }
    }

    private inner class DayEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {
        private val store = Storage(this@DayService)
        private val thread = HandlerThread("Wallpaper draw",Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
        private val worker = Handler(thread.looper)
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private var last = ""
        @Volatile private var surfaceVersion = 0
        private var drawnVersion = -1
        @Volatile private var showing = false
        @Volatile private var ready = false
        @Volatile private var generation = 0
        private var preview = false
        private val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            preview = isPreview
            if (!preview) bound++
            engines += this
            setOffsetNotificationsEnabled(false)
            store.prefs.registerOnSharedPreferenceChangeListener(this)
            registerReceiver(receiver, IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
            })
        }

        override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
            if (key == "current" || preview) refresh()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            showing = visible
            if (visible && !preview && store.get("pending") != null && store.confirmed(false))
                store.finish(true)
            refresh()
        }
        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder,format,width,height)
            ready = true
            refresh(true)
        }
        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = refresh(true)
        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            ready = false
            refresh()
            super.onSurfaceDestroyed(holder)
        }

        fun refresh(force: Boolean = false) {
            if (force) surfaceVersion++
            val token = ++generation
            worker.removeCallbacksAndMessages(null)
            if (ready && (showing || force)) worker.post { render(token,force) }
        }

        private fun render(token: Int, force: Boolean, attempts: Int = 0) {
            if (generation != token || !ready) return
            val paper = (if (preview) store.get("pending") else null) ?: store.get("current")
            val now = ZonedDateTime.now()
            val index = paper?.schedule?.select(now,nightMode(),paper.place)
            val path = if (index != null) paper.image(index).path else ""
            val version = surfaceVersion
            if (force || version != drawnVersion || path != last || last.isEmpty()) {
                val bitmap = try {
                    if (path.isEmpty()) null else BitmapFactory.decodeFile(path)
                } catch (_: OutOfMemoryError) { null }
                try {
                    if (generation != token || !ready) return
                    val holder = surfaceHolder
                    val canvas = holder.lockCanvas() ?: run {
                        if (showing && attempts < 3)
                            worker.postDelayed({ render(token,true,attempts+1) },250)
                        return
                    }
                    try {
                        canvas.drawColor(Color.rgb(24,24,24))
                        if (bitmap == null) {
                            paint.color = Color.WHITE
                            paint.textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,17f,resources.displayMetrics)
                            paint.textAlign = Paint.Align.CENTER
                            canvas.drawText(getString(R.string.open_app),canvas.width/2f,canvas.height/2f,paint)
                        } else {
                            val scale = max(canvas.width.toFloat()/bitmap.width,canvas.height.toFloat()/bitmap.height)
                            val x = (canvas.width - scale*bitmap.width)/2
                            val y = (canvas.height - scale*bitmap.height)/2
                            canvas.drawBitmap(bitmap,null,RectF(x,y,canvas.width-x,canvas.height-y),paint)
                            last = path
                            drawnVersion = version
                        }
                    } finally { holder.unlockCanvasAndPost(canvas) }
                } catch (_: RuntimeException) { last = "" }
                finally { bitmap?.recycle() }
            }
            if (token == generation && ready && showing && paper != null && paper.schedule.mode != Mode.APPEARANCE) {
                worker.postDelayed({ render(token,false) },60000L - System.currentTimeMillis() % 60000L)
            }
        }

        override fun onDestroy() {
            ready = false
            refresh()
            if (!preview) bound--
            engines -= this
            unregisterReceiver(receiver)
            store.prefs.unregisterOnSharedPreferenceChangeListener(this)
            thread.quitSafely()
            super.onDestroy()
        }
    }
}
