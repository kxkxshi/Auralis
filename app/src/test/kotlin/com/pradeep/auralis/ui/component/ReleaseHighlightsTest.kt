package com.pradeep.auralis.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseHighlightsTest {
    @Test
    fun splitsNotesIntoLinesWithoutBulletsOrHeading() {
        assertEquals(
            listOf("Smoother scrolling", "Share lyrics as cards", "What's new in Together"),
            releaseHighlights("What's new:\n• Smoother scrolling\n\n- Share lyrics as cards\n* What's new in Together"),
        )
    }

    @Test
    fun emptyNotesGiveNoHighlights() {
        assertEquals(emptyList<String>(), releaseHighlights(" \n"))
    }
}
