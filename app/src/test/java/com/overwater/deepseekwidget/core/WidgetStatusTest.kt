package com.overwater.deepseekwidget.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class WidgetStatusTest {
    private val now = 1_800_000_000_000L
    private val threshold = BigDecimal("10")
    private val fresh = now - 60_000L

    private fun snapshot(
        balance: BigDecimal? = BigDecimal("100"),
        updatedAt: Long = fresh,
        errorKind: RefreshErrorKind = RefreshErrorKind.NONE,
        needsRelogin: Boolean = false,
        todayTokens: Long? = 100L,
    ) = WidgetSnapshot(
        configured = true,
        balance = balance,
        currency = "CNY",
        todayTokens = todayTokens,
        monthTokens = todayTokens,
        todayCost = if (todayTokens != null) BigDecimal("0.10") else null,
        monthCost = if (todayTokens != null) BigDecimal("0.50") else null,
        updatedAt = updatedAt,
        errorKind = errorKind,
        needsRelogin = needsRelogin,
    )

    @Test
    fun notConfiguredWithoutCredentials() {
        val info = computeWidgetStatus(snapshot(), hasCredentials = false, nowMillis = now, refreshMinutes = 15, lowBalanceThreshold = threshold)
        assertEquals(WidgetStatus.NOT_CONFIGURED, info.status)
        assertEquals("未配置", info.badgeText)
        assertEquals(BadgeStyle.NEUTRAL, info.badgeStyle)
        assertEquals(MascotMood.HAPPY, info.mascotMood)
        assertFalse(info.showRefresh)
    }

    @Test
    fun notConfiguredWhenNoCredentialDataOrConfig() {
        val info = computeWidgetStatus(
            WidgetSnapshot(), hasCredentials = true, nowMillis = now, refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.NOT_CONFIGURED, info.status)
    }

    @Test
    fun needsReloginHasHighestPriorityAfterNotConfigured() {
        val snap = snapshot(errorKind = RefreshErrorKind.PLATFORM_AUTH, needsRelogin = true)
        val info = computeWidgetStatus(snap, hasCredentials = true, nowMillis = now, refreshMinutes = 15, lowBalanceThreshold = threshold)
        assertEquals(WidgetStatus.NEEDS_RELOGIN, info.status)
        assertEquals("需重新登录", info.badgeText)
        assertEquals(BadgeStyle.DANGER, info.badgeStyle)
        assertEquals(MascotMood.DIZZY, info.mascotMood)
        assertTrue(info.showRefresh)
    }

    @Test
    fun platformAuthErrorKindAloneTriggersRelogin() {
        val info = computeWidgetStatus(
            snapshot(errorKind = RefreshErrorKind.PLATFORM_AUTH), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.NEEDS_RELOGIN, info.status)
    }

    @Test
    fun errorWithoutDataIsErrorNotStale() {
        val snap = WidgetSnapshot(configured = true, errorKind = RefreshErrorKind.PLATFORM_NETWORK)
        val info = computeWidgetStatus(snap, hasCredentials = true, nowMillis = now, refreshMinutes = 15, lowBalanceThreshold = threshold)
        assertEquals(WidgetStatus.ERROR, info.status)
        assertEquals("获取失败", info.badgeText)
        assertEquals(BadgeStyle.DANGER, info.badgeStyle)
        assertEquals(MascotMood.SLEEPY, info.mascotMood)
    }

    @Test
    fun noDataAndNoErrorIsLoading() {
        val info = computeWidgetStatus(
            WidgetSnapshot(configured = true), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.LOADING, info.status)
        assertEquals("加载中", info.badgeText)
        assertEquals(BadgeStyle.NEUTRAL, info.badgeStyle)
    }

    @Test
    fun errorWithCachedDataIsStaleAndKeepsData() {
        val snap = snapshot(errorKind = RefreshErrorKind.API_KEY_NETWORK)
        val info = computeWidgetStatus(snap, hasCredentials = true, nowMillis = now, refreshMinutes = 15, lowBalanceThreshold = threshold)
        assertEquals(WidgetStatus.STALE, info.status)
        assertEquals("获取失败", info.badgeText)
        assertEquals(BadgeStyle.DANGER, info.badgeStyle)
        assertEquals(MascotMood.SLEEPY, info.mascotMood)
        assertEquals(BigDecimal("100"), snap.balance)
    }

    @Test
    fun apiKeyAuthErrorUsesSpecificBadgeLabel() {
        val info = computeWidgetStatus(
            snapshot(errorKind = RefreshErrorKind.API_KEY_AUTH), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.STALE, info.status)
        assertEquals("API Key 无效", info.badgeText)
        assertEquals(BadgeStyle.DANGER, info.badgeStyle)
    }

    @Test
    fun staleAfterThreshold() {
        assertEquals(45 * 60_000L, staleAfterMs(15))
        assertEquals(90 * 60_000L, staleAfterMs(30))
        assertEquals(180 * 60_000L, staleAfterMs(60))
        assertEquals(45 * 60_000L, staleAfterMs(5))

        val stale = computeWidgetStatus(
            snapshot(updatedAt = now - 46 * 60_000L), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.STALE, stale.status)
        assertEquals("数据过期", stale.badgeText)
        assertEquals(BadgeStyle.STALE, stale.badgeStyle)
        assertEquals(MascotMood.SLEEPY, stale.mascotMood)

        val stillFreshForLongerInterval = computeWidgetStatus(
            snapshot(updatedAt = now - 60 * 60_000L), hasCredentials = true, nowMillis = now,
            refreshMinutes = 30, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.NORMAL, stillFreshForLongerInterval.status)

        val zeroTimestamp = computeWidgetStatus(
            snapshot(updatedAt = 0L), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.STALE, zeroTimestamp.status)
    }

    @Test
    fun lowBalanceWhenBelowThreshold() {
        val info = computeWidgetStatus(
            snapshot(balance = BigDecimal("5.00")), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.LOW_BALANCE, info.status)
        assertEquals("余额偏低", info.badgeText)
        assertEquals(BadgeStyle.WARN, info.badgeStyle)
        assertEquals(MascotMood.HAPPY, info.mascotMood)
    }

    @Test
    fun lowBalanceBoundaryAndDisabledThreshold() {
        val atThreshold = computeWidgetStatus(
            snapshot(balance = BigDecimal("10.00")), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.NORMAL, atThreshold.status)

        val disabled = computeWidgetStatus(
            snapshot(balance = BigDecimal("0.00")), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = BigDecimal.ZERO,
        )
        assertEquals(WidgetStatus.NORMAL, disabled.status)
    }

    @Test
    fun normalHasNoBadge() {
        val info = computeWidgetStatus(snapshot(), hasCredentials = true, nowMillis = now, refreshMinutes = 15, lowBalanceThreshold = threshold)
        assertEquals(WidgetStatus.NORMAL, info.status)
        assertEquals("", info.badgeText)
        assertEquals(BadgeStyle.NONE, info.badgeStyle)
        assertEquals(MascotMood.HAPPY, info.mascotMood)
        assertTrue(info.showRefresh)
    }

    @Test
    fun missingBalanceWithUsageDataIsNormal() {
        val info = computeWidgetStatus(
            snapshot(balance = null), hasCredentials = true, nowMillis = now,
            refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.NORMAL, info.status)
    }

    @Test
    fun staleCheckRunsBeforeLowBalance() {
        val info = computeWidgetStatus(
            snapshot(balance = BigDecimal("1.00"), updatedAt = now - 2 * 60 * 60_000L), hasCredentials = true,
            nowMillis = now, refreshMinutes = 15, lowBalanceThreshold = threshold,
        )
        assertEquals(WidgetStatus.STALE, info.status)
    }
}
