package com.bookgoblin

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LinkedCodexPreviewTest {
    private val raw = """{"version":1,"entries":[{"id":"ignored","name":"Character","category":"Character"}],"notes":[{"owner":"Character","kind":"note","label":"","text":"Known fact"}],"links":[{"source":"Character","target":"Place","label":"visits","text":""}]}"""
    @Test fun decodesPresentationOnly() {
        val preview = LinkedCodexPreview.decode(raw)
        assertEquals("Character", preview.entries.single().heading)
        assertEquals("Known fact", preview.notes.single().detail)
        assertEquals("Character → Place", preview.links.single().heading)
    }
    @Test fun decodesOptionalScopedSuggestionsWithoutChangingOldFormat() {
        val old = LinkedCodexPreview.decode(raw)
        assertTrue(old.suggestions.isEmpty())
        assertFalse(old.truncated)
        val root = JSONObject(raw).put("scope", "Chapter 2").put("truncated", true)
            .put("suggestions", org.json.JSONArray().put(JSONObject().put("name", "Alice")
                .put("category", "Character").put("detail", "2 mentions")))
        val preview = LinkedCodexPreview.decode(root.toString())
        assertEquals("Chapter 2", preview.scope)
        assertTrue(preview.truncated)
        assertEquals("Alice", preview.suggestions.single().heading)
        assertEquals("Character", preview.entries.single().heading)
    }
    @Test fun rejectsUnsupportedVersionAndOversizedPayload() {
        assertThrows(IllegalArgumentException::class.java) {
            LinkedCodexPreview.decode(JSONObject(raw).put("version", 2).toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            LinkedCodexPreview.decode("x".repeat(192 * 1024 + 1))
        }
    }
    @Test fun rejectsNonStringPresentationFields() {
        val broken = JSONObject(raw)
        broken.getJSONArray("notes").getJSONObject(0).put("text", 42)
        assertThrows(IllegalStateException::class.java) { LinkedCodexPreview.decode(broken.toString()) }
    }
}
