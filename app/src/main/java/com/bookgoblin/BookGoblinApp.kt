package com.bookgoblin

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/** A single shared loader keeps book covers available between screens and app launches. */
class BookGoblinApp : BookSyncApplication(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.20).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("book-cover-cache"))
                .maxSizeBytes(150L * 1024 * 1024)
                .build()
        }
        // Covers have stable URLs. Reuse cached artwork instead of revalidating on every visit.
        .respectCacheHeaders(false)
        .build()
}
