package app.daylight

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

@Composable fun Daylight(vm: Model, choose: () -> Unit, activate: () -> Unit, locate: () -> Unit, city: (Place)->Unit) {
    Theme(isSystemInDarkTheme()) {
        val preview = vm.preview
        val paper = preview ?: vm.current
        BackHandler(vm.busy || preview != null) { vm.back() }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom=8.dp)) {
            if (vm.busy || paper == null) Welcome(vm.busy,choose,vm::cancel)
            else key(paper.folder,preview != null) {
                Detail(paper,preview != null,vm.active,vm::back,choose,activate,vm::stageCrop)
            }
        }
        if (vm.locating) AlertDialog(onDismissRequest={},confirmButton={},containerColor=MaterialTheme.colorScheme.surface,
            text={ Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)
                Copy(words("Finding your location…","Standort wird ermittelt …"))
            } })
        Sheets(vm,choose,activate,locate,city)
    }
}

@Composable fun ColumnScope.Welcome(busy: Boolean, choose: () -> Unit, cancel: () -> Unit) {
    val large = LocalDensity.current.fontScale >= 1.5f
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        if (!large) {
            Cards()
            Spacer(Modifier.height(48.dp))
        }
        if (busy) {
            CircularProgressIndicator(Modifier.size(32.dp),strokeWidth=2.dp)
            Spacer(Modifier.height(24.dp))
            Copy(words("Preparing your wallpaper…","Dein Wallpaper wird vorbereitet …"),20,true,center=true,
                modifier=Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else {
            Copy(words("A wallpaper that changes with your day.",if(large)"Dein Tag in Bildern." else "Dein Wallpaper lebt mit dem Tag."),
                32,true,center=true,modifier=Modifier.padding(horizontal=8.dp))
            Spacer(Modifier.height(12.dp))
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
                                            choose: ()->Unit, activate: ()->Unit, saveCrop: (Crop)->Unit) {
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
    var editIndex by rememberSaveable { mutableIntStateOf(-1) }
    if (editIndex >= 0) {
        if (visible) CropEditor(p.image(editIndex),p.crop,{ editIndex = -1 }) {
            editIndex = -1
            saveCrop(it)
        }
        return
    }
    Row(Modifier.fillMaxWidth().heightIn(min=60.dp).padding(start=if(preview)12.dp else 24.dp,end=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        if (preview) {
            val label = words("Back","Zurück")
            IconButton(back,Modifier.semantics { contentDescription=label }) { Glyph("back") }
            Copy(words("Preview","Vorschau"),20,true,modifier=Modifier.weight(1f))
        } else Copy(words("Your wallpaper","Dein Wallpaper"),26,true,modifier=Modifier.weight(1f))
        val cropLabel = words("Adjust crop","Bildausschnitt wählen")
        IconButton({ editIndex=index },Modifier.semantics { contentDescription=cropLabel }) { Glyph("crop") }
    }

    BoxWithConstraints(Modifier.weight(1f).padding(start=24.dp,end=24.dp,top=16.dp)) {
        val short = maxHeight < 450.dp || LocalDensity.current.fontScale > 1.45f || p.title.length > 32
        val area = if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(area.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            val bounds = if(short) Modifier.height((this@BoxWithConstraints.maxHeight*.45f).coerceAtLeast(150.dp)) else Modifier.weight(1f)
            Box(bounds.fillMaxWidth(),contentAlignment=Alignment.Center) {
                val frame = if(p.crop == Crop()) Modifier.fillMaxSize() else Modifier.aspectRatio(displayAspect())
                if (visible) Photo(p.image(index),frame,p.crop)
            }
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Copy(p.title,26,true,modifier=Modifier.weight(1f))
                    if (!preview && active) {
                        Glyph("check",18)
                        Copy(words("Active","Aktiv"),13,true,modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
                    }
                }
                Copy(when {
                    !preview && !active -> words("No longer active on this device.","Auf diesem Gerät nicht mehr aktiv.")
                    pair -> words("Follows your system theme.","Folgt dem Systemdesign.")
                    else -> words("Changes automatically throughout the day.","Passt sich automatisch dem Tagesverlauf an.")
                },14,color=muted)
            }
            if (preview && pair) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf(words("Light","Hell"),words("Dark","Dunkel")).forEachIndexed { i,label ->
                    val checked = (i==1) == night
                    val shape = RoundedCornerShape(12.dp)
                    Box(Modifier.weight(1f).heightIn(min=52.dp).clip(shape)
                        .then(if(checked) Modifier.border(1.dp,ink,shape) else Modifier.background(MaterialTheme.colorScheme.surfaceVariant))
                        .semantics { selected=checked }.clickable { appearance=i }.padding(12.dp),Alignment.Center) {
                        Copy(label,16,true)
                    }
                }
            } else if (preview) Timeline(instant.hour*60+instant.minute) { minute=it }
        }
    }
    Column(Modifier.padding(start=24.dp,end=24.dp,top=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if (preview) Action(words("Set wallpaper","Wallpaper aktivieren"),click=activate)
        else {
            if (!active) Action(words("Reactivate wallpaper","Erneut aktivieren"),click=activate)
            Action(words("Replace wallpaper","Wallpaper wechseln"),true,choose)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Timeline(minute: Int, change: (Int)->Unit) {
    val label = words("Day preview","Tagesverlauf")
    val time = String.format(Locale.ROOT,"%02d:%02d",minute/60,minute%60)
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Copy(label,14,color=muted)
            Copy(time,16,true)
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Glyph("sun")
            Slider(minute.toFloat(),{ change(it.toInt()) },Modifier.weight(1f).heightIn(min=48.dp)
                .semantics { contentDescription=label; stateDescription=time },
                valueRange=0f..1439f,
                thumb={ Box(Modifier.size(20.dp).shadow(3.dp,CircleShape).background(ink,CircleShape)
                    .border(3.dp,MaterialTheme.colorScheme.background,CircleShape)) },
                track={
                    Box(Modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.outline)) {
                        Box(Modifier.fillMaxWidth(minute/1439f).fillMaxHeight().background(ink))
                    }
                })
            Glyph("moon")
        }
    }
}
