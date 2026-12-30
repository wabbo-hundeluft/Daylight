package app.daylight

import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.os.*
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.view.MotionEvent
import java.time.ZonedDateTime
import kotlin.math.max

class DayService : WallpaperService(), SharedPreferences.OnSharedPreferenceChangeListener {
    companion object {
        internal var bound = 0
            private set
    }

    private val engines = mutableSetOf<DayEngine>()
    private val store by lazy { Storage(this) }
    // Serialize full-sized decodes across home, lock screen and Android's preview.
    private val thread = HandlerThread("Wallpaper draw",Process.THREAD_PRIORITY_BACKGROUND)
    private var screenOn = true
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> screenOn = false
                Intent.ACTION_SCREEN_ON -> screenOn = true
            }
            engines.forEach { it.refresh(waking = intent.action == Intent.ACTION_SCREEN_ON) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        thread.start()
        screenOn = getSystemService(PowerManager::class.java).isInteractive
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        })
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        engines.forEach {
            if (key == null || key == "current" || (key == "pending" && it.preview)) it.refresh()
        }
    }

    override fun onCreateEngine(): Engine = DayEngine()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        engines.forEach { it.refresh() }
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onDestroy()
        thread.quitSafely()
    }

    private inner class DayEngine : Engine() {
        // A separate Handler per Engine keeps callback cancellation independent.
        private val worker = Handler(thread.looper)
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private var last: String? = null
        private var lastCrop: Crop? = null
        private var drawnVersion = -1
        private var refineDrawnFrame = false
        // Kept until a frame is posted so overlapping wake callbacks can replace a pending draw.
        @Volatile private var quickFrame = true
        private var surfaceVersion = 0
        private var showing = false
        private var ready = false
        private var width = 0
        private var height = 0
        @Volatile private var generation = 0
        var preview = false
            private set

        // The engine thread owns the overview. The main thread handles pointer input.
        private var overview: Bitmap? = null
        private var overviewPath: String? = null
        @Volatile private var sourceRatio = 0f
        @Volatile private var draft: Crop? = null
        private var gesture: PreviewGesture? = null

        override fun onTouchEvent(event: MotionEvent) {
            if (!preview || !ready || !showing) return
            if (event.actionMasked == MotionEvent.ACTION_DOWN && sourceRatio > 0f)
                gesture = store.get("pending")?.let { PreviewGesture(it,sourceRatio) }
            val session = gesture ?: return
            when(event.actionMasked) {
                MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                    draft=null
                    gesture=null
                    if(event.actionMasked==MotionEvent.ACTION_UP && session.crop!=session.original.crop)
                        store.adjustPending(session.original,session.crop)
                    refresh()
                }
                else -> {
                    session.update(event,width,height)
                    if(event.actionMasked==MotionEvent.ACTION_MOVE && session.crop!=draft) {
                        draft=session.crop
                        refresh()
                    }
                }
            }
        }

        private fun clearOverview() {
            overview?.recycle()
            overview=null
            overviewPath=null
            sourceRatio=0f
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            preview = isPreview
            if (preview) setTouchEventsEnabled(true) else bound++
            engines += this
            setOffsetNotificationsEnabled(false)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible && !showing) quickFrame = true
            showing = visible
            if (visible && !preview && store.prefs.contains("pending") && store.confirmed(false))
                store.finish(true)
            refresh()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder,format,width,height)
            this.width = width
            this.height = height
            ready = width > 0 && height > 0
            refresh(true)
        }
        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = refresh(true)
        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            ready = false
            refresh()
            super.onSurfaceDestroyed(holder)
        }

        fun refresh(force: Boolean = false, waking: Boolean = false) {
            if (waking) quickFrame = true
            if (force) surfaceVersion++
            val token = ++generation
            worker.removeCallbacksAndMessages(null)
            val live = screenOn && showing
            if (!ready || (!live && !force)) {
                if(preview) {
                    gesture=null
                    draft=null
                    worker.post { clearOverview() }
                }
                return
            }
            val version = surfaceVersion
            val w = width
            val h = height
            worker.post { render(token,version,w,h,live) }
        }

        private fun render(token: Int, version: Int, w: Int, h: Int, live: Boolean, failures: Int = 0) {
            if (generation != token) return
            var next: Long? = null
            var success = false
            try {
                val paper = (if (preview) store.get("pending") else null) ?: store.get("current")
                val plan = paper?.schedule?.plan(ZonedDateTime.now(),nightMode(),paper.place)
                next = plan?.nextMillis
                val file = if (plan != null) paper.image(plan.index) else null
                val framing=draft ?: paper?.crop
                if (version == drawnVersion && last == file?.path && lastCrop == framing &&
                    (!preview || overview != null)) {
                    success = true
                } else {
                    if(preview && file!=null && overviewPath!=file.path) {
                        clearOverview()
                        overview=FrameDecoder.overview(file)
                        overview?.let {
                            sourceRatio=it.width.toFloat()/it.height
                            overviewPath=file.path
                        }
                    }
                    val cached=overview
                    val fast = quickFrame && !preview
                    var usedQuickFrame = false
                    val bitmap = cached ?: file?.let decode@{
                        val activePaper = requireNotNull(paper)
                        val crop = activePaper.crop
                        if (fast) {
                            FrameDecoder.load(it,w,h,4_600_000,crop)?.let { quick ->
                                usedQuickFrame = true
                                return@decode quick
                            }
                        }
                        if (token != generation) return
                        val original = if (!preview && plan != null)
                            OriginalFrame.load(activePaper,plan.index,w,h) { token == generation } else null
                        if (token != generation) { original?.recycle(); return }
                        original ?: if (!fast) FrameDecoder.load(it,w,h,4_600_000,crop) else null
                    }
                    try {
                        // Keep the last good frame on transient I/O or surface failures.
                        if (token != generation) return
                        if (file == null || bitmap != null) {
                            success = draw(bitmap,if(cached!=null) framing else null)
                            if (success) {
                                last = file?.path
                                lastCrop = framing
                                drawnVersion = version
                                refineDrawnFrame = usedQuickFrame
                            }
                        }
                    } finally { if(cached==null) bitmap?.recycle() }
                }
                if (success && token == generation) {
                    if (live) quickFrame = false
                    if (live && refineDrawnFrame && paper != null && plan != null) {
                        // Let the first frame reach the screen before decoding the original.
                        worker.postDelayed({ refine(token,paper,plan.index,w,h) }, 120L)
                    }
                }
            } catch (_: RuntimeException) {
                // A surface may be replaced between lockCanvas and unlockCanvasAndPost.
            }
            if (!live || token != generation) return
            val delay = if (!success) {
                minOf(300_000L, 500L shl failures.coerceAtMost(10))
            } else {
                val deadline = next ?: return
                (deadline - System.currentTimeMillis()).coerceAtLeast(1L)
            }
            worker.postDelayed({
                render(token,version,w,h,true,if (success) 0 else failures + 1)
            },delay)
        }

        private fun refine(token: Int, paper: Paper, index: Int, w: Int, h: Int) {
            if (token != generation) return
            val sharp = OriginalFrame.load(paper,index,w,h) { token == generation }
            try {
                if (token == generation) {
                    if (sharp != null) draw(sharp,null)
                    refineDrawnFrame = false
                }
            } catch (_: RuntimeException) {
                // A surface refresh will request the current frame again.
            } finally {
                sharp?.recycle()
            }
        }

        private fun draw(bitmap: Bitmap?, framing:Crop?): Boolean {
            val holder = surfaceHolder
            val canvas = holder.lockCanvas() ?: return false
            try {
                if (bitmap == null) {
                    canvas.drawColor(Color.BLACK)
                    paint.color = Color.WHITE
                    paint.textSize = android.util.TypedValue.applyDimension(
                        android.util.TypedValue.COMPLEX_UNIT_SP,17f,resources.displayMetrics)
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText(getString(R.string.open_app),canvas.width/2f,canvas.height/2f,paint)
                } else if (framing!=null) {
                    val r=framing.window(bitmap.width.toFloat()/bitmap.height,canvas.width.toFloat()/canvas.height)
                        .pixels(bitmap.width,bitmap.height)
                    canvas.drawBitmap(bitmap,Rect(r.left,r.top,r.left+r.width,r.top+r.height),
                        Rect(0,0,canvas.width,canvas.height),paint)
                } else {
                    val scale = max(canvas.width.toFloat()/bitmap.width,canvas.height.toFloat()/bitmap.height)
                    val x = (canvas.width - scale*bitmap.width)/2
                    val y = (canvas.height - scale*bitmap.height)/2
                    canvas.drawBitmap(bitmap,null,RectF(x,y,canvas.width-x,canvas.height-y),paint)
                }
            } finally { holder.unlockCanvasAndPost(canvas) }
            return true
        }

        override fun onDestroy() {
            ready = false
            refresh()
            if (!preview) bound--
            engines -= this
            super.onDestroy()
        }
    }
}
