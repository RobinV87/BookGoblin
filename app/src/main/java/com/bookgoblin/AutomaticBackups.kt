package com.bookgoblin

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.time.LocalDate
import java.util.UUID

internal object AutomaticBackups {
    private val lock = Any()
    private var verifiedDay: String? = null
    private fun folder(context: Context) = File(context.noBackupFilesDir, "library-snapshots").apply {
        check(isDirectory || mkdirs()) { "Cannot create backup directory." }
    }
    private val pattern = Regex("(daily|safety|manual)-[0-9]{4}-[0-9]{2}-[0-9]{2}(-[0-9]+-[a-f0-9-]+)?\\.json")
    fun list(context: Context): List<File> = synchronized(lock) {
        folder(context).listFiles()?.filter { it.isFile && pattern.matches(it.name) }
            ?.sortedWith(compareByDescending<File> { it.lastModified() }.thenByDescending { it.name }) ?: emptyList()
    }
    fun create(context: Context, raw: String, kind: String): File = synchronized(lock) {
        require(kind in setOf("daily", "safety", "manual"))
        val day = LocalDate.now().toString()
        val name = if (kind == "daily") "daily-$day.json" else "$kind-$day-${System.currentTimeMillis()}-${UUID.randomUUID()}.json"
        val file = File(folder(context), name)
        if (kind == "daily" && file.isFile) {
            if (verifiedDay == day) return@synchronized file
            try { read(context, file.name); verifiedDay = day; return@synchronized file } catch (_: Exception) { /* replace invalid snapshot */ }
        }
        val bytes = makeBackup(context, raw)
        parseBackupBytes(bytes)
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try { output.write(bytes); atomic.finishWrite(output) }
        catch (e: Exception) { atomic.failWrite(output); throw e }
        if (kind == "daily") verifiedDay = day
        // Retain seven daily snapshots and seven safety/manual snapshots separately.
        val all = list(context)
        all.filter { it.name.startsWith("daily-") }.sortedByDescending { it.name }.drop(7).forEach { it.delete() }
        all.filterNot { it.name.startsWith("daily-") }.drop(7).forEach { it.delete() }
        file
    }
    fun read(context: Context, name: String): Preview = synchronized(lock) {
        require(pattern.matches(name)) { "Invalid snapshot name." }
        val file = File(folder(context), name)
        parseBackupBytes(AtomicFile(file).openRead().use { readBounded(it, 50 * 1024 * 1024) })
    }
}
