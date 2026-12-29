package com.pradeep.auralis.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsUtilsTest {
    @Test
    fun `lyrics with a time for their lines are synced`() {
        assertTrue(LyricsUtils.isLrc("[ti:A song]\n[ar:Someone]\n[00:12.34]First line"))
        assertTrue(LyricsUtils.isLrc("[00:12.345][01:12.345]Chorus"))
    }

    @Test
    fun `plain lyrics that start with a section name are not synced`() {
        assertFalse(LyricsUtils.isLrc("[Verse 1]\nFirst line\n\n[Chorus]\nSecond line"))
        assertFalse(LyricsUtils.isLrc("First line"))
        assertFalse(LyricsUtils.isLrc(""))
    }

    @Test
    fun `times are read with and without fractions of a second`() {
        fun timeOf(line: String) = LyricsUtils.parseLyrics(line).single().time

        assertEquals(72_340, timeOf("[01:12.34]Line"))
        assertEquals(72_345, timeOf("[01:12.345]Line"))
        assertEquals(72_300, timeOf("[01:12.3]Line"))
        assertEquals(72_340, timeOf("[01:12:34]Line"))
        assertEquals(72_000, timeOf("[01:12]Line"))
        assertEquals(6_012_000, timeOf("[100:12.00]Line"))
    }

    @Test
    fun `a small tsu doubles the consonant after it`() {
        assertEquals("gakkou", LyricsUtils.katakanaToRomaji("ガッコウ", "ガ"))
        assertEquals("zutto", LyricsUtils.katakanaToRomaji("ズット", "キミ"))
        assertEquals("matcha", LyricsUtils.katakanaToRomaji("マッチャ"))
        assertEquals("omot", LyricsUtils.katakanaToRomaji("オモッ", "タ"))
        assertEquals("a", LyricsUtils.katakanaToRomaji("アッ"))
    }

    @Test
    fun `words from other languages are romanized completely`() {
        assertEquals("fantaji", LyricsUtils.katakanaToRomaji("ファンタジー"))
        assertEquals("pati", LyricsUtils.katakanaToRomaji("パーティー"))
        assertEquals("vaiorin", LyricsUtils.katakanaToRomaji("ヴァイオリン"))
        assertEquals("shefu", LyricsUtils.katakanaToRomaji("シェフ"))
        assertEquals("nee", LyricsUtils.katakanaToRomaji("ネェ"))
    }

    @Test
    fun `a line that is sung twice has two times`() {
        val lines = LyricsUtils.parseLyrics("[00:10.00] [00:30.00]Chorus\n[00:20.00]Verse")

        assertEquals(listOf(10_000L to "Chorus", 20_000L to "Verse", 30_000L to "Chorus"), lines.map { it.time to it.text })
    }
}
