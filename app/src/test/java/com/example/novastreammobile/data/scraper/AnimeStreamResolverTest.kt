package com.example.novastreammobile.data.scraper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeStreamResolverTest {

    @Test
    fun testCleanTitleRemovesSeasonsAndBrackets() {
        assertEquals("Attack on Titan", AnimeStreamResolver.cleanTitle("Attack on Titan Season 2"))
        assertEquals("Demon Slayer", AnimeStreamResolver.cleanTitle("Demon Slayer (TV)"))
        assertEquals("Bleach", AnimeStreamResolver.cleanTitle("Bleach [1080p]"))
        assertEquals("Jujutsu Kaisen", AnimeStreamResolver.cleanTitle("Jujutsu Kaisen 2nd Season"))
        assertEquals("Chainsaw Man", AnimeStreamResolver.cleanTitle("Chainsaw Man Part 1"))
        assertEquals("One Piece", AnimeStreamResolver.cleanTitle("One Piece (TV)"))
    }

    @Test
    fun testResolvedStreamFallbackFlag() {
        val streamDefault = ResolvedStream(
            sources = emptyList(),
            subtitles = emptyList(),
            referer = "https://kaa.lt",
            userAgent = "UA",
            audioLanguage = "ja-JP"
        )
        assertFalse(streamDefault.isFallback)

        val streamWithFallback = streamDefault.copy(isFallback = true)
        assertTrue(streamWithFallback.isFallback)
    }

    @Test
    fun testNormalizeUrlAndCleanTitleEdgeCases() {
        assertEquals("Frieren", AnimeStreamResolver.cleanTitle("Frieren (TV)"))
        assertEquals("One Piece", AnimeStreamResolver.cleanTitle("One Piece Season 21"))
    }
}
