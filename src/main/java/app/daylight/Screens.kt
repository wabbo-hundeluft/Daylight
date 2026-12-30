package app.daylight

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.ZonedDateTime
import java.util.Locale

private data class Page(val paper:Paper?,val preview:Boolean,val busy:Boolean,val gallery:Boolean)

@Composable fun Daylight(vm: Model, choose: () -> Unit, activate: () -> Unit, locate: () -> Unit, city: (Place)->Unit) {
    Theme(isSystemInDarkTheme()) {
        val app=LocalContext.current.applicationContext
        val updates=remember(app) { Updates(app) }
        var updateSheet by remember { mutableStateOf(false) }
        var latest by remember { mutableStateOf(updates.available()) }
        var denied by remember { mutableStateOf(updates.prefs.getString("status",null)=="ACCESS") }
        val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
        DisposableEffect(updates) {
            val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener { _,_ ->
                latest=updates.available()
                denied=updates.prefs.getString("status",null)=="ACCESS"
            }
            updates.prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { updates.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        LaunchedEffect(state) {
            if(state==Lifecycle.State.RESUMED && updates.enabled()) {
                updates.schedule()
                updates.check()
            }
        }
        val preview = vm.preview
        val paper = preview ?: vm.current
        val gallery=!vm.busy && preview==null && vm.collection.isNotEmpty() && (vm.gallery || vm.current==null)
        BackHandler(vm.busy || preview != null || (vm.gallery && vm.current!=null)) { vm.back() }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom=20.dp)) {
            Scene(Page(if(vm.busy) null else paper,preview!=null,vm.busy,gallery),
                { Triple(it.paper?.folder,it.preview,it.busy to it.gallery) }) { page ->
                Column(Modifier.fillMaxSize()) {
                    if(page.gallery) CollectionPage(vm,choose) { updateSheet=true }
                    else if (page.paper == null) Welcome(page.busy,choose,vm::cancel,vm.progress)
                    else Detail(page.paper,page.preview,vm.active,vm::back,activate,vm)
                }
            }
            if(!gallery && !vm.busy && preview==null) {
                val tap=touch()
                TextButton({ tap();updateSheet=true },Modifier.align(Alignment.TopCenter)) {
                    Copy(when {
                        denied -> words("Check GitHub access","GitHub-Zugriff prüfen")
                        latest!=null -> words("Update available","Update verfügbar")
                        else -> "Updates"
                    },14,latest!=null,if(latest!=null) ink else muted)
                }
            }
        }
        if(updateSheet) UpdateSheet(updates) { updateSheet=false }
        if (vm.locating) AlertDialog(onDismissRequest={},confirmButton={},containerColor=MaterialTheme.colorScheme.surface,
            text={ Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)
                Copy(words("Finding your location…","Standort wird ermittelt …"))
            } })
        Sheets(vm,choose,activate,locate,city)
        if(!gallery && vm.active && vm.current!=null && !vm.busy && preview==null && vm.issue==null && vm.panel==null && !vm.locating) BatteryNotice(vm.store)
    }
}

@Composable fun ColumnScope.Welcome(busy: Boolean, choose: () -> Unit, cancel: () -> Unit, progress: Pair<Int,Int>) {
    val large = LocalDensity.current.fontScale >= 1.5f
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        if (!large) {
            if(busy) LoadingArt() else Cards()
            Spacer(Modifier.height(56.dp))
        }
        if (busy) {
            LoadingStatus(progress.first,progress.second)
        } else {
            Copy(words("A wallpaper that changes with your day.",if(large)"Dein Tag in Bildern." else "Dein Wallpaper lebt mit dem Tag."),
                32,true,center=true,modifier=Modifier.padding(horizontal=8.dp))
            Spacer(Modifier.height(16.dp))
            Copy(words("Bring your dynamic macOS wallpaper to Android.","Importiere ein dynamisches macOS-Wallpaper für dein Android-Smartphone."),
                color=muted,center=true,modifier=Modifier.padding(horizontal=8.dp))
        }
    }
    Column(Modifier.padding(start=24.dp,end=24.dp,top=16.dp)) {
        if (busy) Action(words("Cancel import","Import abbrechen"),true,cancel)
        else Action(words("Import wallpaper","Wallpaper importieren"),click=choose)
    }
}

@Composable private fun ColumnScope.Detail(p: Paper, preview: Boolean, active: Boolean, back: ()->Unit,
                                            activate: ()->Unit,vm:Model) {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val visible = lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val dark = isSystemInDarkTheme()
    var minute by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(visible,p,dark,minute < 0) {
        if (!visible || minute >= 0) return@LaunchedEffect
        while (true) {
            now = ZonedDateTime.now()
            val next = p.schedule.plan(now,dark,p.place).nextMillis ?: break
            val ms = System.currentTimeMillis()
            val deadline = if (preview) minOf(next,ms - ms%60000 + 60000) else next
            delay((deadline-ms).coerceAtLeast(1L))
        }
    }
    var appearance by rememberSaveable { mutableIntStateOf(-1) }
    val night = if (appearance < 0) dark else appearance == 1
    val instant = if (minute < 0) now else now.withHour(minute/60).withMinute(minute%60).withSecond(0)
    val index = remember(p,instant,night) { p.schedule.select(instant,night,p.place) }
    val pair = p.schedule.mode == Mode.APPEARANCE
    if(preview) {
        Row(Modifier.fillMaxWidth().heightIn(min=68.dp).padding(horizontal=12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            RoundAction("back",words("Back","Zurück"),back)
            Copy(words("Preview","Vorschau"),18,true,center=true,modifier=Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal=24.dp)) {
        val short=maxHeight<430.dp || LocalDensity.current.fontScale>1.45f || (!preview && p.title.length>32)
        val height=maxHeight
        val area=if(short) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(area.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
            Spacer(Modifier.height(if(preview) 12.dp else 60.dp))
            val bounds=if(short) Modifier.height((height*.58f).coerceIn(200.dp,390.dp)) else Modifier.weight(1f)
            Box(bounds.fillMaxWidth(),contentAlignment=Alignment.Center) {
                val frame=Modifier.aspectRatio(displayAspect()).shadow(10.dp,RoundedCornerShape(20.dp))
                if(visible) Photo(p.image(index),frame,p.crop)
            }
            Spacer(Modifier.height(if(preview) 32.dp else 40.dp))
            if(preview) {
                if(pair) Appearance(night) { appearance=it }
                else Timeline(instant.hour*60+instant.minute) { minute=it }
            } else {
                Copy(p.title,26,true,center=true)
                Spacer(Modifier.height(10.dp))
                if(active && !pair) NextChange(p,visible,index)
                else Copy(if(active) words("Follows your system theme.","Folgt dem Systemdesign.")
                    else words("No longer active on this device.","Auf diesem Gerät nicht mehr aktiv."),
                    16,color=muted,center=true)
            }
            Spacer(Modifier.height(if(preview) 8.dp else 24.dp))
        }
    }
    if(preview) Footer(words("Set wallpaper","Wallpaper festlegen"),activate)
    else Footer(words("Switch wallpaper","Wallpaper wechseln")) { vm.gallery=true }
}

@Composable private fun Appearance(night:Boolean,change:(Int)->Unit) {
    val tap=touch()
    BoxWithConstraints(Modifier.widthIn(max=300.dp).fillMaxWidth()) {
        val half=maxWidth/2
        val dx=animateDpAsState(if(night) half else 0.dp,spring(.9f,480f),label="Appearance")
        HorizontalDivider(Modifier.align(Alignment.BottomCenter),color=MaterialTheme.colorScheme.outline)
        Box(Modifier.align(Alignment.BottomStart).offset { IntOffset(dx.value.roundToPx(),0) }
            .width(half).height(2.dp).background(ink))
        Row {
            listOf(words("Light","Hell"),words("Dark","Dunkel")).forEachIndexed { i,label ->
                val checked=(i==1)==night
                Box(Modifier.weight(1f).heightIn(min=54.dp).semantics { selected=checked }
                    .clickable { if(!checked) { tap();change(i) } },Alignment.Center) {
                    Copy(label,16,checked,if(checked) ink else muted)
                }
            }
        }
    }
}

@Composable private fun Timeline(minute:Int,change:(Int)->Unit) {
    val label=words("Day preview","Tagesverlauf")
    val time=String.format(Locale.ROOT,"%02d:%02d",minute/60,minute%60)
    Column(horizontalAlignment=Alignment.CenterHorizontally) {
        Copy(time,18,true)
        Row(verticalAlignment=Alignment.CenterVertically) {
            val tick=ticks()
            Glyph("sun")
            Dial(minute.toFloat(),0f..1439f,Modifier.weight(1f).padding(horizontal=10.dp)
                .semantics { contentDescription=label; stateDescription=time }) {
                tick(minute/60,it.toInt()/60)
                change(it.toInt())
            }
            Glyph("moon")
        }
    }
}

@Composable internal fun displayAspect(): Float {
    val root = LocalView.current.rootView
    val configuration = LocalConfiguration.current
    return if (root.width > 0 && root.height > 0) root.width.toFloat()/root.height
        else configuration.screenWidthDp.toFloat()/configuration.screenHeightDp.coerceAtLeast(1)
}
