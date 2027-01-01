package com.bookgoblin

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Binder
import com.goblinengine.security.AndroidPeerGuard
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONArray

/** Wire-compatible mirror of GoblinEngine LibraryCatalogueBridge v1. */
internal object CatalogueWire {
    const val URI = "content://com.bookgoblin.catalogue/v1/books"
    const val COVER_URI = "content://com.bookgoblin.catalogue/v1/covers"
    const val MAX_COVER_BYTES = 5L * 1024 * 1024
    const val ACTION_OPEN = "com.goblinengine.bridge.OPEN_CATALOGUE_BOOK"
    const val EXTRA_ID = "com.goblinengine.bridge.CATALOGUE_ID"
    const val MAX_ROWS = 50000
    const val MAX_FIELD = 1024
    val columns = listOf("id", "title", "author", "genre", "series", "isbn", "file_id",
        "status", "formats", "wanted", "favorite")
    fun validId(id: String) = id.isNotBlank() && id.length <= 256 && id.none { it.isISOControl() }
    fun validFileId(id: String) = id.matches(Regex("[a-f0-9]{64}"))
}

internal object CatalogueProjection {
    fun row(book: Book, linked: String?): Array<Any>? {
        if (!CatalogueWire.validId(book.id) || book.title.isBlank()) return null
        fun field(value: String) = value.take(CatalogueWire.MAX_FIELD)
        val formats = JSONArray(book.ownedFormats.sorted()).toString()
        if (formats.length > CatalogueWire.MAX_FIELD) return null
        return arrayOf(book.id, field(book.title), field(book.author), field(book.genre),
            field(book.series), field(book.isbn), linked?.takeIf(CatalogueWire::validFileId).orEmpty(),
            field(book.status), formats, if (book.wanted) 1 else 0, if (book.favorite) 1 else 0)
    }
}

/** Only files in BookGoblin's own cover directory may be shared. */
internal fun shareableCatalogueCover(directory: File, candidate: File): File? = runCatching {
    val root = directory.canonicalFile
    val file = candidate.canonicalFile
    file.takeIf { it.parentFile == root && it.isFile && it.length() in 1L..CatalogueWire.MAX_COVER_BYTES }
}.getOrNull()

/** Read-only provider. Android checks callingPackage against the Binder UID;
 * the existing ReaderBridge pin independently authenticates the official APK. */
class LibraryCatalogueProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val ctx = context ?: return null
        if (!AndroidPeerGuard.isBinderCaller(ctx, callingPackage, Binder.getCallingUid(), ReaderBridge.PACKAGE, ReaderBridge.PIN))
            throw SecurityException("Untrusted catalogue caller")
        if (uri.toString() != CatalogueWire.URI || projection != null || selection != null ||
            selectionArgs != null || sortOrder != null) return null
        val sharing = ctx.getSharedPreferences("catalogue_bridge", 0)
        if (!sharing.getBoolean("enabled", false)) return null
        return synchronized(LiveRestoreJournal) {
            if (LiveRestoreJournal.hasPending(ctx)) return@synchronized null
            val books = BookRepository(ctx, ctx.getSharedPreferences("bookgoblin", 0)).load()
            if (books.size > CatalogueWire.MAX_ROWS) return@synchronized null
            val links = ctx.getSharedPreferences("reader_links", 0)
            val cursor = MatrixCursor(CatalogueWire.columns.toTypedArray(), books.size)
            for (book in books) {
                val row = CatalogueProjection.row(book, links.getString(book.id, null))
                if (row == null) { cursor.close(); return@synchronized null }
                cursor.addRow(row)
            }
            if (!sharing.getBoolean("enabled", false)) { cursor.close(); return@synchronized null }
            cursor
        }
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException("Cover unavailable")
        if (!AndroidPeerGuard.isBinderCaller(ctx, callingPackage, Binder.getCallingUid(), ReaderBridge.PACKAGE, ReaderBridge.PIN))
            throw SecurityException("Untrusted catalogue caller")
        val segments = uri.pathSegments
        if (mode != "r" || uri.scheme != "content" || uri.authority != "com.bookgoblin.catalogue" ||
            uri.query != null || uri.fragment != null || segments.size != 3 ||
            segments[0] != "v1" || segments[1] != "covers" || !CatalogueWire.validId(segments[2]))
            throw FileNotFoundException("Cover unavailable")
        val sharing = ctx.getSharedPreferences("catalogue_bridge", 0)
        return synchronized(LiveRestoreJournal) {
            if (!sharing.getBoolean("enabled", false) || LiveRestoreJournal.hasPending(ctx))
                throw FileNotFoundException("Cover unavailable")
            val book = BookRepository(ctx, ctx.getSharedPreferences("bookgoblin", 0)).load()
                .firstOrNull { it.id == segments[2] } ?: throw FileNotFoundException("Cover unavailable")
            val source = book.cover
            val candidate = when {
                source.startsWith("https://covers.openlibrary.org/") -> CoverStorage.cached(ctx, source)
                source.isNotBlank() && !source.contains("://") -> File(source)
                else -> null
            } ?: throw FileNotFoundException("Cover unavailable")
            val file = shareableCatalogueCover(File(ctx.filesDir, "covers"), candidate)
                ?: throw FileNotFoundException("Cover unavailable")
            if (!sharing.getBoolean("enabled", false)) throw FileNotFoundException("Cover unavailable")
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
}
