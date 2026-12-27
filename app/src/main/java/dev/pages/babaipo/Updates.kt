package dev.pages.babaipo

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** New versions come from GitHub releases. Android itself refuses an APK that is not signed with our key. */
object Updates {
    /** The app and its background check must not write the same file at once. */
    private val downloading = Mutex()

    /** The newest version, or null when this app is already up to date. */
    suspend fun newer(): String? = withContext(Dispatchers.IO) {
        // GitHub answers with a redirect to .../releases/tag/v1.2.3. Unlike its API, this has no hourly limit.
        val http = open("${BuildConfig.UPDATE_URL}/latest")
        try {
            http.instanceFollowRedirects = false
            http.requestMethod = "HEAD"
            http.getHeaderField("Location")?.let(::versionInTag)?.takeIf { isNewer(it, BuildConfig.VERSION_NAME) }
        } finally {
            http.disconnect()
        }
    }

    suspend fun download(context: Context, version: String): File = downloading.withLock { withContext(Dispatchers.IO) { fetch(context, version) } }

    private fun fetch(context: Context, version: String): File {
        val folder = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(folder, "$version.apk")
        if (apk.exists()) return apk
        folder.listFiles()?.forEach { it.delete() }
        val part = File(folder, "part")
        val http = open("${BuildConfig.UPDATE_URL}/download/v$version/baba-ipo.apk")
        try {
            if (http.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${http.responseCode}")
            http.inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
            if (http.contentLengthLong >= 0 && part.length() != http.contentLengthLong) throw IOException("Incomplete download")
        } finally {
            http.disconnect()
        }
        if (context.packageManager.getPackageArchiveInfo(part.path, 0)?.packageName != context.packageName) throw IOException("Not this app")
        if (!part.renameTo(apk)) throw IOException("Could not save the update")
        return apk
    }

    /** Shows Android's own "Update this app?" screen. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Android 12 and newer let an app update itself without asking. If Android says no, the Update button is still there. */
    @RequiresApi(Build.VERSION_CODES.S)
    suspend fun installQuietly(context: Context, apk: File) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        installer.openSession(installer.createSession(params)).use { session ->
            session.openWrite("app", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val done = Intent("${context.packageName}.UPDATED").setPackage(context.packageName)
            session.commit(PendingIntent.getBroadcast(context, 0, done, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE).intentSender)
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
    }
}

fun versionInTag(url: String) = Regex("""/tag/v(\d+(?:\.\d+)*)$""").find(url)?.groupValues?.get(1)

fun isNewer(version: String, than: String): Boolean {
    val a = version.split('.').map { it.toInt() }
    val b = than.split('.').map { it.toInt() }
    for (i in 0 until maxOf(a.size, b.size)) {
        val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (diff != 0) return diff > 0
    }
    return false
}
