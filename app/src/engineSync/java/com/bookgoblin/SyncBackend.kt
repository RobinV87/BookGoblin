package com.bookgoblin

import android.app.Activity
import android.app.Application
import android.content.Context
import com.goblinengine.android.sync.GoblinSync
import com.goblinengine.android.sync.GoblinSyncHost
import com.goblinengine.sync.SyncAdapter
import com.goblinengine.sync.SnapshotEnvelope
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Engine builds only. The existing Application inherits this base; ordinary
 * public/debug builds use the matching no-engine implementation. */
open class BookSyncApplication : Application(), GoblinSyncHost {
    override val syncAppId: String get() = if (packageName == "com.bookgoblin.enginepilot") "bookgoblin-pilot" else "bookgoblin"
    override fun syncAdapter(): SyncAdapter = BookSyncAdapter(this)
}

internal fun syncAvailable() = true
internal fun openSync(activity: Activity) {
    // Drop the current library composition instead of retaining a stale list
    // while the explicit restore runs. Reopening BookGoblin reloads the DB.
    activity.startActivity(GoblinSync.settingsIntent(activity))
    activity.finish()
}
internal fun queueSync(context: Context) {
    runCatching { GoblinSync(context).enqueueOnLaunch() }
}

internal class BookSyncAdapter(private val context: Context) : SyncAdapter {
    private val prefs = context.getSharedPreferences("bookgoblin", Context.MODE_PRIVATE)
    private val repository = BookRepository(context, prefs)
    private fun raw() = BookCodec.encode(repository.load())

    override fun exportSnapshot(): ByteArray = synchronized(LiveRestoreJournal) {
        // A pending manual restore is recovered on app startup, never by a
        // background backup worker. Refuse to snapshot an interrupted restore.
        check(!LiveRestoreJournal.hasPending(context)) { "Open BookGoblin to finish local recovery first" }
        makeBackup(context, raw()).also {
            require(it.size <= SnapshotEnvelope.MAX_PLAINTEXT) { "BookGoblin backup exceeds the sync limit" }
            parseBackupBytes(it)
        }
    }

    override fun mergeSnapshot(snapshot: ByteArray) = synchronized(LiveRestoreJournal) {
        check(BookSyncUi.active == 0) { "Close the library before recovering" }
        check(!LiveRestoreJournal.hasPending(context))
        require(snapshot.size in 1..SnapshotEnvelope.MAX_PLAINTEXT)
        val incoming = parseBackupBytes(snapshot)
        val before = raw()
        // Compare portable representations so identical covers on different
        // phones do not conflict merely because private paths differ.
        val local = parseBackupBytes(makeBackup(context, before))
        val additions = BookSyncMerge.additions(local, incoming)
        if (additions.isEmpty() && incoming.settings == null) return@synchronized
        val current = BookCodec.decode(before)
        val staged = mutableListOf<File>()
        val folder = File(context.filesDir, "covers")
        check(folder.isDirectory || folder.mkdirs())
        try {
            AutomaticBackups.create(context, before, "safety")
            val newBooks = additions.map { index ->
                val row = JSONObject(incoming.books.getJSONObject(index).toString())
                incoming.covers[index]?.let { bytes ->
                    // Unique new files only; original cover files remain intact.
                    val file = File.createTempFile("sync-", ".jpg", folder)
                    staged.add(file)
                    file.outputStream().use { out -> out.write(bytes); out.fd.sync() }
                    row.put("cover", file.absolutePath)
                }
                Book.read(row)
            }
            val settings = BookSyncMerge.settings(prefs.all, incoming.settings)
            check(raw() == before) { "Library changed during recovery. Try again." }
            LiveRestoreJournal.replace(context, prefs, before, current + newBooks, settings, repository::save)
            staged.clear()
        } finally {
            // On a failed journal rollback retain cover files for recovery.
            if (!LiveRestoreJournal.hasPending(context)) staged.forEach { it.delete() }
        }
    }
}

internal object BookSyncMerge {
    /** Reject divergent records rather than choose by timestamp or lose notes.
     * Local-only records are retained; deletion propagation is not in this pilot. */
    fun additions(local: Preview, remote: Preview): List<Int> {
        val byId = (0 until local.books.length()).associateBy { local.books.getJSONObject(it).getString("id") }
        val added = mutableListOf<Int>()
        for (i in 0 until remote.books.length()) {
            val row = remote.books.getJSONObject(i)
            val previous = byId[row.getString("id")]
            if (previous == null) { added += i; continue }
            val a = Book.read(local.books.getJSONObject(previous))
            val b = Book.read(row)
            val ca = local.covers[previous]
            val cb = remote.covers[i]
            require(a == b && (ca == null && cb == null || ca != null && cb != null && ca.contentEquals(cb))) {
                "Conflicting BookGoblin record. Keep both backups and reconcile before recovering."
            }
        }
        return added
    }

    fun settings(local: Map<String, *>, remote: JSONObject?): JSONObject? {
        if (remote == null) return null
        val incoming = remote.getJSONArray("favoriteAuthors")
        val authors = ((local["favoriteAuthors"] as? Set<*>)?.filterIsInstance<String>().orEmpty() +
            (0 until incoming.length()).map { incoming.getString(it) }).distinct().sorted()
        require(authors.size <= 10000) { "Too many favourite authors in merged library" }
        return JSONObject().put("favoriteAuthors", JSONArray(authors))
            .put("analyticsPageGoal", local["analyticsPageGoal"] as? Int ?: remote.getInt("analyticsPageGoal"))
            .put("analyticsMinuteGoal", local["analyticsMinuteGoal"] as? Int ?: remote.getInt("analyticsMinuteGoal"))
    }
}
