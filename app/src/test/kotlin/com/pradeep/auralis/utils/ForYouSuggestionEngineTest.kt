package com.pradeep.auralis.utils

import com.pradeep.auralis.utils.ForYouSuggestionEngine.Companion.baseScore
import org.junit.Assert.assertTrue
import org.junit.Test

class ForYouSuggestionEngineTest {
    @Test
    fun `a like can outweigh a minute more of listening`() {
        val liked = baseScore(playMinutes = 9f, skipCount = 0f, isLiked = true, isRecent = false)
        val other = baseScore(playMinutes = 10f, skipCount = 0f, isLiked = false, isRecent = false)
        assertTrue(liked > other)
    }

    @Test
    fun `skips can outweigh a few minutes more of listening`() {
        val skipped = baseScore(playMinutes = 12f, skipCount = 3f, isLiked = false, isRecent = false)
        val other = baseScore(playMinutes = 10f, skipCount = 0f, isLiked = false, isRecent = false)
        assertTrue(skipped < other)
    }
}
