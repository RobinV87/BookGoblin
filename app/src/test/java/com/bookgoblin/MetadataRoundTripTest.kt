package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test

class MetadataRoundTripTest {
    @Test fun metadataSurvivesBookJson() {
        val book = Book(title="The Hobbit", author="J. R. R. Tolkien", type="Book", status="Finished", progress=300, total=300, notes="Keep", isbn="9780261102217", language="eng", publisher="HarperCollins", editionKey="/books/OL1M", ownedFormats=setOf("Paperback"), appraisalCents=1299)
        assertEquals(book, Book.read(book.json()))
    }
    @Test fun repairPreservesExistingFields() {
        val book = Book(title="The Hobbit", author="J. R. R. Tolkien", type="Book", status="Finished", progress=300, total=300, notes="Keep", appraisalCents=1299)
        val result = BookResult(book.title, book.author, null, null, null, "", null, isbn="9780261102217")
        assertEquals(book.copy(isbn="9780261102217"), applyMetadata(book,result))
    }
}
