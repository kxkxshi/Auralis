package com.pradeep.auralis.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowPileShapeTest {
    private val pile = SnowPileShape(width = 380f, height = 64f, density = 1f).apply { startAt(0.0) }

    @Test
    fun aShakeOnlyClearsTheSnowAroundTheTouch() {
        val full = SnowPileShape.GROW_SECONDS
        val fallen = pile.shake(x = 100f, reach = 60f, seconds = full, minHeight = 1f)!!
        assertTrue(fallen.filterIndexed { i, _ -> i % 2 == 0 }.all { it in 40f..160f })
        // Nothing is left there, but the other end is still covered.
        assertNull(pile.shake(x = 100f, reach = 40f, seconds = full, minHeight = 1f))
        assertNotNull(pile.shake(x = 280f, reach = 60f, seconds = full, minHeight = 1f))
    }

    @Test
    fun snowComesBackAfterAShake() {
        pile.shake(x = 100f, reach = 60f, seconds = 90.0, minHeight = 1f)
        assertNotNull(pile.shake(x = 100f, reach = 60f, seconds = 120.0, minHeight = 1f))
    }

    @Test
    fun effectsGetSparserOnlyWhenFramesAreLate() {
        val pace = EffectPace()
        repeat(600) { pace.onFrame(16_700_000) }
        assertEquals(1f, pace.amount)
        repeat(120) { pace.onFrame(40_000_000) }
        assertEquals(0.7f, pace.amount)
        repeat(2000) { pace.onFrame(40_000_000) }
        assertEquals(0.35f, pace.amount)
    }
}
