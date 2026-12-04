package com.bookgoblin

import android.content.Context
import java.io.File

internal fun resolveBookArtwork(context: Context, directory: File, source: String, fetch: () -> String?): String? = fetch()

internal fun cachedBookArtwork(directory: File, source: String): File? {
    val key = java.security.MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
    return File(directory, "remote-$key.jpg").takeIf { it.isFile && it.length() > 0 }
}
