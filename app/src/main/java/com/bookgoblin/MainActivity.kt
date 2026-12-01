package com.bookgoblin

import android.os.Bundle
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.asImageBitmap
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

private val Orange = Color(0xFFFF7900)
private val Background = Color(0xFF101010)
private val Panel = Color(0xFF1B1B1B)
private val Muted = Color(0xFFC7BDB1)
private val categories = listOf("Book", "Manga", "Comic", "Audiobook")
private val statuses = listOf("Want to read", "Reading", "Finished", "On hold")

private data class Book(val id: String = UUID.randomUUID().toString(), val title: String, val author: String, val type: String, val status: String, val progress: Int, val total: Int, val notes: String, val cover: String = "") {
    fun json() = JSONObject().put("id", id).put("title", title).put("author", author).put("type", type).put("status", status).put("progress", progress).put("total", total).put("notes", notes).put("cover", cover)
    companion object {
        fun read(o: JSONObject) = Book(o.getString("id"), o.getString("title"), o.optString("author"), o.optString("type", "Book"), o.optString("status", "Want to read"), o.optInt("progress"), o.optInt("total"), o.optString("notes"), o.optString("cover"))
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
                "Home" -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Hero() }
                    item { Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { HomeTile("My Library", "Books, manga & comics", Icons.Default.MenuBook, Modifier.weight(1f), true) { filter = "All"; screen = "Library" }; HomeTile("Audiobooks", "Listen & track", Icons.Default.Headphones, Modifier.weight(1f)) { filter = "Audiobook"; screen = "Library" } } }
                    item { Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { HomeTile("Add a book", "Grow your hoard", Icons.Default.LibraryAdd, Modifier.weight(1f)) { selected = null; screen = "Edit" }; HomeTile("Stats", "Your reading progress", Icons.Default.BarChart, Modifier.weight(1f)) { screen = "Stats" } } }
                    item { Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) { SectionTitle("Currently reading"); Spacer(Modifier.weight(1f)); TextButton(onClick = { filter = "All"; screen = "Library" }) { Text("VIEW ALL") } } }
                    val reading = books.filter { it.status == "Reading" }
                    if (reading.isEmpty()) item { Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Panel, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF40372F))) { Column(Modifier.padding(20.dp)) { Text("Your next adventure awaits", fontWeight = FontWeight.Bold); Text("Add a book and mark it as Reading to see it here.", color = Muted, fontSize = 13.sp); TextButton(onClick = { selected = null; screen = "Edit" }) { Text("ADD A BOOK  →") } } } }
                    items(reading, key = { it.id }) { b -> Box(Modifier.padding(horizontal = 16.dp)) { BookRow(b) { selected = b.id; screen = "Detail" } } }
                }
                "Library" -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(20.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("YOUR COLLECTION", color = Orange, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp); SectionTitle("My Library") }; IconButton(onClick = { selected = null; screen = "Edit" }) { Icon(Icons.Default.AddCircle, "Add a book", tint = Orange, modifier = Modifier.size(30.dp)) } }
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp), singleLine = true, placeholder = { Text("Search your collection") }, leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(14.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf("All") + categories).forEach { c -> FilterChip(selected = filter == c, onClick = { filter = c }, label = { Text(c) }) }
                    }
                    val visible = books.filter { (filter == "All" || it.type == filter) && (it.title.contains(query, true) || it.author.contains(query, true)) }
                    if (visible.isEmpty()) Empty(if (books.isEmpty()) "Your library is empty. Tap Add to start your hoard." else "No matching books found.")
                    LazyVerticalGrid(columns = GridCells.Adaptive(105.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(vertical = 16.dp)) { items(visible, key = { it.id }) { b -> BookCard(b) { selected = b.id; screen = "Detail" } } }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { Cover(book, Modifier.width(125.dp).height(185.dp)); Column(Modifier.weight(1f)) { Text(book.title, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp); Spacer(Modifier.height(8.dp)); Text(book.author.ifBlank { "Unknown author" }, color = Muted); Spacer(Modifier.height(12.dp)); Text(book.type.uppercase(), color = Orange, fontSize = 12.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(10.dp)); Text(book.status, color = Color(0xFFFFC078)) } }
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

@Composable private fun Hero() {
    Box(Modifier.fillMaxWidth().height(330.dp)) {
        Image(painterResource(R.drawable.goblin_library), contentDescription = "A goblin reading in a cozy library", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x330D0906), Background), startY = 250f)))
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) { Text("Book", color = Color(0xFFFFD8A7), fontSize = 40.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp); Text("Goblin", color = Orange, fontSize = 40.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp) }
            Icon(Icons.Default.MenuBook, contentDescription = null, tint = Orange, modifier = Modifier.size(30.dp))
            Text("READ  •  LISTEN  •  TRACK  •  COLLECT", color = Color(0xFFFFD5AC), fontSize = 11.sp, letterSpacing = 1.sp)
        }
    }
}
@Composable private fun HomeTile(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, featured: Boolean = false, click: () -> Unit) { Surface(modifier = modifier.height(120.dp).clickable(onClick = click), shape = RoundedCornerShape(16.dp), color = if (featured) Color(0xFF39200F) else Panel, border = BorderStroke(1.dp, if (featured) Orange else Color(0xFF403B37))) { Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(icon, null, tint = Orange, modifier = Modifier.size(34.dp)); Spacer(Modifier.height(7.dp)); Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center); Text(sub, color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1) } } }
@Composable private fun SectionTitle(s: String) { Text(s, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
@Composable private fun Empty(s: String) { Text(s, color = Muted, modifier = Modifier.padding(vertical = 24.dp)) }
@Composable private fun Stat(label: String, value: String) { Surface(shape = RoundedCornerShape(14.dp), color = Panel, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0xFF39332E))) { Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(label); Text(value, color = Orange, fontWeight = FontWeight.Bold) } } }
@Composable private fun Cover(b: Book, modifier: Modifier = Modifier) {
    val bitmap = remember(b.cover) { if (b.cover.isNotBlank() && !b.cover.startsWith("https://")) BitmapFactory.decodeFile(b.cover)?.asImageBitmap() else null }
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF63381B), Color(0xFF23170F), Color(0xFF16110D))), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF68442C), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        if (b.cover.startsWith("https://covers.openlibrary.org/")) AsyncImage(model = b.cover, contentDescription = "Cover of ${b.title}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
        else if (bitmap != null) Image(bitmap, contentDescription = "Cover of ${b.title}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
        else Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(if (b.type == "Audiobook") Icons.Default.Headphones else Icons.Default.MenuBook, contentDescription = null, tint = Orange, modifier = Modifier.size(28.dp)); Spacer(Modifier.height(8.dp)); Text(b.title, color = Color(0xFFFFD4A2), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
    }
}
@Composable private fun BookCard(b: Book, click: () -> Unit) { Column(Modifier.fillMaxWidth().clickable(onClick = click)) { Cover(b, Modifier.fillMaxWidth().aspectRatio(.68f)); Spacer(Modifier.height(8.dp)); Text(b.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(b.author.ifBlank { "Unknown author" }, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
@Composable private fun BookRow(b: Book, click: () -> Unit) { Surface(Modifier.fillMaxWidth().clickable(onClick = click), shape = RoundedCornerShape(14.dp), color = Panel, border = BorderStroke(1.dp, Color(0xFF40372F))) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Cover(b, Modifier.width(68.dp).height(96.dp)); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Text(b.title, fontWeight = FontWeight.Bold); Text(b.author.ifBlank { "Unknown author" }, color = Muted); Spacer(Modifier.height(10.dp)); LinearProgressIndicator(progress = { if (b.total > 0) (b.progress.toFloat() / b.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange); Text(if (b.total > 0) "${b.progress} / ${b.total}" else "${b.progress} logged", color = Muted, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Orange) } } }

@Composable private fun BookEditor(existing: Book?, onCancel: () -> Unit, onSave: (Book) -> Unit) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var author by remember(existing?.id) { mutableStateOf(existing?.author ?: "") }
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: "Book") }
    var status by remember(existing?.id) { mutableStateOf(existing?.status ?: "Want to read") }
    var progress by remember(existing?.id) { mutableStateOf(existing?.progress?.toString() ?: "0") }
    var total by remember(existing?.id) { mutableStateOf(existing?.total?.takeIf { it > 0 }?.toString() ?: "") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var error by remember { mutableStateOf("") }
    var lookupEnabled by remember(existing?.id) { mutableStateOf(existing == null) }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var lookupStatus by remember { mutableStateOf("") }
    var showResults by remember { mutableStateOf(false) }
    LaunchedEffect(title, lookupEnabled) {
        val query = title.trim()
        results = emptyList()
        if (!lookupEnabled || query.length < 3) { lookupStatus = ""; return@LaunchedEffect }
        lookupStatus = "Searching Open Library…"
        delay(700)
        try {
            results = withContext(Dispatchers.IO) { searchOpenLibrary(query) }
            showResults = true
            lookupStatus = if (results.isEmpty()) "No results found. You can enter the details yourself." else "Choose a matching book"
        } catch (_: java.io.IOException) { lookupStatus = "Search unavailable. Check your connection or enter details manually."; showResults = false }
        catch (_: org.json.JSONException) { lookupStatus = "Couldn’t read the search results. You can enter details manually."; showResults = false }
    }
    var cover by remember(existing?.id) { mutableStateOf(existing?.cover ?: "") }
    val context = LocalContext.current
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val source = context.contentResolver.openInputStream(uri) ?: error("Missing image")
                val bitmap = source.use { BitmapFactory.decodeStream(it) } ?: error("Invalid image")
                val scaled = if (bitmap.width > 1000 || bitmap.height > 1500) {
                    val scale = minOf(1000f / bitmap.width, 1500f / bitmap.height)
                    android.graphics.Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
                } else bitmap
                val folder = File(context.filesDir, "covers").apply { mkdirs() }
                val file = File(folder, "${UUID.randomUUID()}.jpg")
                file.outputStream().use { check(scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it)) }
                cover = file.absolutePath
                error = ""
            } catch (_: Exception) { error = "Couldn’t open that image. Please choose another." }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }; SectionTitle(if (existing == null) "Add to your hoard" else "Edit book") }
        OutlinedTextField(title, { title = it; lookupEnabled = true }, Modifier.fillMaxWidth(), label = { Text("Title *") }, singleLine = true)
        Text("Titles are searched on Open Library as you type.", color = Muted, fontSize = 12.sp)
        if (lookupStatus.isNotBlank()) Text(lookupStatus, color = Muted, fontSize = 12.sp)
        if (showResults && results.isNotEmpty()) {
            results.forEach { result ->
                Surface(Modifier.fillMaxWidth().clickable {
                    lookupEnabled = false
                    title = result.title
                    author = result.author
                    if (result.pages != null && (total.isBlank() || total == "0") && type != "Audiobook") total = result.pages.toString()
                    if (result.coverUrl != null) cover = result.coverUrl
                    showResults = false
                    lookupStatus = "Details added from Open Library. You can edit them below."
                }, shape = RoundedCornerShape(10.dp), color = Panel, border = BorderStroke(1.dp, Color(0xFF40372F))) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (result.coverUrl != null) AsyncImage(model = result.coverUrl, contentDescription = null, modifier = Modifier.width(45.dp).height(64.dp).clip(RoundedCornerShape(5.dp)), contentScale = ContentScale.Crop)
                        else Box(Modifier.width(45.dp).height(64.dp).background(Color(0xFF332115)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MenuBook, null, tint = Orange) }
                        Spacer(Modifier.width(12.dp))
                        Column { Text(result.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(listOfNotNull(result.author.takeIf { it.isNotBlank() }, result.year?.toString()).joinToString(" · "), color = Muted, fontSize = 12.sp) }
                    }
                }
            }
            TextButton(onClick = { showResults = false; lookupEnabled = false; lookupStatus = "" }) { Text("Enter details manually") }
        }
        OutlinedTextField(author, { author = it }, Modifier.fillMaxWidth(), label = { Text("Author") }, singleLine = true)
        OutlinedButton(onClick = { pickCover.launch("image/*") }) { Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp)); Text(if (cover.isBlank()) "Add cover image" else "Change cover image") }
        if (cover.isNotBlank()) Text("Cover selected", color = Muted, fontSize = 12.sp)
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
            if (error.isEmpty() && p != null && t != null) onSave(Book(existing?.id ?: UUID.randomUUID().toString(), title.trim(), author.trim(), type, status, p, t, notes.trim(), cover))
        }, Modifier.fillMaxWidth()) { Text("Save book") }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}
