package com.vintagelab.camera.monetize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharePointsTest {
    private val cfg = AdConfig(pointsPerShare = 10, shareDailyLimit = 1, pointsUnlockCost = 10)
    private val empty = SharePoints.Wallet()

    @Test fun oneRewardedSharePerDay() {
        val a = SharePoints.award(empty, cfg, today = 100)
        assertEquals(10, a.points)
        assertEquals(0, SharePoints.sharesLeft(a, cfg, 100))
        assertEquals(a, SharePoints.award(a, cfg, 100)) // second share the same day earns nothing
        val b = SharePoints.award(a, cfg, 101)
        assertEquals(20, b.points)
        assertEquals(1, b.sharesToday)
    }

    @Test fun limitCountsPerDay() {
        val c = cfg.copy(shareDailyLimit = 2)
        var w = empty
        repeat(5) { w = SharePoints.award(w, c, 7) }
        assertEquals(20, w.points)
    }

    @Test fun spendingNeedsTheFullCost() {
        assertFalse(SharePoints.canSpend(empty.copy(points = 9), cfg))
        assertTrue(SharePoints.canSpend(empty.copy(points = 10), cfg))
    }

    @Test fun killSwitchStopsEarningAndSpending() {
        val off = cfg.copy(shareRewardsEnabled = false)
        assertEquals(empty, SharePoints.award(empty, off, 1))
        assertFalse(SharePoints.canSpend(empty.copy(points = 50), off))
    }

    @Test fun remoteConfigReadsTheShareKeys() {
        val c = com.vintagelab.camera.config.AppConfigParser.parse(
            """{"app_config": {"features": {"share_rewards_enabled": false, "points_per_share": 5, "share_daily_limit": 2, "points_unlock_cost": 15, "points_unlock_hours": 48}}}""",
        )!!.ads
        assertFalse(c.shareRewardsEnabled)
        assertEquals(5, c.pointsPerShare)
        assertEquals(2, c.shareDailyLimit)
        assertEquals(15, c.pointsUnlockCost)
        assertEquals(48, c.pointsUnlockHours)
    }
}
