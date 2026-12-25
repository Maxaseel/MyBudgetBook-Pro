package com.maxaseel.mybudgetpro.export

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import java.io.IOException
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.util.io.displayName

fun createFileFailure(context: Context, parent: DocumentFile, fileName: String) =
    IOException(
        context.getString(
            R.string.io_error_unable_to_create_file,
            fileName,
            parent.displayName
        )
    )
