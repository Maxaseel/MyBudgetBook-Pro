package com.maxaseel.mybudgetpro.viewmodel

import android.content.ContentUris
import android.content.ContentValues
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import com.maxaseel.mybudgetpro.db2.findAccountType
import com.maxaseel.mybudgetpro.db2.findSiblingParentId
import com.maxaseel.mybudgetpro.db2.insertCurrency
import com.maxaseel.mybudgetpro.db2.loadSplitParts
import com.maxaseel.mybudgetpro.db2.loadTransaction
import com.maxaseel.mybudgetpro.db2.loadTransactions
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CommodityType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.model2.Category
import com.maxaseel.mybudgetpro.db2.saveCategory
import com.maxaseel.mybudgetpro.db2.loadTrades
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_CONTAINER
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.viewmodel.data.CategoryRef
import com.maxaseel.mybudgetpro.viewmodel.data.CostLeg
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount
import com.maxaseel.mybudgetpro.viewmodel.data.FundingSource
import com.maxaseel.mybudgetpro.viewmodel.data.TradeIntent
import com.maxaseel.mybudgetpro.viewmodel.data.TradeType
import java.math.BigDecimal
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class TradeTest : BaseViewModelTest() {

    private lateinit var viewModel: MyExpensesV2ViewModel
    private lateinit var portfolioA: FullAccount
    private lateinit var portfolioB: FullAccount
    private val aapl = CurrencyUnit("AAPL", "AAPL", 2, "Apple Inc.", CommodityType.SECURITY)

    @Before
    fun setup() {
        viewModel = MyExpensesV2ViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        application.appComponent.inject(viewModel)

        runBlocking {
            repository.insertCurrency(aapl.code, aapl.symbol, aapl.description, aapl.fractionDigits, aapl.commodityType)
        }

        val investmentType = repository.findAccountType(AccountType.INVESTMENT.name)!!

        val pA = Account(
            label = "Portfolio A",
            currency = "USD",
            type = investmentType,
            portfolioRole = PORTFOLIO_CONTAINER
        ).createIn(repository)

        val pB = Account(
            label = "Portfolio B",
            currency = "USD",
            type = investmentType,
            portfolioRole = PORTFOLIO_CONTAINER
        ).createIn(repository)

        portfolioA = FullAccount(
            id = pA.id,
            label = pA.label,
            currencyUnit = currencyContext["USD"],
            type = AccountType.INVESTMENT,
            portfolioRole = PORTFOLIO_CONTAINER
        )

        portfolioB = FullAccount(
            id = pB.id,
            label = pB.label,
            currencyUnit = currencyContext["USD"],
            type = AccountType.INVESTMENT,
            portfolioRole = PORTFOLIO_CONTAINER
        )
    }

    @Test
    fun testAssetTransfer() = runTest {
        val usd = currencyContext["USD"]
        val intent = TradeIntent(
            targetAsset = aapl,
            type = TradeType.Transfer(false),
            date = LocalDateTime.now(),
            quantity = Money(aapl, 1000L),
            price = BigDecimal("150"),
            principal = Money(usd, 150000L),
            peerAccountId = portfolioB.id,
            fee = Money(usd, 0L)
        )

        viewModel.saveTrades(portfolioA, listOf(intent))

        // Verify Portfolio A
        val transactionsA = repository.loadTransactions(portfolioA.id)
        assertThat(transactionsA).hasSize(1)
        val parentA = transactionsA[0]
        assertThat(parentA.categoryId).isEqualTo(SPLIT_CATID)

        val partsA = repository.loadSplitParts(parentA.id)
        assertThat(partsA).hasSize(2)

        val internalLegA = partsA.find { it.transferAccountId != portfolioB.id }!!
        val internalLegAPeer = repository.loadTransaction(internalLegA.transferPeerId!!)
        val externalLegA = partsA.find { it.transferAccountId == portfolioB.id }!!

        assertThat(internalLegA.amount).isEqualTo(150000L) // +Valuation (returning to hub)
        assertThat(internalLegAPeer.data.amount).isEqualTo(-1000L) // -Quantity

        assertThat(externalLegA.amount).isEqualTo(-150000L) // -Valuation (leaving hub)

        // Verify Portfolio B
        val transactionsB = repository.loadTransactions(portfolioB.id)
        assertThat(transactionsB).hasSize(1)
        val parentB = transactionsB[0]

        val partsB = repository.loadSplitParts(parentB.id)
        assertThat(partsB).hasSize(2)

        val externalLegB = partsB.find { it.transferAccountId == portfolioA.id }!!
        val internalLegB = partsB.find { it.transferAccountId != portfolioA.id }!!
        val internalLegBPeer = repository.loadTransaction(internalLegB.transferPeerId!!)

        assertThat(externalLegB.amount).isEqualTo(150000L) // +Valuation (entering hub)
        assertThat(internalLegB.amount).isEqualTo(-150000L) // -Valuation (moving to asset)
        assertThat(internalLegBPeer.data.amount).isEqualTo(1000L) // +Quantity

        // Verify Links
        assertThat(externalLegA.transferPeerId).isEqualTo(externalLegB.id)
        assertThat(externalLegB.transferPeerId).isEqualTo(externalLegA.id)

        // Verify Internal Peers (Spokes)
        assertThat(internalLegA.transferPeerId).isNotNull()
        val peerA = repository.loadTransaction(internalLegA.transferPeerId).data
        assertThat(peerA.accountId).isEqualTo(internalLegA.transferAccountId)
        assertThat(peerA.amount).isEqualTo(-1000L)

        assertThat(internalLegB.transferPeerId).isNotNull()
        val peerB = repository.loadTransaction(internalLegB.transferPeerId).data
        assertThat(peerB.accountId).isEqualTo(internalLegB.transferAccountId)
        assertThat(peerB.amount).isEqualTo(1000L)
    }

    @Test
    fun testIncomingAssetTransfer() = runTest {
        val usd = currencyContext["USD"]
        val intent = TradeIntent(
            targetAsset = aapl,
            type = TradeType.Transfer(true),
            date = LocalDateTime.now(),
            quantity = Money(aapl, 1000L),
            price = BigDecimal("150"),
            principal = Money(usd, 150000L),
            peerAccountId = portfolioA.id,
            fee = Money(usd, 0L)
        )

        // Recording in Portfolio B, Incoming from Portfolio A
        viewModel.saveTrades(portfolioB, listOf(intent))

        // Verify Portfolio B (recipient where created)
        val transactionsB = repository.loadTransactions(portfolioB.id)
        assertThat(transactionsB).hasSize(1)
        val parentB = transactionsB[0]

        val partsB = repository.loadSplitParts(parentB.id)
        assertThat(partsB).hasSize(2)

        val internalLegB = partsB.find { it.transferAccountId != portfolioA.id }!!
        assertThat(internalLegB.amount).isEqualTo(-150000L) // Moving from Hub to Asset
        val internalLegBPeer = repository.loadTransaction(internalLegB.transferPeerId!!)
        assertThat(internalLegBPeer.data.amount).isEqualTo(1000L) // +Quantity

        // Verify Portfolio A (sender)
        val transactionsA = repository.loadTransactions(portfolioA.id)
        assertThat(transactionsA).hasSize(1)
    }

    @Test
    fun testAssetTransferEdit() = runTest {
        val usd = currencyContext["USD"]
        val intent = TradeIntent(
            targetAsset = aapl,
            type = TradeType.Transfer(false),
            date = LocalDateTime.now(),
            quantity = Money(aapl, 1000L),
            price = BigDecimal("150"),
            principal = Money(usd, 150000L),
            peerAccountId = portfolioB.id,
            fee = Money(usd, 0L)
        )

        viewModel.saveTrades(portfolioA, listOf(intent))
        val initialId = repository.loadTransactions(portfolioA.id)[0].id
        val initialPeer = repository.findSiblingParentId(initialId)
        contentResolver.update(ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, initialId),
            ContentValues().apply { put(KEY_COMMENT_2, "source second"); put(KEY_COMMENT_3, "source third") }, null, null)
        contentResolver.update(ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, initialPeer!!),
            ContentValues().apply { put(KEY_COMMENT_2, "target second"); put(KEY_COMMENT_3, "target third") }, null, null)

        val updatedIntent = intent.copy(
            quantity = Money(aapl, 2000L),
            price = BigDecimal("200"),
            principal = Money(usd, 400000L),
            tradeId = initialId
        )

        viewModel.saveTrade(portfolioA, updatedIntent)

        // Verify Portfolio A
        val transactionsA = repository.loadTransactions(portfolioA.id)
        assertThat(transactionsA).hasSize(1)
        val parentA = transactionsA[0]
        assertThat(parentA.id).isEqualTo(initialId)
        assertThat(parentA.comment2).isEqualTo("source second")
        assertThat(parentA.comment3).isEqualTo("source third")

        val partsA = repository.loadSplitParts(parentA.id)
        val internalLegA = partsA.find { it.transferAccountId != portfolioB.id }!!
        val internalLegAPeer = repository.loadTransaction(internalLegA.transferPeerId!!)
        assertThat(internalLegA.amount).isEqualTo(400000L)
        assertThat(internalLegAPeer.data.amount).isEqualTo(-2000L)

        // Verify Portfolio B
        val transactionsB = repository.loadTransactions(portfolioB.id)
        assertThat(transactionsB).hasSize(1)
        val parentB = transactionsB[0]
        assertThat(parentB.id).isEqualTo(initialPeer)
        assertThat(parentB.comment2).isEqualTo("target second")
        assertThat(parentB.comment3).isEqualTo("target third")
        val partsB = repository.loadSplitParts(parentB.id)
        val internalLegB = partsB.find { it.transferAccountId != portfolioA.id }!!
        val internalLegBPeer = repository.loadTransaction(internalLegB.transferPeerId!!)
        assertThat(internalLegB.amount).isEqualTo(-400000L)
        assertThat(internalLegBPeer.data.amount).isEqualTo(2000L)
    }

    @Test
    fun testTradeWithMultipleCostLegs() = runTest {
        val usd = currencyContext["USD"]
        val cat1 = repository.saveCategory(Category(label = "Trading Fees"))!!
        val cat2 = repository.saveCategory(Category(label = "Taxes"))!!

        val cost1 = CostLeg(Money(usd, 1000L), CategoryRef(cat1, "Trading Fees"))
        val cost2 = CostLeg(Money(usd, 250L), CategoryRef(cat2, "Taxes"))

        val intent = TradeIntent(
            targetAsset = aapl,
            type = TradeType.AssetTrade.BUY,
            date = LocalDateTime.now(),
            quantity = Money(aapl, 1000L),
            price = BigDecimal("150"),
            principal = Money(usd, 150000L),
            peerAccountId = null,
            additionalCosts = listOf(cost1, cost2)
        )

        viewModel.saveTrades(portfolioA, listOf(intent))

        val trades = repository.loadTrades(listOf(repository.loadTransactions(portfolioA.id)[0].id))
        assertThat(trades).hasSize(1)
        val loadedTrade = trades[0]

        assertThat(loadedTrade.additionalCosts).hasSize(2)
        assertThat(loadedTrade.additionalCosts[0].amount.amountMinor).isEqualTo(1000L)
        assertThat(loadedTrade.additionalCosts[0].category?.id).isEqualTo(cat1)
        assertThat(loadedTrade.additionalCosts[0].category?.path).isEqualTo("Trading Fees")
        assertThat(loadedTrade.additionalCosts[1].amount.amountMinor).isEqualTo(250L)
        assertThat(loadedTrade.additionalCosts[1].category?.id).isEqualTo(cat2)
        assertThat(loadedTrade.additionalCosts[1].category?.path).isEqualTo("Taxes")
        assertThat(loadedTrade.fee?.amountMinor).isEqualTo(1250L)
    }

    @Test
    fun editingTradePreservesAdditionalNotes() = runTest {
        val usd = currencyContext["USD"]
        val intent = TradeIntent(targetAsset = aapl, type = TradeType.AssetTrade.BUY,
            date = LocalDateTime.now(), quantity = Money(aapl, 1000L), price = BigDecimal("150"),
            principal = Money(usd, 150000L), peerAccountId = null, fee = Money(usd, 0L))
        viewModel.saveTrades(portfolioA, listOf(intent))
        val id = repository.loadTransactions(portfolioA.id).single().id
        contentResolver.update(ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, id),
            ContentValues().apply { put(KEY_COMMENT_2, "second"); put(KEY_COMMENT_3, "third") }, null, null)
        viewModel.saveTrades(portfolioA, listOf(intent.copy(tradeId = id, comment = "changed")))
        val result = repository.loadTransaction(id).data
        assertThat(result.comment).isEqualTo("changed")
        assertThat(result.comment2).isEqualTo("second")
        assertThat(result.comment3).isEqualTo("third")
    }

    @Test
    fun tradeAdditionalNotesCanBeCreatedLoadedAndCleared() = runTest {
        val usd = currencyContext["USD"]
        val intent = TradeIntent(targetAsset = aapl, type = TradeType.AssetTrade.BUY,
            date = LocalDateTime.now(), quantity = Money(aapl, 1000L), price = BigDecimal("150"),
            principal = Money(usd, 150000L), peerAccountId = null, fee = Money(usd, 0L),
            comment2 = "second", comment3 = "third")
        viewModel.saveTrades(portfolioA, listOf(intent))
        val id = repository.loadTransactions(portfolioA.id).single().id
        val trade = repository.loadTrades(listOf(id)).single()
        assertThat(trade.comment2).isEqualTo("second")
        assertThat(trade.comment3).isEqualTo("third")
        viewModel.saveTrades(portfolioA, listOf(intent.copy(tradeId = id, comment2 = "", comment3 = "updated")))
        val updated = repository.loadTransaction(id).data
        assertThat(updated.comment2).isNull()
        assertThat(updated.comment3).isEqualTo("updated")
    }

    @Test
    fun testSellWithExternalFunding() = runTest {
        val usd = currencyContext["USD"]
        val cat1 = repository.saveCategory(Category(label = "Trading Fees"))!!
        val cat2 = repository.saveCategory(Category(label = "Taxes"))!!

        val cost1 = CostLeg(Money(usd, 1000L), CategoryRef(cat1, "Trading Fees"))
        val cost2 = CostLeg(Money(usd, 250L), CategoryRef(cat2, "Taxes"))

        val intent = TradeIntent(
            targetAsset = aapl,
            type = TradeType.AssetTrade.SELL,
            date = LocalDateTime.now(),
            quantity = Money(aapl, 1000L),
            price = BigDecimal("150"),
            principal = Money(usd, 150000L),
            peerAccountId = null,
            additionalCosts = listOf(cost1, cost2),
            fundingSource = FundingSource.EXTERNAL
        )

        viewModel.saveTrades(portfolioA, listOf(intent))

        val trades = repository.loadTrades(listOf(repository.loadTransactions(portfolioA.id)[0].id))
        assertThat(trades).hasSize(1)
        val loadedTrade = trades[0]

        assertThat(loadedTrade.additionalCosts).hasSize(2)
        assertThat(loadedTrade.additionalCosts[0].amount.amountMinor).isEqualTo(1000L)
        assertThat(loadedTrade.additionalCosts[0].category?.id).isEqualTo(cat1)
        assertThat(loadedTrade.additionalCosts[0].category?.path).isEqualTo("Trading Fees")
        assertThat(loadedTrade.additionalCosts[1].amount.amountMinor).isEqualTo(250L)
        assertThat(loadedTrade.additionalCosts[1].category?.id).isEqualTo(cat2)
        assertThat(loadedTrade.additionalCosts[1].category?.path).isEqualTo("Taxes")
        assertThat(loadedTrade.fee?.amountMinor).isEqualTo(1250L)
    }

    @Test
    fun testDepositWithFee() = runTest {
        val usd = currencyContext["USD"]
        val cat1 = repository.saveCategory(Category(label = "Deposit Fees"))!!
        val cost1 = CostLeg(Money(usd, 1500L), CategoryRef(cat1, "Deposit Fees"))

        val intent = TradeIntent(
            targetAsset = usd,
            type = TradeType.CashMovement.DEPOSIT,
            date = LocalDateTime.now(),
            quantity = Money(usd, 500000L),
            price = BigDecimal.ONE,
            principal = Money(usd, 500000L),
            peerAccountId = null,
            additionalCosts = listOf(cost1),
            fundingSource = FundingSource.EXTERNAL
        )

        viewModel.saveTrades(portfolioA, listOf(intent))

        val parentId = repository.loadTransactions(portfolioA.id)[0].id
        val trades = repository.loadTrades(listOf(parentId))
        assertThat(trades).hasSize(1)

        val loadedTrade = trades[0]
        assertThat(loadedTrade.type).isEqualTo(TradeType.CashMovement.DEPOSIT)
        assertThat(loadedTrade.principal.amountMinor).isEqualTo(500000L)
        assertThat(loadedTrade.additionalCosts).hasSize(1)
        assertThat(loadedTrade.additionalCosts[0].amount.amountMinor).isEqualTo(1500L)
        assertThat(loadedTrade.additionalCosts[0].category?.id).isEqualTo(cat1)
        assertThat(loadedTrade.additionalCosts[0].category?.path).isEqualTo("Deposit Fees")
        assertThat(loadedTrade.fee?.amountMinor).isEqualTo(1500L)
    }

    @Test
    fun testWithdrawalWithFee() = runTest {
        val usd = currencyContext["USD"]
        val cat1 = repository.saveCategory(Category(label = "Withdrawal Fees"))!!
        val cost1 = CostLeg(Money(usd, 2000L), CategoryRef(cat1, "Withdrawal Fees"))

        val intent = TradeIntent(
            targetAsset = usd,
            type = TradeType.CashMovement.WITHDRAW,
            date = LocalDateTime.now(),
            quantity = Money(usd, 200000L),
            price = BigDecimal.ONE,
            principal = Money(usd, 200000L),
            peerAccountId = null,
            additionalCosts = listOf(cost1),
            fundingSource = FundingSource.EXTERNAL
        )

        viewModel.saveTrades(portfolioA, listOf(intent))

        val parentId = repository.loadTransactions(portfolioA.id)[0].id
        val trades = repository.loadTrades(listOf(parentId))
        assertThat(trades).hasSize(1)

        val loadedTrade = trades[0]
        assertThat(loadedTrade.type).isEqualTo(TradeType.CashMovement.WITHDRAW)
        assertThat(loadedTrade.principal.amountMinor).isEqualTo(200000L)
        assertThat(loadedTrade.additionalCosts).hasSize(1)
        assertThat(loadedTrade.additionalCosts[0].amount.amountMinor).isEqualTo(2000L)
        assertThat(loadedTrade.additionalCosts[0].category?.id).isEqualTo(cat1)
        assertThat(loadedTrade.additionalCosts[0].category?.path).isEqualTo("Withdrawal Fees")
        assertThat(loadedTrade.fee?.amountMinor).isEqualTo(2000L)
    }
}
