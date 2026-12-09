package com.bookgoblin

import android.content.Context
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object PhysicalHoardPricing {
    private const val TTL = 7L * 24 * 60 * 60 * 1000
    fun eligible(book: Book) = !book.editionSuggested && book.ownedFormats.size == 1 &&
        book.ownedFormats.first() in setOf("Paperback", "Hardcover", "Physical (other)") &&
        HoardPriceLookup.isbn(book.isbn) != null

    fun parse(body: String, book: Book): Long? {
        if (!eligible(book)) return null
        val fields = body.lineSequence().mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon < 1) null else line.substring(0, colon).trim() to line.substring(colon + 1).trim()
        }.groupBy({ it.first }, { it.second })
        fun field(key: String) = fields[key]?.distinct()?.singleOrNull()
        if (HoardPriceLookup.isbn(field("isbn").orEmpty()) != HoardPriceLookup.isbn(book.isbn)) return null
        val form = field("DescriptiveDetail.ProductForm")
        if (form !in setOf("BB", "BC")) return null
        if ("Paperback" in book.ownedFormats && form != "BC") return null
        if ("Hardcover" in book.ownedFormats && form != "BB") return null
        val prefix = "ProductSupply.SupplyDetail.Price."
        if (field(prefix + "CurrencyCode") != "EUR" || field(prefix + "PriceType") != "02") return null
        if (field("ProductSupply.SupplyDetail.ProductAvailability") !in setOf("20", "21")) return null
        return runCatching { BigDecimal(field(prefix + "PriceAmount") ?: return null).movePointRight(2).longValueExact() }
            .getOrNull()?.takeIf { it in 1..100_000_000L }
    }

    suspend fun lookup(context: Context, book: Book, contact: String): Long? = withContext(Dispatchers.IO) {
        if (!eligible(book)) return@withContext null
        require(android.util.Patterns.EMAIL_ADDRESS.matcher(contact).matches())
        val isbn = HoardPriceLookup.isbn(book.isbn) ?: return@withContext null
        val key = isbn + ":" + book.ownedFormats.first()
        val prefs = context.getSharedPreferences("hoard_physical_publisher_eur", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(key + "_time", 0) in 0 until TTL) return@withContext prefs.getLong(key, -1).takeIf { it > 0 }
        val connection = URL("https://easycbapi.nl/isbn/$isbn").openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("contact", contact)
            connection.setRequestProperty("User-Agent", "BookGoblin")
            if (connection.responseCode == 404) return@withContext null
            if (connection.responseCode != 200) throw java.io.IOException("Publisher price service unavailable")
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(262144)
                var n = 0
                while (n < buffer.size) {
                    val read = reader.read(buffer, n, buffer.size - n)
                    if (read < 0) break
                    n += read
                }
                if (n == buffer.size) throw java.io.IOException("Publisher response too large")
                String(buffer, 0, n)
            }
            val cents = parse(body, book)
            prefs.edit().putLong(key, cents ?: -1).putLong(key + "_time", now).apply()
            cents
        } finally { connection.disconnect() }
    }
}
