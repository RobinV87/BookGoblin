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

    @Test fun previewRequiresExactLinkNonceProtocolAndTrustedReader() {
        val id = "a".repeat(64)
        val nonce = "e6884348-54c5-45d7-b5f1-d8258fbcc900"
        val other = "b".repeat(64)
        assertTrue(validPreviewResponse(true, id, id, nonce, 1, id, nonce))
        assertFalse(validPreviewResponse(false, id, id, nonce, 1, id, nonce))
        assertFalse(validPreviewResponse(true, other, id, nonce, 1, id, nonce))
        assertFalse(validPreviewResponse(true, null, id, nonce, 1, id, nonce))
        assertFalse(validPreviewResponse(true, id, id, nonce, 1, other, nonce))
        assertFalse(validPreviewResponse(true, id, id, nonce, 1, id, "wrong"))
        assertFalse(validPreviewResponse(true, id, id, nonce, 2, id, nonce))
    }
}
