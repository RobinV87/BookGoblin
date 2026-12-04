package com.bookgoblin
import android.content.Context
import android.net.Uri
import java.io.IOException

internal fun portableBackupName() = "BookGoblin-backup.bookgoblin"
internal fun writePortableBackup(context: Context, uri: Uri, data: ByteArray) {
    (context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open destination")).use { it.write(data) }
}
internal fun readPortableBackup(context: Context, uri: Uri): ByteArray =
    context.contentResolver.openInputStream(uri)?.use { readBounded(it, 50 * 1024 * 1024) } ?: throw IOException("Could not open file.")
