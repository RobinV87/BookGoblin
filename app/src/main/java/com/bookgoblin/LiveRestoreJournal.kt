package com.bookgoblin

import android.content.Context
import android.content.SharedPreferences
import android.util.AtomicFile
import org.json.JSONObject
import org.json.JSONArray
import java.io.File

/** Single-process restore coordinator. Original cover files are retained. */
internal object LiveRestoreJournal {
    private const val MAX = 50 * 1024 * 1024
    private fun file(context: Context) = File(context.noBackupFilesDir, "pending-library-restore.json")
    private fun settings(prefs: SharedPreferences) = JSONObject()
        .put("favoriteAuthors", JSONArray(prefs.getStringSet("favoriteAuthors", emptySet())?.toList() ?: emptyList<String>()))
        .put("analyticsPageGoal", prefs.getInt("analyticsPageGoal", 20))
        .put("analyticsMinuteGoal", prefs.getInt("analyticsMinuteGoal", 30))
    private fun applySettings(prefs: SharedPreferences, value: JSONObject) {
        val a = value.getJSONArray("favoriteAuthors")
        check(prefs.edit().putStringSet("favoriteAuthors", (0 until a.length()).map { a.getString(it) }.toSet())
            .putInt("analyticsPageGoal", value.getInt("analyticsPageGoal"))
            .putInt("analyticsMinuteGoal", value.getInt("analyticsMinuteGoal")).commit()) { "Could not persist reading settings." }
    }
    private fun pending(context: Context): Boolean {
        val f = file(context)
        return f.exists() || File(f.path + ".bak").exists()
    }
    @Synchronized fun hasPending(context: Context): Boolean = pending(context)
    @Synchronized fun recover(context: Context, prefs: SharedPreferences, save: (List<Book>) -> Unit) {
        if (!pending(context)) return
        val f = file(context)
        val atomic = AtomicFile(f)
        val root = JSONObject(atomic.openRead().use { readBounded(it, MAX) }.toString(Charsets.UTF_8))
        require(root.getInt("version") == 1)
        val original = BookCodec.decode(root.getJSONArray("books").toString())
        save(original)
        applySettings(prefs, root.getJSONObject("settings"))
        atomic.delete()
        check(!pending(context)) { "Recovery marker could not be cleared." }
    }
    @Synchronized fun replace(context: Context, prefs: SharedPreferences, before: String, next: List<Book>, nextSettings: JSONObject?, save: (List<Book>) -> Unit, checkpoint: () -> Unit = {}) {
        check(!pending(context)) { "Pending recovery. Restart BookGoblin before restoring again." }
        val root = JSONObject().put("version", 1).put("books", JSONArray(before)).put("settings", settings(prefs))
        val bytes = root.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX)
        val atomic = AtomicFile(file(context))
        val output = atomic.startWrite()
        try { output.write(bytes); output.fd.sync(); atomic.finishWrite(output) }
        catch (e: Exception) { atomic.failWrite(output); throw e }
        try {
            save(next)
            checkpoint()
            if (nextSettings != null) applySettings(prefs, nextSettings)
            atomic.delete()
            check(!pending(context)) { "Recovery marker could not be cleared." }
        } catch (e: Exception) {
            try { recover(context, prefs, save) }
            catch (rollback: Exception) { e.addSuppressed(rollback); throw IllegalStateException("Restore recovery pending. Restart BookGoblin.", e) }
            throw e
        }
    }
}
