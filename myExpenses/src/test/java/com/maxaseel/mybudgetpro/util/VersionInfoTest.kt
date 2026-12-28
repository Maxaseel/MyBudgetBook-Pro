package com.maxaseel.mybudgetpro.util

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.maxaseel.mybudgetpro.BuildConfig
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.viewmodel.data.VersionInfo

@RunWith(RobolectricTestRunner::class)
class VersionInfoTest {

    val context: Application
        get() = ApplicationProvider.getApplicationContext()

    val currentVersion
        get() = VersionInfo(context.resources.getStringArray(R.array.versions).first())

    val isBugFixVersion
        get() = currentVersion.name.split('.').size == 4

    @Test
    fun brandedVersionMatchesUpstreamReleaseNotes() {
        assertThat(BuildConfig.VERSION_NAME).isEqualTo("${currentVersion.name}-pro")
    }

    @Test
    fun versionLinksDoNotPointToTheOriginalProject() {
        assertThat(currentVersion.githubUrl(context)).isNull()
        assertThat(currentVersion.mastodonUrl(context)).isNull()
    }

    @Test
    fun testVersionCodes() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val versions = context.resources.getStringArray(R.array.versions)
        versions.forEach {
            assertWithMessage(
                "No changes for version $it"
            ).that(VersionInfo(it).getChanges(context))
                .isNotNull()
        }
    }

}
