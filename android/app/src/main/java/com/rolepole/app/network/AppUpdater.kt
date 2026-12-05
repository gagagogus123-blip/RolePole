// android/app/src/main/java/com/rolepole/app/network/AppUpdater.kt
package com.rolepole.app.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.rolepole.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long
)

object AppUpdater {

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        val cParts = current.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    suspend fun checkLatestRelease(currentVersion: String = BuildConfig.VERSION_NAME): Result<ReleaseInfo?> =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "RolePole-Android/${BuildConfig.VERSION_NAME}")
                }
                try {
                    val code = conn.responseCode
                    if (code == 404) return@withContext Result.success(null)
                    if (code == 403 || code == 429) {
                        return@withContext checkViaWebRedirect(currentVersion)
                    }
                    if (code !in 200..299) {
                        return@withContext Result.failure(IllegalStateException("GitHub HTTP $code"))
                    }
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name").trim()
                    val cleanVer = tag.trimStart('v', 'V')
                    if (cleanVer.isBlank() || !isNewerVersion(cleanVer, currentVersion)) {
                        return@withContext Result.success(null)
                    }
                    val assets = json.optJSONArray("assets")
                    var apkUrl = ""
                    var size = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url")
                                size = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }
                    if (apkUrl.isBlank()) return@withContext Result.success(null)
                    Result.success(
                        ReleaseInfo(
                            tagName = tag,
                            versionName = cleanVer,
                            notes = json.optString("body", "").trim(),
                            apkUrl = apkUrl,
                            sizeBytes = size
                        )
                    )
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun checkViaWebRedirect(currentVersion: String): Result<ReleaseInfo?> {
        val url = URL("https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "RolePole-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            if (code !in 300..399) {
                return if (code == 404 || code == 200) Result.success(null)
                else Result.failure(IllegalStateException("GitHub Web HTTP $code"))
            }
            val loc = conn.getHeaderField("Location").orEmpty()
            val tag = loc.substringAfterLast("/tag/", "").trim()
            val cleanVer = tag.trimStart('v', 'V')
            if (cleanVer.isBlank() || !isNewerVersion(cleanVer, currentVersion)) {
                return Result.success(null)
            }
            val apkUrl = "https://github.com/${BuildConfig.GITHUB_REPO}/releases/download/$tag/RolePole.apk"
            Result.success(
                ReleaseInfo(
                    tagName = tag,
                    versionName = cleanVer,
                    notes = "Доступна новая версия $tag на GitHub.",
                    apkUrl = apkUrl,
                    sizeBytes = 0L
                )
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(dir, "RolePole-update.apk")

        var currentUrl = apkUrl
        var conn: HttpURLConnection? = null
        for (hop in 0..5) {
            val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "RolePole-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect without Location")
                currentUrl = loc
                continue
            }
            conn = c
            break
        }

        val activeConn = conn ?: throw IllegalStateException("Too many redirects")
        try {
            val code = activeConn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed: HTTP $code")
            }
            val total = activeConn.contentLengthLong
            activeConn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            onProgress(1f)
            outFile
        } finally {
            activeConn.disconnect()
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }
}
