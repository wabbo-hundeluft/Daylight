package app.daylight

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpdateSheet(tag: String, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val allowInstall = words(
        "Allow installations from Daylight in Android settings, then tap Download update again.",
        "Erlaube in den Android-Einstellungen Installationen aus Daylight. Tippe danach erneut auf „Update herunterladen“."
    )
    val failed = words("Could not prepare the update. Please try again.",
        "Das Update konnte nicht vorbereitet werden. Versuche es erneut.")

    ModalBottomSheet(onDismissRequest = dismiss, containerColor = MaterialTheme.colorScheme.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Copy(words("New version available", "Neue Version verfügbar"), 26, true)
            Copy("Daylight ${tag.removePrefix("v")}", 16, color = muted)
            message?.let { Copy(it) }
            if (downloading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Copy(words("Downloading update…", "Update wird geladen …"))
            } else {
                Action(words("Download update", "Update herunterladen")) {
                    downloading = true
                    message = null
                    scope.launch {
                        try {
                            val apk = UpdateApk.download(context, tag)
                            if (context.packageManager.canRequestPackageInstalls()) {
                                context.startActivity(UpdateApk.installer(context, apk))
                            } else {
                                message = allowInstall
                                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.fromParts("package", context.packageName, null)))
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            message = failed
                        } finally {
                            downloading = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UpdateLink(modifier: Modifier = Modifier, open: () -> Unit) {
    val tap = touch()
    val yellow = Color(0xFFECC00F)
    val color = if (androidx.compose.foundation.isSystemInDarkTheme()) yellow else ink
    TextButton(onClick = { tap(); open() }, modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(yellow, CircleShape))
            Text(
                text = words("New version available", "Neue Version verfügbar"),
                color = color,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text("›", color = color)
        }
    }
}
