package com.bookgoblin

import org.junit.Test
import org.junit.Assert.*

class HoardRegressionTest {
    private fun book(cents: Long = -1, formats: Set<String> = emptySet()) =
        Book(title = "The Hobbit", author = "Tolkien", type = "Book", status = "Finished",
            progress = 0, total = 0, notes = "", genre = "Fantasy", ownedFormats = formats, appraisalCents = cents)

    @Test fun exactPrices() {
        assertEquals(1999L, appraisalPrice("19,99"))
        assertEquals(-1L, appraisalPrice(""))
        assertNull(appraisalPrice("1.001"))
        assertNull(appraisalPrice("-1"))
    }

    @Test fun isbnValidation() {
        assertEquals("9780306406157", HoardPriceLookup.isbn("0-306-40615-2"))
        assertNull(HoardPriceLookup.isbn("9780306406158"))
    }

    @Test fun largeHoardTotals() {
        val books = List(10000) { book(100_000_000L) }
        val sums = hoardPrefix(books)
        assertEquals(0L, sums[0])
        assertEquals(1_000_000_000_000L, sums.last())
        assertEquals(books.sumOf { it.appraisalCents }, sums.last())
    }

    @Test fun filters() {
        val b = book(formats = setOf("Paperback"))
        assertTrue(hoardMatches(b, "tolkien", "Physical"))
        assertTrue(hoardMatches(b, "fantasy", "All"))
        assertFalse(hoardMatches(b, "", "Digital"))
    }

    @Test fun manualPriceRoundTrip() {
        val b = book(1299)
        assertEquals(1299L, Book.read(b.json()).appraisalCents)
        assertEquals(-1L, Book.read(b.json().apply { remove("appraisalCents") }).appraisalCents)
    }
}
