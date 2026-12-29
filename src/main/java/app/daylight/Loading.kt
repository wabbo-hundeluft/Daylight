package app.daylight

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.*

// Only the loading composition owns a repeating clock. Use layers and draw-time
// reads so the import animation never recomposes the screen on each frame.
@Composable internal fun LoadingArt() {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val phase = if(state.isAtLeast(Lifecycle.State.STARTED) && android.animation.ValueAnimator.areAnimatorsEnabled()) {
        rememberInfiniteTransition(label="Sky").animateFloat(0f,1f,
            infiniteRepeatable(tween(6200,easing=LinearEasing)),label="Day cycle")
    } else remember { mutableFloatStateOf(.12f) }
    val shape=RoundedCornerShape(24.dp)
    val entrance=remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f,tween(570,easing=glide)) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(300.dp),contentAlignment=Alignment.Center) {
        val width=minOf(maxWidth*.60f,198.dp)
        for(i in listOf(-1,1)) {
            Box(Modifier.size(width,230.dp).graphicsLayer {
                val fan=entrance.value*(.93f+.07f*cos(phase.value*2*PI).toFloat())
                translationX=size.width*.24f*i*fan
                rotationZ=14f*i*fan
                translationY=12.dp.toPx()*fan
            }.shadow(8.dp,shape).clip(shape)) {
                Image(painterResource(R.drawable.dunes),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                if(i==1) Box(Modifier.fillMaxSize().background(Color(0xaa162454)))
            }
        }
        Box(Modifier.size(width,260.dp).graphicsLayer {
            translationY=(-5).dp.toPx()*sin(phase.value*4*PI).toFloat()
        }.shadow(14.dp,shape).clip(shape)) {
            Canvas(Modifier.fillMaxSize().drawWithCache {
                val w=size.width
                val h=size.height
                fun dune(start:Float,end:Float,bend:Float)=Path().apply {
                    moveTo(0f,start*h)
                    cubicTo(.46f*w,bend*h,.76f*w,(end-.09f)*h,w,end*h)
                    lineTo(w,h);lineTo(0f,h);close()
                }
                val hills=listOf(dune(.62f,.61f,.52f),dune(.68f,.78f,.75f),dune(.90f,.70f,.85f))
                val colors=listOf(Color(0xffdf8a61),Color(0xffaf4f40),Color(0xffffad60))
                val night=listOf(Color(0xff4a4988),Color(0xff262852),Color(0xff131937))
                val daySky=Brush.verticalGradient(listOf(Color(0xff74b9f4),Color(0xffffe0b7),Color(0xffff7850)),endY=.66f*h)
                val evening=Brush.verticalGradient(listOf(Color(0xff0f1944),Color(0xff54559d),Color(0xffef99a0)),endY=.70f*h)
                val stars=List(23) { Offset(w*((it*37+9)%97)/100f,h*((it*19+5)%49)/100f) }
                onDrawBehind {
                    val angle=phase.value*2*PI
                    val daylight=cos(angle).toFloat()
                    val dark=(.5f-daylight*.79f).coerceIn(0f,1f)
                    drawRect(daySky)
                    drawRect(evening,alpha=dark)
                    stars.forEachIndexed { i,pos ->
                        val glow=.68f+.3f*sin(3*angle+i).toFloat()
                        drawCircle(Color.White,w*.008f*glow,pos,alpha=dark*glow)
                    }
                    val x=sin(angle).toFloat()*.37f
                    val sun=Offset(w*(.50f+x),h*(.69f-.41f*daylight))
                    val moon=Offset(w*(.50f-x),h*(.69f+.41f*daylight))
                    for(i in 1..3) drawCircle(Color(0xffffd47c),w*(.14f+i*.055f),sun,alpha=.12f)
                    drawCircle(Color(0xfffff2b2),w*.14f,sun)
                    drawCircle(Color.White,w*.22f,moon,alpha=.07f)
                    drawCircle(Color(0xfffff6db),w*.125f,moon)
                    drawCircle(Color(0xffe6dfc9),w*.028f,moon+Offset(-w*.045f,-w*.035f))
                    drawCircle(Color(0xffe6dfc9),w*.016f,moon+Offset(w*.018f,w*.06f))
                    hills.forEachIndexed { i,hill -> drawPath(hill,lerp(colors[i],night[i],dark)) }
                }
            }) {}
        }
    }
}

@Composable internal fun LoadingStatus(done:Int,total:Int) {
    Copy(words("Preparing your wallpaper","Dein Wallpaper entsteht"),26,true,center=true,
        modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
    Spacer(Modifier.height(10.dp))
    Copy(if(total==0) words("Reading the file…","Datei wird gelesen …")
        else words("$done of $total images ready","$done von $total Bildern fertig"),14,color=muted,center=true)
    val fraction=if(total==0) 0f else done.toFloat()/total
    val progress=animateFloatAsState(fraction,tween(260,easing=glide),label="Prepared frames")
    if(total>0) Box(Modifier.padding(top=16.dp).width(180.dp).height(5.dp).clip(CircleShape)
        .progressSemantics(fraction).background(MaterialTheme.colorScheme.surfaceVariant)) {
        val color=primary
        Canvas(Modifier.fillMaxSize()) { drawRect(color,size=size.copy(width=size.width*progress.value)) }
    }
}
