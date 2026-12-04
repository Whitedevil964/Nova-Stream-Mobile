package com.example.novastreammobile.data.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.data.local.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long
)

/**
 * Checks public GitHub Releases for newer NovaStream Mobile versions,
 * downloads release APKs into cache, and triggers Android package installation.
 */
object AppUpdateManager {
    private const val TAG = "AppUpdateManager"
    private val LATEST_RELEASE_API =
        "https://api.github.com/repos/${BuildConfig.GITHUB_RELEASE_REPO}/releases/latest"
    val RELEASES_PAGE_URL =
        "https://github.com/${BuildConfig.GITHUB_RELEASE_REPO}/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun isNewerVersion(remoteTagOrVersion: String, currentVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteTagOrVersion)
        val currentParts = parseVersionParts(currentVersion)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }

        // Base numeric versions are equal; stable releases beat pre-releases,
        // and higher beta numbers beat lower beta numbers (e.g. 2.0.0 > 2.0.0-beta.2 > 2.0.0-beta.1).
        val remoteBeta = parsePreReleaseNum(remoteTagOrVersion)
        val currentBeta = parsePreReleaseNum(currentVersion)
        return when {
            remoteBeta == null && currentBeta != null -> true
            remoteBeta != null && currentBeta == null -> false
            remoteBeta != null && currentBeta != null -> remoteBeta > currentBeta
            else -> false
        }
    }

    private fun parsePreReleaseNum(raw: String): Int? {
        val trimmed = raw.trim()
        if (!trimmed.contains("-")) return null
        val suffix = trimmed.substringAfter("-")
        return Regex("""(\d+)""").find(suffix)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(".").mapNotNull { part ->
            part.filter { it.isDigit() }.toIntOrNull()
        }
    }

    suspend fun checkForUpdate(
        context: Context,
        ignoreSkipped: Boolean = false
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(LATEST_RELEASE_API)
                .get()
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "NovaStreamMobile/${BuildConfig.VERSION_NAME}")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    UserPreferences.setLastUpdateCheckTimestamp(context, System.currentTimeMillis())
                    return@withContext Result.success(null)
                }
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("GitHub API HTTP ${resp.code}"))
                }
                resp.body?.string() ?: return@withContext Result.success(null)
            }

            UserPreferences.setLastUpdateCheckTimestamp(context, System.currentTimeMillis())

            val root = JSONObject(body)
            if (root.optBoolean("draft", false)) {
                return@withContext Result.success(null)
            }

            val tagName = root.optString("tag_name").trim()
            if (tagName.isBlank()) return@withContext Result.success(null)

            if (!isNewerVersion(tagName, BuildConfig.VERSION_NAME)) {
                UserPreferences.setCachedUpdateJson(context, null)
                return@withContext Result.success(null)
            }

            val cleanVersion = tagName.removePrefix("v").removePrefix("V")
            val title = root.optString("name").ifBlank { "NovaStream Mobile $tagName" }
            val releaseNotes = root.optString("body").ifBlank { "A new version of NovaStream Mobile is available." }
            val htmlUrl = root.optString("html_url").ifBlank { RELEASES_PAGE_URL }

            var apkUrl: String? = null
            var apkSize = 0L
            val assets = root.optJSONArray("assets") ?: JSONArray()
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val dlUrl = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && dlUrl.startsWith("http")) {
                    apkUrl = dlUrl
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }

            val info = AppUpdateInfo(
                tagName = tagName,
                versionName = cleanVersion,
                title = title,
                releaseNotes = releaseNotes,
                releasePageUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkSizeBytes = apkSize
            )

            // Cache so launching app normally from icon also shows the popup immediately
            saveCachedUpdate(context, info)

            if (!ignoreSkipped && UserPreferences.getSkippedUpdateVersion(context) == tagName) {
                return@withContext Result.success(null)
            }

            Result.success(info)
        } catch (e: Exception) {
            Log.w(TAG, "Update check failed: ${e.message}")
            Result.failure(e)
        }
    }

    fun getCachedUpdateIfValid(context: Context, ignoreSkipped: Boolean = false): AppUpdateInfo? {
        return try {
            val raw = UserPreferences.getCachedUpdateJson(context) ?: return null
            val obj = JSONObject(raw)
            val tagName = obj.optString("tagName").trim()
            if (tagName.isBlank() || !isNewerVersion(tagName, BuildConfig.VERSION_NAME)) {
                UserPreferences.setCachedUpdateJson(context, null)
                return null
            }
            if (!ignoreSkipped && UserPreferences.getSkippedUpdateVersion(context) == tagName) {
                return null
            }
            AppUpdateInfo(
                tagName = tagName,
                versionName = obj.optString("versionName"),
                title = obj.optString("title"),
                releaseNotes = obj.optString("releaseNotes"),
                releasePageUrl = obj.optString("releasePageUrl", RELEASES_PAGE_URL),
                apkDownloadUrl = obj.optString("apkDownloadUrl").takeIf { it.startsWith("http") },
                apkSizeBytes = obj.optLong("apkSizeBytes", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun saveCachedUpdate(context: Context, info: AppUpdateInfo) {
        try {
            val obj = JSONObject().apply {
                put("tagName", info.tagName)
                put("versionName", info.versionName)
                put("title", info.title)
                put("releaseNotes", info.releaseNotes)
                put("releasePageUrl", info.releasePageUrl)
                put("apkDownloadUrl", info.apkDownloadUrl ?: "")
                put("apkSizeBytes", info.apkSizeBytes)
            }
            UserPreferences.setCachedUpdateJson(context, obj.toString())
        } catch (_: Exception) {}
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        versionName: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates").apply {
                if (!exists()) mkdirs()
            }
            updatesDir.listFiles()?.forEach { it.delete() }

            val safeVer = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(updatesDir, "NovaStream-$safeVer.apk")

            val req = Request.Builder()
                .url(apkUrl)
                .get()
                .header("User-Agent", "NovaStreamMobile/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Download failed (HTTP ${resp.code})"))
                }
                val respBody = resp.body ?: return@withContext Result.failure(Exception("Empty APK response"))
                val totalBytes = respBody.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                respBody.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        var read: Int
                        var lastPct = -1
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                    }
                }
            }

            Result.success(targetFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed downloading APK update", e)
            Result.failure(e)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed launching APK installer", e)
            false
        }
    }
}
