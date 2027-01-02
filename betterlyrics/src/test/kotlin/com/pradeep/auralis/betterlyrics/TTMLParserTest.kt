package com.pradeep.auralis.betterlyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class TTMLParserTest {
    private fun wordsOf(spans: String): List<String> =
        TTMLParser.parseTTML("""<tt><body><div><p begin="1.0" end="4.0">$spans</p></div></body></tt>""")
            .single()
            .words
            .map { it.text }

    @Test
    fun `a space inside of a span separates words`() {
        val hello = """<span begin="1.0" end="2.0">Hello </span><span begin="2.0" end="3.0">world</span>"""
        val world = """<span begin="1.0" end="2.0">Hello</span><span begin="2.0" end="3.0"> world</span>"""

        assertEquals(listOf("Hello ", "world"), wordsOf(hello))
        assertEquals(listOf("Hello ", "world"), wordsOf(world))
    }

    @Test
    fun `a space between spans separates words`() {
        assertEquals(
            listOf("Hello ", "world"),
            wordsOf("""<span begin="1.0" end="2.0">Hello</span> <span begin="2.0" end="3.0">world</span>"""),
        )
    }

    @Test
    fun `a line inside of nested divs comes once`() {
        val line = """<p begin="1.0" end="4.0">Hello</p>"""
        listOf("<div><div>$line</div></div>", "<div>$line</div>", line).forEach {
            assertEquals(it, listOf("Hello"), TTMLParser.parseTTML("<tt><body>$it</body></tt>").map { line -> line.text })
        }
    }

    @Test
    fun `syllables without a space stay one word`() {
        assertEquals(
            listOf("Hello ", "you"),
            wordsOf("""<span begin="1.0" end="1.5">Hel</span><span begin="1.5" end="2.0">lo </span><span begin="2.0" end="3.0">you</span>"""),
        )
    }
}
