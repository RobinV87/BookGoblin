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

@Composable
internal fun App(initial: List<Book>, prefs: android.content.SharedPreferences, persistAll: (List<Book>) -> Unit) {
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
    var backupWarning by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
            while (true) {
                val snapshot = BookCodec.encode(books + wishlist)
                try {
                    withContext(Dispatchers.IO) { AutomaticBackups.create(coverContext, snapshot, "daily") }
                    backupWarning = ""
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { backupWarning = e.message ?: "Automatic backup failed." }
                delay(60_000)
            }
    }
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
                    if (backupWarning.isNotBlank()) Text("Automatic backup: " + backupWarning, color = MaterialTheme.colorScheme.error)
                    BackupPanel(booksJson = { JSONArray().apply { (books + wishlist).forEach { put(it.json()) } }.toString() }, onRestore = { restored ->
                        val arr = JSONArray(restored); val next = List(arr.length()) { Book.read(arr.getJSONObject(it)) }
                        persistAll(next); books = next.filterNot { it.wanted }; wishlist = next.filter { it.wanted }; selected = null
                    })
                    LibraryImportPanel(books + wishlist) { imported ->
                        val next = books + imported
                        persist(next); books = next
                    }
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

