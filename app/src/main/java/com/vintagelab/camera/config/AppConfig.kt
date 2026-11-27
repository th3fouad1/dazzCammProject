package com.vintagelab.camera.config

import com.vintagelab.camera.monetize.AdConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Everything the remote JSON (dazzcam-config repo, `config.json`) can change. Missing keys keep these defaults,
 * so an old app reading a newer file, or a file with a typo in one key, still runs.
 */
data class AppConfig(
    val ads: AdConfig = AdConfig(),
    val adUnits: AdUnits = AdUnits(),
    val forceUpdate: ForceUpdate = ForceUpdate(),
    val playStore: PlayStoreProtection = PlayStoreProtection(),
    val legal: Legal = Legal(),
)

/** Ad unit IDs that replace the built-in ones in release builds. Blank = keep the built-in ID. */
data class AdUnits(
    val banner: String = "",
    val interstitial: String = "",
    val rewarded: String = "",
    val native: String = "",
    val appOpen: String = "",
) {
    companion object {
        /** An AdMob ad unit ID (`ca-app-pub-…/…`), not an app ID (`~`). */
        fun valid(id: String) = id.startsWith("ca-app-pub-") && '/' in id && '~' !in id

        /** The remote ID when it is usable and the build serves live ads; the built-in one otherwise. */
        fun pick(remote: String, builtIn: String, testAds: Boolean) = if (!testAds && valid(remote)) remote else builtIn
    }
}

data class ForceUpdate(
    /** Builds below this must update: the app is blocked. */
    val minVersionCode: Int = 0,
    /** Builds below this are offered the update. */
    val latestVersionCode: Int = 0,
    /** Offer for builds below [latestVersionCode] cannot be dismissed either. */
    val isMandatory: Boolean = false,
    val title: String = "",
    val message: String = "",
    val updateUrl: String = "",
    val positiveButton: String = "",
    val negativeButton: String = "",
) {
    enum class Kind { None, Optional, Mandatory }

    fun kindFor(versionCode: Int): Kind = when {
        versionCode < minVersionCode -> Kind.Mandatory
        versionCode < latestVersionCode -> if (isMandatory) Kind.Mandatory else Kind.Optional
        else -> Kind.None
    }
}

data class PlayStoreProtection(
    val isActive: Boolean = false,
    val title: String = "",
    val message: String = "",
    val buttonText: String = "",
    val playStoreUrl: String = "",
) {
    /** Debug builds and installs from Play are never blocked; anything else is when the switch is on. */
    fun blocks(debugBuild: Boolean, installer: String?): Boolean = isActive && !debugBuild && installer != PLAY_STORE_INSTALLER

    companion object { const val PLAY_STORE_INSTALLER = "com.android.vending" }
}

data class Legal(
    val privacyPolicyUrl: String = "",
    val contactEmail: String = "",
    /** Replaces the built-in share text when set (write the store link into it). */
    val shareMessage: String = "",
)

object AppConfigParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = false }

    /** The parsed file, or null when it is not JSON or has no `app_config` object (then the caller keeps the last good one). */
    fun parse(text: String): AppConfig? {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val app = root["app_config"] as? JsonObject ?: return null
        val d = AdConfig()
        val ads = app.obj("ads")
        val features = app.obj("features")
        val fu = app.obj("force_update")
        val ps = app.obj("play_store_protection")
        val legal = app.obj("legal")
        val showNative = ads.bool("show_native", true)
        return AppConfig(
            ads = AdConfig(
                adsEnabled = ads.bool("show_ads", d.adsEnabled),
                showBanner = ads.bool("show_banner", d.showBanner),
                showInterstitial = ads.bool("show_interstitial", d.showInterstitial),
                interstitialInterval = ads.int("interstitial_click_interval", d.interstitialInterval).coerceAtLeast(1),
                interstitialMinSeconds = ads.int("interstitial_min_seconds", d.interstitialMinSeconds).coerceAtLeast(0),
                interstitialGraceSessions = ads.int("interstitial_grace_sessions", d.interstitialGraceSessions).coerceAtLeast(0),
                nativeEvery = if (showNative) ads.int("native_every", d.nativeEvery).coerceAtLeast(0) else 0,
                appOpenEnabled = ads.bool("show_app_open", d.appOpenEnabled),
                appOpenMinBackgroundSeconds = ads.int("app_open_min_background_seconds", d.appOpenMinBackgroundSeconds).coerceAtLeast(0),
                appOpenMinIntervalSeconds = ads.int("app_open_min_interval_seconds", d.appOpenMinIntervalSeconds).coerceAtLeast(0),
                rewardUnlockHours = ads.int("reward_unlock_hours", d.rewardUnlockHours).coerceIn(1, 24 * 7),
                rewardFallbackGrant = ads.bool("reward_fallback_grant", d.rewardFallbackGrant),
                shareRewardsEnabled = features.bool("share_rewards_enabled", d.shareRewardsEnabled),
                pointsPerShare = features.int("points_per_share", d.pointsPerShare).coerceIn(0, 1000),
                shareDailyLimit = features.int("share_daily_limit", d.shareDailyLimit).coerceIn(0, 10),
                pointsUnlockCost = features.int("points_unlock_cost", d.pointsUnlockCost).coerceIn(1, 10_000),
                pointsUnlockHours = features.int("points_unlock_hours", d.pointsUnlockHours).coerceIn(1, 24 * 7),
                showProBanner = features.bool("show_pro_banner", d.showProBanner),
                allFree = features.bool("all_free", d.allFree),
            ),
            adUnits = AdUnits(
                banner = ads.str("banner_id"),
                interstitial = ads.str("interstitial_id"),
                rewarded = ads.str("rewarded_id"),
                native = ads.str("native_id"),
                appOpen = ads.str("app_open_id"),
            ),
            forceUpdate = ForceUpdate(
                minVersionCode = fu.int("min_version_code", 0),
                latestVersionCode = fu.int("latest_version_code", 0),
                isMandatory = fu.bool("is_mandatory", false),
                title = fu.str("title"),
                message = fu.str("message"),
                updateUrl = fu.str("update_url"),
                positiveButton = fu.str("positive_button"),
                negativeButton = fu.str("negative_button"),
            ),
            playStore = PlayStoreProtection(
                isActive = ps.bool("is_active", false),
                title = ps.str("title"),
                message = ps.str("message"),
                buttonText = ps.str("button_text"),
                playStoreUrl = ps.str("play_store_url"),
            ),
            legal = Legal(
                privacyPolicyUrl = legal.str("privacy_policy_url"),
                contactEmail = legal.str("contact_email"),
                shareMessage = legal.str("share_message"),
            ),
        )
    }

    private fun JsonObject.obj(key: String): JsonObject = this[key] as? JsonObject ?: JsonObject(emptyMap())
    private fun JsonObject.prim(key: String): JsonPrimitive? = this[key] as? JsonPrimitive
    private fun JsonObject.bool(key: String, def: Boolean) = prim(key)?.booleanOrNull ?: def
    private fun JsonObject.int(key: String, def: Int) = prim(key)?.intOrNull ?: def
    private fun JsonObject.str(key: String) = prim(key)?.takeIf { it.isString }?.contentOrNull?.trim().orEmpty()
}
