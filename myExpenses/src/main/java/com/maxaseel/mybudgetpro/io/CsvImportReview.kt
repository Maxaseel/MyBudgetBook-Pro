package com.maxaseel.mybudgetpro.io

import org.apache.commons.csv.CSVRecord

/** Review positions refer to the preview, including its header, in every presentation. */
internal data class CsvImportReview(
    val selected: List<Int>,
    val issues: Map<Int, Set<Int>>
) {
    val selectedIssues get() = selected.filter(issues::containsKey)
    val selectedReady get() = selected.filterNot(issues::containsKey)

    companion object {
        fun build(
            rows: List<CSVRecord>,
            header: Int,
            bankStatement: Boolean,
            isSelected: (Int) -> Boolean
        ): CsvImportReview {
            val positions = rows.indices.filterNot { it == header || bankStatement && it == 0 }
            val issues = if (bankStatement) {
                positions.mapNotNull { index ->
                    BankStatementCsv.invalidColumns(rows[index]).takeIf { it.isNotEmpty() }
                        ?.let { index to it }
                }.toMap()
            } else emptyMap()
            return CsvImportReview(positions.filter(isSelected), issues)
        }
    }
}
