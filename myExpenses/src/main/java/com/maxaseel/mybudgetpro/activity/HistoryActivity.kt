package com.maxaseel.mybudgetpro.activity

import android.os.Bundle
import com.maxaseel.mybudgetpro.fragment.HistoryChart
import com.maxaseel.mybudgetpro.viewmodel.hasAccountExtras

class HistoryActivity : ProtectedFragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.extras?.hasAccountExtras() != true) {
            finish()
            return
        }
        setupWithFragment(savedInstanceState == null, false) {
            HistoryChart()
        }
        setupToolbar()
    }

    override val drawToBottomEdge = false
}
