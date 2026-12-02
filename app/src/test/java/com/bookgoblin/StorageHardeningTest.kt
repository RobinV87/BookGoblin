package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test

class StorageHardeningTest {
    private fun book(title: String = "Dune") = Book(title = title, author = "Frank Herbert", type = "Book", status = "Reading", progress = 12, total = 400, notes = "Line 1\nLine 2")
    @Test fun csvEscapesQuotesAndNewlines() {
        val b = book("A \"quoted\", title")
        val rows = LibraryCsv.rows(LibraryExport.csv(listOf(b)))
        assertEquals(2, rows.size)
        assertEquals(b.title, rows[1][0])
        assertEquals(b.notes, rows[1].last())
        assertEquals(rows[0].size, rows[1].size)
    }
    @Test fun csvNeutralizesFormula() {
        assertEquals("'=1+1", LibraryCsv.rows(LibraryExport.csv(listOf(book("=1+1"))))[1][0])
    }
    @Test(expected = IllegalArgumentException::class) fun duplicateIdentityRejected() {
        val b = book()
        BookCodec.validate(listOf(b,b))
    }
    @Test fun largeLibraryRoundTrip() {
        val books = List(1000) { book("Book $it") }
        assertEquals(books, BookCodec.decode(BookCodec.encode(books)))
        assertEquals(1001, LibraryCsv.rows(LibraryExport.csv(books)).size)
    }
}
