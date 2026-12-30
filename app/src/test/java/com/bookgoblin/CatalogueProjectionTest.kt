package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test

class CatalogueProjectionTest {
    @Test fun onlyExplicitMetadataIsShared() {
        val book = Book(id = "record", title = "Story", author = "Author", type = "Book",
            status = "Want to read", progress = 0, total = 0, notes = "PRIVATE", genre = "Fantasy",
            ownedFormats = setOf("Paperback"), favorite = true)
        val row = CatalogueProjection.row(book, "a".repeat(64))!!
        assertEquals(CatalogueWire.columns.size, row.size)
        assertEquals("a".repeat(64), row[6])
        assertEquals(1, row[10])
        assertFalse(row.joinToString().contains("PRIVATE"))
        assertEquals("", CatalogueProjection.row(book, "../bad")!![6])
    }
    @Test fun invalidIdsAreRejected() {
        val book = Book(id = "", title = "Story", author = "", type = "Book", status = "Want to read",
            progress = 0, total = 0, notes = "")
        assertNull(CatalogueProjection.row(book, null))
    }
}
