package com.bookgoblin

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryMigrationTest {
    @Test fun migrationPreservesDataAndNeverResurrectsDeletedBooks() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, BookDatabase::class.java).build()
        try {
            val dao = db.library()
            val book = Book(id = "one", title = "Example", author = "Author", type = "Book",
                status = "Reading", progress = 10, total = 100, notes = "legacy",
                cover = "/local/cover", ownedFormats = setOf("EPUB", "Paperback"),
                history = listOf(ReadingEntry("2026-01-01", 10, "pages")),
                journal = listOf(JournalNote(id = "note", body = "**Markdown**")))
            val books = listOf(book, book.copy(id = "two", wanted = true))
            val raw = BookCodec.encode(books)
            dao.initialize(raw)
            assertEquals(books, dao.load())
            try {
                dao.replace(listOf(book, book))
                fail("Duplicate IDs must fail")
            } catch (_: IllegalArgumentException) {}
            assertEquals(books, dao.load())
            dao.replace(emptyList())
            dao.initialize(raw)
            assertTrue(dao.load().isEmpty())
        } finally { db.close() }
    }

    @Test fun invalidLegacyDataDoesNotMarkMigrationComplete() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, BookDatabase::class.java).build()
        try {
            val dao = db.library()
            try { dao.initialize("not JSON"); fail("Expected invalid JSON") }
            catch (_: org.json.JSONException) {}
            assertNull(dao.state())
            dao.initialize("[]")
            assertNotNull(dao.state())
        } finally { db.close() }
    }
}
