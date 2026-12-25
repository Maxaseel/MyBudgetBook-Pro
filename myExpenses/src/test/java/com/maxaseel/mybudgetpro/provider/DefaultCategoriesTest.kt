package com.maxaseel.mybudgetpro.provider

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.maxaseel.mybudgetpro.BaseTestWithRepository
import com.maxaseel.mybudgetpro.db2.FLAG_EXPENSE
import com.maxaseel.mybudgetpro.db2.FLAG_INCOME
import com.maxaseel.mybudgetpro.db2.FLAG_TRANSFER

@RunWith(RobolectricTestRunner::class)
class DefaultCategoriesTest : BaseTestWithRepository() {

    @Suppress("UNCHECKED_CAST")
    private fun setUp() = contentResolver.call(
        TransactionProvider.DUAL_URI,
        TransactionProvider.METHOD_SETUP_CATEGORIES,
        null,
        null
    )!!.getSerializable(TransactionProvider.KEY_RESULT) as Pair<Int, Int>

    /** Labels of the main categories with their type, without the built-in one for transfers */
    private fun mainCategories() = contentResolver.query(
        TransactionProvider.CATEGORIES_URI,
        arrayOf(KEY_LABEL, KEY_TYPE),
        "$KEY_PARENTID IS NULL AND $KEY_TYPE != $FLAG_TRANSFER",
        null,
        null
    )!!.use { cursor ->
        buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getInt(1).toByte()) }
    }

    private fun subCategories(parentId: Long) = contentResolver.query(
        TransactionProvider.CATEGORIES_URI,
        arrayOf(KEY_LABEL),
        "$KEY_PARENTID = ?",
        arrayOf(parentId.toString()),
        null
    )!!.use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    @Test
    @Config(qualifiers = "en")
    fun setsUpEnglishTree() {
        setUp()
        val main = mainCategories()
        assertThat(main).hasSize(22)
        assertThat(main["Food"]).isEqualTo(FLAG_EXPENSE)
        assertThat(main["Salary"]).isEqualTo(FLAG_INCOME)
    }

    @Test
    @Config(qualifiers = "ar")
    fun setsUpArabicTreeWithoutDuplicates() {
        setUp()
        val main = mainCategories()
        assertThat(main).hasSize(22)
        assertThat(main["طعام"]).isEqualTo(FLAG_EXPENSE)
        assertThat(main["راتب"]).isEqualTo(FLAG_INCOME)
        assertThat(setUp().first).isEqualTo(0)
    }

    @Test
    @Config(qualifiers = "ar")
    fun reusesExistingEnglishCategoriesByUuid() {
        val salary = writeCategory(
            "Salary",
            uuid = "e8b5f268-2de7-4245-8f67-dc9954edf109",
            type = FLAG_INCOME
        )
        writeCategory("Net salary", salary, uuid = "b54209e3-1f58-4bf1-997c-824bd7507d99")

        setUp()

        assertThat(mainCategories()["Salary"]).isEqualTo(FLAG_INCOME)
        assertThat(mainCategories()).doesNotContainKey("راتب")
        assertThat(subCategories(salary)).containsAtLeast("Net salary", "ساعات عمل إضافية")
        assertThat(subCategories(salary)).doesNotContain("الراتب الصافي")
    }

    @Test
    @Config(qualifiers = "de")
    fun unsupportedLanguageFallsBackWithoutChangingExistingCategories() {
        val lohn =
            writeCategory("Lohn", uuid = "6ce93bae-319c-4ca7-bb50-341dc49cc1ab", type = FLAG_INCOME)
        writeCategory("Nettogehalt", lohn, uuid = "1bd555da-a087-4ffb-9692-82225f9da91b")

        setUp()

        val main = mainCategories()
        assertThat(main["Food"]).isEqualTo(FLAG_EXPENSE)
        assertThat(main["Salary"]).isEqualTo(FLAG_INCOME)
        assertThat(main["Lohn"]).isEqualTo(FLAG_INCOME)
        assertThat(main).doesNotContainKey("Gehalt & Arbeit")
        assertThat(subCategories(lohn)).containsExactly("Nettogehalt")
    }
}
