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
    @Test fun coverSharingIsRestrictedToBoundedFilesInArtworkDirectory() {
        val root = java.nio.file.Files.createTempDirectory("catalogue-cover").toFile()
        try {
            val covers = java.io.File(root, "covers").apply { mkdir() }
            val image = java.io.File(covers, "cover.jpg").apply { writeBytes(byteArrayOf(1, 2)) }
            val privateFile = java.io.File(root, "private.txt").apply { writeText("private") }
            val empty = java.io.File(covers, "empty.jpg").apply { createNewFile() }
            val oversized = java.io.File(covers, "large.jpg")
            java.io.RandomAccessFile(oversized, "rw").use { it.setLength(CatalogueWire.MAX_COVER_BYTES + 1) }
            assertEquals(image.canonicalFile, shareableCatalogueCover(covers, image))
            assertNull(shareableCatalogueCover(covers, privateFile))
            assertNull(shareableCatalogueCover(covers, empty))
            assertNull(shareableCatalogueCover(covers, oversized))
        } finally { root.deleteRecursively() }
    }
}
