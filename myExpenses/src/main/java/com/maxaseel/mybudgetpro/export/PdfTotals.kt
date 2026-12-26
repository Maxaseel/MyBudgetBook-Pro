package com.maxaseel.mybudgetpro.export

import java.math.BigDecimal
import org.json.JSONObject

internal data class PdfAmountTotals(
    val income: BigDecimal = BigDecimal.ZERO,
    val expenses: BigDecimal = BigDecimal.ZERO
) {
    val balance: BigDecimal get() = income.add(expenses)
    fun add(amount: BigDecimal): PdfAmountTotals = if (amount.signum() < 0) {
        copy(expenses = expenses.add(amount))
    } else {
        copy(income = income.add(amount))
    }
}

internal data class PdfAmountContribution(val currency: String, val amount: BigDecimal, val eligible: Boolean)

internal fun pdfAmountContribution(entry: JSONObject): PdfAmountContribution = PdfAmountContribution(
    currency = entry.getString("currency"),
    amount = BigDecimal(entry.getString("amount")),
    eligible = !entry.optBoolean("part", false) && !entry.optBoolean("void", false) &&
        entry.optString("status") != "VOID"
)

internal fun MutableMap<String, PdfAmountTotals>.addPdfContribution(contribution: PdfAmountContribution) {
    val current = this[contribution.currency] ?: PdfAmountTotals()
    this[contribution.currency] = if (contribution.eligible) current.add(contribution.amount) else current
}

/** A row is counted only when its first slice is actually placed on a page. */
internal class PdfPageTotals {
    private val current = linkedMapOf<String, PdfAmountTotals>()
    private var pending: PdfAmountContribution? = null

    fun stage(contribution: PdfAmountContribution) { pending = contribution }

    fun preview(): Map<String, PdfAmountTotals> = LinkedHashMap(current).also { totals ->
        pending?.let { totals.addPdfContribution(it) }
    }

    fun startRow() {
        pending?.let { current.addPdfContribution(it) }
        pending = null
    }

    fun finishPage(): Map<String, PdfAmountTotals> = LinkedHashMap(current).also { current.clear() }
}
