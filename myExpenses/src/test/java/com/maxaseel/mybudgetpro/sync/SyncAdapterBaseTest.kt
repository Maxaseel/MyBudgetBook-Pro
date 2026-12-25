package com.maxaseel.mybudgetpro.sync

import org.mockito.Mockito
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.feature.FeatureManager
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.sync.json.TransactionChange

open class SyncAdapterBaseTest: BaseTestWithRepository() {
    val syncDelegate = SyncDelegate(
        currencyContext = currencyContext,
        featureManager = Mockito.mock(FeatureManager::class.java),
        repository = repository,
        homeCurrency = CurrencyUnit.DebugInstance
    )

    fun buildCreated(uuid: String) = buildWithTimestamp(uuid,TransactionChange.Type.created)

    fun buildDeleted(uuid: String) = buildWithTimestamp(uuid,TransactionChange.Type.deleted)

    fun buildUpdated(uuid: String) = buildWithTimestamp(uuid,TransactionChange.Type.updated)

    fun buildSpecial(uuid: String) = buildWithTimestamp(uuid,TransactionChange.Type.unsplit)


    private fun buildWithTimestamp(uuid: String, type: TransactionChange.Type) =
        TransactionChange(
            uuid = uuid, type = type, timeStamp = TransactionChange.currentTimStamp
        )
}