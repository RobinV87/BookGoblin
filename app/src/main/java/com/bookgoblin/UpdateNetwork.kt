package com.bookgoblin

import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val ARTIFACTS_API = "https://api.github.com/repos/RobinV87/BookGoblin/actions/artifacts"
private const val MAX_UPDATE_ARCHIVE = 128L * 1024 * 1024

internal data class PrivateBuild(val version: Long, val artifactId: Long)

internal fun signedArtifactVersion(name: String): Long? =
    name.removePrefix("BookGoblin-update-")
        .takeIf { name.startsWith("BookGoblin-update-") && it.matches(Regex("[1-9][0-9]{0,9}")) }
        ?.toLongOrNull()?.takeIf { it <= 2_100_000_000 }

internal fun allowedArtifactRedirect(uri: URI): Boolean {
    val host = uri.host ?: return false
    return uri.scheme == "https" && uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
        (host.endsWith(".blob.core.windows.net") || host.endsWith(".actions.githubusercontent.com"))
}

internal class PrivateUpdateFailure(message: String) : IOException(message)

internal fun findPrivateBuild(token: String, afterVersion: Long): PrivateBuild? {
    // Search recent artifacts. Temporary previews have a separate name and are excluded.
    for (page in 1..3) {
        val response = request(URL("$ARTIFACTS_API?per_page=100&page=$page"), token) { connection ->
            checkResponse(connection)
            connection.inputStream.use { input ->
                val bytes = input.readNBytesCompat(2 * 1024 * 1024)
                JSONObject(bytes.toString(Charsets.UTF_8))
            }
        }
        val artifacts = response.getJSONArray("artifacts")
        val builds = buildList {
            for (index in 0 until artifacts.length()) {
                val artifact = artifacts.getJSONObject(index)
                val version = signedArtifactVersion(artifact.optString("name")) ?: continue
                val id = artifact.optLong("id")
                if (!artifact.optBoolean("expired", true) && id > 0 && version > afterVersion) {
                    add(PrivateBuild(version, id))
                }
            }
        }
        builds.maxByOrNull { it.version }?.let { return it }
        if (artifacts.length() < 100) return null
    }
    return null
}

internal fun downloadPrivateBuild(token: String, build: PrivateBuild, target: File) {
    val authUrl = URL("$ARTIFACTS_API/${build.artifactId}/zip")
    var next = request(authUrl, token, "application/octet-stream") { connection ->
        if (connection.responseCode !in redirectCodes) {
            checkResponse(connection)
            throw IOException("Missing update download redirect")
        }
        redirectTarget(connection, authUrl)
    }
    repeat(4) {
        val redirect = request(next, accept = "application/octet-stream") { connection ->
            if (connection.responseCode in redirectCodes) {
                redirectTarget(connection, next)
            } else {
                checkResponse(connection)
                if (connection.contentLengthLong > MAX_UPDATE_ARCHIVE) throw IOException("Update archive is too large")
                connection.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_UPDATE_ARCHIVE) throw IOException("Update archive is too large")
                            output.write(buffer, 0, count)
                        }
                    }
                }
                null
            }
        }
        if (redirect == null) return
        next = redirect
    }
    throw IOException("Too many update redirects")
}

private val redirectCodes = setOf(301, 302, 303, 307, 308)

private fun redirectTarget(connection: HttpsURLConnection, base: URL): URL {
    val location = connection.getHeaderField("Location") ?: throw IOException("Missing download location")
    val uri = base.toURI().resolve(location)
    if (!allowedArtifactRedirect(uri)) throw IOException("Unexpected update download host")
    return uri.toURL()
}

private inline fun <T> request(
    url: URL,
    token: String? = null,
    accept: String = "application/vnd.github+json",
    block: (HttpsURLConnection) -> T,
): T {
    val connection = url.openConnection() as HttpsURLConnection
    connection.instanceFollowRedirects = false
    connection.connectTimeout = 15_000
    connection.readTimeout = 30_000
    connection.setRequestProperty("Accept", accept)
    if (token != null) {
        check(url.host == "api.github.com")
        connection.setRequestProperty("Authorization", "Bearer $token")
    }
    return try { block(connection) } finally { connection.disconnect() }
}

private fun checkResponse(connection: HttpsURLConnection) {
    when (connection.responseCode) {
        200 -> Unit
        401 -> throw PrivateUpdateFailure("GitHub rejected the token. Check whether it has expired.")
        403, 404 -> throw PrivateUpdateFailure("Check that the token can read Actions in the private BookGoblin repository.")
        410 -> throw PrivateUpdateFailure("This build has expired. Check for updates again.")
        429 -> throw PrivateUpdateFailure("GitHub is rate limiting requests. Try again later.")
        else -> throw IOException("Update request failed")
    }
}

private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) return output.toByteArray()
        if (output.size() + count > limit) throw IOException("Update response is too large")
        output.write(buffer, 0, count)
    }
}

internal enum class UpdateChannel { STABLE, BETA }

internal fun preferredUpdateChannel(saved: String?, installedVersion: String?): UpdateChannel =
    UpdateChannel.entries.firstOrNull { it.name == saved }
        ?: if (installedVersion.orEmpty().matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+-beta\\.[1-9][0-9]*"))) UpdateChannel.BETA else UpdateChannel.STABLE

internal data class PublicBuild(val version: Long, val name: String, val notes: String, val sha256: String, val prerelease: Boolean = false)

internal fun parsePublicReleases(releases: JSONArray, afterVersion: Long, channel: UpdateChannel = UpdateChannel.STABLE): PublicBuild? =
    (0 until releases.length()).mapNotNull { index ->
        val release = releases.optJSONObject(index) ?: return@mapNotNull null
        if (release.optBoolean("draft")) return@mapNotNull null
        val prerelease = release.optBoolean("prerelease")
        if (prerelease && channel != UpdateChannel.BETA) return@mapNotNull null
        val tag = release.optString("tag_name")
        val build = signedArtifactVersion(tag.replaceFirst("android-build-", "BookGoblin-update-")) ?: return@mapNotNull null
        if (tag != "android-build-$build" || build <= afterVersion) return@mapNotNull null
        val assets = release.optJSONArray("assets") ?: return@mapNotNull null
        val asset = (0 until assets.length()).map { assets.optJSONObject(it) }.filterNotNull().singleOrNull {
            it.optString("name") == "BookGoblin-Android.apk" && it.optString("state") == "uploaded" && it.optLong("size") in 1..MAX_UPDATE_ARCHIVE
        } ?: return@mapNotNull null
        val hash = asset.optString("digest").removePrefix("sha256:").lowercase()
        if (!asset.optString("digest").startsWith("sha256:") || !hash.matches(Regex("[0-9a-f]{64}"))) return@mapNotNull null
        PublicBuild(build, release.optString("name").take(160), release.optString("body").take(8000), hash, prerelease)
    }.maxByOrNull { it.version }

internal fun findPublicBuild(afterVersion: Long, channel: UpdateChannel = UpdateChannel.STABLE): PublicBuild? {
    val url = URL("https://api.github.com/repos/RobinV87/BookGoblin/releases?per_page=100")
    return request(url) { connection ->
        if (connection.responseCode != 200) throw PrivateUpdateFailure("Public releases are unavailable. Try again later.")
        val releases = connection.inputStream.use { JSONArray(it.readNBytesCompat(2 * 1024 * 1024).toString(Charsets.UTF_8)) }
        parsePublicReleases(releases, afterVersion, channel)
    }
}
internal fun sha256(file: File): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input -> val buffer = ByteArray(65536); while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun downloadPublicBuild(version: Long, target: File) {
    var next = URL("https://github.com/RobinV87/BookGoblin/releases/download/android-build-$version/BookGoblin-Android.apk")
    repeat(5) {
        val redirect = request(next, accept = "application/octet-stream") { connection ->
            if (connection.responseCode in redirectCodes) {
                val location = connection.getHeaderField("Location") ?: throw IOException("Missing download location")
                val uri = next.toURI().resolve(location)
                val host = uri.host ?: throw IOException("Invalid download location")
                if (uri.scheme != "https" || uri.userInfo != null || uri.port !in listOf(-1, 443) ||
                    host !in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")) {
                    throw IOException("Unexpected download host")
                }
                uri.toURL()
            } else {
                checkResponse(connection)
                if (connection.contentLengthLong > MAX_UPDATE_ARCHIVE) throw IOException("APK too large")
                connection.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_UPDATE_ARCHIVE) throw IOException("APK too large")
                            output.write(buffer, 0, count)
                        }
                    }
                }
                null
            }
        }
        if (redirect == null) return
        next = redirect
    }
    throw IOException("Too many redirects")
}
