package com.example.novastreammobile.data.backup

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.sync.AuthManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class DriveBackupInfo(
    val fileId: String,
    val modifiedTimeMs: Long,
    val sizeBytes: Long,
    val libraryCount: Int,
    val historyCount: Int,
    val appVersion: String,
    val deviceName: String
)

/**
 * Zero-server-storage Google Drive Backup Manager.
 * Stores backups inside each user's private `appDataFolder` via Google Drive REST API v3.
 */
object DriveBackupManager {
    private const val TAG = "DriveBackupManager"
    private const val BACKUP_FILENAME = "novastream_backup_v2.json"
    private const val DRIVE_FILES_API = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_API = "https://www.googleapis.com/upload/drive/v3/files"
    private const val AUTO_BACKUP_MIN_INTERVAL_MS = 3L * 60L * 60L * 1000L

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun getCloudBackupMetadata(context: Context): Result<DriveBackupInfo?> = withContext(Dispatchers.IO) {
        try {
            val token = AuthManager.getDriveAccessToken(context).getOrElse {
                return@withContext Result.failure(it)
            }
            val meta = fetchExistingBackupMeta(context, token)
            Result.success(meta)
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching Drive backup metadata: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun backupNow(context: Context): Result<DriveBackupInfo> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val (rawJson, summary) = BackupManager.buildBackupJson(appCtx)
            val compactJson = JSONObject(rawJson).toString()

            var token = AuthManager.getDriveAccessToken(appCtx).getOrElse {
                return@withContext Result.failure(it)
            }

            val existing = fetchExistingBackupMeta(appCtx, token)
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

            val metaJson = JSONObject().apply {
                put("name", BACKUP_FILENAME)
                if (existing == null) {
                    put("parents", org.json.JSONArray().put("appDataFolder"))
                }
                put("mimeType", "application/json")
                put(
                    "appProperties",
                    JSONObject().apply {
                        put("libraryCount", summary.libraryCount.toString())
                        put("historyCount", summary.historyCount.toString())
                        put("appVersion", BuildConfig.VERSION_NAME)
                        put("deviceName", deviceName.take(64))
                    }
                )
            }.toString()

            val info = uploadMultipartWithRetry(
                context = appCtx,
                existingFileId = existing?.fileId,
                metaJson = metaJson,
                contentJson = compactJson,
                initialToken = token
            ).getOrElse { err ->
                return@withContext Result.failure(err)
            }

            UserPreferences.setLastCloudBackupTimestamp(appCtx, info.modifiedTimeMs)
            UserPreferences.setLastCloudBackupSummary(
                appCtx,
                "${summary.libraryCount} anime · ${summary.historyCount} episodes"
            )
            Result.success(info)
        } catch (e: Exception) {
            Log.e(TAG, "Google Drive backup failed", e)
            Result.failure(Exception(e.message ?: "Google Drive backup failed", e))
        }
    }

    suspend fun restoreLatest(
        context: Context,
        replaceExisting: Boolean = false
    ): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val token = AuthManager.getDriveAccessToken(appCtx).getOrElse {
                return@withContext Result.failure(it)
            }

            val meta = fetchExistingBackupMeta(appCtx, token)
                ?: return@withContext Result.failure(Exception("No NovaStream cloud backup found on this Google account"))

            val jsonBody = downloadFileWithRetry(appCtx, meta.fileId, token).getOrElse {
                return@withContext Result.failure(it)
            }

            val importRes = BackupManager.importFromJsonString(appCtx, jsonBody, replaceExisting)
            if (importRes.isSuccess) {
                UserPreferences.setLastCloudBackupTimestamp(appCtx, meta.modifiedTimeMs)
                importRes.getOrNull()?.let { imp ->
                    UserPreferences.setLastCloudBackupSummary(
                        appCtx,
                        "${imp.libraryImported} anime · ${imp.historyImported} episodes"
                    )
                }
            }
            importRes
        } catch (e: Exception) {
            Log.e(TAG, "Google Drive restore failed", e)
            Result.failure(Exception(e.message ?: "Google Drive restore failed", e))
        }
    }

    fun triggerAutoBackupOnBackgroundIfNeeded(context: Context) {
        val appCtx = context.applicationContext
        if (!UserPreferences.getAutoCloudBackupEnabled(appCtx)) return
        val auth = AuthManager.refreshState(appCtx)
        if (!auth.isSignedIn || !auth.hasDriveScope) return

        val lastTs = UserPreferences.getLastCloudBackupTimestamp(appCtx)
        if (System.currentTimeMillis() - lastTs < AUTO_BACKUP_MIN_INTERVAL_MS) return

        backgroundScope.launch {
            try {
                backupNow(appCtx)
            } catch (_: Exception) {}
        }
    }

    private suspend fun fetchExistingBackupMeta(context: Context, initialToken: String): DriveBackupInfo? {
        var token = initialToken
        repeat(2) { attempt ->
            val url = "$DRIVE_FILES_API?spaces=appDataFolder" +
                "&q=name%3D'$BACKUP_FILENAME'%20and%20trashed%3Dfalse" +
                "&orderBy=modifiedTime%20desc" +
                "&pageSize=1" +
                "&fields=files(id,name,modifiedTime,size,appProperties)"

            val req = Request.Builder()
                .url(url)
                .get()
                .header("Authorization", "Bearer $token")
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 401 && attempt == 0) {
                    AuthManager.invalidateToken(context, token)
                    token = AuthManager.getDriveAccessToken(context).getOrNull() ?: return null
                    return@use
                }
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string().orEmpty()
                    throw Exception("Drive list failed (HTTP ${resp.code}): ${errText.take(180)}")
                }
                val root = JSONObject(resp.body?.string() ?: "{}")
                val files = root.optJSONArray("files") ?: return null
                if (files.length() == 0) return null
                return parseDriveInfo(files.getJSONObject(0))
            }
        }
        return null
    }

    private suspend fun uploadMultipartWithRetry(
        context: Context,
        existingFileId: String?,
        metaJson: String,
        contentJson: String,
        initialToken: String
    ): Result<DriveBackupInfo> {
        var token = initialToken
        val targetUrl = if (existingFileId != null) {
            "$DRIVE_UPLOAD_API/$existingFileId?uploadType=multipart&fields=id,name,modifiedTime,size,appProperties"
        } else {
            "$DRIVE_UPLOAD_API?uploadType=multipart&fields=id,name,modifiedTime,size,appProperties"
        }

        repeat(2) { attempt ->
            val body = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metaJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .addPart(contentJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()

            val builder = Request.Builder()
                .url(targetUrl)
                .header("Authorization", "Bearer $token")
            if (existingFileId != null) builder.patch(body) else builder.post(body)

            client.newCall(builder.build()).execute().use { resp ->
                if (resp.code == 401 && attempt == 0) {
                    AuthManager.invalidateToken(context, token)
                    token = AuthManager.getDriveAccessToken(context).getOrElse {
                        return Result.failure(it)
                    }
                    return@use
                }
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string().orEmpty()
                    return Result.failure(Exception("Drive upload failed (HTTP ${resp.code}): ${errText.take(180)}"))
                }
                val obj = JSONObject(resp.body?.string() ?: "{}")
                return Result.success(parseDriveInfo(obj))
            }
        }
        return Result.failure(Exception("Google Drive authorization expired"))
    }

    private suspend fun downloadFileWithRetry(
        context: Context,
        fileId: String,
        initialToken: String
    ): Result<String> {
        var token = initialToken
        repeat(2) { attempt ->
            val req = Request.Builder()
                .url("$DRIVE_FILES_API/$fileId?alt=media")
                .get()
                .header("Authorization", "Bearer $token")
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 401 && attempt == 0) {
                    AuthManager.invalidateToken(context, token)
                    token = AuthManager.getDriveAccessToken(context).getOrElse {
                        return Result.failure(it)
                    }
                    return@use
                }
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string().orEmpty()
                    return Result.failure(Exception("Drive download failed (HTTP ${resp.code}): ${errText.take(180)}"))
                }
                val txt = resp.body?.string() ?: return Result.failure(Exception("Empty backup file"))
                return Result.success(txt)
            }
        }
        return Result.failure(Exception("Google Drive authorization expired"))
    }

    private fun parseDriveInfo(obj: JSONObject): DriveBackupInfo {
        val appProps = obj.optJSONObject("appProperties")
        val modifiedMs = parseRfc3339Millis(obj.optString("modifiedTime")) ?: System.currentTimeMillis()
        return DriveBackupInfo(
            fileId = obj.optString("id"),
            modifiedTimeMs = modifiedMs,
            sizeBytes = obj.optString("size").toLongOrNull() ?: obj.optLong("size", 0L),
            libraryCount = appProps?.optString("libraryCount")?.toIntOrNull() ?: 0,
            historyCount = appProps?.optString("historyCount")?.toIntOrNull() ?: 0,
            appVersion = appProps?.optString("appVersion").orEmpty(),
            deviceName = appProps?.optString("deviceName").orEmpty()
        )
    }

    private fun parseRfc3339Millis(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                fmt.parse(raw)?.time?.let { return it }
            } catch (_: Exception) {}
        }
        return null
    }
}
