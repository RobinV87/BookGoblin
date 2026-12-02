package com.bookgoblin

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AnalyticsEngineTest {
    private val today = LocalDate.parse("2026-12-02")
    private fun book() = Book(id = "one", title = "Example", author = "Author, author",
        type = "Book", status = "Finished", progress = 100, total = 100, notes = "",
        genre = "Fantasy, fantasy", rating = 5, year = 1987, ownedFormats = setOf("EPUB", "Paperback"),
        history = listOf(ReadingEntry("2026-12-02", 20, "pages"),
            ReadingEntry("2026-12-02", 10, "pages"), ReadingEntry("2026-12-01", 60, "minutes"),
            ReadingEntry("2026-11-01", 40, "pages"), ReadingEntry("2026-12-03", 99, "pages"),
            ReadingEntry("bad", 10, "pages"), ReadingEntry("2026-12-02", -1, "pages")))

    @Test fun periodsAndUnitsStaySeparate() {
        val books = listOf(book())
        val week = AnalyticsEngine.snapshot(books, emptyList(), today, "7 days", "pages")
        assertEquals(30L, week.pages)
        assertEquals(60L, week.minutes)
        assertEquals(2, week.active)
        assertEquals(7, week.daily.size)
        assertEquals(30L, week.daily.last())
        assertEquals(30L, week.todayPages)
        assertEquals(100L, week.loggedPages)
        assertEquals(2, week.streaks.current)
        val all = AnalyticsEngine.snapshot(books, emptyList(), today, "All time", "minutes")
        assertEquals(70L, all.pages)
        assertEquals(60L, all.daily[28])
        assertEquals(30, all.chartDays)
    }

    @Test fun collectionBreakdownsAndWishlist() {
        val b = book()
        val stats = AnalyticsEngine.snapshot(listOf(b), listOf(b.copy(id = "wish", wanted = true, priceCents = 1299), b.copy(id = "unknown", wanted = true)), today, "30 days", "pages")
        assertEquals(1, stats.finished)
        assertEquals(1, stats.genres.single().value)
        assertEquals(1, stats.authors.single().value)
        assertEquals(1, stats.formatCounts["EPUB"])
        assertEquals(1, stats.ratingCounts[5])
        assertEquals(1, stats.decades[1980])
        assertEquals(1299L, stats.wishlistCents)
        assertEquals(1, stats.unpriced)
    }

    @Test fun emptyLibraryIsSafe() {
        val stats = AnalyticsEngine.snapshot(emptyList(), emptyList(), today, "All time", "pages")
        assertEquals(0L, stats.pages)
        assertEquals(0, stats.active)
        assertTrue(stats.daily.all { it == 0L })
        assertTrue(stats.recent.isEmpty())
        assertEquals(AnalyticsEngine.Streaks(0, 0), stats.streaks)
    }
}
