package app.daylight

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants as Feedback
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

// Gate discrete crossings only. Neither recomposition nor a clock change emits a pulse.
internal class TickGate {
    private var last: Long? = null
    fun allow(from: Int, to: Int, now: Long): Boolean {
        if (from == to || last?.let { now-it < 95 } == true) return false
        last = now
        return true
    }
}

@Composable internal fun touch(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { view.performHapticFeedback(Feedback.VIRTUAL_KEY_RELEASE); Unit } }
}

@Composable internal fun ticks(): (Int,Int) -> Unit {
    val view = LocalView.current
    return remember(view) {
        val gate = TickGate();
        { a: Int,b: Int ->
            if (gate.allow(a,b,SystemClock.uptimeMillis()))
                view.performHapticFeedback(if(Build.VERSION.SDK_INT>=34) Feedback.SEGMENT_FREQUENT_TICK
                    else Feedback.CLOCK_TICK)
            Unit
        }
    }
}

internal val glide = CubicBezierEasing(.2f,.78f,.24f,1f)

@Composable internal fun <T> Scene(page: T, keyOf: (T)->Any?, body: @Composable (T)->Unit) {
    AnimatedContent(page,Modifier.fillMaxSize(),contentKey=keyOf,transitionSpec={
        (fadeIn(tween(230,easing=glide)) + slideInVertically(tween(310,easing=glide)) { it/32 })
            .togetherWith(fadeOut(tween(145)) + scaleOut(tween(190),targetScale=.986f))
            .using(null)
    },label="Page") { body(it) }
}

@Composable internal fun Modifier.press(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if(pressed) .965f else 1f,
        if(pressed) tween(85) else spring(dampingRatio=.82f,stiffness=490f),label="Touch")
    return graphicsLayer { scaleX=scale.value;scaleY=scale.value }
}

@Composable internal fun RoundAction(name:String, label:String, click:()->Unit) {
    val source = remember { MutableInteractionSource() }
    val tap = touch()
    Box(Modifier.size(48.dp).press(source).semantics { contentDescription=label }
        .clickable(source,null,role=Role.Button) { tap(); click() },Alignment.Center) {
        Box(Modifier.size(38.dp).shadow(3.dp,CircleShape).background(MaterialTheme.colorScheme.surface,CircleShape)
            .border(.5.dp,ink.copy(alpha=.08f),CircleShape),Alignment.Center) { Glyph(name,20) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun Dial(value: Float, range: ClosedFloatingPointRange<Float>, modifier: Modifier,
                              enabled:Boolean=true, change:(Float)->Unit) {
    val source = remember { MutableInteractionSource() }
    val dragging by source.collectIsDraggedAsState()
    val size = animateFloatAsState(if(dragging) 1.16f else 1f,spring(.85f,550f),label="Thumb")
    Slider(value,change,modifier.heightIn(min=48.dp),enabled=enabled,valueRange=range,interactionSource=source,
        thumb={
            Box(Modifier.size(26.dp).graphicsLayer { scaleX=size.value;scaleY=size.value }
                .shadow(4.dp,CircleShape).background(Color.White,CircleShape)
                .border(1.dp,Color.Black.copy(alpha=.14f),CircleShape))
        },track={
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline)) {
                Box(Modifier.fillMaxWidth((value-range.start)/(range.endInclusive-range.start))
                    .fillMaxHeight().background(ink))
            }
        })
}
