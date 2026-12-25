package com.maxaseel.mybudgetpro.fragment.preferences

import android.os.Bundle
import androidx.annotation.Keep
import androidx.preference.ListPreference
import java.text.NumberFormat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.export.pdf.PdfPrinter
import com.maxaseel.mybudgetpro.preference.FloatSeekBarPreference
import com.maxaseel.mybudgetpro.preference.PrefKey

@Keep
class PreferencesPrintFragment : BasePreferenceFragment() {

    override val preferencesResId = R.xml.preferences_print

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        val percentFormat = NumberFormat.getPercentInstance().also {
            it.setMinimumFractionDigits(1)
        }
        requirePreference<ListPreference>(PrefKey.PRINT_PAPER_FORMAT).apply {
            if (value == null) {
                value = PdfPrinter.defaultPaperSize(requireContext())
            }
        }
        configureMarginPreference(PrefKey.PRINT_MARGIN_LEFT, percentFormat)
        configureMarginPreference(PrefKey.PRINT_MARGIN_RIGHT, percentFormat)
        configureMarginPreference(PrefKey.PRINT_MARGIN_TOP, percentFormat)
        configureMarginPreference(PrefKey.PRINT_MARGIN_BOTTOM, percentFormat)
    }

    private fun configureMarginPreference(prefKey: PrefKey, percentFormat: NumberFormat) {
        with(requirePreference<FloatSeekBarPreference>(prefKey)) {
            formatter = { percentFormat.format(it) }
        }
    }
}
