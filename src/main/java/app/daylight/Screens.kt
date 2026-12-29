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
        val preview = vm.preview
        val paper = preview ?: vm.current
        val gallery=!vm.busy && preview==null && vm.collection.isNotEmpty() && (vm.gallery || vm.current==null)
        BackHandler(vm.busy || preview != null || (vm.gallery && vm.current!=null)) { vm.back() }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom=12.dp)) {
            Scene(Page(if(vm.busy) null else paper,preview!=null,vm.busy,gallery),
                { Triple(it.paper?.folder,it.preview,it.busy to it.gallery) }) { page ->
                Column(Modifier.fillMaxSize()) {
                    if(page.gallery) CollectionPage(vm,choose)
                    else if (page.paper == null) Welcome(page.busy,choose,vm::cancel,vm.progress)
                    else Detail(page.paper,page.preview,vm.active,vm::back,choose,activate,vm::stageCrop,vm)
                }
            }
        }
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
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.daylight_mark),
                    null,Modifier.size(42.dp),tint=ink)
                Copy("Daylight",20,true)
            }
            Spacer(Modifier.height(24.dp))
            if(busy) LoadingArt() else Cards()
            Spacer(Modifier.height(32.dp))
        }
        if (busy) {
            LoadingStatus(progress.first,progress.second)
        } else {
            Copy(words("Your day in a wallpaper.",if(large)"Dein Tag in Bildern." else "Dein Tag als Wallpaper."),
                32,true,center=true,modifier=Modifier.padding(horizontal=8.dp))
            Spacer(Modifier.height(12.dp))
            Copy(words("Import a dynamic macOS wallpaper and watch it change with the light.","Importiere ein dynamisches macOS-Wallpaper. Es verändert sich im Lauf des Tages."),
                color=muted,center=true,modifier=Modifier.padding(horizontal=8.dp))
        }
    }
    Column(Modifier.padding(start=24.dp,end=24.dp,top=16.dp)) {
        if (busy) Action(words("Cancel import","Import abbrechen"),true,cancel)
        else Action(words("Import wallpaper","Wallpaper importieren"),click=choose)
    }
}

@Composable private fun ColumnScope.Detail(p: Paper, preview: Boolean, active: Boolean, back: ()->Unit,
                                            choose: ()->Unit, activate: ()->Unit, saveCrop: (Crop)->Unit,vm:Model) {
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
        CropEditor(p.image(index),p.crop,visible,back,{ saveCrop(it); activate() }) {
            if (pair) BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=8.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant,CircleShape).padding(4.dp)) {
                val half = maxWidth/2
                val dx = animateDpAsState(if(night) half else 0.dp,spring(.9f,480f),label="Appearance")
                Box(Modifier.matchParentSize().offset { IntOffset(dx.value.roundToPx(),0) }) {
                    Box(Modifier.width(half).fillMaxHeight().shadow(2.dp,CircleShape).background(MaterialTheme.colorScheme.surface,CircleShape))
                }
                val tap = touch()
                Row {
                    listOf(words("Light","Hell"),words("Dark","Dunkel")).forEachIndexed { i,label ->
                        val checked = (i==1) == night
                        Row(Modifier.weight(1f).heightIn(min=48.dp).clip(CircleShape)
                            .semantics { selected=checked }.clickable { if(!checked) { tap();appearance=i } },
                            horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterHorizontally),
                            verticalAlignment=Alignment.CenterVertically) {
                            Sky(i==1,20)
                            Copy(label,14,checked)
                        }
                    }
                }
            } else Timeline(instant.hour*60+instant.minute) { minute=it }

        }
        return
    }

    Row(Modifier.fillMaxWidth().heightIn(min=62.dp).padding(horizontal=24.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Copy(words("Your wallpaper","Dein Wallpaper"),26,true)
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal=16.dp)) {
        val short = maxHeight < 455.dp || LocalDensity.current.fontScale > 1.45f || p.title.length > 32
        val area = if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(area.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            val bounds = if(short) Modifier.height(210.dp) else Modifier.weight(1f)
            val tap=touch()
            val edit=words("Adjust wallpaper","Wallpaper anpassen")
            Box(bounds.fillMaxWidth().clickable(onClickLabel=edit) { tap();saveCrop(p.crop) },contentAlignment=Alignment.Center) {
                val frame = if(p.crop == Crop()) Modifier.fillMaxSize() else Modifier.aspectRatio(displayAspect())
                if (visible) Photo(p.image(index),frame,p.crop)
            }
            Column(Modifier.padding(horizontal=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Copy(p.title,26,true,modifier=Modifier.weight(1f))
                    if (active) {
                        Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant,CircleShape)
                            .padding(horizontal=10.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                            Glyph("check",16)
                            Copy(words("Active","Aktiv"),13,true,modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
                        }
                    }
                }
                if(active && !pair) NextChange(p,visible,index) else Copy(when {
                    !active -> words("No longer active on this device.","Auf diesem Gerät nicht mehr aktiv.")
                    pair -> words("Follows your system theme.","Folgt dem Systemdesign.")
                    else -> words("Changes automatically throughout the day.","Passt sich automatisch dem Tagesverlauf an.")
                },14,color=muted)
            }
            if(vm.collection.isNotEmpty()) LibraryStrip(vm)
        }
    }
    ImportButton(choose)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Timeline(minute: Int, change: (Int)->Unit) {
    val label = words("Day preview","Tagesverlauf")
    val time = String.format(Locale.ROOT,"%02d:%02d",minute/60,minute%60)
    Column(Modifier.padding(horizontal=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Copy(label,14,color=muted)
            Copy(time,16,true)
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            val tick = ticks()
            Sky(false)
            Dial(minute.toFloat(),0f..1439f,Modifier.weight(1f).padding(horizontal=6.dp)
                .semantics { contentDescription=label; stateDescription=time }) {
                tick(minute/60,it.toInt()/60)
                change(it.toInt())
            }
            Sky(true)
        }
    }
}
