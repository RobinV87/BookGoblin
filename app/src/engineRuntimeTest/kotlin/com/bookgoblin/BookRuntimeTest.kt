package com.bookgoblin

import android.content.Context
import android.graphics.Bitmap
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.goblinengine.BackupValidator
import com.goblinengine.BackupValidation
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.ZipFile

@RunWith(AndroidJUnit4::class)
class BookRuntimeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun book(id: String) = JSONObject().put("id",id).put("title","Runtime book").put("type","Book").put("status","Reading").put("progress",10).put("total",100)
    @Test fun legacyMigrationAndSnapshot() {
        // Fresh CI emulator only; never run against an installed personal library.
        val prefs = context.getSharedPreferences("runtime-fixture",Context.MODE_PRIVATE)
        val raw = JSONArray().put(book("legacy")).toString()
        assertTrue(prefs.edit().putString("books",raw).commit())
        val repo = BookRepository(context,prefs)
        assertEquals(BookCodec.decode(raw),repo.load())
        val next = BookCodec.decode(JSONArray().put(book("new")).toString())
        repo.save(next)
        assertEquals(next,repo.load())
        val work = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(),"runtime-db-").toFile()
        try {
            val archive = File(work,"snapshot.zip")
            repo.exportDatabaseSnapshot(archive)
            assertTrue(BackupValidator.validate(archive.toPath(),"com.bookgoblin.database",1..1) is BackupValidation.Valid)
            val copy = File(work,"copy.db")
            ZipFile(archive).use { zip -> zip.getInputStream(zip.getEntry("data/database/bookgoblin.db")).use { input -> copy.outputStream().use { input.copyTo(it) } } }
            repo.save(BookCodec.decode(raw))
            SQLiteDatabase.openDatabase(copy.path,null,SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT id FROM books",null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("new",cursor.getString(0))
                    assertFalse(cursor.moveToNext())
                }
            }
        } finally { work.deleteRecursively() }
    }
    @Test fun realImageRoundTrip() {
        val bitmap = Bitmap.createBitmap(32,48,Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().use { out ->
            try { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out)); out.toByteArray() }
            finally { bitmap.recycle() }
        }
        val raw = JSONObject().put("format","BookGoblin backup").put("version",1)
            .put("books",JSONArray().put(book("image").put("coverData",Base64.getEncoder().encodeToString(bytes)))).toString().toByteArray()
        val work = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(),"runtime-image-").toFile()
        try {
            val archive = File(work,"backup.zip")
            encodePortableArchive(raw,work,archive)
            val preview = parseBackupBytes(decodePortableArchive(archive.readBytes(),work))
            assertArrayEquals(bytes,preview.covers[0])
            assertEquals(1,preview.books.length())
        } finally { work.deleteRecursively() }
    }
}
