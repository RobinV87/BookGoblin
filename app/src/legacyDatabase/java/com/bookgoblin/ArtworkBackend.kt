package com.bookgoblin

import android.content.Context
import java.io.File

internal fun resolveBookArtwork(context: Context, directory: File, source: String, fetch: () -> String?): String? = fetch()
