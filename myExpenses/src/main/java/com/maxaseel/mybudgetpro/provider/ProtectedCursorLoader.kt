package com.maxaseel.mybudgetpro.provider

import android.content.Context
import android.database.Cursor
import android.net.Uri
import androidx.core.os.OperationCanceledException
import androidx.loader.content.CursorLoader
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler

class ProtectedCursorLoader(
    context: Context,
    uri: Uri,
    projection: Array<out String>?,
    selection: String?,
    selectionArgs: Array<out String>?,
    sortOrder: String?
) : CursorLoader(context, uri, projection, selection, selectionArgs, sortOrder) {
    override fun loadInBackground(): Cursor? = try {
        super.loadInBackground()
    } catch (e: Exception) {
        if (e is OperationCanceledException) throw e
        CrashHandler.report(e)
        null
    }
}
