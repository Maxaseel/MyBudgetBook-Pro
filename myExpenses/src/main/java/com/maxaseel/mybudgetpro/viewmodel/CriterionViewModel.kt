package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.maxaseel.mybudgetpro.db2.updateAccount
import com.maxaseel.mybudgetpro.dialog.CriterionInfo
import com.maxaseel.mybudgetpro.dialog.CriterionReachedDialogFragment.Companion.KEY_INFO
import com.maxaseel.mybudgetpro.provider.filter.KEY_CRITERION

class CriterionViewModel(
    application: Application,
    val savedStateHandle: SavedStateHandle
) : ContentResolvingAndroidViewModel(application) {

    var info: CriterionInfo
        get() = savedStateHandle.get<CriterionInfo>(KEY_INFO)!!
        set(value) {
            savedStateHandle[KEY_INFO] = value
        }

    val infoLiveData = savedStateHandle.getLiveData<CriterionInfo?>(KEY_INFO)

    fun updateCriterion(accountId: Long, criterion: Long) {
        repository.updateAccount(accountId) {
            put(KEY_CRITERION, criterion)
        }
    }
}
