package com.bookgoblin

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class EditionMetadataTest {
    @Test fun legacyBooksHaveUnknownLanguage() {
        val book = Book.read(JSONObject().put("id", "legacy").put("title", "Example"))
        assertEquals("", book.language)
        assertEquals("", book.editionKey)
    }
    @Test fun editionMetadataSurvivesSerialization() {
        val book = Book(id = "nl", title = "De Hongerspelen", author = "Suzanne Collins",
            type = "Book", status = "Want to read", progress = 0, total = 0, notes = "",
            language = "dut", publisher = "Example", editionKey = "/books/OL1M",
            originalTitle = "The Hunger Games", translator = "Example Translator")
        assertEquals(book, BookCodec.decode(BookCodec.encode(listOf(book))).single())
    }
}
