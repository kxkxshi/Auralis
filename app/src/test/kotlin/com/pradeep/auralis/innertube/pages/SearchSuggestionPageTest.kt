package com.pradeep.auralis.innertube.pages

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSuggestionPageTest {
    private fun suggestion(text: String, kind: String = "searchSuggestionRenderer") =
        """{"$kind":{"suggestion":{"runs":[{"text":"${text.take(1)}","bold":true},{"text":"${text.drop(1)}"}]}}}"""

    private fun song(title: String) =
        """{"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"$title"},"thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://example.com/a.jpg"}]}}},"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$title"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"},{"text":" • "},{"text":"Arijit Singh"}]}}}]}}"""

    private fun section(vararg contents: String) =
        """{"searchSuggestionsSectionRenderer":{"contents":[${contents.joinToString(",")}]}}"""

    private fun read(vararg sections: String) =
        SearchSuggestionPage.fromResponse(Json.parseToJsonElement("""{"contents":[${sections.joinToString(",")}]}""").jsonObject)

    @Test
    fun sections_areReadInAnyOrder() {
        val result = read(section(song("Kesariya")), section(suggestion("kesariya"), suggestion("kesha", "historySuggestionRenderer")))

        assertEquals(listOf("kesariya", "kesha"), result.queries)
        assertEquals(listOf("Kesariya"), result.recommendedItems.map { it.title })
    }

    @Test
    fun unreadableParts_dontHideTheRest() {
        val result =
            read(
                """{"somethingNew":{}}""",
                section(
                    suggestion("kesariya"),
                    """{"searchSuggestionRenderer":{}}""",
                    """{"musicResponsiveListItemRenderer":{"flexColumns":5}}""",
                    song("Kesariya"),
                ),
            )

        assertEquals(listOf("kesariya"), result.queries)
        assertEquals(1, result.recommendedItems.size)
    }

    @Test
    fun suggestionsInOneShelf_areRead() {
        // The layout YouTube Music sometimes sends, seen for "kall" in December 2026
        val shelf = listOf(suggestion("kallo"), suggestion("kalli"), song("Kallo")).joinToString(",")
        val answer = """{"contents":{"sectionListRenderer":{"contents":[{"musicShelfRenderer":{"contents":[$shelf]}}]}}}"""

        val result = SearchSuggestionPage.fromResponse(Json.parseToJsonElement(answer).jsonObject)

        assertEquals(listOf("kallo", "kalli"), result.queries)
        assertEquals(listOf("Kallo"), result.recommendedItems.map { it.title })
    }

    @Test
    fun answerWithoutSuggestions_isEmpty() {
        assertTrue(read().isEmpty)
        assertTrue(SearchSuggestionPage.fromResponse(Json.parseToJsonElement("{}").jsonObject).isEmpty)
    }
}
