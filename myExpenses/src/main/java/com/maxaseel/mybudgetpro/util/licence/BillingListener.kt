package com.maxaseel.mybudgetpro.util.licence

interface BillingListener {
    fun onBillingSetupFinished() {}
    fun onBillingSetupFailed(reason: String)
    fun onLicenceStatusSet(success: Boolean, newStatus: String?)
}
