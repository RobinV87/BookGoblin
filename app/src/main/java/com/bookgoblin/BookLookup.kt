package com.bookgoblin

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

internal data class BookResult(val title: String, val author: String, val year: Int?, val pages: Int?, val coverUrl: String?, val genres: String, val workKey: String?, val seriesNames: List<String> = emptyList(), val language: String = "", val publisher: String = "", val editionKey: String = "", val isbn: String = "")
internal data class SeriesInfo(val name: String, val number: Int?)
private fun fetchJson(url: String): JSONObject = engineFetchJson(url) ?: legacyFetchJson(url)
private fun legacyFetchJson(url: String): JSONObject {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 12_000; connection.readTimeout = 15_000
    connection.setRequestProperty("User-Agent", "BookGoblin/1.0 (Android book lookup)")
    try {
        if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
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
        val coverId = item.optLong("cover_i", 0); val work = item.optString("key").let { if (it.startsWith("OL")) "/works/$it" else it }.takeIf { it.matches(Regex("/works/OL[0-9]+W")) }
        BookResult(title, author, item.optInt("first_publish_year", 0).takeIf { it > 0 }, item.optInt("number_of_pages_median", 0).takeIf { it > 0 }, coverId.takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }, genres, work, item.optJSONArray("series")?.let { values -> (0 until values.length()).mapNotNull { parseSeries(values.optString(it))?.name } } ?: emptyList())
    }
}
internal enum class SearchMode { All, Title, Author, Series }
private fun normalized(value: String): String = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKD)
    .replace(Regex("\\p{M}+"), "").lowercase(java.util.Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
private fun withoutArticle(value: String) = value.replace(Regex("^(the|a|an) "), "")
internal fun rankBooks(results: List<BookResult>, query: String, mode: SearchMode): List<BookResult> {
    val q = normalized(query)
    fun score(value: String): Int {
        val v = normalized(value)
        if (q.isBlank() || v.isBlank()) return 0
        return when {
            v == q -> 100
            withoutArticle(v) == withoutArticle(q) -> 95
            v.startsWith("$q ") -> 80
            v.contains(q) -> 65
            q.split(" ").all { it in v.split(" ") } -> 50
            else -> 0
        }
    }
    return results.distinctBy { it.workKey ?: normalized(it.title) + "|" + normalized(it.author) }
        .sortedByDescending { book ->
            val series = book.seriesNames.maxOfOrNull { score(it) } ?: 0
            when (mode) {
                SearchMode.Title -> score(book.title)
                SearchMode.Author -> score(book.author)
                SearchMode.Series -> series
                SearchMode.All -> maxOf(score(book.title), score(book.author), series)
            }
        }
}
internal fun searchOpenLibrary(query: String, mode: SearchMode = SearchMode.All, language: String = ""): List<BookResult> {
    val encoded = URLEncoder.encode(query.trim(), "UTF-8")
    val phrase = query.trim().replace("\\", "\\\\").replace("\"", "\\\"")
    val parameter = when (mode) {
        SearchMode.All -> "q=$encoded"
        SearchMode.Title -> "title=$encoded"
        SearchMode.Author -> "author=$encoded"
        SearchMode.Series -> "q=" + URLEncoder.encode("series:\"$phrase\"", "UTF-8")
    }
    val fields = "key,title,author_name,first_publish_year,number_of_pages_median,cover_i,subject,series"
    fun request(p: String): List<BookResult> {
        val filtered = if (language.matches(Regex("[a-z]{3}"))) {
            val term = java.net.URLDecoder.decode(p.substringAfter('='), "UTF-8")
            val field = p.substringBefore('=')
            val queryText = if (field == "q") term else "$field:\"" + term.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
            "q=" + URLEncoder.encode("($queryText) AND language:$language", "UTF-8")
        } else p
        return parseSearchResults(fetchJson("https://openlibrary.org/search.json?$filtered&fields=$fields&limit=30"))
    }
    val results = try { if (mode == SearchMode.Series) {
        val direct = try { request(parameter) } catch (_: IOException) { emptyList() }
        if (direct.isEmpty()) request("q=$encoded") else direct
    } else request(parameter) } catch (e: IOException) {
        return try { rankBooks(searchGoogleBooks(query, mode, language), query, mode) }
        catch (fallback: IOException) { throw IOException("Open Library: ${e.message}; Google Books: ${fallback.message}", fallback) }
    }
    return rankBooks(results, query, mode)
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

internal data class WorkDetails(val key: String, val description: String, val year: Int?)
internal data class AuthorProfile(val key: String, val name: String, val bio: String, val birth: String)
private fun metadataText(value: Any?): String = when (value) {
    is String -> value
    is JSONObject -> value.optString("value")
    else -> ""
}
internal fun loadWork(key: String?, title: String, author: String): WorkDetails? {
    val resolved = key?.takeIf { it.matches(Regex("/works/OL[0-9]+W")) }
        ?: searchOpenLibrary(title, SearchMode.Title).firstOrNull {
            normalized(it.title) == normalized(title) && normalized(it.author) == normalized(author)
        }?.workKey ?: return null
    val data = fetchJson("https://openlibrary.org$resolved.json")
    return WorkDetails(resolved, metadataText(data.opt("description")).take(16000), Regex("[0-9]{4}").find(data.optString("first_publish_date"))?.value?.toIntOrNull())
}
internal fun loadAuthor(name: String): AuthorProfile? {
    val docs = fetchJson("https://openlibrary.org/search/authors.json?q=" + URLEncoder.encode(name, "UTF-8")).optJSONArray("docs") ?: return null
    val matches = (0 until docs.length()).mapNotNull { docs.optJSONObject(it) }.filter { normalized(it.optString("name")) == normalized(name) }
    val candidate = matches.singleOrNull() ?: return null
    val key = candidate.optString("key").removePrefix("/authors/").takeIf { it.matches(Regex("OL[0-9]+A")) } ?: return null
    val data = fetchJson("https://openlibrary.org/authors/$key.json")
    return AuthorProfile(key, data.optString("name", name), metadataText(data.opt("bio")).take(16000), data.optString("birth_date"))
}
internal fun authorWorks(name: String, key: String?, page: Int): List<BookResult> {
    val query = if (key != null && key.matches(Regex("OL[0-9]+A"))) "q=" + URLEncoder.encode("author_key:$key", "UTF-8") else "author=" + URLEncoder.encode(name, "UTF-8")
    val fields = "key,title,author_name,first_publish_year,number_of_pages_median,cover_i,subject,series"
    return parseSearchResults(fetchJson("https://openlibrary.org/search.json?$query&fields=$fields&limit=30&page=$page"))
}

internal data class EditionCover(val id: Long, val publisher: String, val date: String, val language: String, val isbn: String) {
    val thumbnail get() = "https://covers.openlibrary.org/b/id/$id-S.jpg?default=false"
    val image get() = "https://covers.openlibrary.org/b/id/$id-M.jpg?default=false"
}
internal data class CoverPage(val covers: List<EditionCover>, val nextOffset: Int?)
internal fun editionCovers(key: String, title: String, author: String, offset: Int): CoverPage {
    val work = key.takeIf { it.matches(Regex("/works/OL[0-9]+W")) }
        ?: searchOpenLibrary(title, SearchMode.Title).firstOrNull { normalized(it.title)==normalized(title) && normalized(it.author)==normalized(author) }?.workKey
        ?: return CoverPage(emptyList(),null)
    val response=fetchJson("https://openlibrary.org$work/editions.json?limit=20&offset=$offset")
    val rows=response.optJSONArray("entries") ?: return CoverPage(emptyList(),null)
    fun first(o: JSONObject, field: String) = o.optJSONArray(field)?.optString(0).orEmpty()
    val covers=(0 until rows.length()).flatMap { i ->
        val e=rows.getJSONObject(i); val ids=e.optJSONArray("covers")
        if(ids==null) emptyList() else (0 until ids.length()).mapNotNull { j ->
            val id=ids.optLong(j); if(id<=0) null else EditionCover(id,first(e,"publishers"),e.optString("publish_date"),e.optJSONArray("languages")?.optJSONObject(0)?.optString("key")?.substringAfterLast('/').orEmpty(),first(e,"isbn_13").ifBlank { first(e,"isbn_10") })
        }
    }.distinctBy { it.id }
    val next=offset+rows.length()
    return CoverPage(covers,next.takeIf { rows.length()==20 && next<response.optInt("size",Int.MAX_VALUE) })
}

internal fun validIsbn(raw: String): String? {
    val s=raw.replace("-","").replace(" ","").uppercase()
    if(s.matches(Regex("[0-9]{13}")) && (s.startsWith("978")||s.startsWith("979")) && s.mapIndexed{i,c->c.digitToInt()*if(i%2==0)1 else 3}.sum()%10==0)return s
    if(s.matches(Regex("[0-9]{9}[0-9X]")) && s.mapIndexed{i,c->(if(c=='X')10 else c.digitToInt())*(10-i)}.sum()%11==0)return s
    return null
}
internal fun lookupIsbn(raw: String): BookResult? {
    val isbn=validIsbn(raw) ?: return null
    val e=try { fetchJson("https://openlibrary.org/isbn/$isbn.json") } catch (e: IOException) { if (e.message == "HTTP 404") return null; throw e }
    val title=e.optString("title").takeIf{it.isNotBlank()} ?: return null
    val work=e.optJSONArray("works")?.optJSONObject(0)?.optString("key")?.takeIf{it.matches(Regex("/works/OL[0-9]+W"))}
    val w=work?.let{fetchJson("https://openlibrary.org$it.json")}
    val authors=e.optJSONArray("authors") ?: w?.optJSONArray("authors")
    val names=if(authors==null) "" else (0 until minOf(authors.length(),3)).mapNotNull{i->val a=authors.optJSONObject(i);val key=(a?.optJSONObject("author") ?: a)?.optString("key")?.takeIf{it.matches(Regex("/authors/OL[0-9]+A"))};key?.let{fetchJson("https://openlibrary.org$it.json").optString("name")}}.joinToString(", ")
    val cover=e.optJSONArray("covers")?.optLong(0)?.takeIf{it>0}
    return BookResult(title,names,Regex("[0-9]{4}").find(e.optString("publish_date"))?.value?.toIntOrNull(),e.optInt("number_of_pages").takeIf{it>0},cover?.let{"https://covers.openlibrary.org/b/id/$it-M.jpg"} ?: "https://covers.openlibrary.org/b/isbn/$isbn-M.jpg?default=false","",work, language = e.optJSONArray("languages")?.optJSONObject(0)?.optString("key")?.substringAfterLast('/').orEmpty(), publisher = e.optJSONArray("publishers")?.optString(0).orEmpty(), editionKey = e.optString("key"), isbn = isbn)
}

internal val bookLanguages = linkedMapOf("" to "Unknown", "eng" to "English", "dut" to "Nederlands", "ger" to "Deutsch", "fre" to "Français", "spa" to "Español", "ita" to "Italiano", "por" to "Português", "jpn" to "日本語", "chi" to "中文", "pol" to "Polski", "rus" to "Русский", "ara" to "العربية")
internal fun bookLanguageName(code: String): String = bookLanguages[code] ?: code

private fun searchGoogleBooks(query: String, mode: SearchMode, language: String): List<BookResult> {
    val term = when (mode) {
        SearchMode.Title -> "intitle:$query"
        SearchMode.Author -> "inauthor:$query"
        else -> query
    }
    val lang = mapOf("eng" to "en", "dut" to "nl", "ger" to "de", "fre" to "fr", "spa" to "es", "ita" to "it", "por" to "pt", "jpn" to "ja", "chi" to "zh", "pol" to "pl", "rus" to "ru", "ara" to "ar")[language]
    val suffix = lang?.let { "&langRestrict=$it" }.orEmpty()
    val data = fetchJson("https://www.googleapis.com/books/v1/volumes?q=" + URLEncoder.encode(term, "UTF-8") + "&maxResults=30" + suffix)
    val items = data.optJSONArray("items") ?: return emptyList()
    return (0 until items.length()).mapNotNull { i ->
        val v = items.optJSONObject(i)?.optJSONObject("volumeInfo") ?: return@mapNotNull null
        val title = v.optString("title").trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val authors = v.optJSONArray("authors")
        val author = if (authors == null) "" else (0 until minOf(authors.length(), 3)).joinToString(", ") { authors.optString(it) }
        val ids = v.optJSONArray("industryIdentifiers")
        val isbn = if (ids == null) "" else (0 until ids.length()).mapNotNull { validIsbn(ids.optJSONObject(it)?.optString("identifier").orEmpty()) }.firstOrNull().orEmpty()
        BookResult(title, author, Regex("[0-9]{4}").find(v.optString("publishedDate"))?.value?.toIntOrNull(), v.optInt("pageCount").takeIf { it > 0 }, isbn.takeIf { it.isNotBlank() }?.let { "https://covers.openlibrary.org/b/isbn/$it-M.jpg?default=false" }, "", null, publisher = v.optString("publisher"), isbn = isbn)
    }
}

internal data class MetadataDebugResult(val candidates: List<BookResult>, val diagnostics: List<String>, val failed: Boolean)

internal fun metadataDebug(book: Book): MetadataDebugResult {
    val log = mutableListOf<String>()
    var successful = false
    fun attempt(provider: String, block: () -> List<BookResult>): List<BookResult> {
        return try {
            val result = block()
            successful = true
            log.add("$provider: ${result.size} candidates")
            result
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) {
            log.add("$provider: ${e.javaClass.simpleName}: ${e.message.orEmpty().take(240)}")
            emptyList()
        }
    }
    fun matches(result: BookResult) = normalized(result.title) == normalized(book.title) &&
        (book.author.isBlank() || normalized(result.author) == normalized(book.author))
    val known = validIsbn(book.isbn)
    if (known != null) {
        val result = attempt("Open Library ISBN") { listOfNotNull(lookupIsbn(known)) }
        if (result.isNotEmpty()) return MetadataDebugResult(result, log, false)
    }
    val open = attempt("Open Library editions") {
        val url = "https://openlibrary.org/search.json?title=" + URLEncoder.encode(book.title, "UTF-8") +
            "&author=" + URLEncoder.encode(book.author, "UTF-8") + "&fields=key,title,author_name&limit=10"
        val works = parseSearchResults(fetchJson(url)).filter(::matches).take(2)
        log.add("Open Library: ${works.size} matching works")
        works.flatMap { work ->
            val key = work.workKey ?: return@flatMap emptyList()
            val rows = fetchJson("https://openlibrary.org$key/editions.json?limit=100").optJSONArray("entries") ?: return@flatMap emptyList()
            (0 until rows.length()).mapNotNull { index ->
                val e = rows.optJSONObject(index) ?: return@mapNotNull null
                val title = e.optString("title")
                if (normalized(title) != normalized(book.title)) return@mapNotNull null
                val lang = e.optJSONArray("languages")?.optJSONObject(0)?.optString("key")?.substringAfterLast('/').orEmpty()
                if (book.language.isNotBlank() && lang.isNotBlank() && book.language != lang) return@mapNotNull null
                val isbn = listOf("isbn_13","isbn_10").flatMap { field ->
                    val a = e.optJSONArray(field)
                    if (a == null) emptyList() else (0 until a.length()).mapNotNull { validIsbn(a.optString(it)) }
                }.firstOrNull() ?: return@mapNotNull null
                if (known != null && HoardPriceLookup.isbn(known) != HoardPriceLookup.isbn(isbn)) return@mapNotNull null
                work.copy(title=title, isbn=isbn, language=lang, publisher=e.optJSONArray("publishers")?.optString(0).orEmpty(), editionKey=e.optString("key"), year=Regex("[0-9]{4}").find(e.optString("publish_date"))?.value?.toIntOrNull())
            }
        }
    }
    val google = if (open.isEmpty()) attempt("Google Books") {
        searchGoogleBooks((book.title + " " + book.author).trim(), SearchMode.All, book.language).filter {
            matches(it) && validIsbn(it.isbn) != null && (known == null || HoardPriceLookup.isbn(known) == HoardPriceLookup.isbn(it.isbn))
        }
    } else emptyList()
    return MetadataDebugResult((open + google).distinctBy { HoardPriceLookup.isbn(it.isbn) }.take(30), log, !successful)
}
internal fun metadataCandidates(book: Book): List<BookResult> = metadataDebug(book).candidates
