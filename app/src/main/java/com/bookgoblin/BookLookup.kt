package com.bookgoblin

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

internal data class BookResult(val title: String, val author: String, val year: Int?, val pages: Int?, val coverUrl: String?, val genres: String, val workKey: String?)
internal data class SeriesInfo(val name: String, val number: Int?)
private fun fetchJson(url: String): JSONObject {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 12_000; connection.readTimeout = 15_000
    connection.setRequestProperty("User-Agent", "BookGoblin/1.0 (Android book lookup)")
    try {
        if (connection.responseCode != 200) throw IOException("Book lookup unavailable")
        val data = connection.inputStream.use { input ->
            val out = ByteArrayOutputStream(); val buffer = ByteArray(8192)
            while (true) { val n = input.read(buffer); if (n < 0) break; if (out.size() + n > 2_000_000) throw IOException("Response too large"); out.write(buffer, 0, n) }
            out.toString("UTF-8")
        }
        return JSONObject(data)
    } finally { connection.disconnect() }
}
private val recognizedGenres = linkedMapOf("science fiction" to "Science fiction", "fantasy" to "Fantasy", "fantastic fiction" to "Fantasy", "mystery" to "Mystery", "detective and mystery stories" to "Mystery", "romance" to "Romance", "horror" to "Horror", "thriller" to "Thriller", "historical fiction" to "Historical fiction", "biography" to "Biography", "nonfiction" to "Nonfiction", "comics" to "Comics", "graphic novels" to "Graphic novels", "manga" to "Manga", "fiction" to "Fiction")
internal fun parseSearchResults(response: JSONObject): List<BookResult> {
    val docs = response.getJSONArray("docs")
    return (0 until docs.length()).mapNotNull { i ->
        val item = docs.getJSONObject(i); val title = item.optString("title").trim()
        if (title.isBlank()) return@mapNotNull null
        val names = item.optJSONArray("author_name")
        val author = if (names == null) "" else (0 until minOf(names.length(), 3)).map { names.optString(it) }.filter { it.isNotBlank() }.joinToString(", ")
        val subject = item.optJSONArray("subject")
        val genres = if (subject == null) "" else (0 until subject.length()).mapNotNull { recognizedGenres[subject.optString(it).trim().lowercase()] }.distinct().let { if (it.size > 1) it.filterNot { g -> g == "Fiction" } else it }.take(3).joinToString(", ")
        val coverId = item.optLong("cover_i", 0); val work = item.optString("key").takeIf { it.matches(Regex("/works/OL[0-9]+W")) }
        BookResult(title, author, item.optInt("first_publish_year", 0).takeIf { it > 0 }, item.optInt("number_of_pages_median", 0).takeIf { it > 0 }, coverId.takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }, genres, work)
    }
}
internal fun searchOpenLibrary(query: String): List<BookResult> {
    val encoded = URLEncoder.encode(query, "UTF-8")
    return parseSearchResults(fetchJson("https://openlibrary.org/search.json?title=$encoded&fields=key,title,author_name,first_publish_year,number_of_pages_median,cover_i,subject&limit=8"))
}
internal fun parseSeries(value: String): SeriesInfo? {
    val text = value.trim().replace(Regex("^(His|Her) ", RegexOption.IGNORE_CASE), "")
    if (text.isBlank() || text.length > 120) return null
    val match = Regex("^(.*?)\\s*(?:--|,|#)\\s*(?:(?:v|vol|volume|book|no)\\.?\\s*)?(\\d{1,3})\\s*$", RegexOption.IGNORE_CASE).matchEntire(text)
    val name = (match?.groupValues?.get(1) ?: text).trim()
    return if (name.isBlank()) null else SeriesInfo(name, match?.groupValues?.get(2)?.toIntOrNull()?.takeIf { it > 0 })
}
internal fun parseEditionSeries(response: JSONObject, selectedTitle: String): SeriesInfo? {
    val entries = response.optJSONArray("entries") ?: return null
    val matches = (0 until entries.length()).mapNotNull { i ->
        val edition = entries.optJSONObject(i) ?: return@mapNotNull null
        if (!edition.optString("title").trim().equals(selectedTitle.trim(), ignoreCase = true)) return@mapNotNull null
        val series = edition.optJSONArray("series") ?: return@mapNotNull null
        (0 until series.length()).mapNotNull { parseSeries(series.optString(it)) }.firstOrNull()
    }
    if (matches.isEmpty()) return null
    val name = matches.groupBy { it.name.lowercase() }.maxByOrNull { it.value.size }?.value ?: return null
    val numbers = name.mapNotNull { it.number }.distinct()
    return SeriesInfo(name.first().name, numbers.singleOrNull())
}
internal fun findSeries(result: BookResult): SeriesInfo? {
    val key = result.workKey ?: return null
    return parseEditionSeries(fetchJson("https://openlibrary.org$key/editions.json?limit=50"), result.title)
}
