package com.bookgoblin
import android.app.Activity
import android.app.Application
import android.content.Context
open class BookSyncApplication : Application()
internal fun syncAvailable() = false
internal fun openSync(activity: Activity) = Unit
internal fun queueSync(context: Context) = Unit
