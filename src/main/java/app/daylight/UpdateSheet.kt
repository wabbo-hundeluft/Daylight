package app.daylight

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun UpdateSheet(store:Updates,dismiss:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Updates.Result?>(null) }
    var error by remember { mutableStateOf(false) }
    val enabled=store.enabled()
    val tag=store.available()
    val access=result==Updates.Result.ACCESS || store.prefs.getString("status",null)=="ACCESS"
    val tap=touch()
    fun browse(url:String) {
        error=runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }.isFailure
    }
    fun runCheck() {
        if(busy) return
        busy=true
        scope.launch {
            result=if(enabled && token.isBlank()) store.check(true) else store.connect(token.trim())
            token=""
            busy=false
        }
    }
    ModalBottomSheet(onDismissRequest=dismiss,containerColor=MaterialTheme.colorScheme.surface,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Copy(words("App updates","App-Updates"),26,true)
            Copy("Daylight "+BuildConfig.VERSION_NAME,16,color=muted)
            if(!enabled || access) {
                Copy(words("To check daily, create a fine-grained GitHub token for Daylight only. Allow read-only access to Contents. The token stays encrypted on this device and is sent only to GitHub.",
                    "Für die tägliche Prüfung braucht Daylight einen GitHub-Token nur für dieses Repository. Wähle „Only select repositories“ → „Daylight“ und „Contents“ → „Read-only“. Der Token wird auf diesem Gerät verschlüsselt gespeichert und nur an GitHub gesendet."),16)
                TextButton({ tap();browse("https://github.com/settings/personal-access-tokens/new") }) {
                    Copy(words("Create token on GitHub","Token auf GitHub erstellen"),16,true)
                }
                OutlinedTextField(token,{ token=it.take(256) },Modifier.fillMaxWidth(),singleLine=true,
                    enabled=!busy,label={ Copy("GitHub-Token") },
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                    visualTransformation=PasswordVisualTransformation())
            } else {
                Copy(if(tag!=null) words("Daylight $tag is available.","Daylight $tag ist verfügbar.")
                    else words("Automatic daily checks are on.","Die tägliche Prüfung ist eingeschaltet."),18,true)
            }
            if(error) Copy(words("Unable to open GitHub.","GitHub lässt sich nicht öffnen."))
            when {
                busy -> Copy(words("Checking GitHub…","GitHub wird geprüft …"))
                result==Updates.Result.OFFLINE -> Copy(words("Could not reach GitHub.","GitHub ist gerade nicht erreichbar."))
                result==Updates.Result.INVALID -> Copy(words("Check failed. No usable release or storage unavailable.",
                    "Prüfung fehlgeschlagen. Release oder sicherer Speicher nicht verfügbar."))
                access -> Copy(words("Check the token and its permissions.","Bitte prüfe Token und Leserechte."))
                result==Updates.Result.OK && tag==null -> Copy(words("You’re up to date.","Du hast die aktuelle Version."))
            }
            if(!busy) {
                if(tag!=null && !access) Action(words("Open GitHub release","Release auf GitHub öffnen")) { browse(Releases.url(tag)) }
                else Action(if(!enabled || access) words("Connect GitHub","GitHub verbinden")
                    else words("Check now","Jetzt prüfen")) { runCheck() }
                if(enabled) Action(words("Disconnect GitHub","GitHub trennen"),true) {
                    busy=true
                    scope.launch { store.disconnect();dismiss() }
                }
            }
        }
    }
}
