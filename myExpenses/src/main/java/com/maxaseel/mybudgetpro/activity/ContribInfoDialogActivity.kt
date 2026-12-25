package com.maxaseel.mybudgetpro.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.IntentCompat
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.model.ContribPayload
import com.maxaseel.mybudgetpro.util.ShortcutHelper

/** Handles feature intents and split shortcuts saved by earlier releases. */
class ContribInfoDialogActivity : ProtectedFragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val featureName = intent.getStringExtra(KEY_FEATURE)
        val feature = ContribFeature.entries.firstOrNull { it.name == featureName }
        if (feature != null) {
            if (callingActivity != null) {
                setResult(
                    RESULT_OK,
                    Intent().apply {
                        putExtra(KEY_FEATURE, feature.name)
                        putExtra(
                            KEY_TAG,
                            IntentCompat.getParcelableExtra(
                                intent,
                                KEY_TAG,
                                ContribPayload::class.java
                            )
                        )
                    }
                )
            } else if (feature == ContribFeature.SPLIT_TRANSACTION) {
                startActivity(ShortcutHelper.createIntentForNewSplit(this))
            }
        }
        finish()
    }

    companion object {
        const val KEY_FEATURE = "feature"
        const val KEY_TAG = "tag"

        fun getIntentFor(context: Context, feature: ContribFeature?) =
            Intent(context, ContribInfoDialogActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                putExtra(KEY_FEATURE, feature?.name)
            }
    }
}
