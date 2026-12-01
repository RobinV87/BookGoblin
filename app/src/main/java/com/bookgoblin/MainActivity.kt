package com.bookgoblin

import android.os.Bundle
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Orange = Color(0xFFFF7900)
private val Background = Color(0xFF101010)
private val Panel = Color(0xFF1B1B1B)
private val Muted = Color(0xFFC7BDB1)
private val categories = listOf("Book", "Manga", "Comic", "Audiobook")
private val statuses = listOf("Want to read", "Reading", "Finished", "On hold")

private data class Book(val id: String = UUID.randomUUID().toString(), val title: String, val author: String, val type: String, val status: String, val progress: Int, val total: Int, val notes: String) {
    fun json() = JSONObject().put("id", id).put("title", title).put("author", author).put("type", type).put("status", status).put("progress", progress).put("total", total).put("notes", notes)
    companion object {
        fun read(o: JSONObject) = Book(o.getString("id"), o.getString("title"), o.optString("author"), o.optString("type", "Book"), o.optString("status", "Want to read"), o.optInt("progress"), o.optInt("total"), o.optString("notes"))
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("bookgoblin", MODE_PRIVATE)
        val raw = prefs.getString("books", "[]") ?: "[]"
        val initial = try { val a = JSONArray(raw); List(a.length()) { Book.read(a.getJSONObject(it)) } } catch (_: Exception) { null }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Orange, background = Background, surface = Panel, onSurface = Color.White)) {
                if (initial == null) {
                    Box(Modifier.fillMaxSize().background(Background).padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Your library could not be opened. Existing data has been preserved.")
                    }
                } else {
                    App(initial) { books -> prefs.edit().putString("books", JSONArray().apply { books.forEach { put(it.json()) } }.toString()).apply() }
                }
            }
        }
    }
}

@Composable
private fun App(initial: List<Book>, persist: (List<Book>) -> Unit) {
    var books by remember { mutableStateOf(initial) }
    var screen by remember { mutableStateOf("Home") }
    var selected by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    fun save(b: Book) { books = if (books.any { it.id == b.id }) books.map { if (it.id == b.id) b else it } else books + b; persist(books); selected = b.id; screen = "Detail" }
    val book = books.find { it.id == selected }
    BackHandler(enabled = screen == "Edit" || screen == "Detail") { screen = if (screen == "Edit" && book != null) "Detail" else "Library" }
    Scaffold(containerColor = Background, bottomBar = {
        if (screen !in listOf("Edit", "Detail")) NavigationBar(containerColor = Color(0xFF161616)) {
            listOf("Home", "Library", "Add", "Stats", "Updates").forEach { tab ->
                val icon = when (tab) { "Home" -> Icons.Default.Home; "Library" -> Icons.Default.MenuBook; "Add" -> Icons.Default.AddCircle; "Updates" -> Icons.Default.SystemUpdate; else -> Icons.Default.BarChart }
                NavigationBarItem(selected = screen == tab, onClick = { if (tab == "Add") { selected = null; screen = "Edit" } else screen = tab }, icon = { Icon(icon, contentDescription = null) }, label = { Text(tab) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Orange, selectedTextColor = Orange, indicatorColor = Panel))
            }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (screen) {
                "Home" -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item { Spacer(Modifier.height(20.dp)); Text("BOOK", color = Color(0xFFFFD3A0), fontSize = 34.sp, fontWeight = FontWeight.Black); Text("GOBLIN", color = Orange, fontSize = 42.sp, fontWeight = FontWeight.Black); Text("Read  •  Listen  •  Track  •  Collect", color = Muted); Spacer(Modifier.height(12.dp)) }
                    item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { HomeTile("My Library", "Books, manga & comics", Modifier.weight(1f)) { screen = "Library" }; HomeTile("Stats", "Your reading progress", Modifier.weight(1f)) { screen = "Stats" } } }
                    item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { HomeTile("Audiobooks", "Your listening collection", Modifier.weight(1f)) { filter = "Audiobook"; screen = "Library" }; HomeTile("Add a book", "Grow your hoard", Modifier.weight(1f)) { selected = null; screen = "Edit" } } }
                    item { SectionTitle("Currently reading") }
                    val reading = books.filter { it.status == "Reading" }
                    if (reading.isEmpty()) item { Empty("Nothing being read yet. Add a book or mark one as Reading.") }
                    items(reading, key = { it.id }) { b -> BookRow(b) { selected = b.id; screen = "Detail" } }
                }
                "Library" -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(20.dp)); SectionTitle("My Library")
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp), singleLine = true, label = { Text("Search title or author") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf("All") + categories).forEach { c -> FilterChip(selected = filter == c, onClick = { filter = c }, label = { Text(c) }) }
                    }
                    val visible = books.filter { (filter == "All" || it.type == filter) && (it.title.contains(query, true) || it.author.contains(query, true)) }
                    if (visible.isEmpty()) Empty(if (books.isEmpty()) "Your library is empty. Tap Add to start your hoard." else "No matching books found.")
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) { items(visible, key = { it.id }) { b -> BookRow(b) { selected = b.id; screen = "Detail" } } }
                }
                "Stats" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(Modifier.height(8.dp)); SectionTitle("Your reading stats")
                    Text("Your collection at a glance", color = Muted)
                    Stat("In your library", books.size.toString()); Stat("Currently reading", books.count { it.status == "Reading" }.toString()); Stat("Finished", books.count { it.status == "Finished" }.toString()); Stat("Pages logged", books.filter { it.type != "Audiobook" }.sumOf { it.progress }.toString())
                    Text("Progress is based on the current values in your library.", color = Muted, fontSize = 13.sp)
                }
                "Updates" -> UpdateScreen()
                "Detail" -> if (book != null) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = { screen = "Library" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }; Spacer(Modifier.weight(1f)); IconButton(onClick = { screen = "Edit" }) { Icon(Icons.Default.Edit, "Edit") }; IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") } }
                    Cover(book, Modifier.fillMaxWidth().height(135.dp)); Text(book.title, fontSize = 28.sp, fontWeight = FontWeight.Bold); Text(book.author.ifBlank { "Unknown author" }, color = Muted); Text("${book.type}  •  ${book.status}", color = Orange)
                    Text("Progress", fontWeight = FontWeight.Bold); LinearProgressIndicator(progress = { if (book.total > 0) (book.progress.toFloat() / book.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth(), color = Orange)
                    Text("${book.progress} / ${if (book.total > 0) book.total.toString() else "?"} ${if (book.type == "Audiobook") "minutes" else "pages"}")
                    Button(onClick = { screen = "Edit" }, modifier = Modifier.fillMaxWidth()) { Text("Update progress") }
                    SectionTitle("Notes"); Text(book.notes.ifBlank { "No notes yet." }, color = Muted)
                    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Delete this book?") }, text = { Text("This removes it from your library.") }, confirmButton = { TextButton(onClick = { books = books.filterNot { it.id == book.id }; persist(books); confirmDelete = false; selected = null; screen = "Library" }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
                }
                "Edit" -> BookEditor(book, onCancel = { screen = if (book == null) "Library" else "Detail" }, onSave = ::save)
            }
        }
    }
}

@Composable private fun HomeTile(title: String, sub: String, modifier: Modifier = Modifier, click: () -> Unit) { Surface(modifier = modifier.height(112.dp).clickable(onClick = click), shape = RoundedCornerShape(16.dp), color = Panel, border = BorderStroke(1.dp, Color.DarkGray)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.Center) { Text(title, fontWeight = FontWeight.Bold, color = Orange, fontSize = 18.sp); Spacer(Modifier.height(6.dp)); Text(sub, color = Muted, fontSize = 13.sp) } } }
@Composable private fun SectionTitle(s: String) { Text(s, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
@Composable private fun Empty(s: String) { Text(s, color = Muted, modifier = Modifier.padding(vertical = 24.dp)) }
@Composable private fun Stat(label: String, value: String) { Surface(shape = RoundedCornerShape(14.dp), color = Panel, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(label); Text(value, color = Orange, fontWeight = FontWeight.Bold) } } }
@Composable private fun Cover(b: Book, modifier: Modifier = Modifier) { Box(modifier.background(Color(0xFF332115), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(if (b.type == "Audiobook") Icons.Default.Headphones else Icons.Default.MenuBook, contentDescription = null, tint = Orange, modifier = Modifier.size(42.dp)) } }
@Composable private fun BookRow(b: Book, click: () -> Unit) { Surface(Modifier.fillMaxWidth().clickable(onClick = click), shape = RoundedCornerShape(14.dp), color = Panel) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Cover(b, Modifier.size(68.dp)); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Text(b.title, fontWeight = FontWeight.Bold); Text(b.author.ifBlank { "Unknown author" }, color = Muted); Text("${b.type} · ${b.status}", color = Orange, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Orange) } } }

@Composable private fun BookEditor(existing: Book?, onCancel: () -> Unit, onSave: (Book) -> Unit) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var author by remember(existing?.id) { mutableStateOf(existing?.author ?: "") }
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: "Book") }
    var status by remember(existing?.id) { mutableStateOf(existing?.status ?: "Want to read") }
    var progress by remember(existing?.id) { mutableStateOf(existing?.progress?.toString() ?: "0") }
    var total by remember(existing?.id) { mutableStateOf(existing?.total?.takeIf { it > 0 }?.toString() ?: "") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }; SectionTitle(if (existing == null) "Add to your hoard" else "Edit book") }
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Title *") }, singleLine = true)
        OutlinedTextField(author, { author = it }, Modifier.fillMaxWidth(), label = { Text("Author") }, singleLine = true)
        Text("Format", color = Muted); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { categories.forEach { FilterChip(type == it, { type = it }, label = { Text(it) }) } }
        Text("Status", color = Muted); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { statuses.forEach { FilterChip(status == it, { status = it }, label = { Text(it) }) } }
        val unit = if (type == "Audiobook") "minutes" else "pages"
        OutlinedTextField(progress, { progress = it }, Modifier.fillMaxWidth(), label = { Text("Current $unit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(total, { total = it }, Modifier.fillMaxWidth(), label = { Text("Total $unit (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 3)
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFAA80))
        Button(onClick = {
            val p = progress.toIntOrNull(); val t = if (total.isBlank()) 0 else total.toIntOrNull()
            error = when { title.isBlank() -> "Please enter a title."; p == null || p < 0 || t == null || t < 0 -> "Enter valid non-negative whole numbers."; t > 0 && p > t -> "Progress cannot exceed the total."; else -> "" }
            if (error.isEmpty() && p != null && t != null) onSave(Book(existing?.id ?: UUID.randomUUID().toString(), title.trim(), author.trim(), type, status, p, t, notes.trim()))
        }, Modifier.fillMaxWidth()) { Text("Save book") }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}
