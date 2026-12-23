package com.example.novastreammobile.data.api

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.GregorianCalendar
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class WatchOrderItem(
    val step: Int,
    val malId: Int,
    val title: String,
    val format: String,
    val episodes: Int?,
    val year: Int?,
    val poster: String,
    val score: Double?,
    val relation: String,
    val category: String,
    val isCanon: Boolean,
    val isCurrent: Boolean,
    val isUpcoming: Boolean,
    val status: String,
    val watchAfter: String
)

data class WatchOrderResult(
    val items: List<WatchOrderItem>,
    val total: Int,
    val canonCount: Int,
    val movieCount: Int
)

object WatchOrderResolver {
    private const val TAG = "WatchOrderResolver"
    private const val ANILIST_URL = "https://graphql.anilist.co"

    private val cache = ConcurrentHashMap<Int, WatchOrderResult>()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private data class WatchAfterHint(
        val keyword: String,
        val label: String,
        val isCanon: Boolean
    )

    private val WATCH_AFTER_HINTS = listOf(
        WatchAfterHint("sword of the wizard king", "After Ep 170 (Black Clover TV)", true),
        WatchAfterHint("mugen train", "After Season 1 (Ep 26)", true),
        WatchAfterHint("infinity castle part 2", "After Infinity Castle Part 1 (2025)", true),
        WatchAfterHint("mugenjou-hen movie 3", "After Infinity Castle Part 2", true),
        WatchAfterHint("infinity castle", "After Hashira Training Arc", true),
        WatchAfterHint("jujutsu kaisen 0", "Before Season 1 or After Ep 24", true),
        WatchAfterHint("hidden inventory / premature death", "Recap of Season 2 Ep 1–5 (Optional Movie)", false),
        WatchAfterHint("execution -shibuya incident", "After Season 2 (Ep 47) / Bridge to Season 3", false),
        WatchAfterHint("the last: naruto", "After Naruto Shippuden Ep 479", true),
        WatchAfterHint("boruto: naruto the movie", "After Naruto Shippuden Ep 500", true),
        WatchAfterHint("one piece: the movie", "After One Piece Ep 18 (Syrup Village)", false),
        WatchAfterHint("clockwork island", "After One Piece Ep 53 (Loguetown)", false),
        WatchAfterHint("chopper's kingdom", "After One Piece Ep 102 (Alabasta)", false),
        WatchAfterHint("chopper’s kingdom", "After One Piece Ep 102 (Alabasta)", false),
        WatchAfterHint("dead end adventure", "After One Piece Ep 130 (Post-Alabasta)", false),
        WatchAfterHint("cursed holy sword", "After One Piece Ep 143 (Jaya)", false),
        WatchAfterHint("curse of the sacred sword", "After One Piece Ep 143 (Jaya)", false),
        WatchAfterHint("baron omatsuri", "After One Piece Ep 224 (Pre-Water 7)", false),
        WatchAfterHint("karakuri castle", "After One Piece Ep 228 (Water 7)", false),
        WatchAfterHint("episode of alabasta", "Recap Movie of Ep 92–130 (Alabasta)", false),
        WatchAfterHint("desert princess", "Recap Movie of Ep 92–130 (Alabasta)", false),
        WatchAfterHint("episode of chopper", "Alt-Retelling of Ep 78–91 (Drum Island)", false),
        WatchAfterHint("strong world", "After One Piece Ep 381 (Thriller Bark)", false),
        WatchAfterHint("straw hat chase", "After One Piece Ep 381 (3D Short)", false),
        WatchAfterHint("mugiwara chase", "After One Piece Ep 381 (3D Short)", false),
        WatchAfterHint("film: z", "After One Piece Ep 578 (Fish-Man Island)", false),
        WatchAfterHint("film: gold", "After One Piece Ep 750 (Dressrosa)", false),
        WatchAfterHint("stampede", "After One Piece Ep 896 (Whole Cake Island)", false),
        WatchAfterHint("film: red", "After One Piece Ep 1030 (Wano Country)", false),
        WatchAfterHint("broly", "After Dragon Ball Super Ep 131", true),
        WatchAfterHint("super hero", "After Dragon Ball Super: Broly", true),
        WatchAfterHint("two heroes", "After My Hero Academia Season 2 (Ep 38)", false),
        WatchAfterHint("heroes rising", "After My Hero Academia Season 4 (Ep 88)", false),
        WatchAfterHint("world heroes' mission", "After My Hero Academia Season 5 (Ep 113)", false),
        WatchAfterHint("you're next", "After My Hero Academia Season 7 Ep 4", false),
        WatchAfterHint("memories of nobody", "After Bleach Ep 109 (Bount Arc)", false),
        WatchAfterHint("diamonddust rebellion", "After Bleach Ep 150", false),
        WatchAfterHint("fade to black", "After Bleach Ep 205", false),
        WatchAfterHint("hell verse", "After Bleach Ep 299", false)
    )

    private val REL_PRIORITY = mapOf(
        "MAIN" to 0,
        "PREQUEL" to 1,
        "SEQUEL" to 2,
        "PARENT" to 3,
        "SIDE_STORY" to 4,
        "SPIN_OFF" to 5,
        "SUMMARY" to 6,
        "ALTERNATIVE" to 7
    )

    private val NODE_FIELDS = """
      id idMal
      title { english romaji }
      format
      status
      episodes
      seasonYear
      startDate { year month day }
      endDate { year month day }
      coverImage { large }
      averageScore
      type
    """.trimIndent()

    private fun postAniList(query: String, variables: JSONObject): JSONObject? {
        return try {
            val payload = JSONObject().apply {
                put("query", query)
                put("variables", variables)
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(ANILIST_URL)
                .post(body)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string() ?: return null
                JSONObject(raw).optJSONObject("data")
            }
        } catch (e: Exception) {
            Log.w(TAG, "AniList GraphQL failed: ${e.message}")
            null
        }
    }

    private fun fetchBatchNodes(alIds: List<Int>): List<JSONObject> {
        if (alIds.isEmpty()) return emptyList()
        val q = """
        query(${'$'}ids: [Int]) {
          Page(page: 1, perPage: 50) {
            media(id_in: ${'$'}ids, type: ANIME) {
              $NODE_FIELDS
              relations {
                edges {
                  relationType
                  node {
                    $NODE_FIELDS
                  }
                }
              }
            }
          }
        }
        """.trimIndent()
        val vars = JSONObject().put("ids", JSONArray(alIds.take(50)))
        val data = postAniList(q, vars) ?: return emptyList()
        val mediaArr = data.optJSONObject("Page")?.optJSONArray("media") ?: return emptyList()
        return List(mediaArr.length()) { idx -> mediaArr.optJSONObject(idx) }.filterNotNull()
    }

    private fun toEpochDay(dateObj: JSONObject?, fallbackYear: Int? = null): Long? {
        val y = dateObj?.optInt("year", 0)?.takeIf { it > 0 } ?: fallbackYear ?: return null
        val m = (dateObj?.optInt("month", 0)?.takeIf { it > 0 } ?: 6).coerceIn(1, 12)
        val d = (dateObj?.optInt("day", 0)?.takeIf { it > 0 } ?: 15).coerceIn(1, 28)
        return try {
            GregorianCalendar(y, m - 1, d).timeInMillis / 86_400_000L
        } catch (_: Exception) {
            null
        }
    }

    private data class CollectedNode(
        val json: JSONObject,
        var rel: String,
        var isCurrent: Boolean
    )

    private data class TempItem(
        val item: WatchOrderItem,
        val startDay: Long?,
        val endDay: Long?
    )

    suspend fun fetchWatchOrder(malOrAlId: Int): WatchOrderResult = withContext(Dispatchers.IO) {
        cache[malOrAlId]?.let { return@withContext it }

        val q = """
        query(${'$'}idMal: Int, ${'$'}id: Int) {
          byMal: Page(page: 1, perPage: 1) {
            media(idMal: ${'$'}idMal, type: ANIME) {
              $NODE_FIELDS
              relations {
                edges {
                  relationType
                  node {
                    $NODE_FIELDS
                    relations {
                      edges {
                        relationType
                        node {
                          $NODE_FIELDS
                        }
                      }
                    }
                  }
                }
              }
            }
          }
          byId: Page(page: 1, perPage: 1) {
            media(id: ${'$'}id, type: ANIME) {
              $NODE_FIELDS
              relations {
                edges {
                  relationType
                  node {
                    $NODE_FIELDS
                    relations {
                      edges {
                        relationType
                        node {
                          $NODE_FIELDS
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
        """.trimIndent()

        val vars = JSONObject().put("idMal", malOrAlId).put("id", malOrAlId)
        val data = postAniList(q, vars) ?: return@withContext WatchOrderResult(emptyList(), 0, 0, 0)
        val byMal = data.optJSONObject("byMal")?.optJSONArray("media")
        val byId = data.optJSONObject("byId")?.optJSONArray("media")
        val root = byMal?.optJSONObject(0) ?: byId?.optJSONObject(0)
            ?: return@withContext WatchOrderResult(emptyList(), 0, 0, 0)

        val rootAlId = root.optInt("id", 0)
        val collected = LinkedHashMap<Int, CollectedNode>()
        val expandedAlIds = HashSet<Int>()
        val frontierAlIds = HashSet<Int>()

        fun register(node: JSONObject?, relType: String, queueCore: Boolean) {
            if (node == null || node.optString("type") != "ANIME") return
            val nid = node.optInt("idMal", 0).takeIf { it > 0 } ?: node.optInt("id", 0)
            val alId = node.optInt("id", 0)
            if (nid <= 0) return
            val isCurrent = alId == rootAlId
            val relNorm = relType.ifBlank { "MAIN" }.uppercase()
            val prev = collected[nid]
            if (prev == null || (REL_PRIORITY[relNorm] ?: 9) < (REL_PRIORITY[prev.rel] ?: 9)) {
                collected[nid] = CollectedNode(node, relNorm, isCurrent)
            } else if (isCurrent) {
                prev.isCurrent = true
            }
            if (queueCore && alId > 0 && alId !in expandedAlIds) {
                frontierAlIds.add(alId)
            }
        }

        fun ingestEdges(parentNode: JSONObject, parentRel: String) {
            val edges = parentNode.optJSONObject("relations")?.optJSONArray("edges") ?: return
            for (i in 0 until edges.length()) {
                val edge = edges.optJSONObject(i) ?: continue
                val rt = edge.optString("relationType", "RELATED").uppercase()
                val child = edge.optJSONObject("node") ?: continue
                if (rt == "CHARACTER" || rt == "ADAPTATION" || rt == "OTHER") continue
                val isCore = rt == "PREQUEL" || rt == "SEQUEL" || rt == "PARENT"
                val relForChild = if (parentRel in setOf("MAIN", "PREQUEL", "SEQUEL", "PARENT")) rt else parentRel
                register(child, relForChild, queueCore = isCore)
                if (isCore || rt == "SIDE_STORY") {
                    val edges2 = child.optJSONObject("relations")?.optJSONArray("edges") ?: continue
                    for (j in 0 until edges2.length()) {
                        val e2 = edges2.optJSONObject(j) ?: continue
                        val rt2 = e2.optString("relationType", "RELATED").uppercase()
                        val c2 = e2.optJSONObject("node") ?: continue
                        if (rt2 in setOf("PREQUEL", "SEQUEL", "PARENT", "SIDE_STORY")) {
                            register(c2, if (isCore) rt2 else rt, queueCore = rt2 in setOf("PREQUEL", "SEQUEL", "PARENT"))
                        }
                    }
                }
            }
        }

        register(root, "MAIN", queueCore = false)
        if (rootAlId > 0) expandedAlIds.add(rootAlId)
        ingestEdges(root, "MAIN")

        repeat(4) {
            val toFetch = (frontierAlIds - expandedAlIds).sorted().take(25)
            if (toFetch.isEmpty() || collected.size >= 65) return@repeat
            expandedAlIds.addAll(toFetch)
            frontierAlIds.removeAll(toFetch.toSet())
            for (n in fetchBatchNodes(toFetch)) {
                ingestEdges(n, "SEQUEL")
            }
        }

        val orderedNodes = collected.values.sortedWith(
            compareBy(
                { c ->
                    val sd = c.json.optJSONObject("startDate")
                    sd?.optInt("year", 0)?.takeIf { it > 0 }
                        ?: c.json.optInt("seasonYear", 0).takeIf { it > 0 }
                        ?: 9999
                },
                { c -> c.json.optJSONObject("startDate")?.optInt("month", 0)?.takeIf { it > 0 } ?: 12 },
                { c -> c.json.optJSONObject("startDate")?.optInt("day", 0)?.takeIf { it > 0 } ?: 31 },
                { c -> c.json.optInt("idMal", 0).takeIf { it > 0 } ?: c.json.optInt("id", 0) }
            )
        )

        val tempList = orderedNodes.mapIndexed { idx, c ->
            val node = c.json
            val titleObj = node.optJSONObject("title")
            val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                ?: "Anime"
            val lowTitle = title.lowercase()
            val fmt = node.optString("format", "TV").ifBlank { "TV" }.uppercase()
            val rel = c.rel
            val nid = node.optInt("idMal", 0).takeIf { it > 0 } ?: node.optInt("id", 0)
            val startDateObj = node.optJSONObject("startDate")
            val year = startDateObj?.optInt("year", 0)?.takeIf { it > 0 }
                ?: node.optInt("seasonYear", 0).takeIf { it > 0 }
            val statusRaw = node.optString("status", "").uppercase()
            val isUpcoming = statusRaw == "NOT_YET_RELEASED"
            val isRecap = rel == "SUMMARY" || listOf(
                "recap", "chronicle", "summary", "compilation",
                "crimson bow and arrow", "wings of freedom", "roar of awakening"
            ).any { it in lowTitle }

            val hintMatch = WATCH_AFTER_HINTS.firstOrNull { it.keyword in lowTitle }
            val isCanon: Boolean
            val category: String
            when {
                isRecap -> {
                    isCanon = false
                    category = if (fmt == "MOVIE") "side_movie" else "special_ova"
                }
                fmt == "MOVIE" -> {
                    isCanon = hintMatch?.isCanon ?: (rel in setOf("MAIN", "PREQUEL", "SEQUEL"))
                    category = if (isCanon) "canon_movie" else "side_movie"
                }
                rel in setOf("MAIN", "PREQUEL", "SEQUEL", "PARENT") && fmt in setOf("TV", "TV_SHORT", "ONA") -> {
                    isCanon = true
                    category = "main_story"
                }
                else -> {
                    isCanon = false
                    category = "special_ova"
                }
            }

            val eps = node.optInt("episodes", 0).takeIf { it > 0 }
            val avgScore = node.optInt("averageScore", 0).takeIf { it > 0 }?.let { (it / 10.0).let { s -> (s * 10.0).roundToInt() / 10.0 } }
            val poster = node.optJSONObject("coverImage")?.optString("large").orEmpty()
            val watchAfter = hintMatch?.label ?: if (isRecap) "Optional Recap / Compilation" else ""

            TempItem(
                item = WatchOrderItem(
                    step = idx + 1,
                    malId = nid,
                    title = title,
                    format = fmt,
                    episodes = eps,
                    year = year,
                    poster = poster,
                    score = avgScore,
                    relation = rel.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() },
                    category = category,
                    isCanon = isCanon,
                    isCurrent = c.isCurrent,
                    isUpcoming = isUpcoming,
                    status = statusRaw,
                    watchAfter = watchAfter
                ),
                startDay = toEpochDay(startDateObj, year),
                endDay = toEpochDay(node.optJSONObject("endDate"))
            )
        }.toMutableList()

        var lastMain: TempItem? = null
        var firstMainSeen = false
        for (i in tempList.indices) {
            val cur = tempList[i]
            if (cur.item.watchAfter.isBlank()) {
                val computed = if (cur.item.category == "main_story") {
                    if (!firstMainSeen) {
                        "Start Here (Series Entry Point)"
                    } else if (lastMain != null) {
                        val yr = lastMain.item.year?.let { " ($it)" } ?: ""
                        "After ${lastMain.item.title}$yr"
                    } else {
                        "Main Storyline"
                    }
                } else {
                    val dt = cur.startDay
                    val mStart = lastMain?.startDay
                    val mEnd = lastMain?.endDay
                    val mEps = lastMain?.item?.episodes ?: 0
                    var placedText: String? = null

                    if (lastMain != null && dt != null && mStart != null && dt >= mStart) {
                        if (mEnd != null && dt <= mEnd && mEps > 1) {
                            val totalDays = max(1L, mEnd - mStart)
                            val frac = (dt - mStart).toDouble() / totalDays.toDouble()
                            val estEp = max(1, min(mEps, (frac * mEps).roundToInt()))
                            placedText = "During ${lastMain.item.title} (~around Ep $estEp)"
                        } else if (mEnd == null && lastMain.item.status == "RELEASING") {
                            val weeks = max(1L, (dt - mStart) / 7L)
                            val estEp = max(1, (weeks * 0.92).toInt())
                            placedText = "During ${lastMain.item.title} (~around Ep $estEp)"
                        }
                    }

                    placedText ?: if (lastMain != null) {
                        val yr = lastMain.item.year?.let { " ($it)" } ?: ""
                        val prefix = if (cur.item.category in setOf("canon_movie", "side_movie")) "After" else "Optional Side Story · After"
                        "$prefix ${lastMain.item.title}$yr"
                    } else {
                        if (cur.item.format == "MOVIE") "Standalone Movie" else "Optional Special / OVA"
                    }
                }
                tempList[i] = cur.copy(item = cur.item.copy(watchAfter = computed))
            }
            if (cur.item.category == "main_story") {
                firstMainSeen = true
                lastMain = tempList[i]
            }
        }

        val finalItems = tempList.map { it.item }
        val result = WatchOrderResult(
            items = finalItems,
            total = finalItems.size,
            canonCount = finalItems.count { it.isCanon },
            movieCount = finalItems.count { it.format == "MOVIE" }
        )
        cache[malOrAlId] = result
        result
    }
}
