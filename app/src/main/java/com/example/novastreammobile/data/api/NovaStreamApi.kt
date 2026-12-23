package com.example.novastreammobile.data.api

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class JikanResponse<T>(
    val data: T
)

data class JikanGenre(
    val mal_id: Int,
    val name: String
)

data class JikanAnime(
    val mal_id: Int,
    val title: String,
    val title_english: String? = null,
    val images: JikanImages? = null,
    val trailer: JikanTrailer? = null,
    val synopsis: String? = null,
    val score: Double? = null,
    val episodes: Int? = null,
    val status: String? = null,
    val type: String? = null,
    val genres: List<JikanGenre>? = null,
    val nextAiringEpisode: Int? = null,
    val nextAiringAtSec: Long? = null
)

data class JikanTrailer(
    val youtube_id: String? = null,
    val url: String? = null,
    val embed_url: String? = null
)

data class JikanImages(
    val jpg: JikanImageUrls? = null,
    val webp: JikanImageUrls? = null
)

data class JikanImageUrls(
    val image_url: String? = null,
    val small_image_url: String? = null,
    val large_image_url: String? = null
)

// UI Presentation Models
data class AnimeSearchResult(
    val id: String,
    val title: String,
    val image: String,
    val provider: String = "jikan",
    val score: Double? = null,
    val status: String? = null,
    val genres: List<String> = emptyList(),
    val episodes: Int? = null,
    val mediaType: String? = null,
    val airingAtEpochSec: Long? = null,
    val nextEpisodeNum: Int? = null
)

data class DiscoverResponse(
    val trending: List<AnimeSearchResult>,
    val popular: List<AnimeSearchResult>,
    val recent: List<AnimeSearchResult>,
    val movies: List<AnimeSearchResult> = emptyList()
)

fun JikanAnime.toAnimeSearchResult(): AnimeSearchResult {
    val cleanEnglish = title_english?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    val cleanTitle = title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    val genreNames = genres?.map { it.name } ?: emptyList()
    return AnimeSearchResult(
        id = mal_id.toString(),
        title = cleanEnglish ?: cleanTitle ?: "Unknown Anime",
        image = images?.jpg?.large_image_url 
            ?: images?.jpg?.image_url 
            ?: images?.webp?.large_image_url 
            ?: "",
        provider = "jikan",
        score = score,
        status = status,
        genres = genreNames,
        episodes = episodes,
        mediaType = type
    )
}

interface NovaStreamApi {

    @GET("top/anime")
    suspend fun getTopAnime(
        @Query("filter") filter: String? = null,
        @Query("type") type: String? = null,
        @Query("limit") limit: Int = 15
    ): JikanResponse<List<JikanAnime>>

    @GET("seasons/now")
    suspend fun getSeasonNow(
        @Query("limit") limit: Int = 15
    ): JikanResponse<List<JikanAnime>>

    @GET("seasons/{year}/{season}")
    suspend fun getSeasonAnime(
        @Path("year") year: Int,
        @Path("season") season: String,
        @Query("limit") limit: Int = 24
    ): JikanResponse<List<JikanAnime>>

    @GET("schedules")
    suspend fun getSchedule(
        @Query("filter") day: String,
        @Query("limit") limit: Int = 25,
        @Query("sfw") sfw: Boolean = true
    ): JikanResponse<List<JikanAnime>>

    @GET("anime")
    suspend fun searchAnime(
        @Query("q") query: String? = null,
        @Query("genres") genres: String? = null,
        @Query("order_by") orderBy: String? = null,
        @Query("sort") sort: String? = null,
        @Query("status") status: String? = null,
        @Query("type") type: String? = null,
        @Query("limit") limit: Int = 24
    ): JikanResponse<List<JikanAnime>>

    @GET("anime/{id}/full")
    suspend fun getAnimeDetails(
        @Path("id") id: Int
    ): JikanResponse<JikanAnime>

    @GET("anime/{id}/recommendations")
    suspend fun getAnimeRecommendations(
        @Path("id") id: Int
    ): JikanResponse<List<JikanRecommendationItem>>
}

data class JikanRecommendationEntry(
    val mal_id: Int,
    val title: String,
    val images: JikanImages? = null
)

data class JikanRecommendationItem(
    val entry: JikanRecommendationEntry,
    val votes: Int = 0
)
