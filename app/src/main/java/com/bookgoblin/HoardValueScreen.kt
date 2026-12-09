package com.bookgoblin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

internal fun appraisalPrice(raw: String): Long? {
    if (raw.isBlank()) return -1
    return runCatching {
        BigDecimal(raw.trim().replace(',', '.')).movePointRight(2).longValueExact()
            .also { require(it in 0..100_000_000L) }
    }.getOrNull()
}

private fun money(cents: Long): String =
    NumberFormat.getCurrencyInstance(Locale.GERMANY).format(BigDecimal.valueOf(cents, 2))

@Composable
internal fun HoardValueScreen(books: List<Book>, onBack: () -> Unit, onPrice: (String, Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var contact by remember { mutableStateOf("") }
    var contactDialog by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("hoard_auto_settings", android.content.Context.MODE_PRIVATE) }
    var autoPrices by remember { mutableStateOf(prefs.getBoolean("auto_prices", false)) }
    var approvedContact by remember { mutableStateOf("") }
    fun eligible(book: Book) = HoardPriceLookup.eligible(book) || PhysicalHoardPricing.eligible(book)
    fun quoteKey(book: Book) = book.id + ":" + book.isbn + ":" + book.ownedFormats.sorted().joinToString(",")
    var busy by remember { mutableStateOf(false) }
    var lookupMessage by remember { mutableStateOf("") }
    var quotes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var lookupJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var selected by remember { mutableStateOf(books.map { it.id }.toSet()) }
    var editing by remember { mutableStateOf<Book?>(null) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var reduced by remember { mutableStateOf(!android.animation.ValueAnimator.areAnimatorsEnabled()) }
    var snapshot by remember { mutableStateOf<List<Book>?>(null) }
    var count by remember { mutableIntStateOf(0) }
    var receipt by remember { mutableStateOf(false) }
    var selectedCount by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("All") }
    var filtersOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(HoardHistory.read(context)) }
    var recorded by remember { mutableStateOf(false) }
    var wholeLibrary by remember { mutableStateOf(false) }
    val visible = remember(books, query, format) { books.filter { hoardMatches(it, query, format) } }
    val priced = remember(books, selected, quotes) { books.filter { it.id in selected }.map { book -> if (book.appraisalCents < 0 && eligible(book)) book.copy(appraisalCents = quotes[quoteKey(book)] ?: -1) else book }.filter { it.appraisalCents in 0..100_000_000L } }
    fun checkPrices() {
        if (busy || snapshot != null) return
        val email = approvedContact
        val targets = books.filter { it.appraisalCents < 0 && (HoardPriceLookup.eligible(it) ||
            (PhysicalHoardPricing.eligible(it) && email.isNotBlank())) }
        if (targets.isEmpty()) { lookupMessage = "No eligible books to check"; return }
        busy = true
        lookupJob = scope.launch {
            var found = 0
            var failures = 0
            try {
                targets.forEachIndexed { index, book ->
                    lookupMessage = "Checking ${index + 1} of ${targets.size} ISBNs"
                    val physical = PhysicalHoardPricing.eligible(book)
                    try {
                        val quote = if (physical) PhysicalHoardPricing.lookup(context, book, email) else HoardPriceLookup.lookup(context, book)
                        val key = quoteKey(book)
                        quotes = if (quote != null) { found++; quotes + (key to quote) } else quotes - key
                    } catch (e: CancellationException) { throw e } catch (e: Exception) {
                        failures++
                        if (failures >= 5) { lookupMessage = "Paused after 5 service errors; $found prices found"; return@launch }
                    }
                    delay(if (physical) 1100L else 350L)
                }
                lookupMessage = "$found prices found · $failures service errors"
            } catch (e: CancellationException) {
                lookupMessage = "Price check cancelled"
                throw e
            } finally { busy = false }
        }
    }
    LaunchedEffect(autoPrices, approvedContact) {
        if (autoPrices) checkPrices()
    }
    val run = snapshot
    val prefix = remember(run) { hoardPrefix(run.orEmpty()) }
    LaunchedEffect(receipt, run) {
        if (receipt && run != null && !recorded) {
            HoardHistory.record(context, prefix.last(), run.size, selectedCount, wholeLibrary)
            history = HoardHistory.read(context)
            recorded = true
        }
    }
    var replay by remember { mutableIntStateOf(0) }
    var exportMessage by remember { mutableStateOf("") }
    val lines = remember(run, selectedCount) { if (run == null) emptyList() else listOf(
        java.time.LocalDate.now().toString(),
        "${run.size} of $selectedCount selected books priced",
        "Total: " + money(prefix.last()),
        "Average: " + money(run.sumOf { it.appraisalCents } / run.size),
        "Manual / ebook / publisher list estimates",
        "Not a guaranteed resale price."
    ) }
    var pendingExport by remember { mutableStateOf<List<String>>(emptyList()) }
    val saveReceipt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            val export = pendingExport.toList()
            scope.launch {
                exportMessage = try {
                    withContext(Dispatchers.IO) {
                        requireNotNull(context.contentResolver.openOutputStream(uri)).use { writeHoardReceipt(export, it) }
                    }
                    "Receipt saved"
                } catch (e: CancellationException) { throw e } catch (e: Exception) { "Could not save receipt" }
            }
        }
    }
    BackHandler(enabled = run != null) { snapshot = null; receipt = false }

    LaunchedEffect(run, reduced, replay) {
        if (run != null) {
            if (reduced) count = run.size
            val start = android.os.SystemClock.elapsedRealtime()
            while (count < run.size) {
                val elapsed = android.os.SystemClock.elapsedRealtime() - start
                if (elapsed >= 8000) { count = run.size; break }
                delay((850L * kotlin.math.exp(-count / 5.0)).toLong().coerceAtLeast(28L))
                count = (count + if (count < 8) 1 else (run.size / 100).coerceAtLeast(1)).coerceAtMost(run.size)
            }
            if (!reduced && !receipt) delay(1000)
            receipt = true
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { if (snapshot != null) { snapshot = null; receipt = false } else onBack() }) { Text("← Back") }
        Text("Hoard Value", style = MaterialTheme.typography.headlineMedium)
        if (run == null) {
            Text("EUR estimates: manual, ebook retail or physical publisher list price. Not resale value.")
            Text("${priced.size} of ${books.count { it.id in selected }} selected books priced")
            Row {
                TextButton(onClick = { filtersOpen = true }) { Text("Filters ($format)") }
                TextButton(onClick = { historyOpen = true }) { Text("History") }
            }
            Text("${visible.size} visible · ${books.count { it.id in selected } - priced.size} selected unpriced")
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selected = visible.map { it.id }.toSet() }) { Text("Select visible") }
                TextButton(onClick = { selected = emptySet() }) { Text("Clear") }
                Checkbox(checked = reduced, onCheckedChange = { reduced = it })
                Text("Skip motion")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = autoPrices, onCheckedChange = {
                    autoPrices = it
                    prefs.edit().putBoolean("auto_prices", it).apply()
                    if (!it) lookupJob?.cancel()
                })
                Text("Auto-check prices")
                TextButton(onClick = { contactDialog = true }) { Text("Physical setup") }
            }
            if (busy) {
                TextButton(onClick = { lookupJob?.cancel() }) { Text("Cancel lookup") }
            } else {
                TextButton(onClick = { checkPrices() }) { Text("Check all prices") }
            }
            if (approvedContact.isBlank() && books.any { PhysicalHoardPricing.eligible(it) && it.appraisalCents < 0 }) {
                Text("Physical prices require contact setup.", style = MaterialTheme.typography.labelSmall)
            }
            if (lookupMessage.isNotBlank()) Text(lookupMessage)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { book ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = book.id in selected, onCheckedChange = { selected = if (it) selected + book.id else selected - book.id })
                        Cover(book, Modifier.width(40.dp).height(60.dp))
                        Column(Modifier.weight(1f).padding(8.dp)) {
                            Text(book.title)
                            if (book.appraisalCents < 0 && !quotes.containsKey(quoteKey(book))) Text(
                                if (HoardPriceLookup.isbn(book.isbn) == null) "Missing or invalid ISBN" else if (book.editionSuggested) "Confirm the edition in Edit book" else if (!eligible(book)) "Manual price needed for format" else "No quote loaded",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        TextButton(onClick = { editing = book; input = if (book.appraisalCents >= 0) BigDecimal.valueOf(book.appraisalCents, 2).toPlainString() else ""; error = false }) {
                            Text(if (book.appraisalCents >= 0) money(book.appraisalCents) + " · manual" else if (eligible(book) && quotes.containsKey(quoteKey(book))) money(quotes.getValue(quoteKey(book))) + (if (PhysicalHoardPricing.eligible(book)) " · publisher" else " · retail") else "Set price")
                        }
                    }
                }
            }
            Button(enabled = priced.isNotEmpty() && !busy, onClick = { selectedCount = books.count { it.id in selected }; wholeLibrary = selectedCount == books.size; recorded = false; count = 0; receipt = false; snapshot = priced.toList() }, modifier = Modifier.fillMaxWidth()) { Text("Appraise ${priced.size} books") }
        } else {
            val total = prefix[count.coerceIn(0, run.size)]
            val rolling by animateFloatAsState(targetValue = total.toFloat(), animationSpec = tween(if (reduced || receipt) 0 else 180), label = "hoard counter")
            val displayTotal = if (receipt || count == run.size || reduced) total else rolling.toLong().coerceIn(0L, total)

            Text(money(displayTotal), style = MaterialTheme.typography.headlineLarge, color = Orange)
            Text("$count of ${run.size} priced books")
            if (count < run.size) {
                TextButton(onClick = { count = run.size; receipt = true }) { Text("Skip animation") }
                run.getOrNull(count)?.let { book ->
                    AnimatedContent(targetState = book, modifier = Modifier.align(Alignment.CenterHorizontally), transitionSpec = {
                        (slideInVertically(tween(160)) { -it / 2 } + fadeIn(tween(160))) togetherWith
                            (slideOutVertically(tween(120)) { it / 2 } + fadeOut(tween(120)))
                    }, label = "cover reveal") { current ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Cover(current, Modifier.width(90.dp).height(132.dp))
                            Text(current.title + " · + " + money(current.appraisalCents), maxLines = 1)
                        }
                    }
                }
            }
            LazyVerticalGrid(columns = GridCells.Adaptive(38.dp), modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items(count = count.coerceIn(0, run.size), key = { run[it].id }) { index ->
                    val book = run[index]
                    val reveal = remember { Animatable(if (reduced || receipt) 1f else 0f) }
                    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(if (reduced || receipt) 0 else 180)) }
                    Cover(book, Modifier.fillMaxWidth().aspectRatio(.68f).graphicsLayer {
                        alpha = reveal.value
                        scaleX = .7f + .3f * reveal.value
                        scaleY = .7f + .3f * reveal.value
                    })
                }
            }
            AnimatedVisibility(visible = receipt, enter = expandVertically(tween(if (reduced) 0 else 850)) + fadeIn(tween(if (reduced) 0 else 400))) {
                Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).background(Color(0xfff5e9d2)).padding(14.dp)) {
                    Text("BOOKGOBLIN · HOARD RECEIPT", color = Color(0xff31251c), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider(color = Color(0xff8a7159))
                    lines.forEach { Text(it, color = Color(0xff31251c), fontFamily = FontFamily.Monospace) }
                    Row {
                        TextButton(onClick = {
                            exportMessage = try { shareHoardReceipt(context, lines); "" } catch (e: Exception) { "Could not share receipt" }
                        }) { Text("Share PNG", color = Color(0xff713b13)) }
                        TextButton(onClick = { pendingExport = lines.toList(); saveReceipt.launch("BookGoblin-hoard.png") }) { Text("Save PNG", color = Color(0xff713b13)) }
                        TextButton(onClick = { count = 0; receipt = false; replay++ }) { Text("Replay", color = Color(0xff713b13)) }
                    }
                    if (exportMessage.isNotBlank()) Text(exportMessage, color = Color(0xff31251c))
                }
            }
        }
    }
    if (filtersOpen) {
        AlertDialog(onDismissRequest = { filtersOpen = false }, title = { Text("Collection filters") }, text = {
            Column {
                OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Title, author, series or genre") }, singleLine = true)
                Row {
                    listOf("All", "Physical", "Digital").forEach { option ->
                        TextButton(onClick = { format = option }) { Text(if (format == option) "✓ $option" else option) }
                    }
                }
                Text("Filters change visible books only. Use Select visible to replace your appraisal selection.")
            }
        }, confirmButton = { TextButton(onClick = { filtersOpen = false }) { Text("Done") } })
    }
    if (historyOpen) {
        AlertDialog(onDismissRequest = { historyOpen = false }, title = { Text("Valuation history") }, text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                if (history.isEmpty()) item { Text("Complete an appraisal to record a snapshot.") }
                items(history) { entry ->
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Text(money(entry.optLong("total")), style = MaterialTheme.typography.titleMedium)
                        Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(entry.optLong("time"))))
                        Text("${entry.optInt("priced")}/${entry.optInt("selected")} priced · " + if (entry.optBoolean("wholeLibrary")) "Whole library" else "Selection")
                    }
                    HorizontalDivider()
                }
            }
        }, confirmButton = { TextButton(onClick = { historyOpen = false }) { Text("Close") } })
    }
    if (contactDialog) {
        AlertDialog(onDismissRequest = { contactDialog = false }, title = { Text("Physical price lookup") }, text = {
            Column {
                Text("EasyCB requires a valid contact email for automated requests. Your email and ISBN are sent to easycbapi.nl only when you request physical prices. Publisher prices may be outdated. Email is kept in memory for this screen only. Confirming allows automatic physical lookups while this screen is open if auto-check is enabled.")
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact email") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            }
        }, confirmButton = { TextButton(enabled = android.util.Patterns.EMAIL_ADDRESS.matcher(contact).matches(), onClick = { approvedContact = contact.trim(); contactDialog = false }) { Text("Confirm") } }, dismissButton = { TextButton(onClick = { contactDialog = false }) { Text("Cancel") } })
    }
    editing?.let { book ->
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(book.title) }, text = {
            OutlinedTextField(value = input, onValueChange = { input = it; error = false }, label = { Text("Estimated value (EUR)") }, supportingText = { Text(if (error) "Enter a valid nonnegative amount with up to two decimals." else "Leave blank for unknown value.") }, isError = error, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        }, confirmButton = { TextButton(onClick = {
            val cents = appraisalPrice(input)
            if (cents == null) error = true else { onPrice(book.id, cents); editing = null }
        }) { Text("Save") } }, dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } })
    }
}
