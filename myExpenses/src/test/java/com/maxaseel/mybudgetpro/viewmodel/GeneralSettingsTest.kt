package com.maxaseel.mybudgetpro.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.activity.chooseAggregateDefaultAccount
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.requireParty
import com.maxaseel.mybudgetpro.db2.writeTag
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.PREDEFINED_NAME_BANK
import com.maxaseel.mybudgetpro.model2.Party
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GeneralSettingsTest : BaseTestWithRepository() {
    @After fun clearDefaults() {
        listOf(PrefKey.DEFAULT_TRANSACTION_ACCOUNT, PrefKey.DEFAULT_TRANSACTION_PERSON,
            PrefKey.DEFAULT_TRANSACTION_METHOD, PrefKey.PERSON_AUTOCOMPLETE_CONTAINS,
            PrefKey.INPUT_PERSON, PrefKey.INPUT_GROUP, PrefKey.INPUT_GROUP_DEFAULT,
            PrefKey.INPUT_CLEARING, PrefKey.INPUT_CLEARED_DEFAULT).forEach(prefHandler::remove)
    }

    @Test fun defaultAccountAndPersonApplyOnlyToNewTransactionsAndRespectExplicitAccount() = runBlocking {
        val defaultId = insertAccount("Default", accountType = PREDEFINED_NAME_BANK)
        val explicitId = insertAccount("Explicit", accountType = PREDEFINED_NAME_BANK)
        val personId = repository.requireParty("أحمد اختبار")!!
        prefHandler.putString(PrefKey.DEFAULT_TRANSACTION_ACCOUNT, defaultId.toString())
        prefHandler.putString(PrefKey.DEFAULT_TRANSACTION_PERSON, personId.toString())
        val vm = TransactionEditViewModel(application, SavedStateHandle())
        application.appComponent.inject(vm)

        val result = vm.newTransaction(0, null, null)!!
        assertThat(result.accountId).isEqualTo(defaultId)
        assertThat(result.party?.id).isEqualTo(personId)
        assertThat(result.party?.name).isEqualTo("أحمد اختبار")
        assertThat(vm.newTransaction(explicitId, null, null)!!.accountId).isEqualTo(explicitId)
        assertThat(vm.newTransaction(explicitId, null, 1L)!!.party).isNull()
        prefHandler.putString(PrefKey.DEFAULT_TRANSACTION_ACCOUNT, "999999999")
        assertThat(vm.newTransaction(0, null, null)!!.accountId).isAnyOf(defaultId, explicitId)
    }

    @Test fun expenseDefaultMethodIsAppliedOnlyWhenItIsAvailableForTheAccount() = runBlocking {
        val id = insertAccount("Bank", accountType = PREDEFINED_NAME_BANK)
        val type = repository.findAccountType(PREDEFINED_NAME_BANK)!!
        val uri = TransactionProvider.METHODS_URI.buildUpon()
            .appendPath(TransactionProvider.URI_SEGMENT_TYPE_FILTER).appendPath("-1")
            .appendQueryParameter(TransactionProvider.QUERY_PARAMETER_ACCOUNT_TYPE_LIST, type.id.toString()).build()
        val methodId = contentResolver.query(uri, null, null, null, null)!!.use {
            check(it.moveToFirst())
            it.getLong(it.getColumnIndexOrThrow("_id"))
        }
        val vm = TransactionEditViewModel(application, SavedStateHandle())
        application.appComponent.inject(vm)
        prefHandler.putString(PrefKey.DEFAULT_TRANSACTION_METHOD, methodId.toString())
        assertThat(vm.newTransaction(id, null, null)!!.methodId).isEqualTo(methodId)
        prefHandler.putString(PrefKey.DEFAULT_TRANSACTION_METHOD, "999999999")
        assertThat(vm.newTransaction(id, null, null)!!.methodId).isNull()
    }

    @Test fun inputTogglesApplyGroupAndClearingDefaultsToNewEntries() = runBlocking {
        val bank = insertAccount("Bank", accountType = PREDEFINED_NAME_BANK)
        val person = repository.requireParty("Person")!!
        val group = repository.writeTag("Group")
        val vm = TransactionEditViewModel(application, SavedStateHandle())
        application.appComponent.inject(vm)
        prefHandler.putString(PrefKey.DEFAULT_TRANSACTION_PERSON, person.toString())
        prefHandler.putBoolean(PrefKey.INPUT_PERSON, false)
        prefHandler.putBoolean(PrefKey.INPUT_GROUP, true)
        prefHandler.putString(PrefKey.INPUT_GROUP_DEFAULT, group.toString())
        prefHandler.putBoolean(PrefKey.INPUT_CLEARED_DEFAULT, true)
        val transaction = vm.newTransaction(bank, null, null)!!
        assertThat(transaction.party).isNull()
        assertThat(transaction.tags.map { it.id }).containsExactly(group)
        assertThat(transaction.crStatus).isEqualTo(CrStatus.CLEARED)

        prefHandler.putBoolean(PrefKey.INPUT_GROUP, false)
        prefHandler.putBoolean(PrefKey.INPUT_CLEARING, false)
        val defaultsDisabled = vm.newTransaction(bank, null, null)!!
        assertThat(defaultsDisabled.tags).isEmpty()
        assertThat(defaultsDisabled.crStatus).isEqualTo(CrStatus.UNRECONCILED)
    }

    @Test fun aggregateCreationPrefersOpenDefaultInTheSameCurrency() {
        val type = repository.findAccountType(PREDEFINED_NAME_BANK)!!
        val first = FullAccount(id = 1, label = "Default", currencyUnit = currencyContext.homeCurrencyUnit, type = type)
        val last = first.copy(id = 2, label = "Recent", lastUsed = 10)
        assertThat(chooseAggregateDefaultAccount(listOf(first, last), first.currency, 1)?.id).isEqualTo(1)
        assertThat(chooseAggregateDefaultAccount(listOf(first.copy(sealed = true), last), first.currency, 1)?.id).isEqualTo(2)
        assertThat(chooseAggregateDefaultAccount(listOf(first, last), "different-currency", 1)).isNull()
    }

    @Test fun fullTextCompletionMatchesInsideNameAndTreatsWildcardsLiterally() {
        repository.requireParty("محمد أحمد")
        repository.requireParty("محمد 100%")
        repository.requireParty("محمد 1000")
        fun matches(input: String): List<String> {
            val (selection, args) = Party.completionSelection(input, true)
            return contentResolver.query(TransactionProvider.PAYEES_URI, arrayOf(KEY_PAYEE_NAME),
                selection, args, null)!!.use { cursor ->
                buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
        }
        assertThat(matches("أحمد")).contains("محمد أحمد")
        assertThat(matches("100%")).containsExactly("محمد 100%")
    }
}
