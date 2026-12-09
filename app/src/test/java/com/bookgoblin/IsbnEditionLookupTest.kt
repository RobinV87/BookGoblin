package com.bookgoblin

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class IsbnEditionLookupTest {
    private val dutchTitle = "Harry Potter en de steen der wijzen"
    private val isbn13 = "9789076174105"
    private val work = "/works/OL82563W"
    private fun book(title: String = dutchTitle, language: String = "dut", key: String = work) =
        Book(title = title, author = "J. K. Rowling", type = "Book", status = "Reading",
            progress = 12, total = 100, notes = "Keep this", language = language,
            workKey = key, ownedFormats = setOf("Paperback"))

    private fun edition(title: String, language: String, isbn: String, format: String = "Paperback") =
        JSONObject().put("title", title).put("key", "/books/OL27096266M")
            .put("languages", JSONArray().put(JSONObject().put("key", "/languages/" + language)))
            .put("physical_format", format).put("isbn_13", JSONArray().put(isbn))
            .put("publishers", JSONArray().put("De Harmonie"))

    @Test fun followsSelectedWorkAndRetainsDutchEditionSuffix() {
        val calls = mutableListOf<String>()
        val result = metadataDebug(book(), fetch = { request ->
            calls += request
            if (request.contains("offset=0")) JSONObject().put("size", 101).put("entries", JSONArray().apply {
                repeat(100) { put(edition("Harry Potter and the Philosopher's Stone", "eng", "9780747532699")) }
            }) else JSONObject().put("size", 101).put("entries", JSONArray().put(edition(dutchTitle + " (Dutch Edition)", "dut", isbn13)))
        }, byIsbn = { fail("Unexpected known ISBN lookup"); null })
        assertEquals(2, calls.size)
        assertTrue(calls.all { it.contains(work + "/editions.json") })
        assertEquals(isbn13, result.candidates.single().isbn)
        assertEquals("Paperback", result.candidates.single().editionFormat)
    }

    @Test fun titleFallbackAcceptsEditionSuffixButNotUnrelatedTitles() {
        val rows = JSONObject().put("entries", JSONArray()
            .put(edition(dutchTitle + " (Dutch Edition)", "dut", isbn13))
            .put(edition("Harry Potter en de geheime kamer", "dut", "9780747532699")))
        val result = metadataDebug(book(key = ""), fetch = { url ->
            if (url.contains("/search.json")) JSONObject().put("docs", JSONArray().put(JSONObject()
                .put("key", work).put("title", dutchTitle)
                .put("author_name", JSONArray().put("J.K. Rowling"))))
            else rows
        })
        assertEquals(listOf(isbn13), result.candidates.map { it.isbn })
    }

    @Test fun acceptsTranslationOnlyForKnownWorkAndSpecifiedLanguage() {
        val rows = JSONObject().put("entries", JSONArray().put(edition(dutchTitle, "dut", isbn13)))
        val base = BookResult("Harry Potter and the Philosopher's Stone", "J. K. Rowling", null, null, null, "", work)
        val target = book(title = base.title)
        assertEquals(isbn13, parseIsbnEditions(rows, base, target, true).single().isbn)
        assertTrue(parseIsbnEditions(rows, base, target, false).isEmpty())
        assertTrue(parseIsbnEditions(rows, base, target.copy(language = "eng"), true).isEmpty())
    }

    @Test fun formatAffectsSuggestionsAndOnlyConfirmedIsbnsArePriceEligible() {
        val rows = JSONObject().put("entries", JSONArray()
            .put(edition(dutchTitle, "dut", "9780747532699", "Hardcover"))
            .put(edition(dutchTitle, "dut", isbn13)))
        val base = BookResult(dutchTitle, "J. K. Rowling", null, null, null, "", work)
        val candidates = parseIsbnEditions(rows, base, book(), true)
        assertEquals(isbn13, bestEditionSuggestion(book(), candidates)?.isbn)
        assertNull(bestEditionSuggestion(book().copy(language = "eng"), candidates))
        val suggested = book().copy(isbn = isbn13, editionSuggested = true)
        val restored = Book.read(JSONObject(suggested.json().toString()))
        assertEquals(suggested, restored)
        assertFalse(PhysicalHoardPricing.eligible(restored))
        assertTrue(PhysicalHoardPricing.eligible(restored.copy(editionSuggested = false)))
        assertFalse(HoardPriceLookup.eligible(restored.copy(ownedFormats = setOf("EPUB"))))
        assertTrue(HoardPriceLookup.eligible(restored.copy(ownedFormats = setOf("EPUB"), editionSuggested = false)))
    }
}
