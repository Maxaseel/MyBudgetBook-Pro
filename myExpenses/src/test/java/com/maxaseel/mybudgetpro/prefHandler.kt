package com.maxaseel.mybudgetpro

import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.PrefKey

abstract class MyAbstractClass : PrefHandler

val prefHandler: PrefHandler = mock<MyAbstractClass>().apply {
    whenever(requireString(any<PrefKey>(), any())).thenCallRealMethod()
}
