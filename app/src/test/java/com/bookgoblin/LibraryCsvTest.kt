package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test

class LibraryCsvTest {
    @Test fun goodreadsImport() {
        val csv = "Title,Author,Exclusive Shelf,My Rating,Number of Pages,ISBN13,My Review\r\n" +
            "Dune,Frank Herbert,read,5,412,9780441172719,\"Great,\n\" \"book\"\"\r\n"
        val fixed = csv.replace("\"Great,\n\" \"book\"\"", "\"Great,\n\"\"book\"\"\"")
        val plan = LibraryCsv.preview(fixed, emptyList())
        assertEquals(1, plan.books.size)
        assertEquals("Finished", plan.books.first().status)
        assertEquals(412, plan.books.first().progress)
        assertEquals(1, LibraryCsv.preview(fixed, plan.books).duplicates)
    }
    @Test fun storygraphImport() {
        val csv = "Title,Authors,Read Status,Star Rating,Format,Owned?,Dates Read,Tags\nDune,Frank Herbert,did-not-finish,3.75,hardcover,true,2024/01/01,SF"
        val b = LibraryCsv.preview(csv, emptyList()).books.single()
        assertEquals("On hold", b.status)
        assertEquals(4, b.rating)
        assertEquals(setOf("Hardcover"), b.ownedFormats)
        assertTrue(b.notes.contains("3.75"))
        assertTrue(b.history.isEmpty())
    }
    @Test fun duplicatesAndBadRows() {
        val csv = "Title,Author,Exclusive Shelf\nDune,Frank Herbert,read\n dune ,FRANK HERBERT,to-read\nBroken\n,Author,read"
        val p = LibraryCsv.preview(csv, emptyList())
        assertEquals(1, p.books.size)
        assertEquals(1, p.duplicates)
        assertEquals(2, p.invalid)
    }
    @Test(expected = IllegalArgumentException::class) fun malformedQuotes() {
        LibraryCsv.rows("Title,Author\n\"Unclosed")
    }
    @Test(expected = IllegalArgumentException::class) fun unknownFormat() {
        LibraryCsv.preview("Name,Value\na,b", emptyList())
    }
}
