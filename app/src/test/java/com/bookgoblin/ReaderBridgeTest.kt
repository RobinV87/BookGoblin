package com.bookgoblin

import org.junit.Test
import org.junit.Assert.*

class ReaderBridgeTest {
    @Test fun hashesExactBytes() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", ReaderBridge.fileId("abc".byteInputStream()))
    }
    @Test fun rejectsInvalidIds() {
        assertFalse(ReaderBridge.validId("../book.epub"))
        assertTrue(ReaderBridge.validId("a".repeat(64)))
        assertFalse(ReaderBridge.validId("A".repeat(64)))
    }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyFile() { ReaderBridge.fileId(byteArrayOf().inputStream()) }
}
