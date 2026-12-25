package com.maxaseel.mybudgetpro.viewmodel

import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import java.util.Locale
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler

fun getNaturalComparator(locale: Locale = Locale.getDefault()): Comparator<String> {
    val collator = Collator.getInstance(locale)

    if (collator is RuleBasedCollator) {
        collator.setNumericCollation(true)
    }

    collator.strength = Collator.TERTIARY

    return Comparator { s1, s2 -> collator.compare(s1, s2) }
}

fun <T> List<T>.safeSortedWith(comparator: Comparator<in T>): List<T> = try {
    this.sortedWith(comparator)
} catch (e: IllegalArgumentException) {
    CrashHandler.throwOrReport(e)
    this
}
