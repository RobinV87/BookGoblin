package com.bookgoblin

import android.content.Context
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object HoardPriceLookup {
    private const val TTL = 7L * 24 * 60 * 60 * 1000
    fun eligible(book: Book): Boolean =
        !book.editionSuggested && book.ownedFormats.isNotEmpty() && book.ownedFormats.all { it in setOf("EPUB", "PDF", "Kindle") } &&
            isbn(book.isbn) != null

    fun isbn(raw: String): String? {
        val s = raw.replace("-", "").replace(" ", "").uppercase(java.util.Locale.ROOT)
        if (s.length == 13 && s.all { it in '0'..'9' } &&
            s.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum() % 10 == 0) return s
        if (s.length == 10 && s.take(9).all { it in '0'..'9' } && (s.last() in '0'..'9' || s.last() == 'X') &&
            s.mapIndexed { i, c -> (if (c == 'X') 10 else c - '0') * (10 - i) }.sum() % 11 == 0) {
            val prefix = "978" + s.take(9)
            val check = (10 - prefix.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum() % 10) % 10
            return prefix + check
        }
        return null
    }

    fun parse(root: JSONObject, expected: String): Long? {
        val items = root.optJSONArray("items") ?: return null
        val prices = mutableSetOf<Long>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val ids = item.optJSONObject("volumeInfo")?.optJSONArray("industryIdentifiers") ?: continue
            if ((0 until ids.length()).none { isbn(ids.optJSONObject(it)?.optString("identifier").orEmpty()) == expected }) continue
            val sale = item.optJSONObject("saleInfo") ?: continue
            if (!sale.optBoolean("isEbook") || sale.optString("country") != "NL" || sale.optString("saleability") != "FOR_SALE") continue
            val price = sale.optJSONObject("listPrice") ?: continue
            if (price.optString("currencyCode") != "EUR") continue
            val cents = runCatching { BigDecimal(price.get("amount").toString()).movePointRight(2).longValueExact() }.getOrNull() ?: continue
            if (cents in 1..100_000_000L) prices.add(cents)
        }
        return prices.singleOrNull()
    }

    suspend fun lookup(context: Context, book: Book): Long? = withContext(Dispatchers.IO) {
        if (!eligible(book)) return@withContext null
        val id = isbn(book.isbn) ?: return@withContext null
        val prefs = context.getSharedPreferences("hoard_price_cache_nl_eur", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val age = now - prefs.getLong(id + "_time", 0)
        if (age in 0 until TTL) return@withContext prefs.getLong(id, -1).takeIf { it > 0 }
        val connection = URL("https://www.googleapis.com/books/v1/volumes?q=isbn:$id&country=NL&maxResults=10").openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.instanceFollowRedirects = false
            if (connection.responseCode != 200) throw java.io.IOException("Pricing service unavailable")
            val body = connection.inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(262144)
                var n = 0
                while (n < buffer.size) {
                    val read = reader.read(buffer, n, buffer.size - n)
                    if (read < 0) break
                    n += read
                }
                if (n == buffer.size) throw java.io.IOException("Pricing response too large")
                String(buffer, 0, n)
            }
            val cents = parse(JSONObject(body), id)
            prefs.edit().putLong(id, cents ?: -1).putLong(id + "_time", now).apply()
            cents
        } finally { connection.disconnect() }
    }
}
