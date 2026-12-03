package com.simprints.feature.dashboard.settings.syncinfo

import android.content.Context
import android.util.Xml
import androidx.annotation.LayoutRes
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.view.ConfigurableSyncInfoFragmentContainer
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

/**
 * The Kotlin host configurations equal what the legacy layouts configure (handoff section 4.6, P2-D3): the
 * `SyncFragmentContainerView` attributes of the containers in fragment_main.xml and fragment_logout_sync.xml, read by the real
 * [ConfigurableSyncInfoFragmentContainer], and the defaults the standalone screen uses. Deleted with the XML in the cleanup.
 */
@RunWith(AndroidJUnit4::class)
class SyncInfoHostConfigsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `main card config equals the container attributes in fragment_main`() {
        assertThat(containerConfig(R.layout.fragment_main)).isEqualTo(SyncInfoHostConfigs.MainCard)
    }

    @Test
    fun `logout panel config equals the container attributes in fragment_logout_sync`() {
        assertThat(containerConfig(R.layout.fragment_logout_sync)).isEqualTo(SyncInfoHostConfigs.LogoutPanel)
    }

    // The standalone destination has no container, so SyncInfoFragment falls back to the defaults.
    @Test
    fun `standalone config equals the defaults used without a container`() {
        assertThat(SyncInfoHostConfigs.Standalone).isEqualTo(SyncInfoFragmentConfig())
    }

    @Test
    fun `each host config receives results on its own destination`() {
        assertThat(SyncInfoRenderRules.currentDestinationId(SyncInfoHostConfigs.Standalone)).isEqualTo(R.id.syncInfoFragment)
        assertThat(SyncInfoRenderRules.currentDestinationId(SyncInfoHostConfigs.MainCard)).isEqualTo(R.id.mainFragment)
        assertThat(SyncInfoRenderRules.currentDestinationId(SyncInfoHostConfigs.LogoutPanel)).isEqualTo(R.id.logOutSyncFragment)
    }

    // Finds the container element in the compiled layout and lets the real container parse its attributes.
    private fun containerConfig(
        @LayoutRes layout: Int,
    ): SyncInfoFragmentConfig? {
        val parser = context.resources.getLayout(layout)
        parser.use {
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == ConfigurableSyncInfoFragmentContainer::class.java.name) {
                    return ConfigurableSyncInfoFragmentContainer(context, Xml.asAttributeSet(parser)).syncInfoFragmentConfig
                }
            }
        }
        error("No ConfigurableSyncInfoFragmentContainer in the layout")
    }
}
