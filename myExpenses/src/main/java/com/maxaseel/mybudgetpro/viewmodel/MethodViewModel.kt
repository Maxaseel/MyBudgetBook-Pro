package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import kotlinx.coroutines.withContext
import com.maxaseel.mybudgetpro.db2.createPaymentMethod
import com.maxaseel.mybudgetpro.db2.deleteMethod
import com.maxaseel.mybudgetpro.db2.loadPaymentMethod
import com.maxaseel.mybudgetpro.db2.updatePaymentMethod
import com.maxaseel.mybudgetpro.model2.PaymentMethod

class MethodViewModel(application: Application) : ContentResolvingAndroidViewModel(application) {

    suspend fun loadPaymentMethod(id: Long) = withContext(coroutineDispatcher) {
        repository.loadPaymentMethod(localizedContext, id)
    }

    suspend fun saveMethod(paymentMethod: PaymentMethod) {
        withContext(coroutineDispatcher) {
            if (paymentMethod.id == 0L) {
                repository.createPaymentMethod(localizedContext, paymentMethod)
            } else {
                repository.updatePaymentMethod(localizedContext, paymentMethod)
            }
        }
    }

    fun deleteMethods(methodsIs: List<Long>) {
        methodsIs.forEach {
            repository.deleteMethod(it)
        }
    }
}
