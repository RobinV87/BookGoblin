package com.bookgoblin

import android.os.Bundle
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.time.LocalDate
import java.time.YearMonth

internal data class ReadingEntry(val date: String, val amount: Int, val unit: String) {
    fun json() = JSONObject().put("date", date).put("amount", amount).put("unit", unit)
    companion object { fun read(o: JSONObject) = ReadingEntry(o.getString("date"), o.getInt("amount"), o.getString("unit")) }
}
internal data class Book(val id: String = UUID.randomUUID().toString(), val title: String, val author: String, val type: String, val status: String, val progress: Int, val total: Int, val notes: String, val cover: String = "", val series: String = "", val seriesNumber: Int = 0, val genre: String = "", val rating: Int = 0, val favorite: Boolean = false, val lists: String = "", val history: List<ReadingEntry> = emptyList(), val year: Int = 0, val workKey: String = "", val description: String = "", val wanted: Boolean = false, val priority: String = "Normal", val priceCents: Long = -1, val purchaseLink: String = "", val preferredFormat: String = "", val journal: List<JournalNote> = emptyList(), val coverLocked: Boolean = false, val ownedFormats: Set<String> = emptySet(), val isbn: String = "", val language: String = "", val publisher: String = "", val editionKey: String = "", val originalTitle: String = "", val translator: String = "", val appraisalCents: Long = -1, val editionSuggested: Boolean = false, val codex: String = "") {
    fun json() = JSONObject().put("id", id).put("title", title).put("author", author).put("type", type).put("status", status).put("progress", progress).put("total", total).put("notes", notes).put("cover", cover).put("series", series).put("seriesNumber", seriesNumber).put("genre", genre).put("rating", rating).put("favorite", favorite).put("lists", lists).put("year", year).put("workKey", workKey).put("description", description).put("wanted", wanted).put("priority", priority).put("priceCents", priceCents).put("purchaseLink", purchaseLink).put("preferredFormat", preferredFormat).put("coverLocked", coverLocked).put("ownedFormats", JSONArray(ownedFormats.toList())).put("isbn", isbn).put("language", language).put("publisher", publisher).put("editionKey", editionKey).put("originalTitle", originalTitle).put("translator", translator).put("appraisalCents", appraisalCents).put("editionSuggested", editionSuggested).apply { if (codex.isNotEmpty()) put("codex", codex) }.put("journal", JSONArray().apply { journal.forEach { put(it.json()) } }).put("history", JSONArray().apply { history.forEach { put(it.json()) } })
    companion object {
        fun read(o: JSONObject): Book {
            val entries = o.optJSONArray("history") ?: JSONArray()
            return Book(o.getString("id"), o.getString("title"), o.optString("author"), o.optString("type", "Book"), o.optString("status", "Want to read"), o.optInt("progress"), o.optInt("total"), o.optString("notes"), o.optString("cover"), o.optString("series"), o.optInt("seriesNumber"), o.optString("genre"), o.optInt("rating"), o.optBoolean("favorite"), o.optString("lists"), List(entries.length()) { ReadingEntry.read(entries.getJSONObject(it)) }, o.optInt("year").coerceIn(0, 9999), o.optString("workKey"), o.optString("description"), o.optBoolean("wanted"), o.optString("priority", "Normal"), o.optLong("priceCents", -1), o.optString("purchaseLink"), o.optString("preferredFormat"), readJournal(o.optJSONArray("journal")), o.optBoolean("coverLocked"), o.optJSONArray("ownedFormats")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet(), o.optString("isbn"), o.optString("language"), o.optString("publisher"), o.optString("editionKey"), o.optString("originalTitle"), o.optString("translator"), o.optLong("appraisalCents", -1), o.optBoolean("editionSuggested"), o.optString("codex").also { BookWorld.decode(o.getString("id"), it) })
        }
    }
}


internal data class JournalNote(val id: String = UUID.randomUUID().toString(), val title: String = "", val body: String = "", val reference: String = "", val tags: String = "", val pinned: Boolean = false, val spoiler: Boolean = false, val updated: Long = System.currentTimeMillis()) {
    fun json() = JSONObject().put("id",id).put("title",title).put("body",body).put("reference",reference).put("tags",tags).put("pinned",pinned).put("spoiler",spoiler).put("updated",updated)
}
internal fun readJournal(array: JSONArray?): List<JournalNote> = if(array == null) emptyList() else (0 until array.length()).map { i -> val o=array.getJSONObject(i); JournalNote(o.getString("id"),o.optString("title"),o.optString("body"),o.optString("reference"),o.optString("tags"),o.optBoolean("pinned"),o.optBoolean("spoiler"),o.optLong("updated")) }

