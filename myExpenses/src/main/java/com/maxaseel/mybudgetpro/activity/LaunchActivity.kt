package com.maxaseel.mybudgetpro.activity

import android.annotation.SuppressLint
import com.vmadalin.easypermissions.EasyPermissions.somePermissionPermanentlyDenied
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.provider.PlannerUtils
import com.maxaseel.mybudgetpro.util.PermissionHelper
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler.Companion.log

@SuppressLint("CustomSplashScreen")
abstract class LaunchActivity : IapActivity() {

    private val plannerUtils: PlannerUtils get() = injector.plannerUtils()

    override val shouldQueryIap: Boolean
        get() = false

    override fun onPermissionsDenied(requestCode: Int, perms: List<String>) {
        super.onPermissionsDenied(requestCode, perms)
        if (requestCode == PermissionHelper.PERMISSIONS_REQUEST_WRITE_CALENDAR &&
            (
                PermissionHelper.PermissionGroup.CALENDAR.androidPermissions.any {
                    perms.contains(it)
                }
                ) &&
            somePermissionPermanentlyDenied(
                this,
                PermissionHelper.PermissionGroup.CALENDAR.androidPermissions
            )
        ) {
            plannerUtils.removePlanner(prefHandler)
        }
    }

    override fun onBillingSetupFinished() {
        if (!licenceHandler.hasAccessTo(ContribFeature.AD_FREE)) {
            checkGdprConsent(false)
        }
    }

    override fun onBillingSetupFailed(reason: String) {
        log().w("Billing setup failed (%s)", reason)
        checkGdprConsent(false)
    }

    override fun onLicenceStatusSet(success: Boolean, newStatus: String?) {
        if (success) {
            showSnackBar(getString(R.string.licence_validation_premium) + " (" + newStatus + ")")
        } else if (newStatus != null) {
            showSnackBar(newStatus)
        } else {
            showSnackBar(R.string.licence_validation_failure)
        }
    }
}
