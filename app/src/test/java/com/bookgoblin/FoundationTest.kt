package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FoundationTest {
    @Test fun libraryRoundTripPreservesAllFields() {
        val book = Book(id = "one", title = "Example", author = "Author", type = "Book",
            status = "Reading", progress = 20, total = 100, notes = "legacy",
            cover = "/local/cover", series = "Series", seriesNumber = 2, genre = "Fantasy",
            rating = 4, favorite = true, lists = "Shelf", year = 2020, workKey = "/works/OL1W",
            description = "Description", wanted = true, priority = "High", priceCents = 999,
            purchaseLink = "https://example.com", preferredFormat = "EPUB", coverLocked = true,
            ownedFormats = setOf("EPUB", "Paperback"), isbn = "9780140328721",
            history = listOf(ReadingEntry("2026-01-01", 20, "pages")),
            journal = listOf(JournalNote(id = "note", body = "**Markdown**", pinned = true, spoiler = true, updated = 1)))
        assertEquals(listOf(book), BookCodec.decode(BookCodec.encode(listOf(book))))
    }

    @Test fun legacyDefaultsAndEmptyLibrary() {
        val book = BookCodec.decode("""[{"id":"old","title":"Old book"}]""").single()
        assertEquals("old", book.id)
        assertTrue(book.journal.isEmpty())
        assertFalse(book.wanted)
        assertTrue(BookCodec.decode("[]").isEmpty())
    }

    @Test fun streaksAndInvalidHistory() {
        val today = LocalDate.parse("2026-01-05")
        val book = Book(title = "Example", author = "", type = "Book", status = "Reading",
            progress = 1, total = 10, notes = "", history = listOf(
                ReadingEntry("2026-01-03", 1, "pages"), ReadingEntry("2026-01-04", 2, "pages"),
                ReadingEntry("2026-01-06", 3, "pages"), ReadingEntry("bad", 1, "pages"),
                ReadingEntry("2026-01-05", 0, "pages")))
        val entries = AnalyticsEngine.entries(listOf(book), today)
        assertEquals(2, entries.size)
        assertEquals(AnalyticsEngine.Streaks(2, 2), AnalyticsEngine.streaks(entries.map { it.second }.toSet(), today))
        assertEquals(AnalyticsEngine.Streaks(0, 0), AnalyticsEngine.streaks(emptySet(), today))
    }
}
