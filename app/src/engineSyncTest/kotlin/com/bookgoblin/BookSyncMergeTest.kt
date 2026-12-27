package com.bookgoblin

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BookSyncMergeTest {
    private val book = Book(id = "a", title = "The book", author = "Author", type = "Book",
        status = "Reading", progress = 42, total = 100, notes = "local")
    private fun preview(vararg books: Book, covers: Map<Int, ByteArray> = emptyMap()) =
        Preview(JSONArray(BookCodec.encode(books.toList())), covers)

    @Test fun cleanRecoveryAndAdditiveMergeRetainLocalRecords() {
        val another = book.copy(id = "b", title = "Another")
        assertEquals(listOf(0, 1), BookSyncMerge.additions(preview(), preview(book, another)))
        assertEquals(listOf(1), BookSyncMerge.additions(preview(book), preview(book, another)))
        assertEquals(emptyList<Int>(), BookSyncMerge.additions(preview(book, another), preview(book)))
    }

    @Test fun conflictingReadingHistoryOrNotesNeverSilentlyOverwrite() {
        assertThrows(IllegalArgumentException::class.java) {
            BookSyncMerge.additions(preview(book), preview(book.copy(notes = "remote")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BookSyncMerge.additions(preview(book), preview(book.copy(progress = 51)))
        }
    }

    @Test fun sameCoverBytesArePortableAndDifferentCoversConflict() {
        val local = preview(book, covers = mapOf(0 to byteArrayOf(1, 2)))
        assertTrue(BookSyncMerge.additions(local, preview(book, covers = mapOf(0 to byteArrayOf(1, 2)))).isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            BookSyncMerge.additions(local, preview(book, covers = mapOf(0 to byteArrayOf(3))))
        }
    }

    @Test fun missingSettingsRestoreAndLocalGoalsWin() {
        val remote = JSONObject().put("favoriteAuthors", JSONArray(listOf("B")))
            .put("analyticsPageGoal", 20).put("analyticsMinuteGoal", 30)
        val merged = BookSyncMerge.settings(mapOf("favoriteAuthors" to setOf("A"), "analyticsPageGoal" to 55), remote)!!
        assertEquals(listOf("A", "B"), (0 until 2).map { merged.getJSONArray("favoriteAuthors").getString(it) })
        assertEquals(55, merged.getInt("analyticsPageGoal"))
        assertEquals(30, merged.getInt("analyticsMinuteGoal"))
    }

    @Test fun scriptoriumAndManualCodexArePreservedOrConflictWithoutOverwrite() {
        val journal = listOf(JournalNote(body = "Personal observation", spoiler = true))
        val raw = BookWorld.put(book, emptyList(), false, kind = com.goblinengine.journal.JournalRules.ENTITY,
            text = "Known character", label = "Character")
        val authored = book.copy(journal = journal, codex = raw)
        assertEquals(authored, BookCodec.decode(BookCodec.encode(listOf(authored))).single())
        assertEquals(listOf(0), BookSyncMerge.additions(preview(), preview(authored)))
        assertTrue(BookSyncMerge.additions(preview(authored), preview(authored)).isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            BookSyncMerge.additions(preview(authored), preview(authored.copy(journal = emptyList())))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BookSyncMerge.additions(preview(authored), preview(authored.copy(codex = "")))
        }
    }
}
