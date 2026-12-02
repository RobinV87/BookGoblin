package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test

class CollectionImportTest {
    @Test fun quotedFieldsAndMultilineReviews() {
        val csv = "Title,Author,My Review\r\n\"A, B\",Writer,\"Line 1\nLine \"\"2\"\"\"\r\n"
        val result = CollectionImport.preview(csv, emptyList())
        assertEquals("A, B", result.books.single().title)
        assertEquals("Line 1\nLine \"2\"", result.books.single().notes)
    }

    @Test fun duplicateRowsAndExistingRecordsAreSkipped() {
        val csv = "Title,Author,ISBN13\nExample,Writer,9780140328721\nOther,Writer,9780140328721\n"
        val first = CollectionImport.preview(csv, emptyList())
        assertEquals(1, first.books.size)
        assertEquals(1, first.duplicates)
        assertEquals(2, CollectionImport.preview(csv, first.books).duplicates)
    }

    @Test fun statusAndDatesDoNotInventActivity() {
        val csv = "Title,Authors,Read Status,Star Rating,Dates Read,Format\nExample,Writer,read,4.5,2026-01-01,audiobook"
        val b = CollectionImport.preview(csv, emptyList()).books.single()
        assertEquals("Finished", b.status)
        assertEquals("Audiobook", b.type)
        assertEquals(0, b.progress)
        assertTrue(b.history.isEmpty())
        assertTrue(b.ownedFormats.isEmpty())
        assertTrue(b.notes.contains("2026-01-01"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedQuotesAreRejected() { CollectionImport.parse("Title,Author\n\"Unclosed,Writer") }
}
