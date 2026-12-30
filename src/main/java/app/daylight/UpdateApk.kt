package app.daylight

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal object UpdateApk {
    private const val MAX_BYTES = 100L * 1024 * 1024
    private val downloadHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    suspend fun download(context: Context, tag: String): File = withContext(Dispatchers.IO) {
        require(Releases.newer(tag))
        val directory = File(context.cacheDir, "updates")
        check(directory.isDirectory || directory.mkdirs())
        val apk = File(directory, "Daylight-${tag.removePrefix("v")}.apk")
        if (apk.isFile && valid(context, apk, tag)) return@withContext apk
        directory.listFiles()?.forEach { it.delete() }
        val temporary = File.createTempFile("update-", ".apk", directory)
        try {
            var url = URL(Releases.apkUrl(tag))
            repeat(5) {
                ensureActive()
                require(url.protocol == "https" && url.host in downloadHosts && url.userInfo == null &&
                    url.port in listOf(-1, 443))
                val connection = url.openConnection() as HttpsURLConnection
                try {
                    connection.instanceFollowRedirects = false
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 15_000
                    val status = connection.responseCode
                    if (status in setOf(301, 302, 303, 307, 308)) {
                        url = URL(url, connection.getHeaderField("Location") ?: throw IOException("Missing redirect"))
                    } else {
                        if (status != 200) throw IOException("HTTP $status")
                        var bytes = 0L
                        connection.inputStream.use { input ->
                            temporary.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    ensureActive()
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    bytes += count
                                    if (bytes > MAX_BYTES) throw IOException("APK too large")
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                        ensureActive()
                        check(valid(context, temporary, tag)) { "Unexpected APK version or signature" }
                        check(temporary.renameTo(apk))
                        return@withContext apk
                    }
                } finally {
                    connection.disconnect()
                }
            }
            throw IOException("Too many redirects")
        } finally {
            temporary.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun valid(context: Context, file: File, tag: String): Boolean {
        val manager = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = manager.getPackageInfo(context.packageName, flags)
        val candidate = manager.getPackageArchiveInfo(file.path, flags) ?: return false
        val expected = installed.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        val actual = candidate.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        return candidate.packageName == installed.packageName &&
            candidate.versionName == tag.removePrefix("v") &&
            candidate.longVersionCode > installed.longVersionCode &&
            expected.isNotEmpty() && actual == expected
    }

    fun installer(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
