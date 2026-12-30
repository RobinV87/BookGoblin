package com.bookgoblin

import android.os.Bundle
import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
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
internal fun App(initial: List<Book>, prefs: android.content.SharedPreferences, snapshot: ((File) -> Unit)?, catalogueRequest: String? = null,
    onCatalogueHandled: () -> Unit = {}, persistAll: (List<Book>) -> Unit) {
    var books by remember { mutableStateOf(initial.filterNot { it.wanted }) }
    var wishlist by remember { mutableStateOf(initial.filter { it.wanted }) }
    var wishlistMode by remember { mutableStateOf(false) }
    var wishlistMessage by remember { mutableStateOf("") }
    fun persist(next: List<Book>) = persistAll(next + wishlist)
    fun saveWishlist(next: List<Book>) { persistAll(books + next); wishlist = next }
    fun sameWork(a: Book, b: Book): Boolean {
        if (a.editionKey.isNotBlank() && b.editionKey.isNotBlank()) return a.editionKey == b.editionKey
        if (a.isbn.isNotBlank() && b.isbn.isNotBlank() && a.isbn == b.isbn) return true
        if (a.language.isNotBlank() && b.language.isNotBlank() && a.language != b.language) return false
        if (a.isbn.isNotBlank() && b.isbn.isNotBlank() && a.isbn.length == b.isbn.length) return false
        return (a.workKey.isNotBlank() && a.workKey == b.workKey) || (a.title.trim().equals(b.title.trim(), true) && a.author.trim().equals(b.author.trim(), true))
    }
    var favoriteAuthors by remember { mutableStateOf(prefs.getStringSet("favoriteAuthors", emptySet())?.toSet() ?: emptySet()) }
    var authorPage by remember { mutableStateOf("") }
    var authorReturn by remember { mutableStateOf("Authors") }
    var seriesPage by remember { mutableStateOf("") }
    val metadataScope = rememberCoroutineScope()
    var metadataStatus by remember { mutableStateOf("") }
    var metadataBusy by remember { mutableStateOf(false) }
    var scanOnEntry by remember { mutableStateOf(false) }
    var entryMetadataIds by remember { mutableStateOf(emptySet<String>()) }
    var suggestedBook by remember { mutableStateOf<BookResult?>(null) }
    fun toggleAuthor(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val existing = favoriteAuthors.firstOrNull { it.equals(clean, true) }
        val next = if (existing != null) favoriteAuthors - existing else favoriteAuthors + clean
        if (prefs.edit().putStringSet("favoriteAuthors", next).commit()) favoriteAuthors = next
    }
    var screen by remember { mutableStateOf("Home") }
    var analyticsTitle by remember { mutableStateOf("") }
    var analyticsIds by remember { mutableStateOf(emptySet<String>()) }
    var analyticsQuery by remember { mutableStateOf("") }
    var analyticsSort by remember { mutableStateOf("Title") }
    var detailReturn by remember { mutableStateOf("Library") }
    val analyticsScroll = androidx.compose.foundation.lazy.rememberLazyListState()
    val analyticsResultsScroll = androidx.compose.foundation.lazy.rememberLazyListState()
    var journalBook by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(catalogueRequest) {
        val requested = catalogueRequest ?: return@LaunchedEffect
        if (books.any { it.id == requested }) {
            detailReturn = "Library"
            selected = requested
            screen = "Detail"
        } else if (wishlist.any { it.id == requested }) {
            screen = "Wishlist"
        }
        onCatalogueHandled()
    }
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
    var listShelf by remember { mutableStateOf(prefs.getBoolean("ui_library_list", false)) }
    val shelfGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val shelfListState = androidx.compose.foundation.lazy.rememberLazyListState()
    fun clearFilters() { filter = "All"; listFilter = "All lists"; authorFilter = "Any"; genreFilter = "Any"; yearFilter = "Any"; statusFilter = "Any"; seriesFilter = "Any"; ratingFilter = "Any" }
    var confirmDelete by remember { mutableStateOf(false) }
    fun reviewEntryMetadata(items: List<Book>) {
        entryMetadataIds = items.filter(::needsMetadata).map { it.id }.toSet()
        if (entryMetadataIds.isNotEmpty()) { scanOnEntry = true; screen = "OptionsMetadata" }
    }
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
        val preserved = if (previous != null) b.copy(journal = previous.journal, appraisalCents = previous.appraisalCents, codex = previous.codex) else b
        val updated = if (delta > 0) preserved.copy(history = preserved.history + ReadingEntry(LocalDate.now().toString(), delta, if (b.type == "Audiobook") "minutes" else "pages")) else preserved
        val next = if (previous != null) books.map { if (it.id == b.id) updated else it } else books + updated
        persist(next); books = next; selected = b.id; screen = "Detail"
        if (previous == null || needsMetadata(updated)) reviewEntryMetadata(listOf(updated))
    }
    val coverContext = LocalContext.current.applicationContext
    var backupWarning by remember { mutableStateOf("") }
    val updateState = remember { UpdateCheckState(coverContext) }
    val isolatedPilot = coverContext.packageName == "com.bookgoblin.enginepilot"
    LaunchedEffect(Unit) { if (!isolatedPilot) updateState.check(coverContext) }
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
    val artworkSources = (books + wishlist).map { it.cover }.filter { it.startsWith("https://covers.openlibrary.org/") }.distinct()
    LaunchedEffect(artworkSources) {
        for (source in artworkSources) {
            val downloaded = withContext(Dispatchers.IO) {
                if (CoverStorage.cached(coverContext, source) != null) false
                else CoverStorage.download(coverContext, source) != null
            }
            if (downloaded) ArtworkRevision.value++
            delay(1000)
        }
    }
    var artworkReturn by remember { mutableStateOf("Options") }
    var missingArtwork by remember { mutableStateOf(emptySet<String>()) }
    var dismissedArtwork by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(books, wishlist, ArtworkRevision.value, screen) {
        if (screen == "Library" || screen == "Home") {
            val missing = withContext(Dispatchers.IO) { missingArtworkIds(coverContext, books + wishlist) }
            missingArtwork = missing
            dismissedArtwork = dismissedArtwork.intersect(missing)
        }
    }
    val showArtworkNotice = missingArtwork.any { it !in dismissedArtwork }
    val book = books.find { it.id == selected }
    BackHandler(enabled = screen.startsWith("Options") && screen != "Options" || screen == "Edit" || screen == "Detail" || screen == "Author" || screen == "Series" || screen == "Collection" || (screen == "AnalyticsResults" || screen == "HoardValue")) { if (screen == "OptionsArtwork") screen = artworkReturn else if (screen.startsWith("Options")) { scanOnEntry = false; entryMetadataIds = emptySet(); screen = "Options" } else if (screen == "Collection") screen = "Home" else if ((screen == "AnalyticsResults" || screen == "HoardValue")) screen = "Stats" else if (screen == "Edit" && wishlistMode) { wishlistMode = false; suggestedBook = null; screen = "Wishlist" } else screen = if (screen == "Series") "Detail" else if (screen == "Author") authorReturn else if (screen == "Edit" && book != null) "Detail" else if (screen == "Detail") detailReturn else "Library" }
    Scaffold(containerColor = Background, bottomBar = {
        if (screen !in listOf("Edit", "Detail", "Journal")) NavigationBar(containerColor = Panel) {
            listOf("Home", "Library", "Add", "Stats", "Options").forEach { tab ->
                val icon = when (tab) { "Home" -> Icons.Default.Home; "Library" -> Icons.Default.MenuBook; "Add" -> Icons.Default.AddCircle; "Options" -> Icons.Default.Settings; else -> Icons.Default.BarChart }
                NavigationBarItem(selected = screen == tab || (tab == "Home" && screen in listOf("Collection", "Wishlist", "Authors")) || (tab == "Stats" && (screen == "AnalyticsResults" || screen == "HoardValue")) || (tab == "Options" && screen.startsWith("Options")), onClick = { detailReturn = "Library"; if (tab == "Add") { selected = null; suggestedBook = null; wishlistMode = false; scanOnEntry = false; screen = "Edit" } else screen = tab }, icon = { if (tab == "Options" && updateState.available != null) UpdateBeacon() else Icon(icon, contentDescription = null) }, label = { Text(tab, color = if (tab == "Options" && updateState.available != null) Orange else Color.Unspecified) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Orange, selectedTextColor = Orange, indicatorColor = Color(0xFF493622)))
            }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (screen) {
                "Home" -> LibraryHome(
                    books = books, wishlistCount = wishlist.size, favoriteAuthorsCount = favoriteAuthors.size,
                    pageGoal = prefs.getInt("analyticsPageGoal", 20).coerceIn(1, 10000),
                    minuteGoal = prefs.getInt("analyticsMinuteGoal", 30).coerceIn(1, 10000),
                    onOpen = { detailReturn = "Home"; selected = it.id; screen = "Detail" },
                    onLibrary = { clearFilters(); query = ""; screen = "Library" },
                    onReading = { clearFilters(); query = ""; statusFilter = "Reading"; screen = "Library" },
                    onAdd = { selected = null; suggestedBook = null; wishlistMode = false; scanOnEntry = false; screen = "Edit" },
                    onScan = { selected = null; suggestedBook = null; wishlistMode = false; scanOnEntry = true; screen = "Edit" },
                    onCollection = { screen = "Collection" },
                    onJournal = { journalBook = null; screen = "Journal" },
                    onWishlist = { screen = "Wishlist" }, onAuthors = { screen = "Authors" },
                    onStats = { screen = "Stats" },
                    artworkNotice = {
                        if (showArtworkNotice) MissingArtworkNotice(missingArtwork.size, { dismissedArtwork = missingArtwork }, { artworkReturn = "Home"; screen = "OptionsArtwork" })
                    }
                )
                "Collection" -> OwnershipCollection(books, onBack = { screen = "Home" }, onOpen = { detailReturn = "Collection"; selected = it.id; screen = "Detail" })
                "Library" -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LibraryHeading("My library", "${books.size} titles in your collection", Modifier.weight(1f))
                        FilledTonalIconButton(onClick = { selected = null; suggestedBook = null; wishlistMode = false; scanOnEntry = false; screen = "Edit" }) {
                            Icon(Icons.Default.Add, "Add a book")
                        }
                    }
                    if (showArtworkNotice) MissingArtworkNotice(missingArtwork.size, { dismissedArtwork = missingArtwork }, { artworkReturn = "Library"; screen = "OptionsArtwork" })
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), singleLine = true,
                        label = { Text("Search your collection") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = { if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear search") } },
                        shape = RoundedCornerShape(14.dp))
                    ShelfStatusChips(statusFilter) { statusFilter = it }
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
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("${visible.size} of ${books.size} books", color = Muted, fontSize = 12.sp); Spacer(Modifier.weight(1f)); if (active > 0 || query.isNotBlank()) TextButton(onClick = { clearFilters(); query = "" }) { Text("Clear") }; IconButton(onClick = { listShelf = !listShelf; prefs.edit().putBoolean("ui_library_list", listShelf).apply() }) { Icon(if (listShelf) Icons.Default.GridView else Icons.Default.ViewList, if (listShelf) "Switch to cover grid" else "Switch to list view", tint = Brass) } }
                    if (visible.isEmpty()) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.MenuBook, null, tint = Brass, modifier = Modifier.size(36.dp))
                            Text(if (books.isEmpty()) "Your shelves are waiting" else "No matching books", style = MaterialTheme.typography.titleLarge)
                            Text(if (books.isEmpty()) "Add a book to begin your collection." else "Try clearing the search or filters.", color = Muted)
                            OutlinedButton(onClick = { if (books.isEmpty()) { selected = null; suggestedBook = null; wishlistMode = false; scanOnEntry = false; screen = "Edit" } else { clearFilters(); query = "" } }) {
                                Text(if (books.isEmpty()) "Add a book" else "Clear filters")
                            }
                        }
                    } else if (listShelf) {
                        LazyColumn(Modifier.weight(1f), state = shelfListState, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                            items(visible, key = { it.id }) { b -> ShelfListRow(b) { detailReturn = "Library"; selected = b.id; screen = "Detail" } }
                        }
                    } else {
                        LazyVerticalGrid(columns = GridCells.Adaptive(116.dp), modifier = Modifier.weight(1f), state = shelfGridState,
                            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                            items(visible, key = { it.id }) { b -> BookCard(b) { detailReturn = "Library"; selected = b.id; screen = "Detail" } }
                        }
                    }
                }
                "Journal" -> JournalScreen(books, journalBook, onBack = { screen = if (journalBook == null) "Home" else "Detail" }, onUpdate = { id, notes -> val next = books.map { if (it.id == id) it.copy(journal = notes) else it }; persist(next); books = next })
                "Wishlist" -> WishlistScreen(wishlist, wishlistMessage, onAuthor = { name -> authorReturn = "Wishlist"; authorPage = name; screen = "Author" }, onAdd = { wishlistMode = true; suggestedBook = null; selected = null; screen = "Edit" }, onChange = { entry -> saveWishlist(wishlist.map { if (it.id == entry.id) entry else it }) }, onRemove = { entry -> saveWishlist(wishlist.filterNot { it.id == entry.id }) }, onAcquire = { entry ->
                    if (books.any { sameWork(it, entry) }) wishlistMessage = "Already owned. Remove the wishlist entry if desired."
                    else { val next = books + entry.copy(wanted = false, status = "Want to read"); val remaining = wishlist.filterNot { it.id == entry.id }; persistAll(next + remaining); books = next; wishlist = remaining; wishlistMessage = "Moved to library." }
                })
                "Authors" -> LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { SectionTitle("Favorite authors"); Text("Follow authors from your library.", color = Muted) }
                    val names = (favoriteAuthors + books.map { it.author.trim() }.filter { it.isNotBlank() }).distinctBy { it.lowercase() }.sortedWith(compareBy<String> { name -> favoriteAuthors.none { it.equals(name, true) } }.thenBy { it.lowercase() })
                    items(names) { name ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f).clickable { authorReturn = "Authors"; authorPage = name; screen = "Author" })
                            TextButton(onClick = { toggleAuthor(name) }) { Text(if (favoriteAuthors.any { it.equals(name, true) }) "★" else "☆") }
                        }
                    }
                }
                "Author" -> AuthorBooks(authorPage, books, favoriteAuthors.any { it.equals(authorPage, true) }, { toggleAuthor(authorPage) }, onOpen = { selected = it.id; screen = "Detail" }, onBack = { screen = authorReturn }, onWish = { result -> wishlistMode = true; suggestedBook = result; selected = null; screen = "Edit" }, onAdd = { result ->
                    wishlistMode = false; suggestedBook = result; selected = null; screen = "Edit"
                })
                "Series" -> LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { TextButton(onClick = { screen = "Detail" }) { Text("← Back") }; SectionTitle(seriesPage); Text("In your library", color = Orange) }
                    items(books.filter { it.series.equals(seriesPage, true) }.sortedBy { if (it.seriesNumber == 0) Int.MAX_VALUE else it.seriesNumber }) { entry -> BookRow(entry) { selected = entry.id; screen = "Detail" } }
                }
                "Stats" -> ReadingAnalytics(books, prefs, wishlist, onExplore = { label, matches ->
                    analyticsTitle = label; analyticsIds = matches.map { it.id }.toSet(); analyticsQuery = ""; analyticsSort = "Title"; screen = "AnalyticsResults"
                }, onOpen = { detailReturn = "Stats"; selected = it.id; screen = "Detail" }, listState = analyticsScroll, onHoard = { screen = "HoardValue" })
                "HoardValue" -> HoardValueScreen(books, onBack = { screen = "Stats" }, onPrice = { id, cents -> val next = books.map { if (it.id == id) it.copy(appraisalCents = cents) else it }; persist(next); books = next })
                "AnalyticsResults" -> {
                    val matching = books.filter { it.id in analyticsIds }
                    val filtered = matching.filter { it.title.contains(analyticsQuery, true) || it.author.contains(analyticsQuery, true) }
                    val sorted = when (analyticsSort) { "Author" -> filtered.sortedBy { it.author.lowercase() }; "Year" -> filtered.sortedBy { if (it.year > 0) it.year else Int.MAX_VALUE }; else -> filtered.sortedBy { it.title.lowercase() } }
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { screen = "Stats" }) { Text("← Reading stats") }
                        SectionTitle(analyticsTitle)
                        Text("${matching.size} books in your collection", color = Muted)
                        OutlinedTextField(analyticsQuery, { analyticsQuery = it }, Modifier.fillMaxWidth(), label = { Text("Search these books") }, singleLine = true)
                        LibraryChoice("Sort", analyticsSort, listOf("Title", "Author", "Year"), { analyticsSort = it })
                        if (sorted.isEmpty()) Text("No matching books.", color = Muted)
                        LazyColumn(Modifier.weight(1f), state = analyticsResultsScroll, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sorted, key = { it.id }) { entry -> BookRow(entry) { detailReturn = "AnalyticsResults"; selected = entry.id; screen = "Detail" } }
                        }
                    }
                }
                "Options" -> OptionsScreen(backupWarning, updateState.available) { scanOnEntry = false; entryMetadataIds = emptySet(); artworkReturn = "Options"; screen = it }
                "OptionsMetadata" -> OptionsPage(onBack = { scanOnEntry = false; entryMetadataIds = emptySet(); screen = "Options" }) { MetadataRepairPanel(if (scanOnEntry) books.filter { it.id in entryMetadataIds } else books, autoScan = scanOnEntry) { id, result, suggested -> val next = books.map { if (it.id == id) applyMetadata(it, result, suggested) else it }; persist(next); books = next } }
                "OptionsArtwork" -> OptionsPage(onBack = { screen = artworkReturn }) { ArtworkPanel(books + wishlist) }
                "OptionsBackup" -> OptionsPage(onBack = { screen = "Options" }) {
                    if (backupWarning.isNotBlank()) Text("Automatic backup: " + backupWarning, color = MaterialTheme.colorScheme.error)
                    BackupPanel(booksJson = { BookCodec.encode(books + wishlist) }, snapshot = snapshot, onRestore = { restored, settings ->
                        val next = BookCodec.decode(restored)
                        val authors = settings?.getJSONArray("favoriteAuthors")?.let { array ->
                            (0 until array.length()).map { array.getString(it) }.toSet()
                        }
                        LiveRestoreJournal.replace(coverContext, prefs, BookCodec.encode(books + wishlist), next, settings, persistAll)
                        if (authors != null) favoriteAuthors = authors
                        books = next.filterNot { it.wanted }; wishlist = next.filter { it.wanted }; selected = null
                        reviewEntryMetadata(books)
                    })
                }
                "OptionsImport" -> OptionsPage(onBack = { screen = "Options" }) {
                    LibraryImportPanel(books + wishlist) { imported ->
                        val next = books + imported
                        persist(next); books = next
                        reviewEntryMetadata(imported)
                    }
                }
                "OptionsUpdates" -> OptionsPage(onBack = { screen = "Options" }) { if (isolatedPilot) Text("Updates disabled in the isolated engine pilot.") else UpdatePanelContent(updateState) }
                "OptionsAbout" -> OptionsPage(onBack = { screen = "Options" }) { OptionsAbout() }
                "Detail" -> if (book != null) {
                    BookDetailScreen(
                        book = book,
                        favoriteAuthor = favoriteAuthors.any { it.equals(book.author.trim(), true) },
                        metadataBusy = metadataBusy,
                        metadataStatus = metadataStatus,
                        onBack = { screen = detailReturn },
                        onEdit = { screen = "Edit" },
                        onDelete = { confirmDelete = true },
                        onAuthor = { authorReturn = "Detail"; authorPage = book.author; screen = "Author" },
                        onFavoriteAuthor = { toggleAuthor(book.author) },
                        onSeries = { seriesPage = book.series; screen = "Series" },
                        onRefresh = {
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
                        },
                        onJournal = { journalBook = book.id; screen = "Journal" },
                        onCodexSave = { expected, raw ->
                            val current = requireNotNull(books.find { it.id == book.id })
                            check(current.codex == expected) { "Codex changed; reopen the editor" }
                            check(BookWorld.edition(current) == BookWorld.edition(book) && current.progress == book.progress) { "Reading scope changed" }
                            BookWorld.decode(current.id, raw)
                            val next = books.map { if (it.id == current.id) it.copy(codex = raw) else it }
                            persist(next); books = next
                        },
                        onProgress = { value, status ->
                            books.find { it.id == book.id }?.let { current ->
                                wishlistMode = false
                                save(current.copy(progress = value, status = status))
                            }
                        }
                    )
                    if (confirmDelete) AlertDialog(
                        onDismissRequest = { confirmDelete = false },
                        title = { Text("Delete this book?") },
                        text = { Text("This removes it from your library, including reading history, journal entries and the manual Living Codex.") },
                        confirmButton = { TextButton(onClick = {
                            val next = books.filterNot { it.id == book.id }
                            persist(next); books = next; confirmDelete = false; selected = null; screen = "Library"
                        }) { Text("Delete") } },
                        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
                    )
                }
                "Edit" -> BookEditor(book, onCancel = { suggestedBook = null; screen = if (wishlistMode) "Wishlist" else if (book == null) "Library" else "Detail"; wishlistMode = false }, onSave = { saved -> suggestedBook = null; save(saved) }, suggestion = suggestedBook, scanOnEntry = scanOnEntry, onScanStarted = { scanOnEntry = false })
            }
        }
    }
}


@Composable
private fun UpdateBeacon() {
    val transition = rememberInfiniteTransition(label = "Update beacon")
    val alpha by transition.animateFloat(
        initialValue = 0.18f, targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "Glow"
    )
    BadgedBox(badge = { Badge(containerColor = Orange) }) {
        Icon(Icons.Default.Settings, contentDescription = "Update available", tint = Orange,
            modifier = Modifier.size(24.dp).drawBehind {
                drawCircle(brush = Brush.radialGradient(listOf(Orange.copy(alpha = alpha), Color.Transparent), center = center, radius = size.width * 0.95f), radius = size.width * 0.95f)
            })
    }
}

@Composable
private fun MissingArtworkNotice(count: Int, onLater: () -> Unit, onFind: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Panel,
        shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Orange.copy(alpha = 0.45f))) {
        Column(Modifier.padding(12.dp)) {
            Text("Missing book covers ($count)", color = Orange, fontWeight = FontWeight.Bold)
            Text("Open Artwork Manager to download available covers or identify books that need a cover selected manually.", color = Muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onLater) { Text("Later") }
                TextButton(onClick = onFind) { Text("Find covers") }
            }
        }
    }
}
