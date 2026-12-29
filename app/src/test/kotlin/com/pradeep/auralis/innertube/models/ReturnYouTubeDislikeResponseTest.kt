package com.pradeep.auralis.innertube.models

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ReturnYouTubeDislikeResponseTest {
    @Test
    fun `videos with more than two billion views are read`() {
        val response = Json.decodeFromString<ReturnYouTubeDislikeResponse>(
            """{"id":"kJQP7kiw5Fk","likes":54000000,"dislikes":4000000,"rating":4.7,"viewCount":8700000000,"deleted":false}""",
        )

        assertEquals(8_700_000_000, response.viewCount)
        assertEquals(54_000_000, response.likes)
    }
}
