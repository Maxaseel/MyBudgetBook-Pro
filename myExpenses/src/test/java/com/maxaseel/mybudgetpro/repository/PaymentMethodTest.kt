package com.maxaseel.mybudgetpro.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.db2.loadPaymentMethod
import com.maxaseel.mybudgetpro.db2.updatePaymentMethod
import com.maxaseel.mybudgetpro.model2.PaymentMethod

@RunWith(RobolectricTestRunner::class)
class PaymentMethodTest: BaseTestWithRepository() {
    val context: Context
        get() = ApplicationProvider.getApplicationContext<MyApplication>()

    @Test
    fun savingAPredefinedMethodWithoutChangingLabelShouldKeepPredefinedInformation() {
        val pm = repository.loadPaymentMethod(context, 1)
        Truth.assertThat(isPredefined(pm)).isTrue()
        repository.updatePaymentMethod(context, pm.copy(isNumbered = !pm.isNumbered))
        Truth.assertThat(isPredefined(repository.loadPaymentMethod(context, 1))).isTrue()
    }

    @Test
    fun savingAPredefinedMethodWithChangingLabelShouldDiscardPredefinedInformation() {
        val pm = repository.loadPaymentMethod(context, 1)
        Truth.assertThat(isPredefined(pm)).isTrue()
        repository.updatePaymentMethod(context, pm.copy(label = "new label"))
        Truth.assertThat(isPredefined(repository.loadPaymentMethod(context, 1))).isFalse()
    }

    private fun isPredefined(pm: PaymentMethod) =
        pm.preDefinedPaymentMethod != null
}