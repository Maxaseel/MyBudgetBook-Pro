package org.totschnig.ocr

import android.content.Context
import android.content.Intent
import androidx.annotation.Keep
import androidx.fragment.app.FragmentManager
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.BaseActivity
import com.maxaseel.mybudgetpro.dialog.MessageDialogFragment
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.Utils

@Keep
class OcrFeatureImpl(@Suppress("unused") val prefHandler: PrefHandler) : OcrFeature() {
    override fun isAvailable(context: Context) =
        Utils.isIntentAvailable(context, com.maxaseel.mybudgetpro.feature.OcrFeature.intent())

    override fun offerInstall(baseActivity: BaseActivity) {
        MessageDialogFragment.newInstance(
            null,
            baseActivity.getString(R.string.ocr_download_info),
            MessageDialogFragment.Button(R.string.action_download, R.id.OCR_DOWNLOAD_COMMAND, null),
            MessageDialogFragment.Button(R.string.learn_more, R.id.FAQ_COMMAND, "OCR"),
            null
        ).show(baseActivity.supportFragmentManager, "OCR_DOWNLOAD")
    }

    override fun handleData(intent: Intent?, fragmentManager: FragmentManager) {
        (
            fragmentManager.findFragmentByTag(
                FRAGMENT_TAG
            ) as? ScanPreviewFragment
            )?.handleData(intent)
    }

    override fun shouldShowEngineSelection() = false
}
