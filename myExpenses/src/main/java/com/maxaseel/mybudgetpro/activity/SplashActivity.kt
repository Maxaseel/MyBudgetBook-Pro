package com.maxaseel.mybudgetpro.activity

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import kotlin.system.exitProcess
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.preference.isOnboardingCompleted
import com.maxaseel.mybudgetpro.widget.EXTRA_START_FROM_WIDGET
import com.maxaseel.mybudgetpro.widget.EXTRA_START_FROM_WIDGET_DATA_ENTRY

@SuppressLint("CustomSplashScreen")
class SplashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (application as? MyApplication)?.also {
            val prefHandler = it.appComponent.prefHandler()
            val targetIntent = if (prefHandler.isOnboardingCompleted) {
                if (intent.getBooleanExtra(EXTRA_START_FROM_WIDGET_DATA_ENTRY, false)) {
                    Intent(this, ExpenseEdit::class.java).apply {
                        putExtra(ExpenseEdit.KEY_AUTOFILL_MAY_SET_ACCOUNT, true)
                        putExtra(EXTRA_START_FROM_WIDGET, true)
                        putExtra(EXTRA_START_FROM_WIDGET_DATA_ENTRY, true)
                    }
                } else {
                    Intent(this, MyExpensesV2::class.java)
                }
            } else {
                Intent(this, OnboardingActivity::class.java)
            }
            startActivity(
                targetIntent.apply {
                    flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                }
            )
        } ?: run {
            Handler().post { exitProcess(0) }
        }
        finish()
    }
}
