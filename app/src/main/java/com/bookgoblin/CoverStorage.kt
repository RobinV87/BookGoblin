package com.bookgoblin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.security.MessageDigest

internal object CoverStorage {
    private val diagnostics = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun diagnostic(source: String): String = diagnostics[source] ?: "Not attempted or retry cooldown"
    private const val MAX_BYTES = 5 * 1024 * 1024

    fun cached(context: Context, source: String): File? {
        if (!source.startsWith("https://covers.openlibrary.org/")) return null
        return cachedBookArtwork(File(context.filesDir, "covers"), source)
    }

    fun download(context: Context, source: String): String? {
        return try {
            val url = URL(source)
            if (url.protocol != "https" || url.host != "covers.openlibrary.org") return null
            val directory = File(context.filesDir, "covers")
            if (!directory.exists() && !directory.mkdirs()) return null
            resolveBookArtwork(context, directory, source) { fetch(context, source) }
        } catch (_: Exception) { null }
    }

    private fun fetch(context: Context, source: String): String? {
        var temporary: File? = null
        return try {
            val url = URL(source)
            if (url.protocol != "https" || url.host != "covers.openlibrary.org") return null
            val directory = File(context.filesDir, "covers")
            if (!directory.exists() && !directory.mkdirs()) return null
            val key = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
            val target = File(directory, "remote-$key.jpg")
            if (target.isFile && target.length() > 0) return target.absolutePath
            val connection = url.openConnection() as HttpsURLConnection
            val bytes = try {
                connection.connectTimeout = 8000
                connection.readTimeout = 10000
                connection.instanceFollowRedirects = false
                if (connection.responseCode != 200) { diagnostics[source] = "HTTP ${connection.responseCode}"; return null }
                connection.inputStream.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (output.size() + count > MAX_BYTES) return null
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                }
            } finally { connection.disconnect() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth < 2 || bounds.outHeight < 2 || bounds.outWidth > 20000 || bounds.outHeight > 20000) { diagnostics[source] = "Invalid image dimensions"; return null }
            var sample = 1
            while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1800) sample *= 2
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
            try {
                val scale = minOf(1f, 600f / bitmap.width, 900f / bitmap.height)
                val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true) else bitmap
                try {
                    val temp = File.createTempFile("cover-", ".tmp", directory)
                    temporary = temp
                    val written = temp.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                    if (!written || !temp.renameTo(target)) return null
                    target.absolutePath
                } finally { if (scaled !== bitmap) scaled.recycle() }
            } finally { bitmap.recycle() }
        } catch (e: Exception) { diagnostics[source] = e.javaClass.simpleName; null } finally { temporary?.delete() }
    }
}
