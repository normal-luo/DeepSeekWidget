package com.overwater.deepseekwidget.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class SnapshotTest {
    @Test
    fun fullRoundTrip() {
        val snapshot = WidgetSnapshot(
            configured = true,
            balance = BigDecimal("12.3400"),
            currency = "CNY",
            granted = BigDecimal("2.50"),
            toppedUp = BigDecimal("9.84"),
            tokenEstimation = 123456789L,
            balanceSource = BalanceSource.OFFICIAL,
            todayTokens = 350L,
            todayCost = BigDecimal("0.12"),
            monthTokens = 1525L,
            monthCost = BigDecimal("1.70"),
            email = "user@example.com",
            daily = listOf(DailyUsage("2026-12-18", 350L, BigDecimal("0.12"))),
            monthDaily = listOf(
                DailyUsage("2026-12-01", 10L, BigDecimal("0.01")),
                DailyUsage("2026-12-18", 350L, BigDecimal("0.12")),
            ),
            models = listOf(ModelUsage("deepseek-chat", 525L, BigDecimal("0.46"), 3L)),
            updatedAt = 1766062800000L,
            lastAttemptAt = 1766062860000L,
            errorKind = RefreshErrorKind.PLATFORM_NETWORK,
            errorMessage = "offline",
            needsRelogin = true,
        )
        val restored = WidgetSnapshot.fromJson(snapshot.toJson())
        assertEquals(snapshot, restored)
        assertEquals(2, org.json.JSONObject(snapshot.toJson()).optInt("v"))
        assertEquals("CNY", restored.currency)
        assertEquals(BalanceSource.OFFICIAL, restored.balanceSource)
        assertEquals(RefreshErrorKind.PLATFORM_NETWORK, restored.errorKind)
        assertEquals(BigDecimal("12.3400"), restored.balance)
    }

    @Test
    fun invalidOrEmptyJsonFallsBackToDefault() {
        assertEquals(WidgetSnapshot(), WidgetSnapshot.fromJson(null))
        assertEquals(WidgetSnapshot(), WidgetSnapshot.fromJson(""))
        assertEquals(WidgetSnapshot(), WidgetSnapshot.fromJson("   "))
        assertEquals(WidgetSnapshot(), WidgetSnapshot.fromJson("not-json"))
        assertEquals(WidgetSnapshot(), WidgetSnapshot.fromJson("{}"))
    }

    @Test
    fun missingOptionalFieldsUseDefaults() {
        val restored = WidgetSnapshot.fromJson("""{"configured":true,"currency":"","errorKind":"BOGUS","balanceSource":"BOGUS"}""")
        assertTrue(restored.configured)
        assertEquals("CNY", restored.currency)
        assertEquals(RefreshErrorKind.NONE, restored.errorKind)
        assertEquals(BalanceSource.NONE, restored.balanceSource)
        assertFalse(restored.hasAnyData)
        assertTrue(restored.daily.isEmpty())
        assertTrue(restored.monthDaily.isEmpty())
        assertTrue(restored.models.isEmpty())
    }

    @Test
    fun derivedFlags() {
        val empty = WidgetSnapshot()
        assertFalse(empty.hasAnyData)
        assertFalse(empty.usageAvailable)

        val balanceOnly = WidgetSnapshot(balance = BigDecimal("1.00"), configured = true)
        assertTrue(balanceOnly.hasAnyData)
        assertFalse(balanceOnly.usageAvailable)

        val usage = WidgetSnapshot(
            todayTokens = 1L, monthTokens = 2L, todayCost = BigDecimal.ZERO, monthCost = BigDecimal.ZERO,
        )
        assertTrue(usage.hasAnyData)
        assertTrue(usage.usageAvailable)

        assertFalse(WidgetSnapshot(todayTokens = 1L, monthTokens = 2L, todayCost = BigDecimal.ZERO).usageAvailable)
    }

    @Test
    fun clearedDataKeepsIdentityButDropsEverythingElse() {
        val snapshot = WidgetSnapshot(
            configured = true,
            balance = BigDecimal("5.00"),
            email = "user@example.com",
            currency = "USD",
            todayTokens = 10L,
            monthDaily = listOf(DailyUsage("2026-12-18", 10L, BigDecimal.ZERO)),
            needsRelogin = true,
            errorKind = RefreshErrorKind.PLATFORM_AUTH,
            errorMessage = "expired",
        )
        val cleared = snapshot.clearedData()
        assertTrue(cleared.configured)
        assertEquals("user@example.com", cleared.email)
        assertEquals("USD", cleared.currency)
        assertFalse(cleared.hasAnyData)
        assertFalse(cleared.needsRelogin)
        assertEquals(RefreshErrorKind.NONE, cleared.errorKind)
        assertEquals(BalanceSource.NONE, cleared.balanceSource)
        assertEquals(0L, cleared.updatedAt)
        assertTrue(cleared.daily.isEmpty() && cleared.models.isEmpty())
        assertTrue(cleared.monthDaily.isEmpty())
    }

    @Test
    fun serializedJsonDoesNotContainCredentialFields() {
        val json = WidgetSnapshot(configured = true, email = "a@b.com").toJson()
        val root = org.json.JSONObject(json)
        assertFalse(root.has("platformToken"))
        assertFalse(root.has("userToken"))
        assertFalse(root.has("apiKey"))
        assertFalse(root.has("token"))
    }
}
