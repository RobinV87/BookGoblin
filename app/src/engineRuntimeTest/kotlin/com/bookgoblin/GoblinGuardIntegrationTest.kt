package com.bookgoblin

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GoblinGuardIntegrationTest {
    @Test fun nonCompanionCannotQueryCatalogueOrOpenCover() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = ctx.contentResolver
        val authority = ctx.packageName + ".catalogue"
        val query = runCatching {
            resolver.query(Uri.parse("content://$authority/v1/books"), null, null, null, null)?.close()
        }
        assertTrue(query.exceptionOrNull() is SecurityException)
        val cover = runCatching {
            resolver.openFileDescriptor(Uri.parse("content://$authority/v1/covers/test"), "r")?.close()
        }
        assertTrue(cover.exceptionOrNull() is SecurityException)
    }
}
