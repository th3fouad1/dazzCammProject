package com.vintagelab.camera.config

import com.vintagelab.camera.monetize.AdConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppConfigParserTest {
    @Test fun invalidFilesAreRejectedSoTheLastGoodOneStays() {
        assertNull(AppConfigParser.parse(""))
        assertNull(AppConfigParser.parse("<html>404</html>"))
        assertNull(AppConfigParser.parse("""{"app_config": {"ads": {"""))
        assertNull(AppConfigParser.parse("""{"something_else": {}}"""))
        assertNull(AppConfigParser.parse("""[1, 2]"""))
    }

    @Test fun emptyConfigKeepsEveryDefault() {
        val c = AppConfigParser.parse("""{"app_config": {}}""")!!
        assertEquals(AppConfig(), c)
    }

    @Test fun readsEverySection() {
        val c = AppConfigParser.parse(
            """
            {"app_config": {
              "force_update": {"min_version_code": 3, "latest_version_code": 5, "is_mandatory": false, "title": " T ", "update_url": "https://x"},
              "play_store_protection": {"is_active": true, "button_text": "Go"},
              "features": {"all_free": true, "show_pro_banner": false, "points_per_share": 20},
              "ads": {"show_ads": false, "show_interstitial": false, "show_native": true, "native_every": 9,
                      "interstitial_click_interval": 0, "banner_id": "ca-app-pub-1/2", "unknown_key": 1},
              "legal": {"privacy_policy_url": "https://p", "contact_email": "a@b.c", "share_message": "hi"},
              "extra_section": {"x": 1}
            }}
            """.trimIndent(),
        )!!
        assertEquals(3, c.forceUpdate.minVersionCode)
        assertEquals(5, c.forceUpdate.latestVersionCode)
        assertEquals("T", c.forceUpdate.title)
        assertTrue(c.playStore.isActive)
        assertEquals("Go", c.playStore.buttonText)
        assertTrue(c.ads.allFree)
        assertFalse(c.ads.showProBanner)
        assertEquals(20, c.ads.pointsPerShare)
        assertFalse(c.ads.adsEnabled)
        assertFalse(c.ads.showInterstitial)
        assertEquals(9, c.ads.nativeEvery)
        assertEquals(1, c.ads.interstitialInterval) // clamped
        assertEquals("ca-app-pub-1/2", c.adUnits.banner)
        assertEquals("a@b.c", c.legal.contactEmail)
        assertEquals("hi", c.legal.shareMessage)
    }

    @Test fun wrongTypesFallBackToDefaults() {
        val c = AppConfigParser.parse("""{"app_config": {"ads": {"show_ads": "yes", "native_every": "lots", "banner_id": 5}}}""")!!
        assertEquals(AdConfig().adsEnabled, c.ads.adsEnabled)
        assertEquals(AdConfig().nativeEvery, c.ads.nativeEvery)
        assertEquals("", c.adUnits.banner)
    }

    @Test fun showNativeOffMeansNoNativeAds() {
        val c = AppConfigParser.parse("""{"app_config": {"ads": {"show_native": false, "native_every": 12}}}""")!!
        assertEquals(0, c.ads.nativeEvery)
    }

    @Test fun forceUpdateKinds() {
        val fu = ForceUpdate(minVersionCode = 3, latestVersionCode = 5)
        assertEquals(ForceUpdate.Kind.Mandatory, fu.kindFor(2))
        assertEquals(ForceUpdate.Kind.Optional, fu.kindFor(3))
        assertEquals(ForceUpdate.Kind.Optional, fu.kindFor(4))
        assertEquals(ForceUpdate.Kind.None, fu.kindFor(5))
        assertEquals(ForceUpdate.Kind.Mandatory, fu.copy(isMandatory = true).kindFor(4))
        assertEquals(ForceUpdate.Kind.None, ForceUpdate().kindFor(1))
    }

    @Test fun playStoreProtection() {
        val on = PlayStoreProtection(isActive = true)
        assertTrue(on.blocks(debugBuild = false, installer = null))
        assertTrue(on.blocks(debugBuild = false, installer = "com.whatsapp"))
        assertFalse(on.blocks(debugBuild = false, installer = "com.android.vending"))
        assertFalse(on.blocks(debugBuild = true, installer = null))
        assertFalse(PlayStoreProtection().blocks(debugBuild = false, installer = null))
    }

    @Test fun adUnitPicking() {
        assertEquals("built", AdUnits.pick("ca-app-pub-1/2", "built", testAds = true)) // debug / test builds keep test IDs
        assertEquals("ca-app-pub-1/2", AdUnits.pick("ca-app-pub-1/2", "built", testAds = false))
        assertEquals("built", AdUnits.pick("ca-app-pub-1~2", "built", testAds = false)) // an app ID is not an ad unit
        assertEquals("built", AdUnits.pick("", "built", testAds = false))
    }

    /** The file published to the dazzcam-config repo must parse. */
    @Test fun publishedSampleParses() {
        val f = File(System.getProperty("repoRoot") ?: ".", "docs/remote-config/config.json")
        if (!f.exists()) return
        assertNotNull(AppConfigParser.parse(f.readText()))
    }
}
