package com.bookgoblin
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.json.JSONObject
import org.json.JSONArray

@RunWith(AndroidJUnit4::class)
class LiveRecoveryTest {
    @Test fun interruptedRestoreRollsBackOnRecovery() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("recovery-test", Context.MODE_PRIVATE)
        prefs.edit().putInt("analyticsPageGoal", 42).commit()
        val before = BookCodec.decode(JSONArray().put(JSONObject().put("id","original").put("title","Original")).toString())
        var stored = before
        val next = emptyList<Book>()
        try {
            LiveRestoreJournal.replace(context,prefs,BookCodec.encode(before),next,null,{ stored = it }) { throw AssertionError("simulated termination") }
            fail("Expected interruption")
        } catch (_: AssertionError) {}
        assertEquals(next,stored)
        prefs.edit().putInt("analyticsPageGoal",99).commit()
        LiveRestoreJournal.recover(context,prefs) { stored = it }
        assertEquals(before,stored)
        assertEquals(42,prefs.getInt("analyticsPageGoal",0))
    }
}
