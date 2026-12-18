package com.overwater.deepseekwidget.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.ZoneId
import java.time.ZonedDateTime

class FormatTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun ms(iso: String): Long = ZonedDateTime.parse(iso).toInstant().toEpochMilli()

    @Test
    fun currencySymbols() {
        assertEquals("¥", currencySymbol("CNY"))
        assertEquals("¥", currencySymbol("rmb"))
        assertEquals("$", currencySymbol("USD"))
        assertEquals("€", currencySymbol("EUR"))
        assertEquals("¥", currencySymbol("JPY"))
        assertEquals("£", currencySymbol("GBP"))
        assertEquals("¥", currencySymbol(""))
        assertEquals("HKD ", currencySymbol("HKD"))
    }

    @Test
    fun moneyFormatting() {
        assertEquals("¥12.30", formatMoney(BigDecimal("12.3"), "CNY"))
        assertEquals("¥0.00", formatMoney(BigDecimal.ZERO, "CNY"))
        assertEquals("¥0.0012", formatMoney(BigDecimal("0.0012"), "CNY"))
        assertEquals("¥12.35", formatMoney(BigDecimal("12.345"), "CNY"))
        assertEquals("-¥12.35", formatMoney(BigDecimal("-12.345"), "CNY"))
        assertEquals("$1000.00", formatMoney(BigDecimal("1000"), "USD"))
    }

    @Test
    fun tokenFormatting() {
        assertEquals("0", formatTokens(0))
        assertEquals("999", formatTokens(999))
        assertEquals("1,234", formatTokens(1234))
        assertEquals("1万", formatTokens(10000))
        assertEquals("1.2万", formatTokens(12345))
        assertEquals("10万", formatTokens(100000))
        assertEquals("1.2亿", formatTokens(123456789))
        assertEquals("-1,234", formatTokens(-1234))
        assertEquals("-1.2万", formatTokens(-12345))
    }

    @Test
    fun absoluteDateTime() {
        val t = ms("2026-12-18T21:05:00+08:00")
        assertEquals("2026-12-18 21:05", formatDateTime(t, zone))
        assertEquals("21:05", formatShortTime(t, zone))
        assertEquals("—", formatDateTime(0L, zone))
        assertEquals("—", formatShortTime(0L, zone))
    }

    @Test
    fun relativeTimeStates() {
        val now = ms("2026-12-18T21:00:00+08:00")
        assertEquals("正在刷新…", formatRelativeTime(now - 60_000L, now, refreshingSince = now - 10_000L, zone = zone))
        // A stuck refreshing marker older than two minutes is ignored.
        assertEquals("1 分钟前更新", formatRelativeTime(now - 60_000L, now, refreshingSince = now - 130_000L, zone = zone))
        assertEquals("尚未更新", formatRelativeTime(0L, now, zone = zone))
        assertEquals("刚刚更新", formatRelativeTime(now - 30_000L, now, zone = zone))
        assertEquals("5 分钟前更新", formatRelativeTime(now - 5 * 60_000L, now, zone = zone))
        assertEquals("19:00 更新", formatRelativeTime(ms("2026-12-18T19:00:00+08:00"), now, zone = zone))
        assertEquals("昨天 23:00", formatRelativeTime(ms("2026-12-17T23:00:00+08:00"), now, zone = zone))
        assertEquals("12-15 20:00 更新", formatRelativeTime(ms("2026-12-15T20:00:00+08:00"), now, zone = zone))
        assertEquals("2025-12-18 21:00 更新", formatRelativeTime(ms("2025-12-18T21:00:00+08:00"), now, zone = zone))
    }

    @Test
    fun monthDay() {
        assertEquals("12/18", formatMonthDay("2026-12-18"))
        assertEquals("bad-date", formatMonthDay("bad-date"))
    }
}
