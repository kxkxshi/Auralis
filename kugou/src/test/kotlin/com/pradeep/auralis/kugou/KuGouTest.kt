package com.pradeep.auralis.kugou

import com.pradeep.auralis.kugou.KuGou.normalize
import org.junit.Assert.assertEquals
import org.junit.Test

class KuGouTest {
    private fun time(line: Int) = "[%02d:%02d.00]".format(line / 60, line % 60)

    @Test
    fun `credits before and after the lyrics are removed`() {
        val sung = (3..42).map { "${time(it)}Line $it" }
        val text = listOf("[ti:Song]", "${time(0)}Singer: Someone", "${time(1)}Writer：Someone") +
            sung + listOf("${time(50)}", "${time(51)}Guitar: Someone")

        assertEquals((sung + time(50)).joinToString("\n"), text.joinToString("\n").normalize())
    }

    @Test
    fun `a lyric with a colon doesn't cut the song`() {
        val sung = (0..80).map { "${time(it)}Line $it" }.toMutableList()
        sung[40] = "${time(40)}She said: hello"

        assertEquals(sung.joinToString("\n"), sung.joinToString("\n").normalize())
    }
}
