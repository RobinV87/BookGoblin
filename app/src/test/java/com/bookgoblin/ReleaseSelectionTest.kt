package com.bookgoblin

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReleaseSelectionTest {
    private val digest = "sha256:" + "a".repeat(64)
    private fun release(build: Int, prerelease: Boolean = false, sha: String = digest): JSONObject = JSONObject()
        .put("tag_name", "android-build-$build").put("name", "Build $build").put("body", "Notes")
        .put("draft", false).put("prerelease", prerelease).put("assets", JSONArray().put(JSONObject()
            .put("name", "BookGoblin-Android.apk").put("state", "uploaded").put("size", 100).put("digest", sha)))
    @Test fun picksHighestStableNewerRelease() {
        val releases = JSONArray().put(release(21)).put(release(22, true)).put(release(20))
        val selected = parsePublicReleases(releases, 19)!!
        assertEquals(21L, selected.version); assertEquals("Notes", selected.notes)
        assertEquals("a".repeat(64), selected.sha256)
    }
    @Test fun rejectsMissingDigestAndOldVersion() {
        assertNull(parsePublicReleases(JSONArray().put(release(21, sha = "")), 19))
        assertNull(parsePublicReleases(JSONArray().put(release(19)), 19))
    }
}
