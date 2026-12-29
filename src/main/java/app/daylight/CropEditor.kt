package app.daylight

import androidx.compose.animation.core.*
import androidx.compose.animation.Crossfade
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

@Composable internal fun CropEditor(file: File, initial: Crop, visible:Boolean, cancel: () -> Unit, done: (Crop) -> Unit, controls:@Composable ()->Unit) {
    val tap = touch()
    val tick = ticks()
    val scope = rememberCoroutineScope()
    var reset by remember { mutableStateOf<Job?>(null) }
    var crop by rememberSaveable(stateSaver=cropSaver) { mutableStateOf(initial) }
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file,visible) {
        if(!visible) { photo=null; return@LaunchedEffect }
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
    fun move(next:Crop) {
        reset?.cancel()
        tick((crop.zoom*2).toInt(),(next.zoom*2).toInt())
        crop = next
    }
    fun shift(dx:Float,dy:Float): Boolean {
        move(crop.move(source,ratio,crop.zoom,dx,dy))
        return true
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).heightIn(min=60.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            RoundAction("back",backLabel,cancel)
            Copy(words("Preview","Vorschau"),18,true,center=true,modifier=Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal=24.dp)) {
            val short = maxHeight < 460.dp || LocalDensity.current.fontScale > 1.5f
            val h = maxHeight
            val scroll = if(short) Modifier.verticalScroll(rememberScrollState()) else Modifier
            Column(scroll.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                val area = if(short) Modifier.height((h*.6f).coerceAtLeast(180.dp)) else Modifier.weight(1f)
                Box(area.fillMaxWidth(),contentAlignment=Alignment.Center) {
                    if (image == null) {
                        if (failed) Copy(words("Couldn’t load this image.","Das Bild lässt sich nicht laden."),center=true)
                        else CircularProgressIndicator(Modifier.size(28.dp),strokeWidth=2.dp)
                    } else {
                        Crossfade(image,Modifier.aspectRatio(ratio).clip(RoundedCornerShape(22.dp)),
                            animationSpec=tween(230,easing=glide),label="Daylight") { frame ->
                        Canvas(Modifier.fillMaxSize()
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
                                    move(crop.move(source,ratio,crop.zoom*scale,
                                        pan.x/size.width,pan.y/size.height,focus.x/size.width,focus.y/size.height))
                                }
                            }) {
                            val rect = crop.window(frame.width.toFloat()/frame.height,ratio).pixels(frame.width,frame.height)
                            drawImage(frame,IntOffset(rect.left,rect.top),IntSize(rect.width,rect.height),
                                IntOffset.Zero,IntSize(size.width.toInt(),size.height.toInt()),
                                filterQuality=FilterQuality.Low)
                        }
                        }
                    }
                }
                Copy(hint,14,color=muted,center=true,modifier=Modifier.padding(top=10.dp))
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.SpaceBetween) {
                    Copy(factor,16,true)
                    Dial(crop.zoom,1f..4f,
                        Modifier.weight(1f).padding(horizontal=10.dp).semantics {
                            contentDescription=zoomLabel
                            stateDescription=factor
                        },enabled=image!=null) { move(crop.move(source,ratio,it)) }
                    TextButton({
                        tap()
                        reset?.cancel()
                        val start = crop
                        reset=scope.launch {
                            animate(0f,1f,animationSpec=tween(300,easing=glide)) { f,_ ->
                                fun mix(a:Float,b:Float) = a*(1f-f)+b*f
                                crop = Crop(mix(start.zoom,1f),mix(start.cx,.5f),mix(start.cy,.5f))
                            }
                        }
                    }) { Copy(words("Reset","Zurücksetzen"),14,true) }
                }
                controls()
            }
        }
        Column(Modifier.padding(start=24.dp,end=24.dp,top=12.dp)) {
            if (image!=null) Action(words("Set wallpaper","Wallpaper aktivieren")) { done(crop) }
            else if(failed) Action(backLabel,true,cancel) else Spacer(Modifier.height(56.dp))
        }
    }
}
