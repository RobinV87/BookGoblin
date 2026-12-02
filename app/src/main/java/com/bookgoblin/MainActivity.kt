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

private val Orange = Color(0xFFFF7900)
private val Background = Color(0xFF101010)
private val Panel = Color(0xFF1B1B1B)
private val Muted = Color(0xFFC7BDB1)
private val ownershipFormats = listOf("Paperback", "Hardcover", "Physical (other)", "EPUB", "PDF", "Kindle", "Audiobook", "Other digital")
private val categories = listOf("Book", "Manga", "Comic", "Audiobook")
private val statuses = listOf("Want to read", "Reading", "Finished", "On hold")

private data class ReadingEntry(val date: String, val amount: Int, val unit: String) {
    fun json() = JSONObject().put("date", date).put("amount", amount).put("unit", unit)
    companion object { fun read(o: JSONObject) = ReadingEntry(o.getString("date"), o.getInt("amount"), o.getString("unit")) }
}
private data class Book(val id: String = UUID.randomUUID().toString(), val title: String, val author: String, val type: String, val status: String, val progress: Int, val total: Int, val notes: String, val cover: String = "", val series: String = "", val seriesNumber: Int = 0, val genre: String = "", val rating: Int = 0, val favorite: Boolean = false, val lists: String = "", val history: List<ReadingEntry> = emptyList(), val year: Int = 0, val workKey: String = "", val description: String = "", val wanted: Boolean = false, val priority: String = "Normal", val priceCents: Long = -1, val purchaseLink: String = "", val preferredFormat: String = "", val journal: List<JournalNote> = emptyList(), val coverLocked: Boolean = false, val ownedFormats: Set<String> = emptySet(), val isbn: String = "") {
    fun json() = JSONObject().put("id", id).put("title", title).put("author", author).put("type", type).put("status", status).put("progress", progress).put("total", total).put("notes", notes).put("cover", cover).put("series", series).put("seriesNumber", seriesNumber).put("genre", genre).put("rating", rating).put("favorite", favorite).put("lists", lists).put("year", year).put("workKey", workKey).put("description", description).put("wanted", wanted).put("priority", priority).put("priceCents", priceCents).put("purchaseLink", purchaseLink).put("preferredFormat", preferredFormat).put("coverLocked", coverLocked).put("ownedFormats", JSONArray(ownedFormats.toList())).put("isbn", isbn).put("journal", JSONArray().apply { journal.forEach { put(it.json()) } }).put("history", JSONArray().apply { history.forEach { put(it.json()) } })
    companion object {
        fun read(o: JSONObject): Book {
            val entries = o.optJSONArray("history") ?: JSONArray()
            return Book(o.getString("id"), o.getString("title"), o.optString("author"), o.optString("type", "Book"), o.optString("status", "Want to read"), o.optInt("progress"), o.optInt("total"), o.optString("notes"), o.optString("cover"), o.optString("series"), o.optInt("seriesNumber"), o.optString("genre"), o.optInt("rating"), o.optBoolean("favorite"), o.optString("lists"), List(entries.length()) { ReadingEntry.read(entries.getJSONObject(it)) }, o.optInt("year").coerceIn(0, 9999), o.optString("workKey"), o.optString("description"), o.optBoolean("wanted"), o.optString("priority", "Normal"), o.optLong("priceCents", -1), o.optString("purchaseLink"), o.optString("preferredFormat"), readJournal(o.optJSONArray("journal")), o.optBoolean("coverLocked"), o.optJSONArray("ownedFormats")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet(), o.optString("isbn"))
        }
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
                    App(initial, prefs) { books -> check(prefs.edit().putString("books", JSONArray().apply { books.forEach { put(it.json()) } }.toString()).commit()) }
                }
            }
        }
    }
}

@Composable
private fun App(initial: List<Book>, prefs: android.content.SharedPreferences, persistAll: (List<Book>) -> Unit) {
    var books by remember { mutableStateOf(initial.filterNot { it.wanted }) }
    var wishlist by remember { mutableStateOf(initial.filter { it.wanted }) }
    var wishlistMode by remember { mutableStateOf(false) }
    var wishlistMessage by remember { mutableStateOf("") }
    fun persist(next: List<Book>) = persistAll(next + wishlist)
    fun saveWishlist(next: List<Book>) { persistAll(books + next); wishlist = next }
    fun sameWork(a: Book, b: Book): Boolean = (a.workKey.isNotBlank() && a.workKey == b.workKey) || (a.title.trim().equals(b.title.trim(), true) && a.author.trim().equals(b.author.trim(), true))
    var favoriteAuthors by remember { mutableStateOf(prefs.getStringSet("favoriteAuthors", emptySet())?.toSet() ?: emptySet()) }
    var authorPage by remember { mutableStateOf("") }
    var seriesPage by remember { mutableStateOf("") }
    val metadataScope = rememberCoroutineScope()
    var metadataStatus by remember { mutableStateOf("") }
    var metadataBusy by remember { mutableStateOf(false) }
    var scanOnEntry by remember { mutableStateOf(false) }
    var suggestedBook by remember { mutableStateOf<BookResult?>(null) }
    fun toggleAuthor(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val existing = favoriteAuthors.firstOrNull { it.equals(clean, true) }
        val next = if (existing != null) favoriteAuthors - existing else favoriteAuthors + clean
        if (prefs.edit().putStringSet("favoriteAuthors", next).commit()) favoriteAuthors = next
    }
    var screen by remember { mutableStateOf("Home") }
    var journalBook by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var listFilter by remember { mutableStateOf("All lists") }
    var authorFilter by remember { mutableStateOf("Any") }
    var genreFilter by remember { mutableStateOf("Any") }
    var yearFilter by remember { mutableStateOf("Any") }
    var statusFilter by remember { mutableStateOf("Any") }
    var seriesFilter by remember { mutableStateOf("Any") }
    var ratingFilter by remember { mutableStateOf("Any") }
    var sort by remember { mutableStateOf("Recently added") }
    var filtersOpen by remember { mutableStateOf(false) }
    fun clearFilters() { filter = "All"; listFilter = "All lists"; authorFilter = "Any"; genreFilter = "Any"; yearFilter = "Any"; statusFilter = "Any"; seriesFilter = "Any"; ratingFilter = "Any" }
    var confirmDelete by remember { mutableStateOf(false) }
    fun save(b: Book) {
        if (wishlistMode) {
            if (books.any { sameWork(it, b) } || wishlist.any { sameWork(it, b) }) wishlistMessage = "Already in your library or wishlist."
            else { saveWishlist(wishlist + b.copy(wanted = true, progress = 0, history = emptyList(), status = "Want to read")); wishlistMessage = "Added to wishlist." }
            wishlistMode = false; suggestedBook = null; screen = "Wishlist"; return
        }
        val duplicate = books.find { it.id != b.id && sameWork(it,b) }
        if(duplicate != null && books.none { it.id == b.id }) { val next=books.map { if(it.id==duplicate.id)it.copy(ownedFormats=it.ownedFormats+b.ownedFormats,isbn=it.isbn.ifBlank{b.isbn}) else it };persist(next);books=next;selected=duplicate.id;screen="Detail";return }
        val previous = books.find { it.id == b.id }
        val delta = if (previous != null && previous.type == b.type) b.progress - previous.progress else 0
        val preserved = if (previous != null) b.copy(journal = previous.journal) else b
        val updated = if (delta > 0) preserved.copy(history = preserved.history + ReadingEntry(LocalDate.now().toString(), delta, if (b.type == "Audiobook") "minutes" else "pages")) else preserved
        val next = if (previous != null) books.map { if (it.id == b.id) updated else it } else books + updated
        persist(next); books = next; selected = b.id; screen = "Detail"
    }
    val coverContext = LocalContext.current.applicationContext
    val remoteCovers = books.map { it.id to it.cover }.filter { it.second.startsWith("https://covers.openlibrary.org/") }
    LaunchedEffect(remoteCovers) {
        for ((id, url) in remoteCovers) {
            val local = withContext(Dispatchers.IO) { CoverStorage.download(coverContext, url) } ?: continue
            if (books.any { it.id == id && it.cover == url }) {
                val next = books.map { if (it.id == id && it.cover == url) it.copy(cover = local) else it }
                persist(next)
                books = next
            }
        }
    }
    val book = books.find { it.id == selected }
    BackHandler(enabled = screen == "Edit" || screen == "Detail" || screen == "Author" || screen == "Series" || screen == "Collection") { if (screen == "Collection") screen = "Home" else if (screen == "Edit" && wishlistMode) { wishlistMode = false; suggestedBook = null; screen = "Wishlist" } else screen = if (screen == "Series") "Detail" else if (screen == "Author") "Authors" else if (screen == "Edit" && book != null) "Detail" else "Library" }
    Scaffold(containerColor = Background, bottomBar = {
        if (screen !in listOf("Edit", "Detail", "Journal")) NavigationBar(containerColor = Color(0xFF161616)) {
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
                    item { Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { HomeTile("My Library", "Books, manga & comics", Icons.Default.MenuBook, Modifier.weight(1f), true) { filter = "All"; screen = "Library" }; HomeTile("My Collection", "Physical & digital", Icons.Default.LibraryBooks, Modifier.weight(1f)) { screen = "Collection" } } }
                    item { Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { HomeTile("Add a book", "Grow your hoard", Icons.Default.LibraryAdd, Modifier.weight(1f)) { selected = null; screen = "Edit" }; HomeTile("Stats", "Your reading progress", Icons.Default.BarChart, Modifier.weight(1f)) { screen = "Stats" } } }
                    item { Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { HomeTile("Scriptorium", "${books.sumOf { it.journal.size }} notes", Icons.Default.Edit, Modifier.weight(1f)) { journalBook = null; screen = "Journal" }; HomeTile("Wishlist", "${wishlist.size} wanted", Icons.Default.FavoriteBorder, Modifier.weight(1f)) { screen = "Wishlist" } } }
                    item { Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { HomeTile("Favorite Authors", "${favoriteAuthors.size} favorites", Icons.Default.Person, Modifier.weight(1f)) { screen = "Authors" }; HomeTile("Scan ISBN", "Scan a book barcode", Icons.Default.Search, Modifier.weight(1f)) { selected = null; suggestedBook = null; wishlistMode = false; scanOnEntry = true; screen = "Edit" } } }
                    item { Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) { SectionTitle("Currently reading"); Spacer(Modifier.weight(1f)); TextButton(onClick = { filter = "All"; screen = "Library" }) { Text("VIEW ALL") } } }
                    val reading = books.filter { it.status == "Reading" }
                    if (reading.isEmpty()) item { Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Panel, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF40372F))) { Column(Modifier.padding(20.dp)) { Text("Your next adventure awaits", fontWeight = FontWeight.Bold); Text("Add a book and mark it as Reading to see it here.", color = Muted, fontSize = 13.sp); TextButton(onClick = { selected = null; screen = "Edit" }) { Text("ADD A BOOK  →") } } } }
                    items(reading, key = { it.id }) { b -> Box(Modifier.padding(horizontal = 16.dp)) { BookRow(b) { selected = b.id; screen = "Detail" } } }
                }
                "Collection" -> OwnershipCollection(books, onBack = { screen = "Home" }, onOpen = { selected = it.id; screen = "Detail" })
                "Library" -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(20.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("YOUR COLLECTION", color = Orange, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp); SectionTitle("My Library") }; IconButton(onClick = { selected = null; screen = "Edit" }) { Icon(Icons.Default.AddCircle, "Add a book", tint = Orange, modifier = Modifier.size(30.dp)) } }
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp), singleLine = true, placeholder = { Text("Search your collection") }, leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(14.dp))
                    val customLists = books.flatMap { tags(it.lists) }.distinctBy { it.lowercase() }.sorted()
                    val active = listOf(filter != "All", listFilter != "All lists", authorFilter != "Any", genreFilter != "Any", yearFilter != "Any", statusFilter != "Any", seriesFilter != "Any", ratingFilter != "Any").count { it }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { filtersOpen = true }) { Icon(Icons.Default.FilterList, null); Spacer(Modifier.width(6.dp)); Text(if (active == 0) "Filters" else "Filters ($active)") }
                        Box(Modifier.weight(1f)) { LibraryChoice("Sort", sort, listOf("Recently added", "Oldest added", "Title A–Z", "Title Z–A", "Author A–Z", "Newest publication", "Oldest publication", "Highest rating", "Series order"), { sort = it }) }
                    }
                    if (filtersOpen) AlertDialog(onDismissRequest = { filtersOpen = false }, title = { Text("Library filters") }, text = {
                        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LibraryChoice("Format", filter, listOf("All") + categories, { filter = it })
                            LibraryChoice("Status", statusFilter, listOf("Any") + statuses, { statusFilter = it })
                            LibraryChoice("Author", authorFilter, listOf("Any", "Favorite authors") + books.flatMap { tags(it.author) }.distinctBy { it.lowercase() }.sorted(), { authorFilter = it })
                            LibraryChoice("Genre", genreFilter, listOf("Any", "Unknown") + books.flatMap { tags(it.genre) }.distinctBy { it.lowercase() }.sorted(), { genreFilter = it })
                            LibraryChoice("Publication year", yearFilter, listOf("Any", "Unknown") + books.map { it.year }.filter { it > 0 }.distinct().sortedDescending().map { it.toString() }, { yearFilter = it })
                            LibraryChoice("Series", seriesFilter, listOf("Any", "Standalone") + books.map { it.series.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.sorted(), { seriesFilter = it })
                            LibraryChoice("Rating", ratingFilter, listOf("Any", "Unrated", "1+", "2+", "3+", "4+", "5+"), { ratingFilter = it })
                            LibraryChoice("List", listFilter, listOf("All lists", "Favorites", "Want to read", "Series") + customLists, { listFilter = it })
                        }
                    }, confirmButton = { TextButton(onClick = { filtersOpen = false }) { Text("Done") } }, dismissButton = { TextButton(onClick = { clearFilters() }) { Text("Reset all") } })
                    val matches = books.filter { b ->
                        (filter == "All" || b.type == filter) &&
                        (query.isBlank() || listOf(b.title, b.author, b.series, b.genre, b.lists, b.year.toString()).any { it.contains(query, true) }) &&
                        (statusFilter == "Any" || b.status == statusFilter) &&
                        (authorFilter == "Any" || if (authorFilter == "Favorite authors") favoriteAuthors.any { it.equals(b.author.trim(), true) || tags(b.author).any { a -> a.equals(it, true) } } else tags(b.author).any { it.equals(authorFilter, true) }) &&
                        (genreFilter == "Any" || if (genreFilter == "Unknown") b.genre.isBlank() else tags(b.genre).any { it.equals(genreFilter, true) }) &&
                        (yearFilter == "Any" || if (yearFilter == "Unknown") b.year == 0 else b.year.toString() == yearFilter) &&
                        (seriesFilter == "Any" || if (seriesFilter == "Standalone") b.series.isBlank() else b.series.equals(seriesFilter, true)) &&
                        (ratingFilter == "Any" || if (ratingFilter == "Unrated") b.rating == 0 else b.rating >= (ratingFilter.removeSuffix("+").toIntOrNull() ?: 0)) &&
                        when (listFilter) { "All lists" -> true; "Favorites" -> b.favorite; "Want to read" -> b.status == "Want to read"; "Series" -> b.series.isNotBlank(); else -> tags(b.lists).any { it.equals(listFilter, true) } }
                    }
                    val visible = when (sort) {
                        "Oldest added" -> matches
                        "Title A–Z" -> matches.sortedBy { it.title.lowercase() }
                        "Title Z–A" -> matches.sortedByDescending { it.title.lowercase() }
                        "Author A–Z" -> matches.sortedBy { it.author.lowercase() }
                        "Newest publication" -> matches.sortedByDescending { it.year }
                        "Oldest publication" -> matches.sortedBy { if (it.year == 0) Int.MAX_VALUE else it.year }
                        "Highest rating" -> matches.sortedByDescending { it.rating }
                        "Series order" -> matches.sortedWith(compareBy<Book> { it.series.ifBlank { "\uffff" }.lowercase() }.thenBy { if (it.seriesNumber == 0) Int.MAX_VALUE else it.seriesNumber }.thenBy { it.title.lowercase() })
                        else -> matches.asReversed()
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("${visible.size} of ${books.size} books", color = Muted, fontSize = 12.sp); Spacer(Modifier.weight(1f)); if (active > 0 || query.isNotBlank()) TextButton(onClick = { clearFilters(); query = "" }) { Text("Clear") } }
                    if (visible.isEmpty()) Empty(if (books.isEmpty()) "Your library is empty. Tap Add to start your hoard." else "No matching books found.")
                    LazyVerticalGrid(columns = GridCells.Adaptive(105.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(vertical = 16.dp)) { items(visible, key = { it.id }) { b -> BookCard(b) { selected = b.id; screen = "Detail" } } }
                }
                "Journal" -> JournalScreen(books, journalBook, onBack = { screen = if (journalBook == null) "Home" else "Detail" }, onUpdate = { id, notes -> val next = books.map { if (it.id == id) it.copy(journal = notes) else it }; persist(next); books = next })
                "Wishlist" -> WishlistScreen(wishlist, wishlistMessage, onAdd = { wishlistMode = true; suggestedBook = null; selected = null; screen = "Edit" }, onChange = { entry -> saveWishlist(wishlist.map { if (it.id == entry.id) entry else it }) }, onRemove = { entry -> saveWishlist(wishlist.filterNot { it.id == entry.id }) }, onAcquire = { entry ->
                    if (books.any { sameWork(it, entry) }) wishlistMessage = "Already owned. Remove the wishlist entry if desired."
                    else { val next = books + entry.copy(wanted = false, status = "Want to read"); val remaining = wishlist.filterNot { it.id == entry.id }; persistAll(next + remaining); books = next; wishlist = remaining; wishlistMessage = "Moved to library." }
                })
                "Authors" -> LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { SectionTitle("Favorite authors"); Text("Follow authors from your library.", color = Muted) }
                    val names = (favoriteAuthors + books.map { it.author.trim() }.filter { it.isNotBlank() }).distinctBy { it.lowercase() }.sortedWith(compareBy<String> { name -> favoriteAuthors.none { it.equals(name, true) } }.thenBy { it.lowercase() })
                    items(names) { name ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f).clickable { authorPage = name; screen = "Author" })
                            TextButton(onClick = { toggleAuthor(name) }) { Text(if (favoriteAuthors.any { it.equals(name, true) }) "★" else "☆") }
                        }
                    }
                }
                "Author" -> AuthorBooks(authorPage, books, favoriteAuthors.any { it.equals(authorPage, true) }, { toggleAuthor(authorPage) }, onOpen = { selected = it.id; screen = "Detail" }, onBack = { screen = "Authors" }, onWish = { result -> wishlistMode = true; suggestedBook = result; selected = null; screen = "Edit" }, onAdd = { result ->
                    wishlistMode = false; suggestedBook = result; selected = null; screen = "Edit"
                })
                "Series" -> LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { TextButton(onClick = { screen = "Detail" }) { Text("← Back") }; SectionTitle(seriesPage); Text("In your library", color = Orange) }
                    items(books.filter { it.series.equals(seriesPage, true) }.sortedBy { if (it.seriesNumber == 0) Int.MAX_VALUE else it.seriesNumber }) { entry -> BookRow(entry) { selected = entry.id; screen = "Detail" } }
                }
                "Stats" -> ReadingAnalytics(books, prefs, wishlist)
                "Updates" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                    BackupPanel(booksJson = { JSONArray().apply { (books + wishlist).forEach { put(it.json()) } }.toString() }, onRestore = { restored ->
                        val arr = JSONArray(restored); val next = List(arr.length()) { Book.read(arr.getJSONObject(it)) }
                        persistAll(next); books = next.filterNot { it.wanted }; wishlist = next.filter { it.wanted }; selected = null
                    })
                    UpdatePanelContent()
                }
                "Detail" -> if (book != null) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = { screen = "Library" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }; Spacer(Modifier.weight(1f)); IconButton(onClick = { screen = "Edit" }) { Icon(Icons.Default.Edit, "Edit") }; IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") } }
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { Cover(book, Modifier.width(125.dp).height(185.dp)); Column(Modifier.weight(1f)) { Text(book.title, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp); Spacer(Modifier.height(8.dp)); Text(book.author.ifBlank { "Unknown author" }, color = if (book.author.isBlank()) Muted else Orange, modifier = Modifier.clickable(enabled = book.author.isNotBlank()) { authorPage = book.author; screen = "Author" }); Spacer(Modifier.height(12.dp)); Text(book.type.uppercase(), color = Orange, fontSize = 12.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(10.dp)); Text(book.status, color = Color(0xFFFFC078)) } }
                    if (book.author.isNotBlank()) { Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = { toggleAuthor(book.author) }) { Text(if (favoriteAuthors.any { it.equals(book.author.trim(), true) }) "★ Favorite author" else "☆ Favorite author") }; TextButton(onClick = { authorPage = book.author; screen = "Author" }) { Text("Also wrote →") } } }
                    SectionTitle("About this book")
                    Text(book.description.ifBlank { "No description saved. Refresh metadata to look it up." }, color = Muted)
                    TextButton(enabled = !metadataBusy, onClick = {
                        metadataBusy = true; metadataStatus = "Looking up metadata…"
                        metadataScope.launch {
                            try {
                                val found = withContext(Dispatchers.IO) { loadWork(book.workKey, book.title, book.author) }
                                if (found != null) {
                                    val next = books.map { current -> if (current.id == book.id && current.title == book.title && current.author == book.author) current.copy(workKey = found.key, description = current.description.ifBlank { found.description }, year = if (current.year == 0) found.year?.takeIf { it in 1..9999 } ?: 0 else current.year) else current }
                                    persist(next); books = next; metadataStatus = if (found.description.isBlank()) "No description available." else "Metadata saved."
                                } else metadataStatus = "No exact matching work found."
                            } catch (_: java.io.IOException) { metadataStatus = "Metadata lookup unavailable." }
                            catch (_: org.json.JSONException) { metadataStatus = "Could not read metadata." }
                            finally { metadataBusy = false }
                        }
                    }) { Text("Refresh metadata") }
                    if (metadataStatus.isNotBlank()) Text(metadataStatus, color = Muted)
                    Text("Owned formats: "+book.ownedFormats.sorted().joinToString(", ").ifBlank{"Not specified"},color=Muted)
                    if(book.isbn.isNotBlank())Text("ISBN: "+book.isbn,color=Muted)
                    Text("Progress", fontWeight = FontWeight.Bold); LinearProgressIndicator(progress = { if (book.total > 0) (book.progress.toFloat() / book.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth(), color = Orange)
                    Text("${book.progress} / ${if (book.total > 0) book.total.toString() else "?"} ${if (book.type == "Audiobook") "minutes" else "pages"}")
                    Button(onClick = { screen = "Edit" }, modifier = Modifier.fillMaxWidth()) { Text("Update progress") }
                    if (book.series.isNotBlank()) Text("Series: ${book.series}" + if (book.seriesNumber > 0) " · #${book.seriesNumber}" else "", color = Orange, modifier = Modifier.clickable { seriesPage = book.series; screen = "Series" })
                    if (book.year > 0) Text("First published: ${book.year}", color = Muted)
                    if (book.genre.isNotBlank()) Text("Genre: ${book.genre}", color = Muted)
                    if (book.rating > 0) Text("Rating: ${"★".repeat(book.rating)}${"☆".repeat(5 - book.rating)}", color = Orange)
                    if (book.favorite) Text("♥ Favorite", color = Orange)
                    if (book.lists.isNotBlank()) Text("Lists: ${book.lists}", color = Muted)
                    SectionTitle("Notes"); Text(book.notes.ifBlank { "No notes yet." }, color = Muted)
                    TextButton(onClick = { journalBook = book.id; screen = "Journal" }) { Text("Open notebook · ${book.journal.size} notes") }
                    SectionTitle("Reading history")
                    if (book.history.isEmpty()) Text("No recorded progress yet.", color = Muted)
                    book.history.asReversed().take(20).forEach { Text("${it.date}  ·  +${it.amount} ${it.unit}", color = Muted) }
                    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Delete this book?") }, text = { Text("This removes it from your library.") }, confirmButton = { TextButton(onClick = { books = books.filterNot { it.id == book.id }; persist(books); confirmDelete = false; selected = null; screen = "Library" }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
                }
                "Edit" -> BookEditor(book, onCancel = { suggestedBook = null; screen = if (wishlistMode) "Wishlist" else if (book == null) "Library" else "Detail"; wishlistMode = false }, onSave = { saved -> suggestedBook = null; save(saved) }, suggestion = suggestedBook, scanOnEntry = scanOnEntry, onScanStarted = { scanOnEntry = false })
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
    val coverData = remember(b.cover) {
        when {
            b.cover.startsWith("https://covers.openlibrary.org/") -> b.cover
            b.cover.isNotBlank() && !b.cover.contains("://") -> File(b.cover)
            else -> null
        }
    }
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF63381B), Color(0xFF23170F), Color(0xFF16110D))), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF68442C), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(if (b.type == "Audiobook") Icons.Default.Headphones else Icons.Default.MenuBook, contentDescription = null, tint = Orange, modifier = Modifier.size(28.dp)); Spacer(Modifier.height(8.dp)); Text(b.title, color = Color(0xFFFFD4A2), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        if (coverData != null) AsyncImage(model = coverData, contentDescription = "Cover of ${b.title}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
    }
}
@Composable private fun BookCard(b: Book, click: () -> Unit) { Column(Modifier.fillMaxWidth().clickable(onClick = click)) { Cover(b, Modifier.fillMaxWidth().aspectRatio(.68f)); Spacer(Modifier.height(8.dp)); Text(b.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(b.author.ifBlank { "Unknown author" }, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
@Composable private fun BookRow(b: Book, click: () -> Unit) { Surface(Modifier.fillMaxWidth().clickable(onClick = click), shape = RoundedCornerShape(14.dp), color = Panel, border = BorderStroke(1.dp, Color(0xFF40372F))) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Cover(b, Modifier.width(68.dp).height(96.dp)); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Text(b.title, fontWeight = FontWeight.Bold); Text(b.author.ifBlank { "Unknown author" }, color = Muted); Spacer(Modifier.height(10.dp)); LinearProgressIndicator(progress = { if (b.total > 0) (b.progress.toFloat() / b.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange); Text(if (b.total > 0) "${b.progress} / ${b.total}" else "${b.progress} logged", color = Muted, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Orange) } } }

@Composable private fun BookEditor(existing: Book?, onCancel: () -> Unit, onSave: (Book) -> Unit, suggestion: BookResult? = null, scanOnEntry: Boolean = false, onScanStarted: () -> Unit = {}) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: suggestion?.title ?: "") }
    var author by remember(existing?.id) { mutableStateOf(existing?.author ?: suggestion?.author ?: "") }
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: "Book") }
    var ownedFormats by remember(existing?.id) { mutableStateOf(existing?.ownedFormats ?: emptySet<String>()) }
    var isbn by remember(existing?.id) { mutableStateOf(existing?.isbn ?: "") }
    var status by remember(existing?.id) { mutableStateOf(existing?.status ?: "Want to read") }
    var progress by remember(existing?.id) { mutableStateOf(existing?.progress?.toString() ?: "0") }
    var total by remember(existing?.id) { mutableStateOf(existing?.total?.takeIf { it > 0 }?.toString() ?: "") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var series by remember(existing?.id) { mutableStateOf(existing?.series ?: "") }
    var seriesNumber by remember(existing?.id) { mutableStateOf(existing?.seriesNumber?.takeIf { it > 0 }?.toString() ?: "") }
    var workKey by remember(existing?.id) { mutableStateOf(existing?.workKey ?: suggestion?.workKey ?: "") }
    var description by remember(existing?.id) { mutableStateOf(existing?.description ?: "") }
    LaunchedEffect(workKey) {
        if (workKey.isNotBlank() && description.isBlank()) {
            try { val details = withContext(Dispatchers.IO) { loadWork(workKey, "", "") }; if (description.isBlank()) description = details?.description ?: "" }
            catch (_: java.io.IOException) {} catch (_: org.json.JSONException) {}
        }
    }
    var year by remember(existing?.id) { mutableStateOf(existing?.year?.takeIf { it > 0 }?.toString() ?: suggestion?.year?.takeIf { it > 0 }?.toString() ?: "") }
    var genre by remember(existing?.id) { mutableStateOf(existing?.genre ?: suggestion?.genres ?: "") }
    var rating by remember(existing?.id) { mutableIntStateOf(existing?.rating ?: 0) }
    var favorite by remember(existing?.id) { mutableStateOf(existing?.favorite ?: false) }
    var lists by remember(existing?.id) { mutableStateOf(existing?.lists ?: "") }
    var error by remember { mutableStateOf("") }
    var lookupEnabled by remember(existing?.id) { mutableStateOf(existing == null && suggestion == null) }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var lookupStatus by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(SearchMode.All) }
    var searchQuery by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var showResults by remember { mutableStateOf(false) }
    val lookupScope = rememberCoroutineScope()
    var selectedLookup by remember { mutableStateOf(0) }
    var detailStatus by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery, searchMode, lookupEnabled) {
        val query = searchQuery.trim()
        results = emptyList()
        if (!lookupEnabled || query.length < 3) { lookupStatus = ""; return@LaunchedEffect }
        lookupStatus = "Searching Open Library…"
        delay(700)
        try {
            results = withContext(Dispatchers.IO) { searchOpenLibrary(query, searchMode) }
            showResults = true
            lookupStatus = if (results.isEmpty()) "No results found. You can enter the details yourself." else "Choose a matching book"
        } catch (_: java.io.IOException) { lookupStatus = "Search unavailable. Check your connection or enter details manually."; showResults = false }
        catch (_: org.json.JSONException) { lookupStatus = "Couldn’t read the search results. You can enter details manually."; showResults = false }
    }
    var cover by remember(existing?.id) { mutableStateOf(existing?.cover ?: suggestion?.coverUrl ?: "") }
    var coverLocked by remember(existing?.id) { mutableStateOf(existing?.coverLocked ?: false) }
    var gallery by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var isbnBusy by remember { mutableStateOf(false) }
    fun findIsbn(raw: String) {
        val code=validIsbn(raw)
        if(code==null){error="Invalid ISBN checksum";return}
        isbn=code;isbnBusy=true;error=""
        lookupScope.launch {
            try { val result=withContext(Dispatchers.IO){lookupIsbn(code)}
                if(result==null)error="No edition found for ISBN" else {
                    title=result.title;author=result.author;workKey=result.workKey.orEmpty();description="";year=result.year?.toString().orEmpty()
                    if(type!="Audiobook" && total.isBlank())total=result.pages?.toString().orEmpty()
                    if(!coverLocked && result.coverUrl!=null)cover=result.coverUrl
                    ownedFormats=ownedFormats+"Physical (other)";lookupEnabled=false;showResults=false
                }
            } catch(e:kotlinx.coroutines.CancellationException){throw e} catch(e:Exception){error="ISBN lookup unavailable. Enter details manually."} finally{isbnBusy=false}
        }
    }
    val scanner=rememberLauncherForActivityResult(com.journeyapps.barcodescanner.ScanContract()){ result -> result.contents?.let{findIsbn(it)} }
    LaunchedEffect(scanOnEntry) { if(scanOnEntry) { onScanStarted(); scanner.launch(com.journeyapps.barcodescanner.ScanOptions().apply { setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.EAN_13); setPrompt("Scan book ISBN barcode"); setBeepEnabled(false); setOrientationLocked(false) }) } }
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
                coverLocked = true
                error = ""
            } catch (_: Exception) { error = "Couldn’t open that image. Please choose another." }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }; SectionTitle(if (existing == null) "Add to your hoard" else "Edit book") }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SearchMode.entries.forEach { mode -> FilterChip(searchMode == mode, { searchMode = mode; lookupEnabled = true; selectedLookup++; detailStatus = "" }, label = { Text(mode.name) }) }
        }
        OutlinedTextField(searchQuery, { searchQuery = it; lookupEnabled = true; selectedLookup++; detailStatus = "" }, Modifier.fillMaxWidth(), label = { Text(if (searchMode == SearchMode.All) "Search books" else "Search by " + searchMode.name.lowercase()) }, singleLine = true)
        Text(if (searchMode == SearchMode.Series) "Series matches depend on Open Library metadata; other related books may appear." else "Search Open Library by title, author or series.", color = Muted, fontSize = 12.sp)
        OutlinedButton(enabled=!isbnBusy,onClick={scanner.launch(com.journeyapps.barcodescanner.ScanOptions().apply{setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.EAN_13);setPrompt("Scan book ISBN barcode");setBeepEnabled(false);setOrientationLocked(false)})}){Text("Scan ISBN barcode")}
        OutlinedTextField(isbn,{isbn=it},Modifier.fillMaxWidth(),label={Text("ISBN")},singleLine=true)
        TextButton(enabled=!isbnBusy,onClick={findIsbn(isbn)}){Text(if(isbnBusy)"Looking up ISBN…" else "Find ISBN")}
        OutlinedTextField(title, { title = it; selectedLookup++; detailStatus = "" }, Modifier.fillMaxWidth(), label = { Text("Title *") }, singleLine = true)
        if (detailStatus.isNotBlank()) Text(detailStatus, color = Muted, fontSize = 12.sp)
        if (lookupStatus.isNotBlank()) Text(lookupStatus, color = Muted, fontSize = 12.sp)
        if (showResults && results.isNotEmpty()) {
            results.forEach { result ->
                Surface(Modifier.fillMaxWidth().clickable {
                    lookupEnabled = false
                    title = result.title
                    searchQuery = result.title
                    author = result.author
                    workKey = result.workKey ?: ""
                    description = ""
                    year = result.year?.takeIf { it in 1..9999 }?.toString() ?: ""
                    if (result.pages != null && (total.isBlank() || total == "0") && type != "Audiobook") total = result.pages.toString()
                    if (!coverLocked && result.coverUrl != null) cover = result.coverUrl
                    if (genre.isBlank() && result.genres.isNotBlank()) genre = result.genres
                    val lookupId = ++selectedLookup
                    if (result.workKey != null && series.isBlank()) {
                        detailStatus = "Looking for series information…"
                        lookupScope.launch {
                            val found = try { withContext(Dispatchers.IO) { findSeries(result) } } catch (_: Exception) { null }
                            if (lookupId == selectedLookup && title == result.title) {
                                if (found != null && series.isBlank()) {
                                    series = found.name
                                    if (seriesNumber.isBlank() && found.number != null) seriesNumber = found.number.toString()
                                    detailStatus = "Series suggested by Open Library; check the edition."
                                } else detailStatus = if (found == null) "No series details found; you can add them manually." else ""
                            }
                        }
                    } else detailStatus = "Details from Open Library; check they match your edition."
                    showResults = false
                    lookupStatus = "Details added from Open Library. You can edit them below."
                }, shape = RoundedCornerShape(10.dp), color = Panel, border = BorderStroke(1.dp, Color(0xFF40372F))) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (result.coverUrl != null) AsyncImage(model = result.coverUrl, contentDescription = null, modifier = Modifier.width(45.dp).height(64.dp).clip(RoundedCornerShape(5.dp)), contentScale = ContentScale.Crop)
                        else Box(Modifier.width(45.dp).height(64.dp).background(Color(0xFF332115)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MenuBook, null, tint = Orange) }
                        Spacer(Modifier.width(12.dp))
                        Column { Text(result.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(listOfNotNull(result.author.takeIf { it.isNotBlank() }, result.year?.toString(), result.genres.takeIf { it.isNotBlank() }, result.seriesNames.firstOrNull()).joinToString(" · "), color = Muted, fontSize = 12.sp) }
                    }
                }
            }
            TextButton(onClick = { showResults = false; lookupEnabled = false; lookupStatus = "" }) { Text("Enter details manually") }
        }
        OutlinedTextField(author, { author = it }, Modifier.fillMaxWidth(), label = { Text("Author") }, singleLine = true)
        OutlinedButton(onClick = { pickCover.launch("image/*") }) { Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp)); Text(if (cover.isBlank()) "Add cover image" else "Change cover image") }
        Text("Formats you own (select all that apply)",color=Orange)
        ownershipFormats.forEach { format -> Row(verticalAlignment=Alignment.CenterVertically){Checkbox(format in ownedFormats,{checked->ownedFormats=if(checked)ownedFormats+format else ownedFormats-format});Text(format)} }
        if (cover.isNotBlank()) AsyncImage(model=if(cover.startsWith("https://")) cover else File(cover),contentDescription="Selected cover",modifier=Modifier.width(100.dp).height(150.dp),contentScale=ContentScale.Fit)
        OutlinedButton(enabled=title.isNotBlank(),onClick={gallery=true}) { Text("Browse edition covers") }
        Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(coverLocked,{coverLocked=it}); Text("Keep selected cover") }
        if(existing!=null) TextButton(onClick={cover=existing.cover;coverLocked=existing.coverLocked}){Text("Restore saved cover")}
        if(gallery) CoverGallery(workKey,title,author,onDismiss={gallery=false},onSelect={cover=it;coverLocked=true;gallery=false})
        Text("Reading type (controls progress units)", color = Muted); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { categories.forEach { FilterChip(type == it, { type = it }, label = { Text(it) }) } }
        Text("Status", color = Muted); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { statuses.forEach { FilterChip(status == it, { status = it }, label = { Text(it) }) } }
        val unit = if (type == "Audiobook") "minutes" else "pages"
        OutlinedTextField(progress, { progress = it }, Modifier.fillMaxWidth(), label = { Text("Current $unit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(total, { total = it }, Modifier.fillMaxWidth(), label = { Text("Total $unit (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(series, { series = it }, Modifier.fillMaxWidth(), label = { Text("Series (optional)") }, singleLine = true)
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Book description") }, minLines = 3)
        OutlinedTextField(year, { year = it }, Modifier.fillMaxWidth(), label = { Text("First publication year (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(seriesNumber, { seriesNumber = it }, Modifier.fillMaxWidth(), label = { Text("Number in series (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(genre, { genre = it }, Modifier.fillMaxWidth(), label = { Text("Genre (optional)") }, singleLine = true)
        OutlinedTextField(lists, { lists = it }, Modifier.fillMaxWidth(), label = { Text("Custom lists, separated by commas") }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(favorite, { favorite = it }); Text("Favorite") }
        Text("Rating (optional)", color = Muted)
        Row { (1..5).forEach { n -> IconButton(onClick = { rating = if (rating == n) 0 else n }) { Icon(if (n <= rating) Icons.Default.Star else Icons.Default.StarBorder, "$n stars", tint = Orange) } } }
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 3)
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFAA80))
        Button(enabled = detailStatus != "Looking for series information…", onClick = {
            val p = progress.toIntOrNull(); val t = if (total.isBlank()) 0 else total.toIntOrNull(); val sn = if (seriesNumber.isBlank()) 0 else seriesNumber.toIntOrNull()
            error = when { title.isBlank() -> "Please enter a title."; p == null || p < 0 || t == null || t < 0 -> "Enter valid non-negative whole numbers."; sn == null || sn < 0 -> "Enter a valid series number."; t > 0 && p > t -> "Progress cannot exceed the total."; else -> "" }
            if (year.isNotBlank() && year.toIntOrNull()?.let { it in 1..9999 } != true) error = "Enter a valid publication year."
            if (error.isEmpty() && p != null && t != null && sn != null) onSave(Book(existing?.id ?: UUID.randomUUID().toString(), title.trim(), author.trim(), type, status, p, t, notes.trim(), cover, series.trim(), sn, genre.trim(), rating, favorite, lists.trim(), existing?.history ?: emptyList(), year.toIntOrNull() ?: 0, workKey, description.trim(), coverLocked = coverLocked, ownedFormats = ownedFormats, isbn = isbn))
        }, modifier = Modifier.fillMaxWidth()) { Text("Save book") }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}


@Composable private fun AuthorBooks(name: String, books: List<Book>, favorite: Boolean, onFavorite: () -> Unit, onOpen: (Book) -> Unit, onBack: () -> Unit, onWish: (BookResult) -> Unit, onAdd: (BookResult) -> Unit) {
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
private fun tags(value: String) = value.split(",").map { it.trim() }.filter { it.isNotBlank() }
@Composable private fun LibraryChoice(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: $value", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            options.distinct().forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}

@Composable private fun ReadingAnalytics(books: List<Book>, prefs: android.content.SharedPreferences, wishlist: List<Book>) {
    val today = LocalDate.now()
    val entries = books.flatMap { b -> b.history.mapNotNull { e -> runCatching { LocalDate.parse(e.date) }.getOrNull()?.takeIf { !it.isAfter(today) && e.amount > 0 }?.let { Triple(b, it, e) } } }
    val days = entries.map { it.second }.toSet()
    var period by remember { mutableStateOf("30 days") }
    var unit by remember { mutableStateOf("pages") }
    var pageGoal by remember { mutableIntStateOf(prefs.getInt("analyticsPageGoal", 20).coerceIn(1, 10000)) }
    var minuteGoal by remember { mutableIntStateOf(prefs.getInt("analyticsMinuteGoal", 30).coerceIn(1, 10000)) }
    var editGoals by remember { mutableStateOf(false) }
    var pg by remember { mutableStateOf("") }
    var mg by remember { mutableStateOf("") }
    val start = when (period) { "7 days" -> today.minusDays(6); "This year" -> today.withDayOfYear(1); "All time" -> entries.minOfOrNull { it.second } ?: today; else -> today.minusDays(29) }
    val selected = entries.filter { !it.second.isBefore(start) }
    val pages = selected.filter { it.third.unit == "pages" }.sumOf { it.third.amount.toLong() }
    val minutes = selected.filter { it.third.unit == "minutes" }.sumOf { it.third.amount.toLong() }
    val active = selected.map { it.second }.distinct().size
    val finished = books.count { it.status == "Finished" }
    val ratings = books.filter { it.rating in 1..5 }
    val ordered = days.sorted()
    var longest = 0
    var run = 0
    var previous: LocalDate? = null
    ordered.forEach { day -> run = if (previous?.plusDays(1) == day) run + 1 else 1; longest = maxOf(longest, run); previous = day }
    var cursor = if (today in days) today else today.minusDays(1)
    var streak = 0
    while (cursor in days) { streak++; cursor = cursor.minusDays(1) }
    val todayPages = entries.filter { it.second == today && it.third.unit == "pages" }.sumOf { it.third.amount.toLong() }
    val todayMinutes = entries.filter { it.second == today && it.third.unit == "minutes" }.sumOf { it.third.amount.toLong() }
    val chartDays = if (period == "7 days") 7 else 30
    val daily = (0 until chartDays).map { offset -> today.minusDays((chartDays - 1 - offset).toLong()) }.map { day -> entries.filter { it.second == day && it.third.unit == unit }.sumOf { it.third.amount.toLong() } }
    val maxBar = daily.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val genres = books.flatMap { tags(it.genre).distinctBy { g -> g.lowercase() } }.groupingBy { it.lowercase() }.eachCount().entries.sortedByDescending { it.value }.take(8)
    val authors = books.flatMap { tags(it.author).distinctBy { a -> a.lowercase() } }.groupingBy { it.lowercase() }.eachCount().entries.sortedByDescending { it.value }.take(5)
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 20.dp)) {
        item { Text("READING ANALYTICS", color = Orange, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp); SectionTitle("Your reading stats"); Text("Collection and recorded activity", color = Muted) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Library", books.size.toString(), Modifier.weight(1f)); AnalyticsTile("Finished", finished.toString(), Modifier.weight(1f)); AnalyticsTile("Reading", books.count { it.status == "Reading" }.toString(), Modifier.weight(1f)) } }
        item { AnalyticsPanel("Wishlist") { Text("${wishlist.size} wanted books", color = Orange); Text(java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY).format(wishlist.filter { it.priceCents >= 0 }.sumOf { it.priceCents } / 100.0) + " estimated · ${wishlist.count { it.priceCents < 0 }} unpriced", color = Muted) } }
        item { AnalyticsPanel("Collection completion") { Text(if (books.isEmpty()) "0%" else "${finished * 100 / books.size}%", color = Orange, fontSize = 28.sp, fontWeight = FontWeight.Bold); LinearProgressIndicator(progress = { if (books.isEmpty()) 0f else finished.toFloat()/books.size }, modifier = Modifier.fillMaxWidth(), color = Orange); statuses.forEach { label -> Text("$label · ${books.count { it.status == label }}", color = Muted) } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Pages logged", books.filter { it.type != "Audiobook" }.sumOf { it.progress.toLong() }.toString(), Modifier.weight(1f)); AnalyticsTile("Audio logged", "${books.filter { it.type == "Audiobook" }.sumOf { it.progress.toLong() } / 60}h", Modifier.weight(1f)) } }
        item { LibraryChoice("Activity period", period, listOf("7 days", "30 days", "This year", "All time"), { period = it }) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Recorded pages", pages.toString(), Modifier.weight(1f)); AnalyticsTile("Listening", "${minutes / 60}h ${minutes % 60}m", Modifier.weight(1f)) } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Active days", active.toString(), Modifier.weight(1f)); AnalyticsTile("Pages / active day", if (active == 0) "0" else (pages / active).toString(), Modifier.weight(1f)) } }
        item { AnalyticsPanel("Reading activity · last $chartDays days") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("pages", "minutes").forEach { label -> FilterChip(unit == label, { unit = label }, label = { Text(label.replaceFirstChar { it.uppercase() }) }) } }
            Text("Peak: $maxBar $unit".takeIf { daily.any { it > 0 } } ?: "No activity recorded", color = Muted)
            Row(Modifier.fillMaxWidth().height(100.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) { daily.forEach { value -> Box(Modifier.weight(1f).fillMaxHeight(if (value == 0L) 0.02f else (value.toFloat()/maxBar).coerceIn(0.03f, 1f)).background(if (value == 0L) Muted.copy(alpha = 0.2f) else Orange, RoundedCornerShape(2.dp))) } }
            Row { Text(today.minusDays((chartDays - 1).toLong()).toString(), color = Muted, fontSize = 11.sp); Spacer(Modifier.weight(1f)); Text("Today", color = Muted, fontSize = 11.sp) }
        } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Current streak", "$streak days", Modifier.weight(1f)); AnalyticsTile("Best streak", "$longest days", Modifier.weight(1f)) } }
        item { AnalyticsPanel("Activity calendar · 12 weeks") {
            val first = today.minusDays(83)
            repeat(7) { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(12) { col -> val day = first.plusDays((col * 7 + row).toLong()); Box(Modifier.weight(1f).aspectRatio(1f).background(if (day in days) Orange else Muted.copy(alpha = 0.12f), RoundedCornerShape(3.dp))) } } }
            Text("Orange = recorded reading or listening · ${days.size} active days overall", color = Muted, fontSize = 12.sp)
        } }
        item { AnalyticsPanel("Daily goals") {
            Text("Pages · $todayPages / $pageGoal"); LinearProgressIndicator(progress = { (todayPages.toFloat()/pageGoal).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth(), color = Orange)
            Text("Listening · $todayMinutes / $minuteGoal min"); LinearProgressIndicator(progress = { (todayMinutes.toFloat()/minuteGoal).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth(), color = Orange)
            TextButton(onClick = { pg = pageGoal.toString(); mg = minuteGoal.toString(); editGoals = true }) { Text("Edit goals") }
        } }
        item { AnalyticsPanel("Owned formats") { ownershipFormats.forEach { label -> AnalyticsBar(label,books.count { label in it.ownedFormats },books.size) } } }
        item { AnalyticsPanel("Library breakdown") { categories.forEach { label -> AnalyticsBar(label, books.count { it.type == label }, books.size) } } }
        item { AnalyticsPanel("Favorite genres by collection size") { if (genres.isEmpty()) Text("No genres recorded.", color = Muted); genres.forEach { AnalyticsBar(it.key.replaceFirstChar { c -> c.uppercase() }, it.value, books.size) }; Text("Books can belong to multiple genres.", color = Muted, fontSize = 12.sp) } }
        item { AnalyticsPanel("Most collected authors") { if (authors.isEmpty()) Text("No authors recorded.", color = Muted); authors.forEach { AnalyticsBar(it.key.replaceFirstChar { c -> c.uppercase() }, it.value, books.size) } } }
        item { AnalyticsPanel("Ratings") { Text(if (ratings.isEmpty()) "No ratings yet" else java.lang.String.format(java.util.Locale.getDefault(), "%.1f / 5 · %d rated", ratings.map { it.rating }.average(), ratings.size), color = Orange); (5 downTo 1).forEach { n -> AnalyticsBar("$n stars", ratings.count { it.rating == n }, ratings.size) } } }
        item { AnalyticsPanel("Publication decades") { val decades = books.filter { it.year > 0 }.groupingBy { it.year / 10 * 10 }.eachCount().toSortedMap(); if (decades.isEmpty()) Text("No publication years recorded.", color = Muted); decades.forEach { (year, count) -> AnalyticsBar("${year}s", count, books.size) }; Text("${books.count { it.year == 0 }} unknown publication years", color = Muted) } }
        item { AnalyticsPanel("Recent reading") { val recent = entries.sortedByDescending { it.second }.take(15); if (recent.isEmpty()) Text("No reading history yet.", color = Muted); recent.forEach { (book, day, entry) -> Text("${book.title} · +${entry.amount} ${entry.unit}"); Text(day.toString(), color = Muted, fontSize = 12.sp) } } }
        item { Text("Collection totals reflect current saved progress. Activity, streaks and goals use recorded history only; earlier reading is not backfilled. Deleting a book removes its history.", color = Muted, fontSize = 12.sp) }
    }
    if (editGoals) AlertDialog(onDismissRequest = { editGoals = false }, title = { Text("Daily reading goals") }, text = { Column { OutlinedTextField(pg, { pg = it }, label = { Text("Pages per day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)); OutlinedTextField(mg, { mg = it }, label = { Text("Minutes per day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) } }, confirmButton = { TextButton(enabled = (pg.toIntOrNull() ?: 0) in 1..10000 && (mg.toIntOrNull() ?: 0) in 1..10000, onClick = { pageGoal = pg.toInt(); minuteGoal = mg.toInt(); prefs.edit().putInt("analyticsPageGoal", pageGoal).putInt("analyticsMinuteGoal", minuteGoal).apply(); editGoals = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { editGoals = false }) { Text("Cancel") } })
}
@Composable private fun AnalyticsTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Panel, shape = RoundedCornerShape(12.dp)) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(value, color = Orange, fontSize = 22.sp, fontWeight = FontWeight.Bold); Text(label, color = Muted, fontSize = 12.sp) } }
}
@Composable private fun AnalyticsPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp); content() } }
}
@Composable private fun AnalyticsBar(label: String, count: Int, total: Int) {
    Row { Text(label, Modifier.weight(1f)); Text(count.toString(), color = Orange) }
    LinearProgressIndicator(progress = { if (total == 0) 0f else (count.toFloat()/total).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth(), color = Orange)
}

@Composable private fun WishlistScreen(entries: List<Book>, message: String, onAdd: () -> Unit, onChange: (Book) -> Unit, onRemove: (Book) -> Unit, onAcquire: (Book) -> Unit) {
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("Priority") }
    var filter by remember { mutableStateOf("Any") }
    var editing by remember { mutableStateOf<Book?>(null) }
    var removing by remember { mutableStateOf<Book?>(null) }
    val priorities = listOf("Must-have", "High", "Normal", "Low")
    val context = LocalContext.current
    fun money(cents: Long) = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY).format(cents / 100.0)
    val filtered = entries.filter { (filter == "Any" || it.priority == filter) && listOf(it.title,it.author,it.genre,it.series).any { v -> v.contains(query,true) } }
    val visible = when(sort) { "Title" -> filtered.sortedBy { it.title.lowercase() }; "Author" -> filtered.sortedBy { it.author.lowercase() }; "Price" -> filtered.sortedBy { if(it.priceCents < 0) Long.MAX_VALUE else it.priceCents }; else -> filtered.sortedBy { priorities.indexOf(it.priority).let { n -> if(n < 0) 2 else n } } }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SectionTitle("Wishlist"); Text("${entries.size} wanted · ${money(entries.filter { it.priceCents >= 0 }.sumOf { it.priceCents })} estimated · ${entries.count { it.priceCents < 0 }} unpriced", color = Orange); if(message.isNotBlank()) Text(message,color=Muted)
            Row { TextButton(onClick=onAdd) { Text("+ Add wish") }; TextButton(onClick={
                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type="text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, entries.joinToString("\n") { it.title + " — " + it.author + if(it.priceCents >= 0) " · " + money(it.priceCents) else "" }) }; context.startActivity(android.content.Intent.createChooser(share,"Share wishlist"))
            }) { Text("Share") } }
            OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Search wishlist")},singleLine=true)
            LibraryChoice("Priority",filter,listOf("Any")+priorities,{filter=it})
            LibraryChoice("Sort",sort,listOf("Priority","Title","Author","Price"),{sort=it})
        }
        items(visible,key={it.id}) { entry -> Surface(color=Panel,shape=RoundedCornerShape(12.dp)) { Column(Modifier.padding(12.dp)) {
            BookRow(entry) { editing=entry }
            Text(entry.priority + " · " + if(entry.priceCents >= 0) money(entry.priceCents) else "Price unknown",color=Orange)
            if(entry.preferredFormat.isNotBlank()) Text(entry.preferredFormat,color=Muted)
            Row { TextButton(onClick={editing=entry}) { Text("Edit") }; TextButton(onClick={onAcquire(entry)}) { Text("Acquired") }; TextButton(onClick={removing=entry}) { Text("Remove") } }
            if(entry.purchaseLink.startsWith("https://")) TextButton(onClick={runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(entry.purchaseLink))) }}) { Text("Purchase link") }
        } } }
    }
    editing?.let { entry ->
        var priority by remember(entry.id) { mutableStateOf(entry.priority) }
        var price by remember(entry.id) { mutableStateOf(if(entry.priceCents < 0) "" else java.math.BigDecimal.valueOf(entry.priceCents,2).toPlainString()) }
        var link by remember(entry.id) { mutableStateOf(entry.purchaseLink) }
        var format by remember(entry.id) { mutableStateOf(entry.preferredFormat) }
        val cents = runCatching { price.replace(',','.').toBigDecimal().movePointRight(2).longValueExact() }.getOrNull()
        AlertDialog(onDismissRequest={editing=null},title={Text(entry.title)},text={Column(Modifier.verticalScroll(rememberScrollState())) {
            LibraryChoice("Priority",priority,priorities,{priority=it})
            LibraryChoice("Format",format,listOf("","Paperback","Hardcover","Ebook","Audiobook"),{format=it})
            OutlinedTextField(price,{price=it},label={Text("Estimated price (€)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
            OutlinedTextField(link,{link=it},label={Text("HTTPS purchase link")})
        }},confirmButton={TextButton(enabled=(price.isBlank() || (cents != null && cents in 0L..100000000L)) && (link.isBlank() || link.startsWith("https://")),onClick={onChange(entry.copy(priority=priority,priceCents=cents ?: -1,purchaseLink=link.trim(),preferredFormat=format));editing=null}){Text("Save")}},dismissButton={TextButton(onClick={editing=null}){Text("Cancel")}})
    }
    removing?.let { entry -> AlertDialog(onDismissRequest={removing=null},title={Text("Remove wish?")},text={Text(entry.title)},confirmButton={TextButton(onClick={onRemove(entry);removing=null}){Text("Remove")}},dismissButton={TextButton(onClick={removing=null}){Text("Cancel")}}) }
}

private data class JournalNote(val id: String = UUID.randomUUID().toString(), val title: String = "", val body: String = "", val reference: String = "", val tags: String = "", val pinned: Boolean = false, val spoiler: Boolean = false, val updated: Long = System.currentTimeMillis()) {
    fun json() = JSONObject().put("id",id).put("title",title).put("body",body).put("reference",reference).put("tags",tags).put("pinned",pinned).put("spoiler",spoiler).put("updated",updated)
}
private fun readJournal(array: JSONArray?): List<JournalNote> = if(array == null) emptyList() else (0 until array.length()).map { i -> val o=array.getJSONObject(i); JournalNote(o.getString("id"),o.optString("title"),o.optString("body"),o.optString("reference"),o.optString("tags"),o.optBoolean("pinned"),o.optBoolean("spoiler"),o.optLong("updated")) }

@Composable private fun JournalScreen(books: List<Book>, bookId: String?, onBack: () -> Unit, onUpdate: (String,List<JournalNote>) -> Unit) {
    var query by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf<String?>(bookId) }
    var active by remember { mutableStateOf<String?>(null) }
    var choose by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf("Blank") }
    val context = LocalContext.current
    val currentBook = books.find { it.id == owner }
    val note = currentBook?.journal?.find { it.id == active }
    fun change(n: JournalNote) { currentBook?.let { b -> onUpdate(b.id,b.journal.map { if(it.id==n.id) n.copy(updated=System.currentTimeMillis()) else it }) } }
    fun create(b: Book, body: String = "", title: String = "") {
        val n=JournalNote(title=title,body=body,reference=if(b.progress>0) (if(b.type=="Audiobook") "Minute " else "Page ")+b.progress else "")
        onUpdate(b.id,b.journal+n); owner=b.id; active=n.id; preview=false; reveal=false; choose=false
    }
    fun close() { if(active!=null) { active=null; preview=false } else onBack() }
    BackHandler { close() }
    if(note!=null) {
        JournalWritingEditor(note, currentBook?.title.orEmpty(), preview, { preview=it }, reveal, { reveal=true },
            onClose={close()}, onChange={ if (it.spoiler != note.spoiler) reveal=false; change(it) }, onDelete={remove=true})
        if(remove) AlertDialog(onDismissRequest={remove=false},title={Text("Delete note?")},confirmButton={TextButton(onClick={currentBook?.let{onUpdate(it.id,it.journal.filterNot{n->n.id==note.id})};active=null;remove=false}){Text("Delete")}},dismissButton={TextButton(onClick={remove=false}){Text("Cancel")}})
    } else {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item { TextButton(onClick=onBack){Text("← Back")};SectionTitle("Scriptorium");Text(books.find{it.id==bookId}?.title ?: "All book notebooks",color=Muted)
                OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Search notes, books and tags")})
                TextButton(onClick={choose=true}){Text("+ New note")}
            }
            val scoped=books.filter{bookId==null || it.id==bookId}
            val notes=scoped.flatMap{b->b.journal.map{b to it}}.filter{(b,n)->listOf(b.title,n.title,n.tags,n.reference,if(n.spoiler) "" else n.body).any{it.contains(query,true)}}.sortedWith(compareByDescending<Pair<Book,JournalNote>>{it.second.pinned}.thenByDescending{it.second.updated})
            items(notes,key={it.first.id+it.second.id}){(b,n)->Surface(color=Panel,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth().clickable{owner=b.id;active=n.id;preview=false;reveal=false}){Column(Modifier.padding(12.dp)){Text((if(n.pinned)"★ " else "")+n.title.ifBlank{"Untitled"},fontWeight=FontWeight.Bold);Text(b.title+" · "+n.reference,color=Muted);Text(if(n.spoiler)"Spoiler hidden" else n.body.take(140),maxLines=3,overflow=TextOverflow.Ellipsis);Text(n.tags,color=Orange)}}}
            items(scoped.filter{it.notes.isNotBlank() && it.journal.none{n->n.title=="Legacy notes"}}){b->TextButton(onClick={create(b,b.notes,"Legacy notes")}){Text("Copy existing notes: "+b.title)}}
        }
        if(choose) AlertDialog(onDismissRequest={choose=false},title={Text("New journal note")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){
            LibraryChoice("Template",template,listOf("Blank","Review","Character","Lore","Study","Quote"),{template=it})
            books.filter{bookId==null||it.id==bookId}.forEach{b->TextButton(onClick={create(b,when(template){"Review"->"## Summary\n\n## Strengths\n\n## Final thoughts\n";"Character"->"## Background\n\n## Motivations\n\n## Development\n";"Lore"->"## Context\n\n## Connections\n";"Study"->"## Key concepts\n\n## Examples\n\n- [ ] Review\n";"Quote"->"> \n\n## Reflection\n";else->""},if(template=="Blank")"" else template)}){Text(b.title)}}
        }},confirmButton={TextButton(onClick={choose=false}){Text("Cancel")}})
    }
}
@Composable private fun MarkdownPreview(body: String) {
    val context=LocalContext.current
    val html=remember(body) {
        val parser=org.commonmark.parser.Parser.builder().extensions(listOf(org.commonmark.ext.gfm.tables.TablesExtension.create())).build()
        org.commonmark.renderer.html.HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true).extensions(listOf(org.commonmark.ext.gfm.tables.TablesExtension.create())).build().render(parser.parse(body))
    }
    val styled=remember(html) { android.text.Html.fromHtml(html,android.text.Html.FROM_HTML_MODE_COMPACT) }
    androidx.compose.ui.viewinterop.AndroidView(factory={android.widget.TextView(it).apply{setTextColor(android.graphics.Color.WHITE);textSize=16f;setTextIsSelectable(true)}},update={it.text=styled},modifier=Modifier.fillMaxWidth())
}

@Composable private fun CoverGallery(work: String,title: String,author: String,onDismiss: ()->Unit,onSelect: (String)->Unit) {
    var covers by remember { mutableStateOf<List<EditionCover>>(emptyList()) }
    var offset by remember { mutableStateOf<Int?>(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var isbn by remember { mutableStateOf("") }
    var candidate by remember { mutableStateOf<String?>(null) }
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    fun load() {
        val page=offset ?: return
        if(busy)return
        busy=true
        scope.launch {
            try { val result=withContext(Dispatchers.IO){editionCovers(work,title,author,page)};covers=(covers+result.covers).distinctBy{it.id};offset=result.nextOffset;message=if(covers.isEmpty())"No covers on this page. Try ISBN or load more." else "" }
            catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){message="Could not load editions. Try again."}
            finally{busy=false}
        }
    }
    fun select(url:String) {
        if(busy)return
        busy=true;message="Saving cover…"
        scope.launch {
            try { val saved=withContext(Dispatchers.IO){CoverStorage.download(context,url)};if(saved!=null)onSelect(saved) else message="Cover unavailable. Try another image." }
            finally{busy=false}
        }
    }
    LaunchedEffect(Unit){load()}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Choose cover")},text={
        Column(Modifier.heightIn(max=480.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(title,color=Orange)
            OutlinedTextField(isbn,{isbn=it;candidate=null},label={Text("ISBN-10 or ISBN-13")},singleLine=true)
            val clean=isbn.replace("-","").replace(" ","").uppercase()
            TextButton(enabled=!busy && clean.matches(Regex("([0-9]{9}[0-9X]|[0-9]{13})")),onClick={candidate="https://covers.openlibrary.org/b/isbn/$clean-M.jpg?default=false"}){Text("Find ISBN cover")}
            if(candidate!=null) Row(verticalAlignment=Alignment.CenterVertically){AsyncImage(model=candidate,contentDescription="ISBN cover",modifier=Modifier.width(65.dp).height(90.dp));TextButton(enabled=!busy,onClick={candidate?.let{select(it)}}){Text("Use ISBN cover")}}
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank()) Text(message,color=Muted)
            LazyVerticalGrid(columns=GridCells.Fixed(2),modifier=Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                items(covers,key={it.id}){entry->Column(Modifier.clickable(enabled=!busy){select(entry.image)}){
                    AsyncImage(model=entry.thumbnail,contentDescription="Edition cover",modifier=Modifier.fillMaxWidth().height(135.dp),contentScale=ContentScale.Fit)
                    Text(entry.publisher.ifBlank{"Unknown publisher"},fontSize=12.sp,maxLines=2)
                    Text(listOf(entry.date,entry.language,entry.isbn).filter{it.isNotBlank()}.joinToString(" · "),fontSize=10.sp,color=Muted)
                }}
            }
            if(offset!=null) TextButton(enabled=!busy,onClick={load()}){Text("Load more editions")}
            Text("Artwork from Open Library",fontSize=11.sp,color=Muted)
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("Close")}})
}

@Composable private fun OwnershipCollection(books: List<Book>, onBack: () -> Unit, onOpen: (Book) -> Unit) {
    var format by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    val physical=setOf("Paperback","Hardcover","Physical (other)")
    val digital=setOf("EPUB","PDF","Kindle","Audiobook","Other digital")
    fun matches(b:Book,f:String)=when(f) {
        "All" -> true
        "Physical" -> b.ownedFormats.any { it in physical }
        "Digital" -> b.ownedFormats.any { it in digital }
        "Multiple formats" -> b.ownedFormats.size>1
        "Unspecified" -> b.ownedFormats.isEmpty()
        else -> f in b.ownedFormats
    }
    val visible=books.filter { matches(it,format) && (it.title.contains(query,true)||it.author.contains(query,true)) }.sortedBy{it.title.lowercase()}
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=24.dp)){
        item { Row(verticalAlignment=Alignment.CenterVertically){IconButton(onClick=onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back")};SectionTitle("My Collection")} }
        item { Text("One library, every format you own.",color=Muted) }
        item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){AnalyticsTile("Physical",books.count{matches(it,"Physical")}.toString(),Modifier.weight(1f));AnalyticsTile("Digital",books.count{matches(it,"Digital")}.toString(),Modifier.weight(1f))} }
        item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){AnalyticsTile("Multiple formats",books.count{matches(it,"Multiple formats")}.toString(),Modifier.weight(1f));AnalyticsTile("Unspecified",books.count{matches(it,"Unspecified")}.toString(),Modifier.weight(1f))} }
        item { LibraryChoice("Owned format",format,listOf("All","Physical","Digital","Multiple formats","Unspecified")+ownershipFormats,{format=it}) }
        item { OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Search collection")},singleLine=true) }
        item { Text("${visible.size} books",color=Orange) }
        if(visible.isEmpty()) item { Text("No matching books. Edit a book to specify the formats you own.",color=Muted) }
        items(visible,key={it.id}){b->Column { BookRow(b){onOpen(b)};Text(b.ownedFormats.sorted().joinToString(" · ").ifBlank{"Ownership not specified"},color=Muted,fontSize=12.sp,modifier=Modifier.padding(start=8.dp)) }}
    }
}


@Composable
private fun JournalWritingEditor(note: JournalNote, bookTitle: String, preview: Boolean,
    onPreview: (Boolean) -> Unit, reveal: Boolean, onReveal: () -> Unit,
    onClose: () -> Unit, onChange: (JournalNote) -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var metadata by remember(note.id) { mutableStateOf(false) }
    var menu by remember(note.id) { mutableStateOf(false) }
    var message by remember(note.id) { mutableStateOf("") }
    var editor by remember(note.id) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(note.body)) }
    LaunchedEffect(note.body) {
        if (editor.text != note.body) editor = editor.copy(text = note.body,
            selection = androidx.compose.ui.text.TextRange(editor.selection.end.coerceIn(0, note.body.length)))
    }
    fun update(value: androidx.compose.ui.text.input.TextFieldValue) {
        editor = value
        if (value.text != note.body) onChange(note.copy(body = value.text))
    }
    fun format(prefix: String, suffix: String = "", placeholder: String = "") {
        val start = editor.selection.min
        val end = editor.selection.max
        val selected = editor.text.substring(start, end)
        val middle = selected.ifEmpty { placeholder }
        val insertion = prefix + middle + suffix
        val text = editor.text.replaceRange(start, end, insertion)
        val cursor = start + prefix.length
        update(androidx.compose.ui.text.input.TextFieldValue(text,
            androidx.compose.ui.text.TextRange(cursor, cursor + middle.length)))
    }
    val markdown = "# " + note.title + "\n\n" + note.reference + "\n\n" + note.body
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) message = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(markdown.toByteArray(Charsets.UTF_8)) }
                ?: error("Cannot open destination")
            "Markdown exported"
        }.getOrElse { "Export failed: " + (it.message ?: "Unknown error") }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to notes", tint = Orange) }
            Column(Modifier.weight(1f)) {
                Text("SCRIPTORIUM", color = Orange, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(bookTitle, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("Saved locally", color = Muted, fontSize = 11.sp)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Note actions") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (note.pinned) "Unpin note" else "Pin note") }, onClick = { menu = false; onChange(note.copy(pinned = !note.pinned)) })
                    DropdownMenuItem(text = { Text(if (note.spoiler) "Remove spoiler flag" else "Mark as spoiler") }, onClick = { menu = false; onChange(note.copy(spoiler = !note.spoiler)) })
                    DropdownMenuItem(text = { Text("Share Markdown") }, onClick = {
                        menu = false
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/markdown"; putExtra(android.content.Intent.EXTRA_TEXT, markdown)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Share Markdown"))
                    })
                    DropdownMenuItem(text = { Text("Save .md file") }, onClick = {
                        menu = false; export.launch(note.title.ifBlank { "note" }.replace(Regex("[^\\p{L}\\p{N}_ -]"), "_") + ".md")
                    })
                    DropdownMenuItem(text = { Text("Delete note", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
        TextField(note.title, { onChange(note.copy(title = it)) }, Modifier.fillMaxWidth(),
            placeholder = { Text("Untitled note") }, singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Orange))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { metadata = !metadata }) { Text(if (metadata) "Hide details" else "Details  ▾", color = Orange) }
            Text(listOf(note.reference, note.tags).filter { it.isNotBlank() }.joinToString(" · "), Modifier.weight(1f), color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (metadata) {
            OutlinedTextField(note.reference, { onChange(note.copy(reference = it)) }, Modifier.fillMaxWidth(), label = { Text("Page / chapter / timestamp") }, singleLine = true)
            OutlinedTextField(note.tags, { onChange(note.copy(tags = it)) }, Modifier.fillMaxWidth(), label = { Text("Tags, comma separated") }, singleLine = true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Write", true to "Preview").forEach { (mode, label) ->
                FilterChip(selected = preview == mode, onClick = { onPreview(mode) }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Orange.copy(alpha = 0.18f), selectedLabelColor = Orange))
            }
        }
        if (!preview) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { format("# ", "", "Heading") }) { Text("H1") }
                TextButton(onClick = { format("## ", "", "Heading") }) { Text("H2") }
                IconButton(onClick = { format("**", "**", "bold") }) { Icon(Icons.Default.FormatBold, "Bold", tint = Orange) }
                IconButton(onClick = { format("*", "*", "italic") }) { Icon(Icons.Default.FormatItalic, "Italic", tint = Orange) }
                IconButton(onClick = { format("> ", "", "Quote") }) { Icon(Icons.Default.FormatQuote, "Quote", tint = Orange) }
                IconButton(onClick = { format("- ", "", "Item") }) { Icon(Icons.Default.FormatListBulleted, "List", tint = Orange) }
                TextButton(onClick = { format("- [ ] ", "", "Task") }) { Text("Task") }
                IconButton(onClick = { format("[", "](https://)", "Link") }) { Icon(Icons.Default.Link, "Link", tint = Orange) }
                TextButton(onClick = { format(Char(96).toString(), Char(96).toString(), "code") }) { Text("Code") }
                TextButton(onClick = { format("\n| Column | Value |\n| --- | --- |\n| ", " | Value |\n", "Item") }) { Text("Table") }
            }
            HorizontalDivider(color = Muted.copy(alpha = 0.25f))
            TextField(editor, { update(it) }, Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text("Start writing…", color = Muted) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Orange))
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                if (note.spoiler && !reveal) TextButton(onClick = onReveal) { Text("Reveal spoiler") }
                else MarkdownPreview(note.body)
            }
        }
        HorizontalDivider(color = Muted.copy(alpha = 0.25f))
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(note.body.trim().split(Regex("\\s+")).count { it.isNotBlank() }.toString() + " words", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(if (message.isNotBlank()) message else listOfNotNull("Pinned".takeIf { note.pinned }, "Spoiler".takeIf { note.spoiler }, "Markdown").joinToString(" · "), color = Muted, fontSize = 12.sp)
        }
    }
}
