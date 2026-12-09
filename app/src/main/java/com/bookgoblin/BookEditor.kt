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

@Composable internal fun BookEditor(existing: Book?, onCancel: () -> Unit, onSave: (Book) -> Unit, suggestion: BookResult? = null, scanOnEntry: Boolean = false, onScanStarted: () -> Unit = {}) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: suggestion?.title ?: "") }
    var author by remember(existing?.id) { mutableStateOf(existing?.author ?: suggestion?.author ?: "") }
    var type by remember(existing?.id) { mutableStateOf(existing?.type ?: "Book") }
    var ownedFormats by remember(existing?.id) { mutableStateOf(existing?.ownedFormats ?: emptySet<String>()) }
    var editionSuggested by remember(existing?.id) { mutableStateOf(existing?.editionSuggested ?: (suggestion?.isbn?.isNotBlank() == true)) }
    var isbn by remember(existing?.id) { mutableStateOf(existing?.isbn ?: suggestion?.isbn ?: "") }
    var language by remember(existing?.id) { mutableStateOf(existing?.language ?: suggestion?.language.orEmpty()) }
    var publisher by remember(existing?.id) { mutableStateOf(existing?.publisher ?: suggestion?.publisher.orEmpty()) }
    var editionKey by remember(existing?.id) { mutableStateOf(existing?.editionKey ?: suggestion?.editionKey.orEmpty()) }
    var originalTitle by remember(existing?.id) { mutableStateOf(existing?.originalTitle.orEmpty()) }
    var translator by remember(existing?.id) { mutableStateOf(existing?.translator.orEmpty()) }
    var searchLanguage by remember { mutableStateOf("") }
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
    LaunchedEffect(searchQuery, searchMode, lookupEnabled, searchLanguage) {
        val query = searchQuery.trim()
        results = emptyList()
        if (!lookupEnabled || query.length < 3) { lookupStatus = ""; return@LaunchedEffect }
        lookupStatus = "Searching book providers…"
        delay(700)
        try {
            results = withContext(Dispatchers.IO) { searchOpenLibrary(query, searchMode, searchLanguage) }
            showResults = true
            lookupStatus = if (results.isEmpty()) "No results found. You can enter the details yourself." else "Choose a matching book"
        } catch (e: java.io.IOException) { lookupStatus = "Search unavailable: ${e.message ?: e.javaClass.simpleName}. You can enter details manually."; showResults = false }
        catch (_: org.json.JSONException) { lookupStatus = "Couldn’t read the search results. You can enter details manually."; showResults = false }
    }
    var cover by remember(existing?.id) { mutableStateOf(existing?.cover ?: suggestion?.coverUrl ?: "") }
    var coverLocked by remember(existing?.id) { mutableStateOf(existing?.coverLocked ?: false) }
    var gallery by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var discovery by remember(existing?.id) { mutableStateOf(existing == null && suggestion == null) }
    var isbnBusy by remember { mutableStateOf(false) }
    var isbnNotice by remember { mutableStateOf("") }
    var proposedIsbn by remember { mutableStateOf<String?>(null) }
    var editionBusy by remember { mutableStateOf(false) }
    var editionCandidates by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var editionDialog by remember { mutableStateOf(false) }
    var editionRequest by remember { mutableIntStateOf(0) }
    fun invalidateEditionLookup() {
        editionRequest++
        editionBusy = false
        editionCandidates = emptyList()
        isbnNotice = ""
    }
    fun useEdition(result: BookResult, confirmed: Boolean = false) {
        isbn = validIsbn(result.isbn).orEmpty()
        editionSuggested = isbn.isNotBlank() && !confirmed
        language = result.language.ifBlank { language }
        publisher = result.publisher
        editionKey = result.editionKey
        if (!coverLocked && result.coverUrl != null) cover = result.coverUrl
        if (result.year != null) year = result.year.toString()
    }
    fun resolveEdition() {
        val request = ++editionRequest
        val draft = Book(title=title, author=author, type=type, status=status, progress=0, total=0, notes="", language=language.ifBlank { searchLanguage }, workKey=workKey, cover=cover, ownedFormats=ownedFormats, preferredFormat=existing?.preferredFormat.orEmpty())
        editionBusy = true
        editionCandidates = emptyList()
        isbnNotice = ""
        lookupScope.launch {
            try {
                val response = withContext(Dispatchers.IO) { metadataDebug(draft) }
                if (request != editionRequest) return@launch
                editionCandidates = response.candidates.filter { validIsbn(it.isbn) != null }
                val best = bestEditionSuggestion(draft, editionCandidates)
                if (best != null && validIsbn(isbn) == null) useEdition(best)
                isbnNotice = if (best == null && validIsbn(isbn) == null) "No edition ISBN found: " + response.diagnostics.joinToString(" | ") else ""
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { if (request == editionRequest) isbnNotice = "Edition lookup failed: " + e.message.orEmpty() }
            finally { if (request == editionRequest) editionBusy = false }
        }
    }
    LaunchedEffect(suggestion) { if (existing == null && suggestion != null && validIsbn(isbn) == null) resolveEdition() }
    fun findIsbn(raw: String) {
        val code=validIsbn(raw)
        if(isbnBusy)return
        discovery=true
        if(code==null){isbnNotice="This barcode is not a valid ISBN. Scan another barcode or enter the ISBN manually.";return}
        selectedLookup++; detailStatus = ""; invalidateEditionLookup()
        isbn=code;editionSuggested=false;isbnBusy=true;error="";isbnNotice=""
        lookupScope.launch {
            try { val result=withContext(Dispatchers.IO){lookupIsbn(code)}
                if(result==null)isbnNotice="No book found for ISBN $code. Try another scan, search by title, or enter details manually." else {
                    title=result.title;author=result.author;language=result.language;publisher=result.publisher;editionKey=result.editionKey;workKey=result.workKey.orEmpty();description="";year=result.year?.toString().orEmpty()
                    if(type!="Audiobook" && total.isBlank())total=result.pages?.toString().orEmpty()
                    if(!coverLocked && result.coverUrl!=null)cover=result.coverUrl
                    ownedFormats=ownedFormats+"Physical (other)";lookupEnabled=false;showResults=false;discovery=false
                }
            } catch(e:kotlinx.coroutines.CancellationException){throw e} catch(e:Exception){isbnNotice="Could not look up ISBN $code. ${e.message ?: "Connection or provider error"}. Retry or enter details manually."} finally{isbnBusy=false}
        }
    }
    val scanner=rememberLauncherForActivityResult(com.journeyapps.barcodescanner.ScanContract()){ result ->
        if (result.contents != null) findIsbn(result.contents)
        else { discovery = true; isbnNotice = "Scan cancelled. You can scan again or enter details manually." }
    }
    fun scanBarcode() {
        isbnNotice = ""
        scanner.launch(com.journeyapps.barcodescanner.ScanOptions().apply {
            setCaptureActivity(PortraitScanActivity::class.java)
            setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.EAN_13)
            setPrompt("Scan book ISBN barcode")
            setBeepEnabled(false)
            setOrientationLocked(true)
        })
    }
    LaunchedEffect(scanOnEntry) { if(scanOnEntry) { onScanStarted(); scanBarcode() } }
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
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            SectionTitle(if (existing == null) "Add to your hoard" else "Edit book")
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EditorSection("Find a book", "Search or scan ISBN", discovery, { discovery = it }) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SearchMode.entries.forEach { mode -> FilterChip(searchMode == mode, { searchMode = mode; lookupEnabled = true; selectedLookup++; detailStatus = "" }, label = { Text(mode.name) }) }
        }
        LibraryChoice("Search language", if (searchLanguage.isBlank()) "All languages" else bookLanguageName(searchLanguage), listOf("All languages") + bookLanguages.filterKeys { it.isNotBlank() }.values, { choice ->
            searchLanguage = bookLanguages.entries.firstOrNull { it.value == choice }?.key.orEmpty()
            lookupEnabled = true
        })
        OutlinedTextField(searchQuery, { searchQuery = it; lookupEnabled = true; selectedLookup++; detailStatus = ""; invalidateEditionLookup() }, Modifier.fillMaxWidth(), label = { Text(if (searchMode == SearchMode.All) "Search books" else "Search by " + searchMode.name.lowercase()) }, singleLine = true)
        Text(if (searchMode == SearchMode.Series) "Series matches depend on Open Library metadata; other related books may appear." else "Search Open Library by title, author or series.", color = Muted, fontSize = 12.sp)
        OutlinedButton(enabled=!isbnBusy,onClick={scanBarcode()}){Text("Scan ISBN barcode")}
        OutlinedTextField(isbn,{isbn=it;editionSuggested=false},Modifier.fillMaxWidth(),label={Text("ISBN")},singleLine=true)
        if (editionSuggested) Text("Suggested edition · edit ISBN or scan your copy to confirm")
        TextButton(enabled=!isbnBusy && validIsbn(isbn)!=null,onClick={findIsbn(isbn)}){Text(if(isbnBusy)"Looking up ISBN…" else "Find ISBN")}
        if (isbnNotice.isNotBlank()) {
            Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(isbnNotice, color = Color(0xFFFFAA80))
                    TextButton(onClick = { isbnNotice = ""; discovery = false; lookupEnabled = false; showResults = false }) { Text("Enter details manually") }
                }
            }
        }
        if (detailStatus.isNotBlank()) Text(detailStatus, color = Muted, fontSize = 12.sp)
        if (lookupStatus.isNotBlank()) Text(lookupStatus, color = Muted, fontSize = 12.sp)
        if (showResults && results.isNotEmpty()) {
            results.forEach { result ->
                Surface(Modifier.fillMaxWidth().clickable {
                    lookupEnabled = false
                    title = result.title
                    searchQuery = result.title
                    author = result.author
                    invalidateEditionLookup()
                    language = result.language.ifBlank { searchLanguage }; publisher = result.publisher; editionKey = result.editionKey; isbn = result.isbn; editionSuggested = isbn.isNotBlank()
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
                    discovery = false
                    lookupStatus = "Details added from book search. You can edit them below."
                    isbnNotice = ""
                    if (validIsbn(isbn) == null) resolveEdition()
                }, shape = RoundedCornerShape(10.dp), color = Panel, border = BorderStroke(1.dp, Color(0xFF40372F))) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (result.coverUrl != null) AsyncImage(model = result.coverUrl, contentDescription = null, modifier = Modifier.width(45.dp).height(64.dp).clip(RoundedCornerShape(5.dp)), contentScale = ContentScale.Crop)
                        else Box(Modifier.width(45.dp).height(64.dp).background(Color(0xFF332115)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MenuBook, null, tint = Orange) }
                        Spacer(Modifier.width(12.dp))
                        Column { Text(result.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(listOfNotNull(result.author.takeIf { it.isNotBlank() }, result.year?.toString(), result.genres.takeIf { it.isNotBlank() }, result.seriesNames.firstOrNull()).joinToString(" · "), color = Muted, fontSize = 12.sp) }
                    }
                }
            }
            TextButton(onClick = { showResults = false; lookupEnabled = false; lookupStatus = ""; discovery = false }) { Text("Enter details manually") }
        }

            }
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Book essentials", fontWeight = FontWeight.Bold)
                    Text(if (editionBusy) "Finding edition ISBN…" else if (isbn.isNotBlank()) "ISBN: $isbn" + if (editionSuggested) " · suggested" else "" else "ISBN not yet available")
                    if (!discovery && isbnNotice.isNotBlank()) Text(isbnNotice)
                    TextButton(enabled = !editionBusy && title.isNotBlank(), onClick = { if (editionCandidates.isEmpty()) { editionDialog = true; resolveEdition() } else editionDialog = true }) { Text("Change edition / find ISBN") }
                    if (editionSuggested && validIsbn(isbn) != null) TextButton(onClick = { editionSuggested = false }) { Text("Confirm this ISBN matches my copy") }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.width(64.dp).height(92.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF332115)).clickable { pickCover.launch("image/*") }, contentAlignment = Alignment.Center) {
                            if (cover.isBlank()) Icon(Icons.Default.AddPhotoAlternate, "Add cover", tint = Orange)
                            else AsyncImage(model = if (cover.startsWith("https://")) cover else File(cover), contentDescription = "Change cover", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(title, { title = it; selectedLookup++; detailStatus = ""; invalidateEditionLookup() }, Modifier.fillMaxWidth(), label = { Text("Title *") }, singleLine = true)
        OutlinedTextField(author, { author = it; invalidateEditionLookup() }, Modifier.fillMaxWidth(), label = { Text("Author") }, singleLine = true)

                        }
                    }
                    LibraryChoice("Status", status, statuses.toList(), { status = it })
                }
            }
            var formatOpen by remember { mutableStateOf(false) }
            EditorSection("Ownership & cover", ownedFormats.sorted().joinToString(" · ").ifBlank { "Formats and artwork" }, formatOpen, { formatOpen = it }) {
        Text("Formats you own (select all that apply)",color=Orange)
        ownershipFormats.chunked(2).forEach { formats ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                formats.forEach { format -> FilterChip(selected = format in ownedFormats, onClick = { ownedFormats = if (format in ownedFormats) ownedFormats - format else ownedFormats + format }, label = { Text(format) }, modifier = Modifier.weight(1f)) }
            }
        }
        OutlinedButton(onClick = { pickCover.launch("image/*") }) { Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp)); Text(if (cover.isBlank()) "Add cover image" else "Change cover image") }
        OutlinedButton(enabled=title.isNotBlank(),onClick={gallery=true}) { Text("Browse edition covers") }
        Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(coverLocked,{coverLocked=it}); Text("Keep selected cover") }
        if(existing!=null) TextButton(onClick={cover=existing.cover;coverLocked=existing.coverLocked}){Text("Restore saved cover")}


            }
            var readingOpen by remember { mutableStateOf(false) }
            EditorSection("Reading progress", "$status · $progress / ${total.ifBlank { "?" }}", readingOpen, { readingOpen = it }) {
        Text("Reading type", color = Muted); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { categories.forEach { FilterChip(type == it, { type = it }, label = { Text(it) }) } }
        val unit = if (type == "Audiobook") "minutes" else "pages"
        OutlinedTextField(progress, { progress = it }, Modifier.fillMaxWidth(), label = { Text("Current $unit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(total, { total = it }, Modifier.fillMaxWidth(), label = { Text("Total $unit (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)

            }
            var editionOpen by remember { mutableStateOf(false) }
            EditorSection("Edition information", bookLanguageName(language), editionOpen, { editionOpen = it }) {
        LibraryChoice("Book language", bookLanguageName(language), (bookLanguages.values + bookLanguageName(language)).distinct(), { choice -> language = bookLanguages.entries.firstOrNull { it.value == choice }?.key ?: language })
        OutlinedTextField(originalTitle, { originalTitle = it }, Modifier.fillMaxWidth(), label = { Text("Original title (optional)") })
        OutlinedTextField(publisher, { publisher = it }, Modifier.fillMaxWidth(), label = { Text("Publisher (optional)") })
        OutlinedTextField(translator, { translator = it }, Modifier.fillMaxWidth(), label = { Text("Translator (optional)") })

            }
            var infoOpen by remember { mutableStateOf(false) }
            EditorSection("Book information", series.ifBlank { "Series, genre and description" }, infoOpen, { infoOpen = it }) {
        OutlinedTextField(series, { series = it }, Modifier.fillMaxWidth(), label = { Text("Series (optional)") }, singleLine = true)
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Book description") }, minLines = 3, maxLines = 6)
        OutlinedTextField(year, { year = it }, Modifier.fillMaxWidth(), label = { Text("First publication year (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(seriesNumber, { seriesNumber = it }, Modifier.fillMaxWidth(), label = { Text("Number in series (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(genre, { genre = it }, Modifier.fillMaxWidth(), label = { Text("Genre (optional)") }, singleLine = true)
        OutlinedTextField(lists, { lists = it }, Modifier.fillMaxWidth(), label = { Text("Custom lists, separated by commas") }, singleLine = true)

            }
            var notesOpen by remember { mutableStateOf(false) }
            EditorSection("Personal notes & rating", if (rating > 0) "$rating / 5 stars" else "Optional", notesOpen, { notesOpen = it }) {
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(favorite, { favorite = it }); Text("Favorite") }
        Text("Rating (optional)", color = Muted)
        Row { (1..5).forEach { n -> IconButton(onClick = { rating = if (rating == n) 0 else n }) { Icon(if (n <= rating) Icons.Default.Star else Icons.Default.StarBorder, "$n stars", tint = Orange) } } }
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 3)

            }
        }
        if (editionDialog) AlertDialog(onDismissRequest={editionDialog=false}, title={Text("Choose edition")}, text={ LazyColumn(Modifier.heightIn(max=360.dp)) { items(editionCandidates) { candidate -> TextButton(onClick={useEdition(candidate, confirmed = true); if (existing == null && candidate.workKey == workKey) { title = candidate.title; selectedLookup++; detailStatus = "" }; editionDialog=false}) { Text(listOf(candidate.title,candidate.isbn,candidate.publisher,candidate.language,candidate.editionFormat,candidate.year?.toString().orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")) } }; if (editionBusy) item { Text("Searching editions…") }; if (!editionBusy && editionCandidates.isEmpty()) item { Text(isbnNotice.ifBlank { "No editions found" }) } } }, confirmButton={TextButton(onClick={editionDialog=false}){Text("Close")}})
        proposedIsbn?.let { code -> AlertDialog(onDismissRequest={proposedIsbn=null},title={Text("Save edition ISBN?")},text={Text("Does $code identify your actual copy, not just its cover?")},confirmButton={TextButton(onClick={isbn=code;editionSuggested=false;proposedIsbn=null;isbnNotice=""}){Text("Save ISBN")}},dismissButton={TextButton(onClick={proposedIsbn=null}){Text("Cover only")}}) }
        if(gallery) CoverGallery(workKey,title,author,onDismiss={gallery=false},onSelect={url, editionIsbn -> cover=url;coverLocked=true;gallery=false; if (isbn.isBlank() && editionIsbn != null) { isbnNotice="Edition ISBN available: $editionIsbn. Confirm it matches your copy."; proposedIsbn=editionIsbn } })
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFAA80))
        Button(enabled = !editionBusy && !isbnBusy && detailStatus != "Looking for series information…", onClick = {
            val p = progress.toIntOrNull(); val t = if (total.isBlank()) 0 else total.toIntOrNull(); val sn = if (seriesNumber.isBlank()) 0 else seriesNumber.toIntOrNull()
            error = when { title.isBlank() -> "Please enter a title."; p == null || p < 0 || t == null || t < 0 -> "Enter valid non-negative whole numbers."; sn == null || sn < 0 -> "Enter a valid series number."; t > 0 && p > t -> "Progress cannot exceed the total."; else -> "" }
            if (year.isNotBlank() && year.toIntOrNull()?.let { it in 1..9999 } != true) error = "Enter a valid publication year."
            if (error.isEmpty() && p != null && t != null && sn != null) onSave(Book(existing?.id ?: UUID.randomUUID().toString(), title.trim(), author.trim(), type, status, p, t, notes.trim(), cover, series.trim(), sn, genre.trim(), rating, favorite, lists.trim(), existing?.history ?: emptyList(), year.toIntOrNull() ?: 0, workKey, description.trim(), coverLocked = coverLocked, ownedFormats = ownedFormats, isbn = isbn, editionSuggested = editionSuggested, language = language, publisher = publisher.trim(), editionKey = editionKey, originalTitle = originalTitle.trim(), translator = translator.trim(), journal = existing?.journal ?: emptyList(), wanted = existing?.wanted ?: false, priority = existing?.priority ?: "Normal", priceCents = existing?.priceCents ?: -1, purchaseLink = existing?.purchaseLink.orEmpty(), preferredFormat = existing?.preferredFormat.orEmpty(), appraisalCents = existing?.appraisalCents ?: -1))
        }, modifier = Modifier.fillMaxWidth()) { Text("Save book") }


        }
    }
}



@Composable private fun EditorSection(title: String, summary: String, expanded: Boolean, onExpanded: (Boolean) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clickable { onExpanded(!expanded) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold)
                    Text(summary, color = Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, if (expanded) "Collapse $title" else "Expand $title", tint = Orange)
            }
            if (expanded) Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        }
    }
}

@Composable internal fun CoverGallery(work: String,title: String,author: String,onDismiss: ()->Unit,onSelect: (String, String?)->Unit) {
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
    fun select(url:String, editionIsbn:String? = null) {
        if(busy)return
        busy=true;message="Saving cover…"
        scope.launch {
            try { val saved=withContext(Dispatchers.IO){CoverStorage.download(context,url)};if(saved!=null)onSelect(saved, editionIsbn?.let(::validIsbn)) else message="Cover unavailable. Try another image." }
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
            if(candidate!=null) Row(verticalAlignment=Alignment.CenterVertically){AsyncImage(model=candidate,contentDescription="ISBN cover",modifier=Modifier.width(65.dp).height(90.dp));TextButton(enabled=!busy,onClick={candidate?.let{select(it, clean)}}){Text("Use ISBN cover")}}
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank()) Text(message,color=Muted)
            LazyVerticalGrid(columns=GridCells.Fixed(2),modifier=Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                items(covers,key={it.id}){entry->Column(Modifier.clickable(enabled=!busy){select(entry.image, entry.isbn)}){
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
