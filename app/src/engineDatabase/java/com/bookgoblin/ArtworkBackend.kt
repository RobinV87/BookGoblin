package com.bookgoblin

import android.content.Context
import android.graphics.BitmapFactory
import com.goblinengine.ArtworkCache
import com.goblinengine.AssetStore
import java.io.File

private class ArtworkOwner(directory: File) {
    val cache = ArtworkCache(directory)
    private val vault = File(directory.parentFile, "goblin-cover-assets").apply {
        check(isDirectory || mkdirs())
    }
    val assets = AssetStore(vault.toPath(), 5 * 1024 * 1024)
}
private val artworkOwners = mutableMapOf<String, ArtworkOwner>()
private fun owner(directory: File): ArtworkOwner = synchronized(artworkOwners) {
    artworkOwners.getOrPut(directory.canonicalPath) { ArtworkOwner(directory) }
}

internal fun resolveBookArtwork(context: Context, directory: File, source: String, fetch: () -> String?): String? {
    val owner = owner(directory)
    val target = owner.cache.target(source)
    if (target.isFile && target.length() > 0) return target.absolutePath
    // Keep existing paths for the UI and legacy backup format. Never remove an existing cover.
    val result = owner.cache.resolve(source, fetch) ?: return null
    val file = File(result)
    if (file.canonicalFile != target.canonicalFile || !file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth < 2 || bounds.outHeight < 2) return null
    // A failed secondary copy must not hide an otherwise usable cover.
    runCatching { file.inputStream().use { owner.assets.put(it) } }
    return file.absolutePath
}
