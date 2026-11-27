package com.vintagelab.camera.monetize

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** SPEC 4: entitlements, remote config (GitHub JSON), ads and billing, owned by [com.vintagelab.camera.App]. */
class Monetize(context: Context, scope: CoroutineScope) {
    val entitlements = EntitlementStore(context, scope)
    val remote = com.vintagelab.camera.config.RemoteConfig(context, scope)

    init {
        remote.fetch() // cached config applies at once; the network refresh runs in the background
        scope.launch { remote.config.collect { entitlements.setAllFree(it.allFree) } }
    }

    val ads = AdsManager(context, scope, remote.config, entitlements.state) { remote.app.value.adUnits }
    val billing = BillingManager(context, entitlements)
    private var started = false

    /** First activity start, after the first frame: nothing here sits on the cold-start path. */
    fun start(activity: Activity) {
        if (started) return
        started = true
        billing.connect()
        ads.gatherConsent(activity)
    }
}
