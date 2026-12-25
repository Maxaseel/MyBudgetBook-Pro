package org.totschnig.ocr

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import javax.inject.Inject
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.activity.OCR_REQUEST
import com.maxaseel.mybudgetpro.feature.OcrFeature.Companion.ACTION
import com.maxaseel.mybudgetpro.feature.OcrFeature.Companion.MIME_TYPE
import com.maxaseel.mybudgetpro.feature.OcrResult
import com.maxaseel.mybudgetpro.util.AppDirHelper

class ScanPreviewViewModel(application: Application) : AndroidViewModel(application) {
    private var running: Boolean = false

    @Inject
    lateinit var ocrHandler: OcrHandler

    private val result = MutableLiveData<Result<OcrResult>>()

    fun getResult(): LiveData<Result<OcrResult>> = result

    init {
        DaggerOcrComponent.builder().appComponent((application as MyApplication).appComponent)
            .build().inject(this)
    }

    fun runTextRecognition(scanUri: Uri, activity: Activity) {
        if (!running) {
            running = true
            if (BuildConfig.FLAVOR == "extern") {
                runExternal(scanUri, activity)
            } else {
                viewModelScope.launch {
                    result.postValue(
                        runCatching {
                            ocrHandler.runTextRecognition(
                                scanUri,
                                activity
                            )
                        }
                    )
                }
            }
        }
    }

    private fun runExternal(scanUri: Uri, activity: Activity) {
        activity.startActivityForResult(
            Intent(ACTION).apply {
                setDataAndType(AppDirHelper.ensureContentUri(scanUri, activity), MIME_TYPE)
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            },
            OCR_REQUEST
        )
    }

    fun handleData(intent: Intent?) {
        viewModelScope.launch {
            result.postValue(
                runCatching {
                    ocrHandler.handleData(
                        intent ?: throw Exception("Received null intent")
                    )
                }
            )
        }
    }

    fun getOcrInfo(context: Context): CharSequence? = ocrHandler.info(context)
}
