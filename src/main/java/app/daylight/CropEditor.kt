package app.daylight

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale

@Composable internal fun displayAspect(): Float {
    val root = LocalView.current.rootView
    val configuration = LocalConfiguration.current
    return if (root.width > 0 && root.height > 0) root.width.toFloat()/root.height
        else configuration.screenWidthDp.toFloat()/configuration.screenHeightDp.coerceAtLeast(1)
}

private val cropSaver = listSaver<Crop,Float>(
    save = { listOf(it.zoom,it.cx,it.cy) },
    restore = { Crop(it[0],it[1],it[2]) }
)

@Composable internal fun CropEditor(file: File, initial: Crop, cancel: () -> Unit, done: (Crop) -> Unit) {
    BackHandler { cancel() }
    var crop by rememberSaveable(stateSaver=cropSaver) { mutableStateOf(initial) }
    var photo by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file) {
        photo = withContext(Dispatchers.IO) { FrameDecoder.overview(file)?.asImageBitmap() }
        failed = photo == null
    }
    val ratio = displayAspect()
    val backLabel = words("Cancel","Abbrechen")
    val hint = words("Drag to move. Pinch to zoom.","Verschieben und mit zwei Fingern zoomen.")
    val description = words("Wallpaper crop","Bildausschnitt")
    val left = words("Move view left","Ausschnitt nach links")
    val right = words("Move view right","Ausschnitt nach rechts")
    val up = words("Move view up","Ausschnitt nach oben")
    val down = words("Move view down","Ausschnitt nach unten")
    val zoomLabel = words("Zoom","Vergrößerung")
    val factor = String.format(LocalConfiguration.current.locales[0],"%.1f×",crop.zoom)
    val image = photo
    val source = if (image == null) 1f else image.width.toFloat()/image.height
    fun shift(dx:Float,dy:Float): Boolean {
        crop = crop.move(source,ratio,crop.zoom,dx,dy)
        return true
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).heightIn(min=60.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            IconButton(cancel,Modifier.semantics { contentDescription=backLabel }) { Glyph("back") }
            Copy(words("Adjust crop","Bildausschnitt"),20,true,modifier=Modifier.weight(1f))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal=24.dp)) {
            val short = maxHeight < 420.dp || LocalDensity.current.fontScale > 1.5f
            val h = maxHeight
            val scroll = if(short) Modifier.verticalScroll(rememberScrollState()) else Modifier
            Column(scroll.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                val area = if(short) Modifier.height((h*.6f).coerceAtLeast(180.dp)) else Modifier.weight(1f)
                Box(area.fillMaxWidth(),contentAlignment=Alignment.Center) {
                    if (image == null) {
                        if (failed) Copy(words("Couldn’t load this image.","Das Bild lässt sich nicht laden."),center=true)
                        else CircularProgressIndicator(Modifier.size(28.dp),strokeWidth=2.dp)
                    } else {
                        Canvas(Modifier.aspectRatio(ratio).clip(RoundedCornerShape(20.dp))
                            .semantics {
                                contentDescription = description
                                stateDescription = factor
                                customActions = listOf(
                                    CustomAccessibilityAction(left){ shift(.1f,0f) },
                                    CustomAccessibilityAction(right){ shift(-.1f,0f) },
                                    CustomAccessibilityAction(up){ shift(0f,.1f) },
                                    CustomAccessibilityAction(down){ shift(0f,-.1f) })
                            }
                            .pointerInput(image,ratio) {
                                detectTransformGestures { focus,pan,scale,_ ->
                                    crop = crop.move(source,ratio,crop.zoom*scale,
                                        pan.x/size.width,pan.y/size.height,focus.x/size.width,focus.y/size.height)
                                }
                            }) {
                            val rect = crop.window(source,ratio).pixels(image.width,image.height)
                            drawImage(image,IntOffset(rect.left,rect.top),IntSize(rect.width,rect.height),
                                IntOffset.Zero,IntSize(size.width.toInt(),size.height.toInt()),
                                filterQuality=FilterQuality.Low)
                        }
                    }
                }
                Copy(hint,14,color=muted,center=true,modifier=Modifier.padding(top=16.dp))
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.SpaceBetween) {
                    Copy(factor,16,true)
                    TextButton({ crop=Crop() }) { Copy(words("Reset","Zurücksetzen"),14,true) }
                }
                Slider(crop.zoom,{ crop=crop.move(source,ratio,it) },
                    Modifier.fillMaxWidth().semantics { contentDescription=zoomLabel; stateDescription=factor },
                    enabled=image!=null,valueRange=1f..4f,
                    colors=SliderDefaults.colors(activeTrackColor=ink,thumbColor=ink,
                        inactiveTrackColor=MaterialTheme.colorScheme.outline))
            }
        }
        Column(Modifier.padding(start=24.dp,end=24.dp,top=12.dp)) {
            if (image!=null) Action(words("Use crop","Ausschnitt übernehmen")) { done(crop) }
            else Action(backLabel,true,cancel)
        }
    }
}
