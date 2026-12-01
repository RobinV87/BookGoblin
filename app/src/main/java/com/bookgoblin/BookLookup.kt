package com.bookgoblin

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

internal data class BookResult(val title: String, val author: String, val year: Int?, val pages: Int?, val coverUrl: String?)

internal fun searchOpenLibrary(query: String): List<BookResult> {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val url = URL("https://openlibrary.org/search.json?title=$encoded&fields=title,author_name,first_publish_year,number_of_pages_median,cover_i&limit=8")
    val connection = url.openConnection() as HttpURLConnection
    connection.connectTimeout = 12_000
    connection.readTimeout = 15_000
    connection.setRequestProperty("User-Agent", "BookGoblin/1.0 (Android book lookup)")
    try {
        if (connection.responseCode != 200) throw IOException("Book lookup unavailable")
        val data = connection.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (out.size() + n > 1_000_000) throw IOException("Response too large")
                out.write(buffer, 0, n)
            }
            out.toString("UTF-8")
        }
        val docs = JSONObject(data).getJSONArray("docs")
        return (0 until docs.length()).mapNotNull { i ->
            val item = docs.getJSONObject(i)
            val title = item.optString("title").trim()
            if (title.isBlank()) return@mapNotNull null
            val names = item.optJSONArray("author_name")
            val author = if (names == null) "" else (0 until minOf(names.length(), 3)).map { names.optString(it) }.filter { it.isNotBlank() }.joinToString(", ")
            val coverId = item.optLong("cover_i", 0)
            BookResult(title, author, item.optInt("first_publish_year", 0).takeIf { it > 0 }, item.optInt("number_of_pages_median", 0).takeIf { it > 0 }, coverId.takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" })
        }
    } finally { connection.disconnect() }
}
