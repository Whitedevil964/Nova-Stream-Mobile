package com.example.novastreammobile.ui.stats

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.novastreammobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a Dark Cinema "NovaStream Wrapped" PNG stats card and opens Android's share sheet.
 */
object StatsShareCardGenerator {

    suspend fun generateAndShare(context: Context, state: UserStatsState): Boolean = withContext(Dispatchers.Default) {
        try {
            val w = 1080
            val h = 1350
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            // Deep Obsidian Canvas
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawColor(android.graphics.Color.parseColor("#020203"))

            // Ambient Indigo & Cyan Radial Glows
            bgPaint.shader = RadialGradient(
                220f, 200f, 700f,
                intArrayOf(android.graphics.Color.argb(85, 94, 106, 210), android.graphics.Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            bgPaint.shader = RadialGradient(
                900f, 1100f, 650f,
                intArrayOf(android.graphics.Color.argb(60, 34, 211, 238), android.graphics.Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
            bgPaint.shader = null

            // Outer Cinema Frame
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = android.graphics.Color.argb(40, 255, 255, 255)
            }
            canvas.drawRoundRect(RectF(40f, 40f, w - 40f, h - 40f), 42f, 42f, framePaint)

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Header Eyebrow
            textPaint.color = android.graphics.Color.parseColor("#8B95F6")
            textPaint.textSize = 28f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("NOVASTREAM MOBILE  ·  PLAYER INTEL", 88f, 118f, textPaint)

            // Rank Title
            textPaint.color = android.graphics.Color.parseColor("#EDEDEF")
            textPaint.textSize = 60f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("${state.currentRank.emoji} ${state.currentRank.title}", 88f, 200f, textPaint)

            textPaint.color = android.graphics.Color.parseColor("#8A8F98")
            textPaint.textSize = 30f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(
                "Level ${state.currentRank.level}  ·  ${state.xpBreakdown.totalXp} Total XP",
                88f,
                252f,
                textPaint
            )

            // XP Progress Bar
            val barLeft = 88f
            val barRight = w - 88f
            val barTop = 286f
            val barBottom = 306f
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(35, 255, 255, 255)
            }
            canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barBottom), 10f, 10f, trackPaint)

            val fillRight = barLeft + ((barRight - barLeft) * state.xpProgressFraction.coerceIn(0.04f, 1f))
            val xpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    barLeft, barTop, barRight, barBottom,
                    android.graphics.Color.parseColor("#5E6AD2"),
                    android.graphics.Color.parseColor("#22D3EE"),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(RectF(barLeft, barTop, fillRight, barBottom), 10f, 10f, xpPaint)

            // 2x2 Stat Cards
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#0A0A0F")
            }
            val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = android.graphics.Color.argb(30, 255, 255, 255)
            }

            val stats = listOf(
                Triple("CURRENT STREAK", "${state.streak} Days", "Best: ${state.bestStreak}d"),
                Triple("EPISODES WATCHED", "${state.totalEpisodesWatched}", "Max day: ${state.maxInSingleDay}"),
                Triple("TIME WATCHED", state.timeWatchedFormatted, "${state.hindiEpisodesCount} Hindi · ${state.mainAudioEpisodesCount} Main"),
                Triple("SERIES COMPLETED", "${state.completedAnimeCount}", "${state.libraryList.size} in Library")
            )

            val cardW = 434f
            val cardH = 220f
            stats.forEachIndexed { idx, (label, value, sub) ->
                val col = idx % 2
                val row = idx / 2
                val left = 88f + col * (cardW + 36f)
                val top = 360f + row * (cardH + 28f)
                val rect = RectF(left, top, left + cardW, top + cardH)
                canvas.drawRoundRect(rect, 28f, 28f, cardPaint)
                canvas.drawRoundRect(rect, 28f, 28f, cardBorder)

                textPaint.color = android.graphics.Color.parseColor("#5E6AD2")
                textPaint.textSize = 23f
                textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                canvas.drawText(label, left + 28f, top + 54f, textPaint)

                textPaint.color = android.graphics.Color.WHITE
                textPaint.textSize = 54f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(value, left + 28f, top + 128f, textPaint)

                textPaint.color = android.graphics.Color.parseColor("#8A8F98")
                textPaint.textSize = 24f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText(sub, left + 28f, top + 180f, textPaint)
            }

            // Bottom Highlights Box
            val infoRect = RectF(88f, 868f, w - 88f, 1185f)
            canvas.drawRoundRect(infoRect, 28f, 28f, cardPaint)
            canvas.drawRoundRect(infoRect, 28f, 28f, cardBorder)

            val topGenre = state.topGenres.firstOrNull()?.let { "${it.name} (${it.percentage}%)" } ?: "Discovering"
            val topAnime = state.topWatchedAnime.firstOrNull()?.let { "${it.title} (${it.episodesWatched} eps)" } ?: "No episodes yet"
            val unlockedCount = state.achievements.count { it.unlocked }

            textPaint.color = android.graphics.Color.parseColor("#22D3EE")
            textPaint.textSize = 24f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("TOP DNA  ·  SIGNATURES", 120f, 924f, textPaint)

            textPaint.color = android.graphics.Color.WHITE
            textPaint.textSize = 33f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Top Genre:  $topGenre", 120f, 992f, textPaint)
            val truncatedAnime = if (topAnime.length > 36) topAnime.take(33) + "..." else topAnime
            canvas.drawText("Most Watched:  $truncatedAnime", 120f, 1060f, textPaint)
            canvas.drawText("Badges Unlocked:  $unlockedCount / ${state.achievements.size}", 120f, 1128f, textPaint)

            // Footer Signature
            textPaint.color = android.graphics.Color.parseColor("#686E7C")
            textPaint.textSize = 24f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            canvas.drawText("NovaStream Mobile v${BuildConfig.VERSION_NAME}  ·  Dark Cinema Edition", 88f, 1266f, textPaint)

            val shareDir = File(context.cacheDir, "shares").apply { if (!exists()) mkdirs() }
            val outFile = File(shareDir, "novastream_stats_card.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bmp.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "My NovaStream Mobile Stats: ${state.currentRank.emoji} ${state.currentRank.title} (${state.xpBreakdown.totalXp} XP) • ${state.totalEpisodesWatched} Episodes Watched!"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share NovaStream Stats Card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Generates a 1080x1920 vertical Year-End NovaStream Wrapped Story Card PNG and opens Android Share Sheet.
     */
    suspend fun generateAndShareWrapped(
        context: Context,
        state: UserStatsState,
        userName: String? = null
    ): Boolean = withContext(Dispatchers.Default) {
        try {
            val w = 1080
            val h = 1920
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawColor(android.graphics.Color.parseColor("#020203"))

            // Cinema radial gradients (top indigo, mid violet, bottom cyan)
            paint.shader = RadialGradient(
                180f, 240f, 820f,
                intArrayOf(android.graphics.Color.argb(120, 94, 106, 210), android.graphics.Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

            paint.shader = RadialGradient(
                920f, 1580f, 860f,
                intArrayOf(android.graphics.Color.argb(100, 34, 211, 238), android.graphics.Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null

            // Outer frame
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = android.graphics.Color.argb(46, 255, 255, 255)
            }
            canvas.drawRoundRect(RectF(36f, 36f, w - 36f, h - 36f), 46f, 46f, borderPaint)

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Eyebrow & Year Header
            textPaint.color = android.graphics.Color.parseColor("#22D3EE")
            textPaint.textSize = 30f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("NOVASTREAM WRAPPED  ·  ${state.yearLabel}", 86f, 130f, textPaint)

            val heroName = userName?.takeIf { it.isNotBlank() }?.let { "$it's Anime Year" } ?: "Your Anime Year"
            textPaint.color = android.graphics.Color.WHITE
            textPaint.textSize = 68f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(heroName.take(24), 86f, 224f, textPaint)

            // Rank & Archetype pill card
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#0B0C14")
            }
            val accentBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = android.graphics.Color.argb(120, 94, 106, 210)
            }
            val archRect = RectF(86f, 278f, w - 86f, 480f)
            canvas.drawRoundRect(archRect, 30f, 30f, cardPaint)
            canvas.drawRoundRect(archRect, 30f, 30f, accentBorder)

            textPaint.color = android.graphics.Color.parseColor("#8B95F6")
            textPaint.textSize = 24f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("WATCH ARCHETYPE  ·  ${state.currentRank.emoji} LVL ${state.currentRank.level}", 124f, 338f, textPaint)

            textPaint.color = android.graphics.Color.WHITE
            textPaint.textSize = 48f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("${state.archetype.emoji} ${state.archetype.title}", 124f, 404f, textPaint)

            textPaint.color = android.graphics.Color.parseColor("#9CA3AF")
            textPaint.textSize = 24f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("${state.currentRank.title}  ·  ${state.xpBreakdown.totalXp} XP Earned", 124f, 450f, textPaint)

            // 4 Metrics Grid
            val metrics = listOf(
                Triple("TIME WATCHED", state.timeWatchedFormatted, "${state.activeDaysCount} Active Days"),
                Triple("EPISODES", "${state.totalEpisodesWatched}", "${state.hindiEpisodesCount} Hindi · ${state.mainAudioEpisodesCount} Main"),
                Triple("BEST STREAK", "${state.bestStreak} Days", "Now: ${state.streak}d  ·  Peak: ${state.maxInSingleDay}/day"),
                Triple("COMPLETED", "${state.completedAnimeCount} Series", "${state.libraryList.size} in Vault")
            )
            val mW = 434f
            val mH = 216f
            metrics.forEachIndexed { idx, (label, valText, sub) ->
                val col = idx % 2
                val row = idx / 2
                val left = 86f + col * (mW + 40f)
                val top = 524f + row * (mH + 30f)
                val r = RectF(left, top, left + mW, top + mH)
                canvas.drawRoundRect(r, 28f, 28f, cardPaint)
                canvas.drawRoundRect(r, 28f, 28f, borderPaint)

                textPaint.color = android.graphics.Color.parseColor("#22D3EE")
                textPaint.textSize = 22f
                textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                canvas.drawText(label, left + 28f, top + 52f, textPaint)

                textPaint.color = android.graphics.Color.WHITE
                textPaint.textSize = 56f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(valText, left + 28f, top + 128f, textPaint)

                textPaint.color = android.graphics.Color.parseColor("#8A8F98")
                textPaint.textSize = 23f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText(sub, left + 28f, top + 178f, textPaint)
            }

            // Top 5 Anime Podium Card
            val topRect = RectF(86f, 1020f, w - 86f, 1465f)
            canvas.drawRoundRect(topRect, 30f, 30f, cardPaint)
            canvas.drawRoundRect(topRect, 30f, 30f, borderPaint)

            textPaint.color = android.graphics.Color.parseColor("#8B95F6")
            textPaint.textSize = 25f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("TOP WATCHED ANIME OF ${state.yearLabel}", 124f, 1078f, textPaint)

            val topList = state.topWatchedAnime.take(5)
            if (topList.isEmpty()) {
                textPaint.color = android.graphics.Color.parseColor("#9CA3AF")
                textPaint.textSize = 32f
                canvas.drawText("Start watching episodes to populate your podium!", 124f, 1180f, textPaint)
            } else {
                topList.forEachIndexed { i, item ->
                    val y = 1148f + i * 64f
                    textPaint.color = if (i == 0) android.graphics.Color.parseColor("#FBBF24") else android.graphics.Color.parseColor("#22D3EE")
                    textPaint.textSize = 32f
                    textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    canvas.drawText("#${i + 1}", 124f, y, textPaint)

                    textPaint.color = android.graphics.Color.WHITE
                    textPaint.textSize = 33f
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    val trimmed = if (item.title.length > 30) item.title.take(27) + "..." else item.title
                    canvas.drawText(trimmed, 196f, y, textPaint)

                    textPaint.color = android.graphics.Color.parseColor("#9CA3AF")
                    textPaint.textSize = 26f
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    canvas.drawText("${item.episodesWatched} eps", w - 220f, y, textPaint)
                }
            }

            // Top Genres Row
            val genreRect = RectF(86f, 1502f, w - 86f, 1730f)
            canvas.drawRoundRect(genreRect, 30f, 30f, cardPaint)
            canvas.drawRoundRect(genreRect, 30f, 30f, borderPaint)

            textPaint.color = android.graphics.Color.parseColor("#22D3EE")
            textPaint.textSize = 25f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("TOP GENRE DNA", 124f, 1560f, textPaint)

            val genreStr = if (state.topGenres.isEmpty()) {
                "Explorer · Multi-Genre Anime"
            } else {
                state.topGenres.take(3).joinToString("  ·  ") { "${it.name} ${it.percentage}%" }
            }
            textPaint.color = android.graphics.Color.WHITE
            textPaint.textSize = 34f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(genreStr.take(44), 124f, 1626f, textPaint)

            val unlockedCount = state.achievements.count { it.unlocked }
            textPaint.color = android.graphics.Color.parseColor("#9CA3AF")
            textPaint.textSize = 26f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Achievements Unlocked: $unlockedCount / ${state.achievements.size} Badges", 124f, 1682f, textPaint)

            // Footer
            textPaint.color = android.graphics.Color.parseColor("#6B7280")
            textPaint.textSize = 25f
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            canvas.drawText("NovaStream Mobile v${BuildConfig.VERSION_NAME}  ·  Dark Cinema Wrapped", 86f, 1834f, textPaint)

            val shareDir = File(context.cacheDir, "shares").apply { if (!exists()) mkdirs() }
            val outFile = File(shareDir, "novastream_wrapped_${state.yearLabel}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bmp.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "My ${state.yearLabel} NovaStream Wrapped: ${state.archetype.emoji} ${state.archetype.title} · ${state.timeWatchedFormatted} & ${state.totalEpisodesWatched} Episodes Watched!"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${state.yearLabel} NovaStream Wrapped").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
