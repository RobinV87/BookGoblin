package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject

class BackupValidationTest {
    private fun book() = JSONObject().put("id", "book-1").put("title", "Example").put("type", "Book").put("status", "Reading").put("progress", 10).put("total", 100).put("history", JSONArray().put(JSONObject().put("date", "2026-12-01").put("amount", 10).put("unit", "pages")))
    private fun backup(books: JSONArray, version: Int = 1) = JSONObject().put("format", "BookGoblin backup").put("version", version).put("books", books).toString().toByteArray()
    private fun rejected(data: ByteArray) { try { parseBackupBytes(data); fail("Expected backup to be rejected") } catch (_: IllegalArgumentException) {} }
    @Test fun acceptsValidBookAndHistory() { val result = parseBackupBytes(backup(JSONArray().put(book()))); assertEquals(1, result.books.length()); assertEquals(0, result.covers.size) }
    @Test fun rejectsDuplicateIdsAndFutureFormat() { rejected(backup(JSONArray().put(book()).put(book()))); rejected(backup(JSONArray(), 3)) }
    @Test fun rejectsUntrustedCoverPathsAndImpossibleProgress() { rejected(backup(JSONArray().put(book().put("cover", "/etc/passwd")))); rejected(backup(JSONArray().put(book().put("progress", 101)))) }
    @Test fun rejectsInvalidHistoryUnit() { val b = book().put("history", JSONArray().put(JSONObject().put("date", "2026-12-01").put("amount", 1).put("unit", "hours"))); rejected(backup(JSONArray().put(b))) }
    private fun portable(pages: Int = 20): ByteArray = JSONObject()
        .put("format", "BookGoblin backup").put("version", 2)
        .put("books", JSONArray().put(book()))
        .put("settings", JSONObject().put("favoriteAuthors", JSONArray().put("Example Author"))
            .put("analyticsPageGoal", pages).put("analyticsMinuteGoal", 45))
        .toString().toByteArray()

    @Test fun portableArchivePreservesSettingsAndHistory() {
        val result = parseBackupBytes(portable())
        assertEquals("Example Author", result.settings!!.getJSONArray("favoriteAuthors").getString(0))
        assertEquals(45, result.settings!!.getInt("analyticsMinuteGoal"))
        assertEquals(10, BookCodec.decode(result.books.toString()).single().history.single().amount)
    }
    @Test fun legacyArchiveDoesNotOverwriteSettings() {
        assertNull(parseBackupBytes(backup(JSONArray().put(book()))).settings)
    }
    @Test fun rejectsInvalidReadingGoal() { rejected(portable(0)) }
    @Test fun rejectsDuplicateJsonKeysBeforeBackupInterpretation() {
        val raw = String(backup(JSONArray().put(book())), Charsets.UTF_8)
        rejected(raw.replace("\"version\":1", "\"version\":1,\"version\":1").toByteArray())
        rejected((raw + " {}").toByteArray())
    }
    @Test fun rejectsMalformedUtf8AndExcessiveDepth() {
        rejected(byteArrayOf(0xc3.toByte(), 0x28))
        val raw = """{"format":"BookGoblin backup","version":1,"books":[],"extra":""" +
            "[".repeat(70) + "0" + "]".repeat(70) + "}"
        rejected(raw.toByteArray())
    }
    @Test fun permitsExistingLargeEmbeddedCoverStringBudget() {
        val text = "a".repeat(7 * 1024 * 1024)
        val root = BackupParserGuard.parse(JSONObject().put("coverData", text).toString().toByteArray())
        assertEquals(text.length, root.getString("coverData").length)
    }
}
