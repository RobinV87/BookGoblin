package com.bookgoblin

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.goblinengine.ArtworkManager
import java.io.File

private val managers = mutableMapOf<String, ArtworkManager>()
private fun manager(directory: File): ArtworkManager = synchronized(managers) {
    managers.getOrPut(directory.canonicalPath) { ArtworkManager(directory) }
}
internal fun cachedBookArtwork(directory: File, source: String): File? = manager(directory).cached(source)
internal fun resolveBookArtwork(context: Context, directory: File, source: String, fetch: () -> String?): String? =
    manager(directory).resolve(source, online = {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm?.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }, fetch = { target ->
        fetch()?.let { File(it).canonicalFile == target.canonicalFile } == true
    })?.absolutePath
