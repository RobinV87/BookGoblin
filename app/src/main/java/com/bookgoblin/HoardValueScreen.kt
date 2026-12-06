package com.bookgoblin

import android.content.Intent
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
    var busy by remember { mutableStateOf(false) }
    var lookupMessage by remember { mutableStateOf("") }
    var quotes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var lookupJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var selected by remember { mutableStateOf(books.map { it.id }.toSet()) }
    var editing by remember { mutableStateOf<Book?>(null) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var reduced by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf<List<Book>?>(null) }
    var count by remember { mutableIntStateOf(0) }
    var receipt by remember { mutableStateOf(false) }
    var selectedCount by remember { mutableIntStateOf(0) }
    val priced = books.filter { it.id in selected }.map { book -> if (book.appraisalCents < 0 && HoardPriceLookup.eligible(book)) book.copy(appraisalCents = quotes[book.id + ":" + book.isbn] ?: -1) else book }.filter { it.appraisalCents in 0..100_000_000L }
    val run = snapshot
    LaunchedEffect(run, reduced) {
        if (run != null) {
            if (reduced) count = run.size
            val start = android.os.SystemClock.elapsedRealtime()
            while (count < run.size) {
                val elapsed = android.os.SystemClock.elapsedRealtime() - start
                if (elapsed >= 8000) { count = run.size; break }
                delay((650L - count * 55L).coerceAtLeast(35L))
                count = (count + if (count < 8) 1 else (run.size / 100).coerceAtLeast(1)).coerceAtMost(run.size)
            }
            if (!reduced) delay(600)
            receipt = true
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { if (snapshot != null) { snapshot = null; receipt = false } else onBack() }) { Text("← Back") }
        Text("Hoard Value", style = MaterialTheme.typography.headlineMedium)
        if (run == null) {
            Text("Manual estimates and NL ebook retail list prices · EUR. Physical books require manual pricing.")
            Text("${priced.size} of ${books.count { it.id in selected }} selected books priced")
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selected = books.map { it.id }.toSet() }) { Text("Select all") }
                TextButton(onClick = { selected = emptySet() }) { Text("Clear") }
                Checkbox(checked = reduced, onCheckedChange = { reduced = it })
                Text("Skip motion")
            }
            if (busy) {
                TextButton(onClick = { lookupJob?.cancel() }) { Text("Cancel lookup") }
            } else {
                TextButton(enabled = books.any { it.id in selected && it.appraisalCents < 0 && HoardPriceLookup.eligible(it) }, onClick = {
                    val targets = books.filter { it.id in selected && it.appraisalCents < 0 && HoardPriceLookup.eligible(it) }.take(50)
                    busy = true
                    lookupJob = scope.launch {
                        var found = 0
                        var failures = 0
                        try {
                            targets.forEachIndexed { index, book ->
                                lookupMessage = "Checking ${index + 1} of ${targets.size} ebook ISBNs"
                                val quote = try { HoardPriceLookup.lookup(context, book) } catch (e: CancellationException) { throw e } catch (e: Exception) { failures++; null }
                                val key = book.id + ":" + book.isbn
                                quotes = if (quote != null) { found++; quotes + (key to quote) } else quotes - key
                                delay(350)
                            }
                            lookupMessage = "$found prices found · $failures service errors · up to 50 per lookup"
                        } finally { busy = false }
                    }
                }) { Text("Find ebook prices (NL)") }
            }
            if (lookupMessage.isNotBlank()) Text(lookupMessage)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(books, key = { it.id }) { book ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = book.id in selected, onCheckedChange = { selected = if (it) selected + book.id else selected - book.id })
                        Cover(book, Modifier.width(40.dp).height(60.dp))
                        Text(book.title, Modifier.weight(1f).padding(8.dp))
                        TextButton(onClick = { editing = book; input = if (book.appraisalCents >= 0) BigDecimal.valueOf(book.appraisalCents, 2).toPlainString() else ""; error = false }) {
                            Text(if (book.appraisalCents >= 0) money(book.appraisalCents) + " · manual" else if (HoardPriceLookup.eligible(book) && quotes.containsKey(book.id + ":" + book.isbn)) money(quotes.getValue(book.id + ":" + book.isbn)) + " · retail" else "Set price")
                        }
                    }
                }
            }
            Button(enabled = priced.isNotEmpty() && !busy, onClick = { selectedCount = books.count { it.id in selected }; count = 0; receipt = false; snapshot = priced.toList() }, modifier = Modifier.fillMaxWidth()) { Text("Appraise ${priced.size} books") }
        } else {
            val total = run.take(count).sumOf { it.appraisalCents }
            Text(money(total), style = MaterialTheme.typography.headlineLarge, color = Orange)
            Text("$count of ${run.size} priced books")
            if (count < run.size) {
                TextButton(onClick = { count = run.size; receipt = true }) { Text("Skip animation") }
                run.getOrNull(count)?.let { book ->
                    Cover(book, Modifier.align(Alignment.CenterHorizontally).width(90.dp).height(132.dp))
                    Text(book.title + " · + " + money(book.appraisalCents))
                }
            }
            LazyVerticalGrid(columns = GridCells.Adaptive(38.dp), modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items(run.take(count), key = { it.id }) { book -> Cover(book, Modifier.fillMaxWidth().aspectRatio(.68f)) }
            }
            if (receipt) {
                val summary = "BOOKGOBLIN • HOARD RECEIPT\nManual estimates / NL ebook retail list prices\n${java.time.LocalDate.now()}\n${run.size} of $selectedCount selected books priced\nTotal: ${money(total)}\nAverage: ${money(total / run.size)}\nNot a guaranteed resale price."
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(summary)
                        Button(onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, summary) }
                            context.startActivity(Intent.createChooser(intent, "Share hoard receipt"))
                        }) { Text("Share receipt") }
                    }
                }
            }
        }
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
