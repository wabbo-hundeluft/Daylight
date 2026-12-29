package app.daylight

import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.io.File

@OptIn(ExperimentalTextApi::class)
private val dm = FontFamily(Font(R.font.dm),Font(R.font.dm,FontWeight.SemiBold,
    variationSettings=FontVariation.Settings(FontVariation.weight(650))))
val ink @Composable get() = MaterialTheme.colorScheme.onBackground
val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val primary @Composable get() = MaterialTheme.colorScheme.primary

@Composable fun Theme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) darkColorScheme(
        background=Color(0xff121212),surface=Color(0xff1c1c1c),surfaceVariant=Color(0xff262626),
        onBackground=Color(0xfff5f5f5),onSurface=Color(0xfff5f5f5),onSurfaceVariant=Color(0xffb3b3b3),
        primary=Color(0xfff5f5f5),onPrimary=Color(0xff181818),outline=Color(0xff444444)
    ) else lightColorScheme(
        background=Color.White,surface=Color.White,surfaceVariant=Color(0xfff2f2f2),
        onBackground=Color(0xff222222),onSurface=Color(0xff222222),onSurfaceVariant=Color(0xff717171),
        primary=Color(0xff181818),onPrimary=Color.White,outline=Color(0xffdddddd)
    )
    MaterialTheme(colorScheme=scheme,content=content)
}

@Composable fun words(en: String, de: String) =
    if (LocalConfiguration.current.locales[0].language == "de") de else en

@Composable fun Copy(value: String, size: Int = 16, bold: Boolean = false, color: Color = ink,
                     center: Boolean = false, modifier: Modifier = Modifier) {
    Text(value,modifier,color,size.sp,fontFamily=dm,fontWeight=if (bold) FontWeight.SemiBold else FontWeight.Normal,
        letterSpacing=if (size >= 20) (-0.7).sp else 0.sp,
        lineHeight=when(size){32->38;26->32;20->26;16->if(bold)22 else 24;14->20;else->18}.sp,
        textAlign=if(center) TextAlign.Center else TextAlign.Start)
}

@Composable fun Action(label: String, secondary: Boolean = false, click: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scheme = MaterialTheme.colorScheme
    val bg by androidx.compose.animation.animateColorAsState(when {
        secondary -> if(pressed) scheme.outline else scheme.surfaceVariant
        pressed -> if (primary == Color(0xff181818)) Color(0xff303030) else Color(0xffd9d9d9)
        else -> primary
    },tween(120),label="Press")
    Box(Modifier.fillMaxWidth().heightIn(min=56.dp).clip(RoundedCornerShape(12.dp)).background(bg)
        .clickable(interactionSource=interaction,indication=null,role=Role.Button,onClick=click)
        .padding(16.dp),Alignment.Center) {
        Copy(label,16,true,if(secondary) ink else scheme.onPrimary,true)
    }
}

@Composable fun Cards() {
    val shape = RoundedCornerShape(20.dp)
    val blue = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        .13f,.08f,.03f,0f,0f, .09f,.18f,.05f,0f,4f, .06f,.19f,.22f,0f,19f, 0f,0f,0f,1f,0f)))
    BoxWithConstraints(Modifier.fillMaxWidth().height(300.dp),contentAlignment=Alignment.Center) {
        val width = maxWidth * .48f
        for (i in listOf(-1,1)) Image(painterResource(R.drawable.dunes),null,
            Modifier.offset((width-52.dp)/2*i,if(i==1)16.dp else 0.dp)
                .size(width,264.dp).rotate(9f*i).shadow(12.dp,shape).clip(shape),
            contentScale=ContentScale.Crop,colorFilter=if(i==1) blue else null)
    }
}

private val previewDecode = Mutex()

@Composable fun Photo(file: File, modifier: Modifier, crop: Crop) {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(file,size,crop) {
        val target = size
        if (target.width <= 0 || target.height <= 0) return@LaunchedEffect
        val next = withContext(Dispatchers.IO) {
            previewDecode.withLock {
                ensureActive()
                FrameDecoder.load(file,target.width,target.height,2_800_000,crop)?.asImageBitmap()
            }
        }
        if (next != null) image = next
    }
    Box(modifier.onSizeChanged { size = it }.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Crossfade(image,Modifier.fillMaxSize(),animationSpec=tween(280),label="Light") {
            if (it != null) Image(it,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        }
    }
}

@Composable fun Glyph(name: String, size: Int = 22) {
    val tint = ink
    Canvas(Modifier.size(size.dp)) {
        val u = this.size.width/24
        val pen = 1.8f*u
        fun p(x:Int,y:Int) = Offset(x*u,y*u)
        fun line(x:Int,y:Int,a:Int,b:Int) = drawLine(tint,p(x,y),p(a,b),pen,StrokeCap.Round)
        when(name) {
            "crop" -> {
                line(6,2,6,18); line(6,18,22,18)
                line(2,6,18,6); line(18,6,18,22)
            }
            "back" -> { line(4,12,20,12); line(4,12,11,5); line(4,12,11,19) }
            "sun" -> {
                line(2,19,22,19);line(4,15,20,15);line(12,3,12,6);line(4,7,6,9);line(20,7,18,9)
                drawArc(tint,180f,180f,false,p(7,10),androidx.compose.ui.geometry.Size(10*u,10*u),style=Stroke(pen))
            }
            "moon" -> {
                val path = Path().apply {
                    moveTo(20*u,15*u)
                    cubicTo(14*u,18*u,6*u,10*u,9*u,4*u)
                    cubicTo(-5*u,10*u,11*u,30*u,20*u,15*u)
                }
                drawPath(path,tint,style=Stroke(pen))
            }
            else -> {
                drawCircle(tint,9*u,style=Stroke(pen))
                if (name=="check") { line(8,12,11,15);line(11,15,16,9) }
                else { line(12,7,12,13);line(12,16,12,16) }
            }
        }
    }
}
