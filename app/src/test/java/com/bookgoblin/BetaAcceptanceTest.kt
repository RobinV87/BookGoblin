package com.bookgoblin

import com.goblinengine.journal.JournalRules
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BetaAcceptanceTest {
    private fun book(index: Int): Book = Book(
        id = "fixture-$index", title = "Fixture title $index", author = "Author ${index % 25}",
        type = if (index % 2 == 0) "Book" else "Audiobook", status = "Reading",
        progress = 37, total = 200, notes = "Original note $index", favorite = index % 3 == 0,
        wanted = index % 5 == 0, ownedFormats = setOf(if (index % 2 == 0) "Paperback" else "Audiobook"),
        journal = listOf(JournalNote(id = "note-$index", title = "My note", body = "Original journal $index", spoiler = true, updated = 123456)),
        history = listOf(ReadingEntry("2026-12-27", 37, if (index % 2 == 0) "pages" else "minutes"))
    )

    private fun archive(books: List<Book>): ByteArray = JSONObject()
        .put("format", "BookGoblin backup").put("version", 2)
        .put("books", JSONArray(BookCodec.encode(books)))
        .put("settings", JSONObject().put("favoriteAuthors", JSONArray().put("Favorite"))
            .put("analyticsPageGoal", 42).put("analyticsMinuteGoal", 30))
        .toString().toByteArray(Charsets.UTF_8)

    @Test fun largeLibraryPortableRoundTripRetainsIdentityAndRecords() {
        val books = List(1000, ::book)
        val start = System.nanoTime()
        val decoded = parseBackupBytes(archive(books))
        assertEquals(books, BookCodec.decode(decoded.books.toString()))
        assertEquals(42, decoded.settings!!.getInt("analyticsPageGoal"))
        assertEquals(30, decoded.settings!!.getInt("analyticsMinuteGoal"))
        println("1000-record portable roundtrip: ${(System.nanoTime() - start) / 1_000_000} ms (JVM, not device benchmark)")
    }

    @Test fun portableArchivePreservesManualCodexAndItsHiddenBoundary() {
        val original = book(2)
        val codex = BookWorld.put(original, emptyList(), true, kind = JournalRules.ENTITY,
            text = "Hidden fixture", label = "Character")
        val authored = original.copy(codex = codex)
        val restored = BookCodec.decode(parseBackupBytes(archive(listOf(authored))).books.toString()).single()
        assertEquals(authored, restored)
        val rows = BookWorld.decode(restored.id, restored.codex)
        assertTrue(BookWorld.visible(restored.copy(progress = restored.total), rows, false).isEmpty())
        assertEquals("Hidden fixture", BookWorld.visible(restored, rows, true).single().entityName)
    }

    @Test fun refusesCodexFromUnrelatedBookDuringBackupPreflight() {
        val original = book(2)
        val codex = BookWorld.put(original, emptyList(), false, kind = JournalRules.ENTITY,
            text = "Known fixture", label = "Character")
        val unrelated = book(4).copy(codex = codex)
        assertThrows(IllegalArgumentException::class.java) {
            parseBackupBytes(archive(listOf(unrelated)))
        }
    }
}
