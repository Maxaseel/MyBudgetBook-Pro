package com.maxaseel.mybudgetpro.activity

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.util.NougatFileProviderException

class SystemViewIntentProvider : ViewIntentProvider {
    override fun getViewIntent(context: Context, uri: Uri, type: String?) = try {
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(AppDirHelper.ensureContentUri(uri, context), type)
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
    } catch (_: NougatFileProviderException) {
        getFallbackIntent(context, uri)
    }

    private fun getFallbackIntent(context: Context, pictureUri: Uri) =
        Intent(Intent.ACTION_VIEW, pictureUri, context, SimpleImageActivity::class.java)
}
