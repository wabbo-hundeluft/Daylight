package app.daylight

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.WallpaperManager
import android.content.*
import android.content.pm.PackageManager
import android.location.*
import android.net.Uri
import android.os.*
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.lifecycle.*
import kotlinx.coroutines.*
import kotlin.coroutines.resume

enum class Panel { SUN, CITY }

class Model(app: Application) : AndroidViewModel(app) {
    val store = Storage(app)
    var current by mutableStateOf(store.get("current"))
    var preview by mutableStateOf(store.get("preview"))
    var active by mutableStateOf(store.active())
    var issue by mutableStateOf<Issue?>(null)
    var panel by mutableStateOf<Panel?>(null)
    var progress by mutableStateOf(0 to 0)
    var busy by mutableStateOf(false)
    var locating by mutableStateOf(false)
    private var work: Job? = null
    var gallery by mutableStateOf(false)
    var collection by mutableStateOf(emptyList<Paper>())
        private set
    init {
        current?.let(store::collect)
        preview?.let(store::collect)
        reload()
        store.clean()
    }
    fun reload() { collection=store.library() }
    fun open(p:Paper) {
        store.stage(p)
        preview=p
    }
    fun remove(p:Paper) {
        if(store.forget(p)) {
            reload()
            viewModelScope.launch(Dispatchers.IO) { p.folder.deleteRecursively() }
        }
    }

    fun load(uri: Uri?) {
        if (uri == null) return
        progress=0 to 0
        busy = true
        work = viewModelScope.launch {
            try {
                val p = store.prepare(uri) { done,total -> progress=done to total }
                store.collect(p)
                reload()
                store.stage(p)
                preview = p
            } catch (p: Problem) { issue = p.issue }
            catch (_: CancellationException) { issue = Issue.CANCELED }
            finally { busy = false }
        }
    }

    fun stageCrop(crop: Crop) {
        val paper = preview ?: current ?: return
        val updated = paper.copy(crop = crop)
        store.stage(updated)
        preview = updated
    }

    fun cancel() { work?.cancel() }
    fun back() {
        when {
            issue != null -> issue = null
            panel != null -> panel = null
            busy -> cancel()
            preview != null -> { preview = null; store.discard() }
            gallery -> gallery=false
        }
    }

    fun complete(ok: Boolean) {
        gallery=false
        reload()
        if (store.get("pending") == null) {
            active = store.active()
            current = store.get("current")
            preview = store.get("preview")
            return
        }
        active = store.active()
        val accepted = store.confirmed(ok)
        store.finish(accepted)
        reload()
        if (accepted) {
            current = store.get("current")
            preview = null
        } else issue = Issue.ACTIVATION
    }
}

class MainActivity : ComponentActivity() {
    private val vm by viewModels<Model>()
    private val picker = registerForActivityResult(OpenDocument()) { vm.load(it) }
    private val apply = registerForActivityResult(StartActivityForResult()) {
        val ok = it.resultCode == RESULT_OK
        lifecycleScope.launch {
            // Some launchers bind the service just after reporting the result.
            for (attempt in 1..10) {
                if (vm.store.confirmed(ok) || vm.store.get("pending") == null) break
                delay(180)
            }
            vm.complete(ok)
        }
    }
    private val location = registerForActivityResult(RequestPermission()) {
        if (it) locate() else vm.issue = Issue.LOCATION
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Daylight(vm,::choose,::activate,{
                vm.panel = null
                location.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },::usePlace)
        }
    }
    override fun onResume() {
        super.onResume()
        vm.active = vm.store.active()
        vm.reload()
        if (vm.store.get("pending") != null && vm.store.confirmed(false)) vm.complete(false)
        vm.current = vm.store.get("current")
        vm.preview = vm.store.get("preview")
    }

    private fun choose() {
        runCatching { picker.launch(arrayOf("image/heic","image/heif","image/heic-sequence","image/heif-sequence","application/octet-stream")) }
            .onFailure { vm.issue = Issue.FORMAT }
    }

    private fun activate() {
        val paper = vm.preview ?: vm.current ?: return
        if (paper.schedule.mode == Mode.SOLAR && paper.place == null) {
            vm.panel = Panel.SUN
            return
        }
        try {
            val wm = vm.store.manager
            if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed ||
                !packageManager.hasSystemFeature(PackageManager.FEATURE_LIVE_WALLPAPER)) {
                vm.issue = Issue.UNSUPPORTED
                return
            }
            vm.store.begin(paper)
            apply.launch(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,DayService::class.java)))
        } catch (_: Exception) {
            vm.store.finish(false)
            vm.issue = Issue.UNSUPPORTED
        }
    }

    private fun usePlace(place: Place) {
        val paper = vm.preview ?: return
        val updated = paper.copy(place = place)
        vm.preview = updated
        vm.store.stage(updated)
        vm.panel = null
        activate()
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun locate() {
        val lm = getSystemService(LocationManager::class.java)
        lifecycleScope.launch {
            vm.locating = true
            val point = try {
                withTimeoutOrNull(12000) {
                    val providers = lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER }
                    val cached = providers.mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.elapsedRealtimeNanos }
                    if (cached != null && SystemClock.elapsedRealtimeNanos()-cached.elapsedRealtimeNanos < 86_400_000_000_000L)
                        cached
                    else {
                        val provider = listOf("fused",LocationManager.NETWORK_PROVIDER,LocationManager.GPS_PROVIDER)
                            .firstOrNull { it in providers } ?: return@withTimeoutOrNull null
                        suspendCancellableCoroutine<Location?> { cont ->
                            if (Build.VERSION.SDK_INT >= 30) {
                                val signal = CancellationSignal()
                                cont.invokeOnCancellation { signal.cancel() }
                                lm.getCurrentLocation(provider,signal,mainExecutor) { cont.resume(it) }
                            } else {
                                val listener = object : LocationListener {
                                    override fun onLocationChanged(p: Location) { if (cont.isActive) cont.resume(p) }
                                    override fun onProviderEnabled(s: String) {}
                                    override fun onProviderDisabled(s: String) {}
                                    override fun onStatusChanged(s: String?, status: Int, extras: Bundle?) {}
                                }
                                lm.requestSingleUpdate(provider,listener,mainLooper)
                                cont.invokeOnCancellation { lm.removeUpdates(listener) }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
            finally { vm.locating = false }
            if (point == null) vm.issue = Issue.LOCATION
            else usePlace(Place(Math.round(point.latitude*10)/10.0,Math.round(point.longitude*10)/10.0))
        }
    }
}
