package org.totschnig.ocr

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.Keep
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.feature.OcrFeature.Companion.intent
import com.maxaseel.mybudgetpro.feature.OcrResult
import com.maxaseel.mybudgetpro.preference.PrefHandler
import javax.inject.Inject

@Keep
class OcrHandlerImpl @Inject constructor(prefHandler: PrefHandler, application: MyApplication) : AbstractOcrHandlerImpl(prefHandler, application) {
    override suspend fun handleData(intent: Intent) = (intent.getParcelableExtra("result") as? Text)?.let {
        processTextRecognitionResult(it, queryPayees())
    } ?: throw IllegalArgumentException("Unable to retrieve result from intent")

    override fun info(context: Context): CharSequence =
            intent().resolveActivity(context.packageManager).toShortString()

    override suspend fun runTextRecognition(uri: Uri, context: Context): OcrResult {
        throw IllegalStateException()
    }
}