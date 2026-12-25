package com.maxaseel.mybudgetpro.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.google.android.material.snackbar.Snackbar
import com.maxaseel.mybudgetpro.feature.Feature
import com.maxaseel.mybudgetpro.feature.OcrResultFlat
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.model.ContribPayload
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY

class OcrLauncher : ProtectedFragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ocrViewModel.registerCaptureLaunchers(
            baseActivity = this,
            onCancel = { finish() }
        )
        if (savedInstanceState == null) {
            contribFeatureRequested(ContribFeature.OCR)
        }
    }

    override fun contribFeatureCalled(feature: ContribFeature, tag: ContribPayload?) {
        featureViewModel.requireFeature(this, Feature.OCR) {
            startCapture()
        }
    }

    override fun onFeatureAvailable(feature: Feature) {
        super.onFeatureAvailable(feature)
        if (feature == Feature.OCR) {
            startCapture()
        }
    }

    private fun startCapture() {
        ocrViewModel.startCapture(this)
    }

    override suspend fun getEditIntent(): Intent = super.getEditIntent()!!.apply {
        putExtra(KEY_ACCOUNTID, intent.getLongExtra(KEY_ACCOUNTID, 0))
        putExtra(KEY_CURRENCY, intent.getStringExtra(KEY_CURRENCY))
        putExtra(KEY_COLOR, intent.getIntExtra(KEY_COLOR, 0))
    }

    override fun startEditFromOcrResult(result: OcrResultFlat?, scanUri: Uri) {
        super.startEditFromOcrResult(result, scanUri)
        finish()
    }

    override val imageCaptureErrorDismissCallback: Snackbar.Callback
        get() = object : Snackbar.Callback() {
            override fun onDismissed(transientBottomBar: Snackbar?, event: Int) {
                finish()
            }
        }
}
