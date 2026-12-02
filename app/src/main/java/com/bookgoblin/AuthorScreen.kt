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

@Composable internal fun AuthorBooks(name: String, books: List<Book>, favorite: Boolean, onFavorite: () -> Unit, onOpen: (Book) -> Unit, onBack: () -> Unit, onWish: (BookResult) -> Unit, onAdd: (BookResult) -> Unit) {
    var results by remember(name) { mutableStateOf<List<BookResult>>(emptyList()) }
    var profile by remember(name) { mutableStateOf<AuthorProfile?>(null) }
    var status by remember(name) { mutableStateOf("Loading books…") }
    var page by remember(name) { mutableIntStateOf(1) }
    var more by remember(name) { mutableStateOf(true) }
    var busy by remember(name) { mutableStateOf(false) }
    var retry by remember(name) { mutableIntStateOf(0) }
    var tab by remember(name) { mutableStateOf("All") }
    val owned = books.filter { it.author.equals(name, true) || tags(it.author).any { a -> a.equals(name, true) } }
    LaunchedEffect(name) {
        try { profile = withContext(Dispatchers.IO) { loadAuthor(name) } }
        catch (_: java.io.IOException) {} catch (_: org.json.JSONException) {}
    }
    LaunchedEffect(name, profile?.key, page, retry) {
        busy = true
        try {
            val found = withContext(Dispatchers.IO) { authorWorks(name, profile?.key, page) }
            results = (if (page == 1) found else results + found).distinctBy { it.workKey ?: it.title.lowercase() + "|" + it.author.lowercase() }
            more = found.size == 30
            status = "Bibliography from Open Library; may be incomplete."
        } catch (_: java.io.IOException) { status = "Author lookup unavailable. Try again." }
        catch (_: org.json.JSONException) { status = "Could not read author results." }
        finally { busy = false }
    }
    val missing = results.filterNot { result -> owned.any { (it.workKey.isNotBlank() && it.workKey == result.workKey) || (it.title.trim().equals(result.title.trim(), true) && it.author.trim().equals(result.author.trim(), true)) } }
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(onClick = onBack) { Text("← Authors") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                profile?.let { AsyncImage(model = "https://covers.openlibrary.org/a/olid/${it.key}-M.jpg", contentDescription = "Author portrait", modifier = Modifier.width(80.dp).height(110.dp), contentScale = ContentScale.Crop) }
                Column(Modifier.weight(1f).padding(8.dp)) { SectionTitle(name); profile?.birth?.takeIf { it.isNotBlank() }?.let { Text(it, color = Muted) }; TextButton(onClick = onFavorite) { Text(if (favorite) "★ Favorite" else "☆ Favorite") } }
            }
            Text(profile?.bio?.ifBlank { "Biography unavailable." } ?: "Biography unavailable.", color = Muted)
            Text("${owned.size} owned · ${missing.size} discovered missing", color = Orange)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("All", "Owned", "Missing").forEach { FilterChip(tab == it, { tab = it }, label = { Text(it) }) } }
            Text(status, color = Muted)
        }
        if (tab != "Missing") items(owned) { entry -> BookRow(entry) { onOpen(entry) } }
        if (tab != "Owned") items(missing) { result ->
            Surface(color = Panel, shape = RoundedCornerShape(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (result.coverUrl != null) AsyncImage(model = result.coverUrl, contentDescription = null, modifier = Modifier.width(45.dp).height(64.dp), contentScale = ContentScale.Crop)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) { Text(result.title, fontWeight = FontWeight.Bold); Text(listOfNotNull(result.author, result.year?.toString()).joinToString(" · "), color = Muted) }
                    Column { TextButton(onClick = { onAdd(result) }) { Text("Add") }; TextButton(onClick = { onWish(result) }) { Text("Wish") } }
                }
            }
        }
        item { if (busy) CircularProgressIndicator() else { if (more && tab != "Owned") TextButton(onClick = { page++ }) { Text("Load more") }; TextButton(onClick = { retry++ }) { Text("Retry") } } }
    }
}
