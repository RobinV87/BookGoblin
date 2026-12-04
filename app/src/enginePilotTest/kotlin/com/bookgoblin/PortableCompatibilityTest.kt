package com.bookgoblin

import com.goblinengine.BackupExporter
import com.goblinengine.BackupSource
import com.goblinengine.Storage
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Base64
import java.util.zip.ZipFile

class PortableCompatibilityTest {
    @get:Rule val temp = TemporaryFolder()
    private fun book(id: String) = JSONObject().put("id", id).put("title", "Example").put("type", "Book").put("status", "Reading").put("progress", 10).put("total", 100)
    private fun payload(version: Int = 2, books: JSONArray = JSONArray().put(book("one"))): ByteArray {
        val root = JSONObject().put("format", "BookGoblin backup").put("version", version).put("books", books)
        if (version == 2) root.put("settings", JSONObject().put("favoriteAuthors", JSONArray().put("Author")).put("analyticsPageGoal", 20).put("analyticsMinuteGoal", 30))
        return root.toString().toByteArray()
    }
    private fun archive(data: ByteArray, schema: Int = 1, app: String = "com.bookgoblin", assets: Map<String, ByteArray> = emptyMap()): ByteArray {
        val dir = temp.newFolder()
        val sources = mutableListOf(BackupSource("data/library.json", File(dir,"library").apply { writeBytes(data) }.toPath()))
        assets.forEach { (name, bytes) -> sources.add(BackupSource("data/assets/$name.blob", File(dir,name).apply { writeBytes(bytes) }.toPath())) }
        val zip = File(dir,"archive.zip")
        BackupExporter.export(app,schema,sources,zip.toPath())
        return zip.readBytes()
    }
    private fun canonical(value: Any?): Any? = when (value) {
        is JSONObject -> value.keys().asSequence().associateWith { canonical(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { canonical(value.get(it)) }
        else -> value
    }
    private fun decode(bytes: ByteArray) = decodePortableArchive(bytes,temp.root)
    private fun reject(bytes: ByteArray) {
        try { decode(bytes); fail("Expected rejection") } catch (_: Exception) {}
    }
    @Test fun legacyJsonAndSchemaOneZip() {
        for (version in 1..2) {
            val raw = payload(version)
            assertArrayEquals(raw,decode(raw))
            assertArrayEquals(raw,decode(archive(raw)))
            val preview = parseBackupBytes(decode(archive(raw)))
            assertEquals(1,preview.books.length())
            if (version == 1) assertNull(preview.settings) else assertEquals(20,preview.settings!!.getInt("analyticsPageGoal"))
        }
    }
    @Test fun schemaTwoDeduplicatesAndReconstructs() {
        val image = byteArrayOf(1,2,3,4)
        val encoded = Base64.getEncoder().encodeToString(image)
        val raw = payload(2,JSONArray().put(book("one").put("coverData",encoded)).put(book("two").put("coverData",encoded)))
        val dir = temp.newFolder()
        val zip = File(dir,"archive.zip")
        encodePortableArchive(raw,dir,zip)
        ZipFile(zip).use { assertEquals(3,it.size()); assertNotNull(it.getEntry("data/assets/"+Storage.sha256(image)+".blob")) }
        val restored = JSONObject(decode(zip.readBytes()).toString(Charsets.UTF_8))
        assertEquals(canonical(JSONObject(raw.toString(Charsets.UTF_8))), canonical(restored))
    }
    @Test fun rejectsWrongAppFutureSchemaAndTruncation() {
        reject(archive(payload(),app="com.other"))
        reject(archive(payload(),schema=3))
        val valid = archive(payload())
        reject(valid.copyOf(valid.size/2))
    }
    @Test fun rejectsMissingMismatchedAndUnreferencedAssets() {
        val hash = Storage.sha256(byteArrayOf(1))
        val raw = payload(2,JSONArray().put(book("one").put("coverAsset",hash)))
        reject(archive(raw,2))
        reject(archive(raw,2,assets=mapOf(hash to byteArrayOf(2))))
        reject(archive(payload(),2,assets=mapOf(hash to byteArrayOf(1))))
    }
}
