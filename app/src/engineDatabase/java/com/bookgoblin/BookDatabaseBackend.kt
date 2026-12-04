package com.bookgoblin
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.goblinengine.android.DatabaseOptions
import com.goblinengine.android.DatabaseSchema
import com.goblinengine.android.GoblinDatabase

internal fun openBookDatabase(context: Context): BookDatabase = object : BookDatabase {
    private val owner = GoblinDatabase(context, DatabaseOptions("bookgoblin.db", 1, wal = false), object : DatabaseSchema {
        override fun create(db: SQLiteDatabase) = createBookSchema(db)
        override fun upgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = error("Unsupported database migration")
    })
    override fun exportSnapshot(destination: java.io.File) {
        owner.snapshot(context.cacheDir.canonicalFile).use { snapshot ->
            com.goblinengine.BackupExporter.export(
                "com.bookgoblin.database", snapshot.schemaVersion,
                listOf(snapshot.backupSource()), destination.toPath()
            )
        }
    }
    override fun <T> transaction(block: (SQLiteDatabase) -> T): T = owner.transaction(block)
}
