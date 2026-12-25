package com.bookgoblin

import com.goblinengine.android.journal.JournalJsonCodec
import com.goblinengine.journal.JournalRecord
import com.goblinengine.journal.JournalRules
import org.json.JSONObject
import java.util.UUID
import java.security.MessageDigest

internal data class PrintBoundary(val edition: String, val position: Int)
internal typealias WorldRecord = JournalRecord<PrintBoundary>

/** Manual journal scope is specific to the catalog entry and edition.
 * Estimated EPUB progress is not a verified EPUB locator. Never translate
 * these boundaries into Reader boundaries automatically. */
internal object BookWorld {
    val codec = JournalJsonCodec<PrintBoundary>(
        encodeBoundary = { JSONObject().put("edition", it.edition).put("position", it.position) },
        decodeBoundary = { PrintBoundary(it.getString("edition"), it.getInt("position")) },
        validateBoundary = { require(it.edition.matches(Regex("[a-f0-9]{64}")) && it.position >= 0) },
        validateSource = { _, _ -> error("EPUB attachments require GoblinReader") },
    )
    fun edition(book: Book): String = MessageDigest.getInstance("SHA-256").digest(
        org.json.JSONArray(listOf(book.id, book.type, book.isbn, book.editionKey, book.total.toString(),
            book.language, book.translator)).toString().toByteArray(Charsets.UTF_8)
    ).joinToString("") { "%02x".format(it.toInt() and 255) }
    fun decode(id: String, raw: String): List<WorldRecord> =
        if (raw.isEmpty()) emptyList() else codec.decodeVersioned(id, raw).also { codec.audit(it) }
    fun encode(book: Book, rows: List<WorldRecord>): String {
        codec.audit(rows)
        return codec.encodeVersioned(book.id, rows)
    }
    fun visible(book: Book, rows: List<WorldRecord>, reveal: Boolean): List<WorldRecord> {
        val edition = edition(book)
        val position = book.progress
        val allowed = rows.filter { !it.deleted && (reveal || (!it.wholeBookOnly &&
            it.boundary?.let { b -> b.edition == edition && b.position <= position } == true)) }
        val entities = allowed.filter { it.kind == JournalRules.ENTITY }.map { it.id }.toSet()
        return allowed.filter {
            it.kind == JournalRules.ENTITY || (it.entityId in entities &&
                (it.kind != JournalRules.RELATIONSHIP || it.targetId in entities))
        }
    }
    fun put(book: Book, rows: List<WorldRecord>, reveal: Boolean, existing: WorldRecord? = null,
            owner: String? = null, kind: String, text: String, label: String = "", target: String = ""): String {
        val visible = visible(book, rows, reveal).associateBy { it.id }
        if (existing != null) require(visible[existing.id] == existing && existing.kind == kind)
        val id = existing?.id ?: UUID.randomUUID().toString()
        val entityId = if (kind == JournalRules.ENTITY) id else requireNotNull(owner)
        val name = if (kind == JournalRules.ENTITY) text.trim() else requireNotNull(visible[entityId]).also {
            require(it.kind == JournalRules.ENTITY)
        }.entityName
        if (kind == JournalRules.RELATIONSHIP) {
            require(target != entityId && visible[target]?.kind == JournalRules.ENTITY)
            if (existing != null) require(existing.targetId == target && existing.entityId == entityId)
        }
        if (existing != null) require(existing.entityId == entityId)
        val now = maxOf(System.currentTimeMillis(), (existing?.modified ?: 0) + 1)
        val row = WorldRecord(id, entityId, name, kind, text.trim(),
            PrintBoundary(edition(book), book.progress.coerceAtLeast(0)), reveal || existing?.wholeBookOnly == true,
            created = existing?.created ?: now, modified = now, label = label.trim(), targetId = target)
        return encode(book, rows.filterNot { it.id == id } + row)
    }
    fun remove(book: Book, rows: List<WorldRecord>, reveal: Boolean, record: WorldRecord): String {
        require(record.kind != JournalRules.ENTITY && record in visible(book, rows, reveal))
        return encode(book, rows.map { if (it.id == record.id) it.copy(deleted = true, text = "",
            label = "", excerpt = "", sourceLocator = "", modified = maxOf(System.currentTimeMillis(), it.modified + 1)) else it })
    }
}
