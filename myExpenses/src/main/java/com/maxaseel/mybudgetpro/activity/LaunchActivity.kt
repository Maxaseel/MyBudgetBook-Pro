package com.maxaseel.mybudgetpro.activity

import android.annotation.SuppressLint
import com.vmadalin.easypermissions.EasyPermissions.somePermissionPermanentlyDenied
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.provider.PlannerUtils
import com.maxaseel.mybudgetpro.util.PermissionHelper

@SuppressLint("CustomSplashScreen")
abstract class LaunchActivity : ProtectedFragmentActivity() {

    private val plannerUtils: PlannerUtils get() = injector.plannerUtils()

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
}
