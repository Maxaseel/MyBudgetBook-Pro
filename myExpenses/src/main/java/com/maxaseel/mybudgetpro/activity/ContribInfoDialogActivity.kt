package com.maxaseel.mybudgetpro.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.evernote.android.state.State
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.dialog.ContribDialogFragment
import com.maxaseel.mybudgetpro.dialog.DonateDialogFragment
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.model.ContribPayload
import com.maxaseel.mybudgetpro.util.ShortcutHelper
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler.Companion.report
import com.maxaseel.mybudgetpro.util.distrib.DistributionHelper
import com.maxaseel.mybudgetpro.util.distrib.DistributionHelper.distribution
import com.maxaseel.mybudgetpro.util.distrib.DistributionHelper.isGithub
import com.maxaseel.mybudgetpro.util.distrib.DistributionHelper.isPlay
import com.maxaseel.mybudgetpro.util.licence.Package
import com.maxaseel.mybudgetpro.util.safeMessage
import com.maxaseel.mybudgetpro.util.tracking.Tracker
import timber.log.Timber

/**
 * Manages the dialog shown to user when they request usage of a premium functionality or click on
 * the dedicated entry on the preferences screen. If called from an activity extending
 * [ProtectedFragmentActivity], [ContribIFace.contribFeatureCalled]
 * or [ContribIFace.contribFeatureNotCalled] will be triggered on it, depending on
 * if user canceled or has usages left. If called from shortcut, this activity will launch the intent
 * for the premium feature directly
 */
class ContribInfoDialogActivity : IapActivity() {
    @State
    var doFinishAfterMessageDismiss = true

    @State
    var purchaseStarted = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (licenceHandler.featuresAreFree) {
            finish(false)
            return
        }
        if (savedInstanceState == null) {
            packageFromExtra?.also {
                if (isGithub) {
                    contribBuyDo(it)
                }
            } ?: run {
                ContribDialogFragment.newInstance(
                    intent.getStringExtra(KEY_FEATURE),
                    IntentCompat.getParcelableExtra(intent, KEY_TAG, ContribPayload::class.java)
                )
                    .show(supportFragmentManager, "CONTRIB")
                supportFragmentManager.executePendingTransactions()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!licenceHandler.featuresAreFree && purchaseStarted) {
            if (intent.action == ACTION_FINISH) {
                showMessage(
                    "${getString(
                        R.string.paypal_callback_info
                    )} ${intent.getStringExtra(KEY_MESSAGE)}"
                )
            } else {
                finish(true)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(
            intent.also {
                it.putExtra(KEY_FEATURE, this.intent.getStringExtra(KEY_FEATURE))
                it.putExtra(
                    KEY_TAG,
                    IntentCompat.getParcelableExtra(
                        this.intent,
                        KEY_TAG,
                        ContribPayload::class.java
                    )
                )
            }
        )
    }

    private val packageFromExtra: Package?
        get() {
            return intent.getStringExtra(KEY_PACKAGE)?.let {
                Package.fromString(it)
            }
        }

    private fun contribBuyGithub(aPackage: Package) {
        val paymentOptions = licenceHandler.getPaymentOptions(aPackage, injector.userCountry())
        if (paymentOptions.size > 1) {
            DonateDialogFragment.newInstance(aPackage).show(supportFragmentManager, "CONTRIB")
        } else {
            startPayment(paymentOptions[0], aPackage)
        }
    }

    fun contribBuyDo(aPackage: Package) {
        logEvent(
            Tracker.EVENT_CONTRIB_DIALOG_BUY,
            Bundle(1).apply {
                putString(Tracker.EVENT_PARAM_PACKAGE, aPackage.javaClass.simpleName)
            }
        )
        when (distribution) {
            DistributionHelper.Distribution.PLAY, DistributionHelper.Distribution.AMAZON ->
                lifecycleScope.launch {
                    try {
                        licenceHandler.launchPurchase(
                            aPackage,
                            intent.getBooleanExtra(KEY_SHOULD_REPLACE_EXISTING, false),
                            billingManager!!
                        )
                    } catch (e: IllegalStateException) {
                        if (e !is CancellationException) {
                            report(e)
                            showMessage(e.safeMessage)
                        }
                    }
                }

            else -> contribBuyGithub(aPackage)
        }
    }

    fun complain(message: String) {
        report(Exception("**** InAppPurchase Error: $message"))
        showMessage(message)
    }

    fun startPayment(paymentOption: Int, aPackage: Package) {
        if (paymentOption == R.string.donate_button_paypal) {
            purchaseStarted = true
            val intent: CustomTabsIntent = CustomTabsIntent.Builder().build()
            intent.launchUrl(this, licenceHandler.getPaypalUri(aPackage).toUri())
        } else if (paymentOption == R.string.donate_button_invoice) {
            sendInvoiceRequest(aPackage)
            finish()
        }
    }

    override fun onMessageDialogDismissOrCancel() {
        if (doFinishAfterMessageDismiss) {
            finish(true)
        }
    }

    override fun onPurchaseCancelled() {
        finish(true)
    }

    fun finish(canceled: Boolean) {
        val feature = ContribFeature.entries.firstOrNull {
            it.name == intent.getStringExtra(KEY_FEATURE)
        }
        if (feature != null) {
            val shouldCallFeature =
                licenceHandler.hasAccessTo(feature) ||
                    (!canceled && licenceHandler.usagesLeft(feature))
            if (callerIsContribIface()) {
                val i = Intent()
                i.putExtra(KEY_FEATURE, feature.name)
                i.putExtra(
                    KEY_TAG,
                    IntentCompat.getParcelableExtra(intent, KEY_TAG, ContribPayload::class.java)
                )
                if (shouldCallFeature) {
                    setResult(RESULT_OK, i)
                } else {
                    setResult(RESULT_CANCELED, i)
                }
            } else if (shouldCallFeature) {
                callFeature(feature)
            }
        }
        super.finish()
    }

    private fun callFeature(feature: ContribFeature) {
        if (feature === ContribFeature.SPLIT_TRANSACTION) {
            startActivity(ShortcutHelper.createIntentForNewSplit(this))
        }
        // else User bought licence in the meantime
    }

    private fun callerIsContribIface(): Boolean {
        var result = false
        val callingActivity = callingActivity
        if (callingActivity != null) {
            try {
                val caller = Class.forName(callingActivity.className)
                result = ContribIFace::class.java.isAssignableFrom(caller)
            } catch (_: ClassNotFoundException) {
            }
        }
        return result
    }

    override fun onLicenceStatusSet(success: Boolean, newStatus: String?) {
        if (success) {
            Timber.d("Purchase is premium upgrade. Congratulating user.")
            showMessage(
                String.format(
                    "%s (%s) %s",
                    getString(R.string.licence_validation_premium),
                    newStatus,
                    getString(R.string.thank_you)
                )
            )
        } else if (newStatus != null) {
            showMessage(newStatus)
        } else {
            complain("Validation of purchase failed")
        }
    }

    override fun onBillingSetupFinished() {
        packageFromExtra?.let { contribBuyDo(it) }
    }

    override fun onBillingSetupFailed(reason: String) {
        if (isPlay) {
            doFinishAfterMessageDismiss = false
            complain(String.format("Billing setup failed (%s)", reason))
        }
    }

    override val shouldQueryIap: Boolean
        get() = false

    companion object {
        const val KEY_FEATURE = "feature"
        private const val KEY_PACKAGE = "package"
        const val KEY_TAG = "tag"
        private const val KEY_SHOULD_REPLACE_EXISTING = "shouldReplaceExisting"
        private const val ACTION_FINISH = "FINISH"
        private const val KEY_MESSAGE = "message"

        fun getOnPurchaseCompleteIntent(context: Context, message: String) =
            Intent(context, ContribInfoDialogActivity::class.java).apply {
                action = ACTION_FINISH
                putExtra(KEY_MESSAGE, message)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }

        fun getIntentFor(context: Context?, feature: ContribFeature?) =
            Intent(context, ContribInfoDialogActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                if (feature != null) {
                    putExtra(KEY_FEATURE, feature.name)
                }
            }

        fun getIntentFor(
            context: Context,
            aPackage: Package,
            shouldReplaceExisting: Boolean
        ) = Intent(context, ContribInfoDialogActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            putExtra(KEY_PACKAGE, aPackage.id)
            putExtra(KEY_SHOULD_REPLACE_EXISTING, shouldReplaceExisting)
        }
    }
}
