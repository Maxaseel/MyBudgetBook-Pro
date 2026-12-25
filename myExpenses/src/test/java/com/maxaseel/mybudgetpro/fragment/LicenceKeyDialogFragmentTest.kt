package com.maxaseel.mybudgetpro.fragment

import androidx.fragment.app.testing.launchFragmentInContainer
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.dialog.LicenceKeyDialogFragment


@RunWith(AndroidJUnit4::class)
class LicenceKeyDialogFragmentTest {
    @Test
    fun testLicenceKeyEntry() {
        launchFragmentInContainer<LicenceKeyDialogFragment>(
            themeResId = R.style.MyTheme
        )
    }
}