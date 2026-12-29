package com.maxaseel.mybudgetpro.activity

import android.content.Intent
import android.os.Looper
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.dialog.ExportDialogFragment
import com.maxaseel.mybudgetpro.export.XlsxColumn
import com.maxaseel.mybudgetpro.preference.PrefKey
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class ExportDialogExcelTest : BaseTestWithRepository() {
    @Test
    fun selectingExcelShowsColumnPickerAndPartialSelectionDisablesReset() {
        val account = insertAccount("Excel picker")
        val previous = prefHandler.getString(PrefKey.EXPORT_FORMAT)
        prefHandler.putString(PrefKey.EXPORT_FORMAT, "CSV")
        try {
            ActivityScenario.launch<ExpenseEdit>(Intent(application, ExpenseEdit::class.java)).use { scenario ->
                scenario.onActivity { activity ->
                    val dialog = ExportDialogFragment.newInstance(
                        ExportDialogFragment.AccountInfo(
                            account, "Excel picker", currencyContext.homeCurrencyString,
                            emptyList(), hasExported = false, isFiltered = false
                        )
                    )
                    dialog.showNow(activity.supportFragmentManager, "export")
                    dialog.binding.format.performClick()
                    val formatPicker = ShadowDialog.getLatestDialog() as AlertDialog
                    formatPicker.listView.performItemClick(null, 1, 1)
                    shadowOf(Looper.getMainLooper()).idle()
                    val columnPicker = ShadowDialog.getLatestDialog() as AlertDialog
                    assertDefaultExcelColumns(columnPicker)
                    selectOnlySplit(columnPicker)
                    columnPicker.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    val saved = android.os.Bundle()
                    dialog.onSaveInstanceState(saved)
                    assertThat(saved.getStringArray("export_xlsx_columns")!!.toList())
                        .containsExactly(XlsxColumn.SPLIT.name)
                    assertThat(dialog.binding.exportXlsxColumns.visibility).isEqualTo(android.view.View.VISIBLE)
                    assertThat(dialog.binding.exportDelete.isEnabled).isFalse()
                    assertThat(dialog.binding.exportDeleteDisabledText.visibility).isEqualTo(android.view.View.VISIBLE)
                }
            }
        } finally {
            prefHandler.putString(PrefKey.EXPORT_FORMAT, previous)
        }
    }

    private fun assertDefaultExcelColumns(picker: AlertDialog) {
        val list = picker.listView
        assertThat(list.count).isEqualTo(XlsxColumn.entries.size)
        // Material's adapter checks each item as it is bound, including offscreen items.
        XlsxColumn.entries.indices.forEach { list.adapter.getView(it, null, list) }
        val selected = XlsxColumn.entries.filterIndexed { index, _ -> list.isItemChecked(index) }
        assertThat(selected).containsExactly(
            XlsxColumn.ROW_NUMBER,
            XlsxColumn.DATE,
            XlsxColumn.NAME,
            XlsxColumn.CATEGORY,
            XlsxColumn.SUBCATEGORY,
            XlsxColumn.ACCOUNT,
            XlsxColumn.AMOUNT,
            XlsxColumn.NOTES,
            XlsxColumn.REFERENCE
        ).inOrder()
        val numberIndex = XlsxColumn.entries.indexOf(XlsxColumn.ROW_NUMBER)
        list.setItemChecked(numberIndex, false)
        list.onItemClickListener!!.onItemClick(list, null, numberIndex, numberIndex.toLong())
        assertThat(list.isItemChecked(numberIndex)).isFalse()
        list.setItemChecked(numberIndex, true)
        list.onItemClickListener!!.onItemClick(list, null, numberIndex, numberIndex.toLong())
        assertThat(list.isItemChecked(numberIndex)).isTrue()
    }

    private fun selectOnlySplit(picker: AlertDialog) {
        val list = picker.listView
        val splitIndex = XlsxColumn.entries.indexOf(XlsxColumn.SPLIT)
        for (index in XlsxColumn.entries.indices) {
            val shouldSelect = index == splitIndex
            if (list.isItemChecked(index) != shouldSelect) {
                list.setItemChecked(index, shouldSelect)
                list.onItemClickListener!!.onItemClick(list, null, index, index.toLong())
            }
        }
    }
}
