package com.maxaseel.mybudgetpro.util

import android.content.res.Resources
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import com.maxaseel.mybudgetpro.activity.AccountEdit
import com.maxaseel.mybudgetpro.activity.BudgetActivity
import com.maxaseel.mybudgetpro.activity.BudgetEdit
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.activity.DebtEdit
import com.maxaseel.mybudgetpro.activity.DistributionActivity
import com.maxaseel.mybudgetpro.activity.ExpenseEdit
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_ACCOUNTS
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_BALANCE_SHEET
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_MANGE
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_MERGE_MODE
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_PLANNER
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_PLANS
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_PORTFOLIO
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_SELECT_FILTER
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_SELECT_MAPPING
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_SPLIT
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_SPLIT_PART_CATEGORY
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_SPLIT_PART_TRANSFER
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_TEMPLATES
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_TEMPLATE_CATEGORY
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_TEMPLATE_SPLIT
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_TEMPLATE_TRANSFER
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_TRANSACTION
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_TRANSACTIONS
import com.maxaseel.mybudgetpro.activity.HELP_VARIANT_TRANSFER
import com.maxaseel.mybudgetpro.activity.HistoryActivity
import com.maxaseel.mybudgetpro.activity.ManageBudgets
import com.maxaseel.mybudgetpro.activity.ManageCategories
import com.maxaseel.mybudgetpro.activity.ManageCurrencies
import com.maxaseel.mybudgetpro.activity.ManageMethods
import com.maxaseel.mybudgetpro.activity.ManageParties
import com.maxaseel.mybudgetpro.activity.ManageStaleImages
import com.maxaseel.mybudgetpro.activity.ManageSyncBackends
import com.maxaseel.mybudgetpro.activity.ManageTags
import com.maxaseel.mybudgetpro.activity.ManageTemplates
import com.maxaseel.mybudgetpro.activity.MethodEdit
import com.maxaseel.mybudgetpro.activity.MyExpensesV2
import com.maxaseel.mybudgetpro.activity.ProtectedFragmentActivity
import com.maxaseel.mybudgetpro.activity.RoadmapVoteActivity

@RunWith(ParameterizedRobolectricTestRunner::class)
class HelpDialogHelperTest(private val activity: Class<out ProtectedFragmentActivity>) :
    BaseHelpTest() {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params() = listOf(
            arrayOf(AccountEdit::class.java),
            arrayOf(BudgetActivity::class.java),
            arrayOf(BudgetEdit::class.java),
            arrayOf(CsvImportActivity::class.java),
            arrayOf(DebtEdit::class.java),
            arrayOf(DistributionActivity::class.java),
            arrayOf(ExpenseEdit::class.java),
            arrayOf(HistoryActivity::class.java),
            arrayOf(ManageBudgets::class.java),
            arrayOf(ManageCategories::class.java),
            arrayOf(ManageCurrencies::class.java),
            arrayOf(ManageMethods::class.java),
            arrayOf(ManageParties::class.java),
            arrayOf(ManageStaleImages::class.java),
            arrayOf(ManageSyncBackends::class.java),
            arrayOf(ManageTags::class.java),
            arrayOf(ManageTemplates::class.java),
            arrayOf(MethodEdit::class.java),
            arrayOf(MyExpensesV2::class.java),
            arrayOf(RoadmapVoteActivity::class.java)
        )
    }

    @Test
    fun testHelpStringResExists() {
        var menuItemsIdentifier: Int
        val className = activity.simpleName
        assertThat(activity).isAssignableTo(ProtectedFragmentActivity::class.java)
        val title = try {
            helper.getStringOrThrowIf0("help_" + className + "_title")
        } catch (_: Resources.NotFoundException) {
            null
        }
        menuItemsIdentifier = getArrayIdentifier(className + "_menuitems")
        if (menuItemsIdentifier != 0) {
            testMenuItems(
                className,
                null,
                resources.getStringArray(menuItemsIdentifier),
                "menu"
            )
        }
        menuItemsIdentifier = getArrayIdentifier(className + "_cabitems")
        if (menuItemsIdentifier != 0) {
            testMenuItems(className, null, resources.getStringArray(menuItemsIdentifier), "cab")
        }
        menuItemsIdentifier = getArrayIdentifier(className + "_formfields")
        if (menuItemsIdentifier != 0) {
            testMenuItems(
                className,
                null,
                resources.getStringArray(menuItemsIdentifier),
                "form"
            )
        }
        val helpVariants = getHelpVariants(activity)
        if (helpVariants.isEmpty()) {
            assertWithMessage("title not defined for $className").that(title)
                .isNotNull()
            // info can be null, so we do not assert on it, but we test if it resolves without raising
            // exception
            resolveStringOrArray("help_" + className + "_" + "_info")
        } else {
            for (variantName in helpVariants) {
                //if there is no generic title, variant specific ones are required
                if (title == null) assertWithMessage(
                    "title not defined for $className, variant $variantName and no generic title exists"
                ).that(
                    helper.getStringOrThrowIf0("help_" + className + "_" + variantName + "_title")
                ).isNotNull()
                // info can be null, so we do not assert on it, but we test if it resolves without raising
                // exception
                resolveStringOrArray("help_" + className + "_" + variantName + "_info")
                menuItemsIdentifier =
                    getArrayIdentifier(className + "_" + variantName + "_menuitems")
                if (menuItemsIdentifier != 0) {
                    testMenuItems(
                        className,
                        variantName,
                        resources.getStringArray(menuItemsIdentifier),
                        "menu"
                    )
                }
                menuItemsIdentifier =
                    getArrayIdentifier(className + "_" + variantName + "_cabitems")
                if (menuItemsIdentifier != 0) {
                    testMenuItems(
                        className,
                        variantName,
                        resources.getStringArray(menuItemsIdentifier),
                        "cab"
                    )
                }
            }
        }
    }

    private fun getHelpVariants(clazz: Class<out ProtectedFragmentActivity>): List<String> =
        when (clazz) {
            ExpenseEdit::class.java -> listOf(
                HELP_VARIANT_TRANSACTION, HELP_VARIANT_TRANSFER, HELP_VARIANT_SPLIT,
                HELP_VARIANT_TEMPLATE_CATEGORY, HELP_VARIANT_TEMPLATE_TRANSFER,
                HELP_VARIANT_TEMPLATE_SPLIT, HELP_VARIANT_SPLIT_PART_CATEGORY,
                HELP_VARIANT_SPLIT_PART_TRANSFER
            )

            ManageParties::class.java -> listOf(
                HELP_VARIANT_MERGE_MODE
            )

            ManageCategories::class.java, ManageTags::class.java -> listOf(
                HELP_VARIANT_MANGE, HELP_VARIANT_SELECT_FILTER, HELP_VARIANT_SELECT_MAPPING
            )

            ManageTemplates::class.java -> listOf(
                HELP_VARIANT_TEMPLATES,
                HELP_VARIANT_PLANS,
                HELP_VARIANT_PLANNER
            )

            MyExpensesV2::class.java -> listOf(
                HELP_VARIANT_BALANCE_SHEET, HELP_VARIANT_ACCOUNTS, HELP_VARIANT_TRANSACTIONS,
                HELP_VARIANT_PORTFOLIO
            )

            else -> emptyList()
        }
}