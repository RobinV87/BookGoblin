package com.bookgoblin

import android.content.Context
import android.net.Uri
import java.util.Base64
import org.json.JSONObject
import com.goblinengine.Storage
import com.goblinengine.BackupRestore
import com.goblinengine.BackupExporter
import com.goblinengine.BackupLimits
import com.goblinengine.BackupSource
import com.goblinengine.android.DocumentStorage
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipFile

private const val PAYLOAD = "data/library.json"
private const val MAX_PAYLOAD = 50 * 1024 * 1024
private const val MAX_ARCHIVE = 64L * 1024 * 1024
private val limits = BackupLimits(maxEntries = 10001, maxFileBytes = MAX_PAYLOAD.toLong(), maxTotalBytes = MAX_PAYLOAD.toLong())
internal fun portableBackupName() = "BookGoblin-backup.zip"

internal fun writePortableBackup(context: Context, uri: Uri, data: ByteArray) {
    val work = Files.createTempDirectory(context.cacheDir.toPath(), "book-export-").toFile()
    try {
        val archive = File(work, "backup.zip")
        encodePortableArchive(data, work, archive)
        DocumentStorage(context).exportNew(archive, uri, MAX_ARCHIVE)
    } finally { work.deleteRecursively() }
}

internal fun encodePortableArchive(data: ByteArray, work: File, archive: File) {
    require(data.size <= MAX_PAYLOAD)
    val root = JSONObject(data.toString(Charsets.UTF_8))
        val books = root.getJSONArray("books")
        val sources = mutableListOf<BackupSource>()
        val seen = mutableSetOf<String>()
        for (i in 0 until books.length()) {
            val book = books.getJSONObject(i)
            if (!book.has("coverData")) continue
            val image = Base64.getDecoder().decode(book.getString("coverData"))
            require(image.size in 1..5 * 1024 * 1024)
            val hash = Storage.sha256(image)
            if (seen.add(hash)) {
                val asset = File(work, hash).apply { writeBytes(image) }
                sources.add(BackupSource("data/assets/$hash.blob", asset.toPath()))
            }
            book.remove("coverData")
            book.put("coverAsset", hash)
        }
        val payload = File(work, "library.json").apply { writeText(root.toString(), Charsets.UTF_8) }
        sources.add(BackupSource(PAYLOAD, payload.toPath()))
        BackupExporter.export("com.bookgoblin", 2, sources, archive.toPath(), limits)
}

internal fun readPortableBackup(context: Context, uri: Uri): ByteArray {
    val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_ARCHIVE.toInt()) }
        ?: throw IOException("Could not open file.")
    return decodePortableArchive(bytes, context.cacheDir)
}

internal fun decodePortableArchive(bytes: ByteArray, staging: File): ByteArray {
    require(bytes.size <= MAX_ARCHIVE)
    val work = Files.createTempDirectory(staging.toPath(), "book-import-").toFile()
    try {
        val staged = File(work, "incoming")
        if (bytes.size < 4 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4b.toByte()) {
            require(bytes.size <= MAX_PAYLOAD)
            return bytes
        }
        staged.writeBytes(bytes)
        val validation = com.goblinengine.BackupValidator.validate(staged.toPath(), "com.bookgoblin", 1..2, limits)
        require(validation is com.goblinengine.BackupValidation.Valid) { "Invalid BookGoblin archive" }
        val manifest = validation.manifest
        if (manifest.schemaVersion == 1) {
            require(manifest.entries.map { it.path } == listOf(PAYLOAD))
            return ZipFile(staged).use { zip ->
                zip.getInputStream(zip.getEntry(PAYLOAD)).use { readBounded(it, MAX_PAYLOAD) }
            }
        }
        val destination = File(work, "validated-payload").canonicalFile.toPath()
        BackupRestore.restore(staged.toPath(), destination, "com.bookgoblin", 2..2, limits) { true }
        val root = JSONObject(File(destination.toFile(), "library.json").inputStream().use { readBounded(it, MAX_PAYLOAD) }.toString(Charsets.UTF_8))
        val books = root.getJSONArray("books")
        require(books.length() <= 10000)
        val expected = mutableSetOf(PAYLOAD)
        var expanded = 0L
        for (i in 0 until books.length()) {
            val book = books.getJSONObject(i)
            require(!book.has("coverData"))
            if (!book.has("coverAsset")) continue
            val hash = book.getString("coverAsset")
            require(hash.matches(Regex("[0-9a-f]{64}")))
            expected.add("data/assets/$hash.blob")
            val image = File(destination.toFile(), "assets/$hash.blob").inputStream().use { readBounded(it, 5 * 1024 * 1024) }
            require(image.isNotEmpty() && Storage.sha256(image) == hash)
            expanded += ((image.size.toLong() + 2) / 3) * 4
            require(expanded <= MAX_PAYLOAD)
            book.remove("coverAsset")
            book.put("coverData", Base64.getEncoder().encodeToString(image))
        }
        require(manifest.entries.map { it.path }.toSet() == expected)
        return root.toString().toByteArray(Charsets.UTF_8).also { require(it.size <= MAX_PAYLOAD) }
    } finally { work.deleteRecursively() }
}
