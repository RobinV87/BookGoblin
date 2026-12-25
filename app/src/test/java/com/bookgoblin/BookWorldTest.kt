package com.bookgoblin

import com.goblinengine.journal.JournalRules as J
import org.junit.Assert.*
import org.junit.Test

class BookWorldTest {
    private val book = Book(title = "Test story", author = "Author", type = "Book", status = "Reading",
        progress = 20, total = 100, notes = "Original note", isbn = "9780000000000")
    private fun rows(raw: String) = BookWorld.decode(book.id, raw)

    @Test fun physicalCodexPersistsWithBookWithoutChangingExistingJournal() {
        val raw = BookWorld.put(book, emptyList(), false, kind = J.ENTITY, text = "Mara", label = "Character")
        val entity = rows(raw).single()
        val withNote = BookWorld.put(book, rows(raw), false, owner = entity.id, kind = J.ATTRIBUTE,
            text = "Archivist", label = "Occupation")
        val updated = book.copy(codex = withNote, journal = listOf(JournalNote(body = "Scriptorium stays separate")))
        assertEquals(updated, BookCodec.decode(BookCodec.encode(listOf(updated))).single())
        assertEquals(updated, Book.read(updated.json()))
        assertEquals(2, BookWorld.visible(book, rows(withNote), false).size)
        assertTrue(BookWorld.visible(book.copy(progress = 19), rows(withNote), false).isEmpty())
        assertTrue(BookWorld.visible(book.copy(total = 200), rows(withNote), false).isEmpty())
        assertThrows(IllegalArgumentException::class.java) { BookWorld.decode("different-book", withNote) }
        assertEquals("", Book.read(book.json()).codex)
    }

    @Test fun linksRequireBothVisibleEndpointsAndRenamesAdvanceBoundary() {
        val a = rows(BookWorld.put(book, emptyList(), false, kind = J.ENTITY, text = "Mara", label = "Character"))
        val later = book.copy(progress = 30)
        val both = rows(BookWorld.put(later, a, false, kind = J.ENTITY, text = "City", label = "Location"))
        val linked = rows(BookWorld.put(later, both, false, owner = a.single().id, kind = J.RELATIONSHIP,
            text = "My observation", label = "visits", target = both.last().id))
        assertEquals(1, BookWorld.visible(book, linked, false).size)
        assertEquals(3, BookWorld.visible(later, linked, false).size)
        val renamed = rows(BookWorld.put(book.copy(progress = 40), linked, false, existing = both.last(),
            kind = J.ENTITY, text = "New city", label = "Location"))
        assertEquals(1, BookWorld.visible(later, renamed, false).size)
        assertEquals(both.last().id, renamed.last().id)
        assertThrows(IllegalArgumentException::class.java) {
            BookWorld.put(book, linked, false, owner = a.single().id, kind = J.RELATIONSHIP, text = "", label = "visits", target = both.last().id)
        }
    }

    @Test fun explicitWholeBookRecordsAreNeverAutomaticallyRevealed() {
        val raw = BookWorld.put(book, emptyList(), true, kind = J.ENTITY, text = "Later discovery", label = "Concept")
        assertTrue(BookWorld.visible(book.copy(progress = 100), rows(raw), false).isEmpty())
        assertEquals(1, BookWorld.visible(book, rows(raw), true).size)
    }

    @Test fun deletingRecordWritesTombstoneWithoutRemovingProfile() {
        val a = rows(BookWorld.put(book, emptyList(), false, kind = J.ENTITY, text = "Mara", label = "Character"))
        val withNote = rows(BookWorld.put(book, a, false, owner = a.single().id, kind = J.NOTE, text = "Note"))
        val removed = rows(BookWorld.remove(book, withNote, false, withNote.last()))
        assertEquals(a, BookWorld.visible(book, removed, false))
        assertTrue(removed.last().deleted)
        assertEquals(removed, BookWorld.codec.merge(removed, withNote))
    }
}
