package com.maxaseel.mybudgetpro.testutils

import android.content.Context
import android.net.Uri
import com.maxaseel.mybudgetpro.activity.BaseActivity
import com.maxaseel.mybudgetpro.di.FeatureModule
import com.maxaseel.mybudgetpro.feature.Feature
import com.maxaseel.mybudgetpro.feature.FeatureManager
import com.maxaseel.mybudgetpro.feature.OcrFeature
import com.maxaseel.mybudgetpro.preference.PrefHandler

object TestFeatureModule : FeatureModule() {
    override fun provideFeatureManager(prefHandler: PrefHandler) = TestFeatureManager

    var testOcrFeature: OcrFeature = object : OcrFeature {
        private lateinit var resultCallback: (Uri) -> Unit

        override fun registerCaptureLaunchers(
            activity: BaseActivity,
            onResult: (Uri) -> Unit,
            onException: (Exception) -> Unit,
            onCancel: (() -> Unit)?
        ) {
            resultCallback = onResult
        }

        override fun startCapture(activity: BaseActivity, fileName: String, withCrop: Boolean) {
            resultCallback(Uri.parse("file:///android_asset/screenshot.jpg"))
        }
    }

    override fun provideOcrFeature(prefHandler: PrefHandler): OcrFeature = testOcrFeature
}

object TestFeatureManager : FeatureManager() {
    // we assume running with sqlcrypt installed, provideSQLiteOpenHelper in TestDataModule mocks an
    // encrypted database just by virtue of the file name "data.enc"
    override fun isFeatureInstalled(feature: Feature, context: Context) =
        feature == Feature.SQLCRYPT || feature == Feature.CAPTURE || feature == Feature.OCR
}
