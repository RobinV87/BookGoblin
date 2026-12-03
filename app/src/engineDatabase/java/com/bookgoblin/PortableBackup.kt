package com.bookgoblin

import android.content.Context
import android.net.Uri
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
private val limits = BackupLimits(maxEntries = 1, maxFileBytes = MAX_PAYLOAD.toLong(), maxTotalBytes = MAX_PAYLOAD.toLong())
internal fun portableBackupName() = "BookGoblin-backup.zip"

internal fun writePortableBackup(context: Context, uri: Uri, data: ByteArray) {
    require(data.size <= MAX_PAYLOAD)
    val work = Files.createTempDirectory(context.cacheDir.toPath(), "book-export-").toFile()
    try {
        val payload = File(work, "library.json").apply { writeBytes(data) }
        val archive = File(work, "backup.zip")
        BackupExporter.export("com.bookgoblin", 1, listOf(BackupSource(PAYLOAD, payload.toPath())), archive.toPath(), limits)
        DocumentStorage(context).exportNew(archive, uri, MAX_ARCHIVE)
    } finally { work.deleteRecursively() }
}

internal fun readPortableBackup(context: Context, uri: Uri): ByteArray {
    // Stage once so format detection and validation use the same bytes.
    val work = Files.createTempDirectory(context.cacheDir.toPath(), "book-import-").toFile()
    try {
        val staged = File(work, "incoming")
        val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_ARCHIVE.toInt()) }
            ?: throw IOException("Could not open file.")
        if (bytes.size < 4 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4b.toByte()) {
            require(bytes.size <= MAX_PAYLOAD)
            return bytes
        }
        staged.writeBytes(bytes)
        val validation = com.goblinengine.BackupValidator.validate(staged.toPath(), "com.bookgoblin", 1..1, limits)
        require(validation is com.goblinengine.BackupValidation.Valid) { "Invalid BookGoblin archive" }
        require(validation.manifest.entries.map { it.path } == listOf(PAYLOAD)) { "Unexpected backup contents" }
        return ZipFile(staged).use { zip ->
            zip.getInputStream(zip.getEntry(PAYLOAD)).use { readBounded(it, MAX_PAYLOAD) }
        }
    } finally { work.deleteRecursively() }
}
