package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject

class BookLookupTest {
    @Test fun extractsGenresAndWorkWithoutTreatingSubjectsAsSeries() {
        val doc = JSONObject().put("title", "Example").put("key", "/works/OL123W").put("subject", JSONArray().put("Dragons").put("Fantasy").put("Fiction").put("Science fiction"))
        val result = parseSearchResults(JSONObject().put("docs", JSONArray().put(doc))).single()
        assertEquals("Fantasy, Science fiction", result.genres)
        assertEquals("/works/OL123W", result.workKey)
    }
    @Test fun readsNumberedSeries() { assertEquals(SeriesInfo("The Lord of the Rings", 1), parseSeries("His The Lord of the Rings -- v. 1")) }
    @Test fun doesNotGuessConflictingOrOtherEditionNumbers() {
        fun edition(title: String, series: String) = JSONObject().put("title", title).put("series", JSONArray().put(series))
        val entries = JSONArray().put(edition("Other language", "Wrong -- 3")).put(edition("Example", "Series -- 1")).put(edition("Example", "Series -- 2"))
        assertEquals(SeriesInfo("Series", null), parseEditionSeries(JSONObject().put("entries", entries), "Example"))
    }
    @Test fun noSeriesStaysEmpty() { assertNull(parseEditionSeries(JSONObject().put("entries", JSONArray().put(JSONObject().put("title", "Example"))), "Example")) }
}
