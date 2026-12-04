package com.example.novastreammobile.data.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.theme.NovaThemeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-memory ring buffer capturing recent errors/events for #456 Discord Bug Reporting
 * and #482 Discord Support launching.
 */
object AppDiagnosticsLog {

    const val DISCORD_SUPPORT_URL = "https://discord.gg/jQ2xYVj77r"

    private const val MAX_ENTRIES = 40
    private val entries = ArrayDeque<String>(MAX_ENTRIES)
    private val lock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun recordInfo(tag: String, message: String) {
        append("I", tag, message)
    }

    fun recordError(tag: String, message: String, throwable: Throwable? = null) {
        val detail = if (throwable != null && !throwable.message.isNullOrBlank()) {
            "$message (${throwable.javaClass.simpleName}: ${throwable.message})"
        } else {
            message
        }
        append("E", tag, detail)
    }

    private fun append(level: String, tag: String, message: String) {
        val stamp = synchronized(timeFormat) { timeFormat.format(Date()) }
        val cleanMsg = message.replace("\n", " ").trim().take(240)
        val line = "[$stamp] $level/$tag: $cleanMsg"
        synchronized(lock) {
            if (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(line)
        }
    }

    fun getRecentLogs(limit: Int = 12): List<String> {
        synchronized(lock) {
            return entries.takeLast(limit.coerceAtLeast(1))
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
        }
    }

    /**
     * Pure formatter suitable for unit tests and pre-filling Discord bug reports (#456).
     */
    fun formatBugReport(
        appVersion: String,
        osVersion: String,
        sdkInt: Int,
        deviceModel: String,
        themeName: String,
        userDescription: String = "",
        recentLogs: List<String> = getRecentLogs()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("**NovaStream Bug Report**")
        sb.appendLine("- App Version: `v$appVersion`")
        sb.appendLine("- Android OS: `Android $osVersion (API $sdkInt)`")
        sb.appendLine("- Device: `$deviceModel`")
        sb.appendLine("- Active Theme: `$themeName`")
        if (userDescription.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("**Issue Description:**")
            sb.appendLine(userDescription.trim())
        }
        sb.appendLine()
        sb.appendLine("**Recent Error / Event Log:**")
        if (recentLogs.isEmpty()) {
            sb.appendLine("```")
            sb.appendLine("(No recent errors recorded in this session)")
            sb.appendLine("```")
        } else {
            sb.appendLine("```")
            recentLogs.forEach { sb.appendLine(it) }
            sb.appendLine("```")
        }
        return sb.toString().trim()
    }

    fun buildCurrentDeviceBugReport(userDescription: String = ""): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val fullModel = if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model".trim()
        }.ifBlank { "Android Device" }

        return formatBugReport(
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            osVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            deviceModel = fullModel,
            themeName = NovaThemeState.preset.displayName,
            userDescription = userDescription,
            recentLogs = getRecentLogs()
        )
    }

    fun launchDiscord(context: Context): Boolean {
        val discordInviteIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_SUPPORT_URL)).apply {
            setPackage("com.discord")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(discordInviteIntent)
            true
        } catch (_: Exception) {
            openDiscordWeb(context)
        }
    }

    private fun openDiscordWeb(context: Context): Boolean {
        return try {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_SUPPORT_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
