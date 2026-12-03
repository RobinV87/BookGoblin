package com.bookgoblin
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal fun openBookDatabase(context: Context): BookDatabase = object : BookDatabase {
    private val helper = object : SQLiteOpenHelper(context.applicationContext, "bookgoblin.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) = createBookSchema(db)
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = error("Unsupported database migration")
    }
    @Synchronized override fun <T> transaction(block: (SQLiteDatabase) -> T): T {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val result = block(db)
            db.setTransactionSuccessful()
            return result
        } finally { db.endTransaction() }
    }
}
