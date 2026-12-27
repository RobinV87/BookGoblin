package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LibraryDesignTest {
    private val today = LocalDate.of(2026, 12, 27)
    private fun book(title: String, status: String = "Reading", type: String = "Book", progress: Int = 0, total: Int = 0, history: List<ReadingEntry> = emptyList(), wanted: Boolean = false) =
        Book(title = title, author = "Author", type = type, status = status, progress = progress, total = total, notes = "", history = history, wanted = wanted)

    @Test fun dailyTotalsUseRecordedHistoryAndKeepUnitsSeparate() {
        val books = listOf(
            book("Novel", progress = 200, total = 400, history = listOf(ReadingEntry(today.toString(), 22, "pages"), ReadingEntry(today.minusDays(1).toString(), 15, "pages"))),
            book("Audio", type = "Audiobook", history = listOf(ReadingEntry(today.toString(), 35, "minutes"))),
            book("Finished", status = "Finished", progress = 400),
            book("Wishlist", history = listOf(ReadingEntry(today.toString(), 999, "pages")), wanted = true)
        )
        assertEquals(LibraryDay(22L, 35L, 1, 2), libraryDay(books, today))
    }

    @Test fun currentShelfOrdersRecentActivityAndExcludesOtherStatuses() {
        val older = book("Older", history = listOf(ReadingEntry(today.minusDays(2).toString(), 20, "pages")))
        val recent = book("Recent", history = listOf(ReadingEntry(today.toString(), 4, "pages")))
        val noHistory = book("No history")
        val finished = book("Finished", status = "Finished", history = listOf(ReadingEntry(today.toString(), 3, "pages")))
        assertEquals(listOf(recent, older, noHistory), currentShelf(listOf(recent, older, noHistory, finished, book("Wanted", wanted = true))))
    }

    @Test fun unknownLengthAndAudioProgressAreLabeledAccurately() {
        assertEquals("25 pages logged", bookProgressLabel(book("Unknown", progress = 25)))
        assertEquals("20 / 120 min", bookProgressLabel(book("Audio", type = "Audiobook", progress = 20, total = 120)))
        assertEquals(LibraryDay(0L, 0L, 0, 0), libraryDay(emptyList(), today))
    }
}
