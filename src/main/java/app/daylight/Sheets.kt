package app.daylight

import androidx.compose.foundation.*
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Sheets(vm: Model, choose: ()->Unit, activate: ()->Unit, locate: ()->Unit, city: (Place)->Unit) {
    val issue = vm.issue
    val panel = vm.panel
    if (issue == null && panel == null) return
    val dismiss = { vm.issue = null; vm.panel = null }
    ModalBottomSheet(onDismissRequest=dismiss,containerColor=MaterialTheme.colorScheme.surface,
        dragHandle={ BottomSheetDefaults.DragHandle() },shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).animateContentSize(tween(265,easing=glide)).padding(start=24.dp,end=24.dp,bottom=24.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(issue==null) Sky(false,42) else Glyph("error",32)
            when {
                issue != null -> {
                    val (title,message) = when(issue) {
                        Issue.FORMAT -> words("Unsupported file","Datei nicht unterstützt") to
                            words("Choose a HEIC or HEIF wallpaper from your Mac.","Wähle ein HEIC- oder HEIF-Wallpaper von deinem Mac.")
                        Issue.STATIC -> words("This image is static","Dieses Bild ist statisch") to
                            words("Choose a dynamic macOS wallpaper with timing information.","Wähle ein dynamisches macOS-Wallpaper mit Zeitangaben.")
                        Issue.DAMAGED -> words("File couldn’t be read","Datei nicht lesbar") to
                            words("Try importing a fresh copy from your Mac.","Versuche es mit einer neuen Kopie von deinem Mac.")
                        Issue.METADATA -> words("Timing data is invalid","Zeitangaben sind ungültig") to
                            words("We can’t tell when the images should change.","Wir können die Zeiten für den Bildwechsel nicht erkennen.")
                        Issue.DECODE -> words("An image won’t open","Bild nicht lesbar") to
                            words("One of the images couldn’t be read on this device.","Ein Bild lässt sich auf diesem Gerät nicht öffnen.")
                        Issue.STORAGE -> words("More space needed","Mehr Speicherplatz nötig") to
                            words("Free up space or choose a smaller file.","Gib Speicherplatz frei oder wähle eine kleinere Datei.")
                        Issue.CANCELED -> words("Import canceled","Import abgebrochen") to
                            words("Your current wallpaper hasn’t changed.","Dein bisheriges Wallpaper bleibt erhalten.")
                        Issue.LOCATION -> words("Location unavailable","Standort nicht verfügbar") to
                            words("Choose a nearby city for local sunrise and sunset.","Wähle eine Stadt in deiner Nähe für den lokalen Sonnenaufgang und Sonnenuntergang.")
                        Issue.UNSUPPORTED -> words("Live wallpapers unavailable","Live-Wallpaper nicht verfügbar") to
                            words("Android can’t set a live wallpaper on this device.","Android kann hier kein Live-Wallpaper aktivieren.")
                        Issue.ACTIVATION -> words("Wallpaper wasn’t set","Wallpaper nicht aktiviert") to
                            words("Android didn’t confirm the change. Your preview is still here.","Android hat die Änderung nicht bestätigt. Deine Vorschau bleibt erhalten.")
                    }
                    Copy(title,26,true)
                    Copy(message,color=muted)
                    when(issue) {
                        Issue.LOCATION -> Action(words("Choose a city","Stadt auswählen")) { vm.issue=null;vm.panel=Panel.CITY }
                        Issue.UNSUPPORTED -> Action(words("Close","Schließen"),click=dismiss)
                        Issue.ACTIVATION -> Action(words("Try again","Erneut versuchen")) { dismiss();activate() }
                        else -> Action(words("Choose another file","Andere Datei auswählen")) { dismiss();choose() }
                    }
                    if(issue != Issue.UNSUPPORTED) Action(words("Back","Zurück"),true,dismiss)
                }
                panel == Panel.SUN -> {
                    Copy(words("Follow the sun","Dein Wallpaper folgt der Sonne"),26,true)
                    Copy(words("Use your approximate location once to match local sunrise and sunset. Your location stays on this device.",
                        "Erlaube einmalig deinen ungefähren Standort für Sonnenaufgang und Sonnenuntergang. Er bleibt auf diesem Gerät."),color=muted)
                    Action(words("Use approximate location","Standort verwenden"),click=locate)
                    Action(words("Choose a city","Stadt auswählen"),true) { vm.panel = Panel.CITY }
                }
                else -> Cities(city)
            }
        }
    }
}

@Composable private fun Cities(select: (Place)->Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val matches by produceState<List<List<String>>>(emptyList(),query) {
        value = emptyList()
        if (query.isBlank()) return@produceState
        delay(150)
        value = withContext(Dispatchers.IO) {
            context.assets.open("cities.tsv").bufferedReader().useLines { rows ->
                rows.filter { it.startsWith(query.trim(),ignoreCase=true) }.take(6).map { it.split('\t') }.toList()
            }
        }
    }
    Copy(words("Choose your city","Stadt auswählen"),26,true)
    Copy(words("A nearby city is enough. Results are stored offline.","Eine Stadt in deiner Nähe genügt. Die Liste ist offline verfügbar."),color=muted)
    OutlinedTextField(query,{ query=it.take(80) },Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(18.dp),
        label={ Copy(words("City","Stadt")) })
    for (row in matches) {
        val place = Place(row[2].toDouble(),row[3].toDouble())
        Action(row[0]+", "+row[1],true) { select(place) }
    }
    if(query.isNotBlank() && matches.isEmpty()) Copy(words("Try another nearby city.","Versuche eine andere Stadt in der Nähe."),14,color=muted)
}
