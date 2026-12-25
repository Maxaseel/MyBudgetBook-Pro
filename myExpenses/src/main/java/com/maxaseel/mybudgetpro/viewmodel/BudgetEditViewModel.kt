package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.db2.saveBudget
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.FilterPersistence
import com.maxaseel.mybudgetpro.provider.filter.SimpleCriterion
import com.maxaseel.mybudgetpro.provider.filter.asSimpleList
import com.maxaseel.mybudgetpro.viewmodel.data.Budget

class BudgetEditViewModel(application: Application) : BudgetViewModel(application) {
    /**
     * provides id of budget on success, -1 on error
     */
    val databaseResult = MutableLiveData<Long>()

    private val _criteria: MutableStateFlow<Set<SimpleCriterion<*>>> = MutableStateFlow(emptySet())
    val criteria: StateFlow<Set<SimpleCriterion<*>>> = _criteria

    fun budget(budgetId: Long) = liveData(context = coroutineContext()) {
        contentResolver.query(
            BaseTransactionProvider.budgetUri(budgetId),
            null,
            null,
            null,
            null
        )?.use {
            if (it.moveToFirst()) emit(repository.budgetCreatorFunction(it))
        }
    }

    fun saveBudget(budget: Budget, initialAmount: Long?) {
        viewModelScope.launch(coroutineContext()) {
            val result = repository.saveBudget(budget, initialAmount)
            if (result > -1) persistPreferences(result)
            databaseResult.postValue(result)
        }
    }

    fun initWith(budgetId: Long) {
        viewModelScope.launch {
            FilterPersistence(
                dataStore,
                prefNameForCriteria(budgetId)
            ).getValue()?.asSimpleList?.let { criteria ->
                _criteria.update { criteria.toSet() }
            }
        }
    }

    fun persistPreferences(budgetId: Long) {
        viewModelScope.launch {
            FilterPersistence(
                dataStore,
                prefNameForCriteria(budgetId)
            ).persist(criteria.value)
        }
    }

    fun addFilterCriterion(criterion: SimpleCriterion<*>) {
        _criteria.update {
            it.filterNot { it::class == criterion::class }.toSet() + criterion
        }
    }

    fun removeFilter(id: Int) {
        _criteria.update {
            it.filterNot { it.id == id }.toSet()
        }
    }
}
