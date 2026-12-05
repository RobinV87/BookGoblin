package com.bookgoblin

import android.content.Context
import com.goblinengine.*
import com.goblinengine.android.*
import org.json.JSONObject
import org.json.JSONException
import java.io.IOException
import java.net.URI

@Volatile private var network: GoblinNetwork? = null

internal fun initializeBookNetwork(context: Context) {
    synchronized(BookNetworkLock) {
        if (network == null) network = GoblinNetwork(
            context, mapOf(
                "openlibrary" to AndroidProvider(HttpPolicy(setOf("openlibrary.org")), ProviderSchedule(1000)),
                "googlebooks" to AndroidProvider(HttpPolicy(setOf("www.googleapis.com")), ProviderSchedule(1000))
            ), "BookGoblin/1.0 (Android book lookup)"
        )
    }
}
private object BookNetworkLock

internal fun engineFetchJson(url: String): JSONObject? {
    val service = network ?: return null
    val provider = when (URI(url).host) {
        "openlibrary.org" -> "openlibrary"
        "www.googleapis.com" -> "googlebooks"
        else -> throw IOException("Unsupported metadata provider")
    }
    return when (val result = service.lookup(listOf(ProviderRequest(provider, url))) { _, bytes, _ ->
        try { Decoded.Found(JSONObject(bytes.toString(Charsets.UTF_8))) }
        catch (_: JSONException) { Decoded.Invalid }
    }) {
        is LookupResult.Found -> result.value
        LookupResult.Interrupted -> throw java.io.InterruptedIOException("Lookup interrupted")
        is LookupResult.Unavailable -> {
            val attempt = result.attempts.lastOrNull()
            throw IOException(attempt?.status?.let { "HTTP $it" } ?: "Metadata unavailable: " + (attempt?.issue?.name ?: "UNKNOWN"))
        }
    }
}
