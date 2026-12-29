package app.daylight

import android.app.ActivityManager
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.*
import kotlinx.coroutines.*

/** A plan deadline may only be a solar check or DST boundary. Skip unchanged frames. */
internal fun Schedule.nextSwitch(now:ZonedDateTime,place:Place?): Long? {
    val first=plan(now,false,place)
    var at=now.toInstant().toEpochMilli()
    val limit=at+48*3600_000L
    var next=first.nextMillis ?: return null
    while(next in (at+1)..limit) {
        at=next
        val step=plan(Instant.ofEpochMilli(at).atZone(now.zone),false,place)
        if(step.index!=first.index) return at
        next=step.nextMillis ?: return null
    }
    return null
}

internal fun remaining(ms:Long,de:Boolean):String {
    val seconds=(ms.coerceAtLeast(1)+999)/1000
    val minutes=(seconds+59)/60
    return when {
        seconds<60 -> if(de) "$seconds Sek." else "$seconds sec"
        minutes<60 -> if(de) "$minutes Min." else "$minutes min"
        de -> "${minutes/60} Std. ${minutes%60} Min."
        else -> "${minutes/60} hr ${minutes%60} min"
    }
}

@Composable internal fun NextChange(p:Paper,visible:Boolean,index:Int) {
    val de=words("en","de")=="de"
    val solar=p.schedule.mode==Mode.SOLAR
    var label by remember(p,index,de) { mutableStateOf("") }
    LaunchedEffect(p,index,visible,de) {
        if(!visible) return@LaunchedEffect
        var now=ZonedDateTime.now()
        while(isActive) {
            val deadline=withContext(Dispatchers.Default) { p.schedule.nextSwitch(now,p.place) }
            if(deadline==null) {
                label=if(de) "Kein Wechsel in den nächsten 48 Stunden" else "No change in the next 48 hours"
                delay(3600_000)
            } else {
                while(isActive) {
                    val left=deadline-System.currentTimeMillis()
                    if(left<=0) break
                    val prefix=if(de) "Nächster Wechsel in " else "Next change in "
                    label=prefix+(if(solar) (if(de) "ca. " else "about ") else "")+remaining(left,de)
                    val unit=if(left<=60_000) 1000L else 60_000L
                    delay((left-1)%unit+1)
                    if(ZoneId.systemDefault()!=now.zone || System.currentTimeMillis()<now.toInstant().toEpochMilli()) break
                }
            }
            now=ZonedDateTime.now()
        }
    }
    Copy(label,16,color=muted,center=true)
}

internal fun batteryNoticeNeeded(restricted:Boolean, exempt:Boolean, seen:Boolean) =
    restricted && !exempt && !seen

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun BatteryNotice(store:Storage) {
    val context=LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    var show by remember { mutableStateOf(false) }
    val key="restrictedNoticeShown"
    LaunchedEffect(lifecycle) {
        if(lifecycle!=Lifecycle.State.RESUMED || store.prefs.getBoolean(key,false)) return@LaunchedEffect
        val restricted=context.getSystemService(ActivityManager::class.java).isBackgroundRestricted
        val exempt=context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        if(batteryNoticeNeeded(restricted,exempt,false)) {
            show=true
            store.prefs.edit().putBoolean(key,true).apply()
        }
    }
    if(show) ModalBottomSheet(onDismissRequest={show=false},containerColor=MaterialTheme.colorScheme.surface,
        shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.padding(start=24.dp,end=24.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Copy(words("Allow background updates?","Hintergrundaktivität erlauben?"),26,true)
            Copy(words("Android restricts Daylight. If wallpaper changes arrive late, open App battery usage and allow unrestricted background use. This can use more battery.",
                "Android schränkt Daylight ein. Wenn Bilder zu spät wechseln, wähle unter „Akkunutzung der App“ die Option „Uneingeschränkt“. Das kann mehr Akku verbrauchen."),color=muted)
            Action(words("Open app settings","App-Einstellungen öffnen")) {
                show=false
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package",context.packageName,null))) }
            }
            Action(words("Keep current settings","Einstellung beibehalten"),true) { show=false }
        }
    }
}
