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

    @Test fun betaOptInSelectsNewestValidBuildAcrossChannels() {
        val releases = JSONArray().put(release(21)).put(release(23, true)).put(release(22))
        val selected = parsePublicReleases(releases, 19, UpdateChannel.BETA)!!
        assertEquals(23L, selected.version)
        assertTrue(selected.prerelease)
        assertEquals(22L, parsePublicReleases(releases, 19, UpdateChannel.STABLE)!!.version)
        assertNull(parsePublicReleases(releases, 23, UpdateChannel.STABLE))
    }
    @Test fun betaCanMoveForwardToStableWithoutDowngrading() {
        val releases = JSONArray().put(release(25)).put(release(24, true))
        val selected = parsePublicReleases(releases, 24, UpdateChannel.BETA)!!
        assertEquals(25L, selected.version)
        assertFalse(selected.prerelease)
    }
    @Test fun rejectsDraftMalformedWrongTagAndMissingDigestOnBetaChannel() {
        val releases = JSONArray()
            .put("malformed")
            .put(release(30, true).put("draft", true))
            .put(release(29, true).put("tag_name", "v0.3.0-beta.1"))
            .put(release(28, true, sha = ""))
            .put(release(27, true).put("assets", JSONArray()))
            .put(release(26, true))
        assertEquals(26L, parsePublicReleases(releases, 25, UpdateChannel.BETA)!!.version)
    }
    @Test fun duplicateApkAssetsAndOversizedApkAreRejected() {
        val duplicate = release(22, true)
        val assets = duplicate.getJSONArray("assets")
        assets.put(assets.getJSONObject(0))
        val large = release(23, true)
        large.getJSONArray("assets").getJSONObject(0).put("size", 129L * 1024 * 1024)
        assertNull(parsePublicReleases(JSONArray().put(duplicate).put(large), 19, UpdateChannel.BETA))
    }
    @Test fun channelPreferenceDefaultsAndExplicitChoice() {
        assertEquals(UpdateChannel.STABLE, preferredUpdateChannel(null, "0.2.62"))
        assertEquals(UpdateChannel.BETA, preferredUpdateChannel(null, "0.3.0-beta.1"))
        assertEquals(UpdateChannel.BETA, preferredUpdateChannel("BETA", "0.2.62"))
        assertEquals(UpdateChannel.STABLE, preferredUpdateChannel("STABLE", "0.3.0-beta.1"))
        assertEquals(UpdateChannel.STABLE, preferredUpdateChannel("invalid", "0.2.62"))
    }
}
