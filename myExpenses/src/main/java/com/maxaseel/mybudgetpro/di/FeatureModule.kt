package com.maxaseel.mybudgetpro.di

import androidx.annotation.Keep
import dagger.Module
import dagger.Provides
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Singleton
import com.maxaseel.mybudgetpro.feature.BankingFeature
import com.maxaseel.mybudgetpro.feature.FeatureManager
import com.maxaseel.mybudgetpro.feature.OcrFeature
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.distrib.DistributionHelper

// workaround for https://issuetracker.google.com/issues/297226570
// force R8 to keep toInstant method
@Keep
object Bogus {
    fun calculateInstant(): Instant = LocalDateTime.now().atZone(ZoneId.systemDefault()).toInstant()
}

@Module
open class FeatureModule {
    private var ocrFeature: OcrFeature? = null

    @Provides
    open fun provideOcrFeature(prefHandler: PrefHandler): OcrFeature? = ocrFeature ?: try {
        (
            Class.forName(
                "org.totschnig.ocr.OcrFeatureImpl"
            ).getConstructor(PrefHandler::class.java)
                .newInstance(prefHandler) as OcrFeature
            ).also {
            ocrFeature = it
        }
    } catch (_: ClassNotFoundException) {
        null
    }

    // An older installation may still contain the dynamic split. Never load it.
    @Provides
    open fun provideBankingFeature(): BankingFeature? = null

    @Provides
    @Singleton
    open fun provideFeatureManager(prefHandler: PrefHandler): FeatureManager = try {
        Class.forName("com.maxaseel.mybudgetpro.util.locale.PlatformSplitManager")
            .getConstructor(PrefHandler::class.java)
            .newInstance(prefHandler) as FeatureManager
    } catch (e: Exception) {
        if (DistributionHelper.distribution != DistributionHelper.Distribution.GITHUB) {
            CrashHandler.report(e)
        }
        object : FeatureManager() {}
    }
}
