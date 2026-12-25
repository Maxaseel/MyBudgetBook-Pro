package com.maxaseel.mybudgetpro.util.ads

import android.content.Context
import com.maxaseel.mybudgetpro.BuildConfig
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler
import com.maxaseel.mybudgetpro.util.tracking.Tracker

@Suppress("unused")
open class
DefaultAdHandlerFactory(
    protected val context: Context,
    protected val prefHandler: PrefHandler,
    protected val userCountry: String,
    private val licenceHandler: LicenceHandler,
    protected val tracker: Tracker
) : AdHandlerFactory {
    override val isAdDisabled: Boolean
        get() = !prefHandler.getBoolean(PrefKey.DEBUG_ADS, false) &&
            (
                licenceHandler.hasAccessTo(ContribFeature.AD_FREE) ||
                    isInInitialGracePeriod || BuildConfig.DEBUG
                )
    private val isInInitialGracePeriod: Boolean
        get() = Utils.getDaysSinceInstall(context) < INITIAL_GRACE_DAYS

    companion object {
        private const val INITIAL_GRACE_DAYS = 2
    }
}
