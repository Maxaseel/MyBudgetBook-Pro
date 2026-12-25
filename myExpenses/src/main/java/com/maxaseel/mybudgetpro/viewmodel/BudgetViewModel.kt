package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import app.cash.copper.flow.mapToList
import app.cash.copper.flow.observeQuery
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import com.maxaseel.mybudgetpro.provider.KEY_TITLE
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.viewmodel.data.Budget
import timber.log.Timber

open class BudgetViewModel(application: Application) :
    ContentResolvingAndroidViewModel(application) {
    val data: Flow<List<Budget>> by lazy {
        contentResolver.observeQuery(
            uri = TransactionProvider.BUDGETS_URI,
            notifyForDescendants = true,
            sortOrder = KEY_TITLE

        ).onEach {
            Timber.i("budget data received")
        }
            .mapToList(mapper = repository.budgetCreatorFunction)
    }

    companion object {
        fun prefNameForCriteria(budgetId: Long): String =
            "budgetFilter_%d".format(Locale.ROOT, budgetId)

        fun prefNameForCriteriaLegacy(budgetId: Long): String =
            "budgetFilter_%%s_%d".format(Locale.ROOT, budgetId)
    }
}
