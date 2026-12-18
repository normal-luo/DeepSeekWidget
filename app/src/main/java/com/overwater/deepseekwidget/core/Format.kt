package com.overwater.deepseekwidget.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

const val REFRESHING_WINDOW_MS = 120_000L

fun currencySymbol(currency: String): String = when (currency.trim().uppercase()) {
    "CNY", "RMB" -> "¥"
    "USD" -> "$"
    "EUR" -> "€"
    "JPY" -> "¥"
    "GBP" -> "£"
    else -> if (currency.isBlank()) "¥" else currency.trim() + " "
}

/**
 * Money is shown with two decimals, except tiny non-zero balances where four
 * decimals are used so a real positive balance is never displayed as zero.
 */
fun formatMoney(amount: BigDecimal, currency: String): String {
    val negative = amount.signum() < 0
    val absolute = amount.abs()
    val rounded = if (absolute.signum() != 0 && absolute < BigDecimal("0.01")) {
        absolute.setScale(4, RoundingMode.HALF_UP)
    } else {
        absolute.setScale(2, RoundingMode.HALF_UP)
    }
    val text = rounded.stripTrailingZeros().let {
        if (it.scale() < 2) it.setScale(2, RoundingMode.UNNECESSARY).toPlainString() else it.toPlainString()
    }
    return (if (negative) "-" else "") + currencySymbol(currency) + text
}

/** Compact token count: 1234 -> 1,234; 12345 -> 1.2万; 1.2e8 -> 1.2亿. */
fun formatTokens(value: Long): String {
    val n = abs(value)
    val sign = if (value < 0) "-" else ""
    if (n < 10_000) {
        val digits = n.toString()
        val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
        return sign + grouped
    }
    if (n < 100_000_000) {
        return sign + trimUnit(BigDecimal(n).divide(BigDecimal(10_000), 1, RoundingMode.HALF_UP)) + "万"
    }
    return sign + trimUnit(BigDecimal(n).divide(BigDecimal(100_000_000), 1, RoundingMode.HALF_UP)) + "亿"
}

private fun trimUnit(value: BigDecimal): String {
    val stripped = value.stripTrailingZeros()
    return if (stripped.scale() <= 0) stripped.toBigInteger().toString() else stripped.toPlainString()
}

fun formatDateTime(timestampMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    if (timestampMs <= 0L) return "—"
    return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(zone).format(Instant.ofEpochMilli(timestampMs))
}

fun formatShortTime(timestampMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    if (timestampMs <= 0L) return "—"
    return DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(Instant.ofEpochMilli(timestampMs))
}

/**
 * Footer text for the widget and home card. A "refreshing" marker older than
 * [REFRESHING_WINDOW_MS] is ignored, so a killed process cannot leave it stuck.
 */
fun formatRelativeTime(
    updatedAt: Long,
    now: Long,
    refreshingSince: Long = 0L,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    if (refreshingSince > 0L && now >= refreshingSince && now - refreshingSince <= REFRESHING_WINDOW_MS) {
        return "正在刷新…"
    }
    if (updatedAt <= 0L) return "尚未更新"
    val elapsed = now - updatedAt
    if (elapsed < 0L) return "刚刚更新"
    if (elapsed < 60_000L) return "刚刚更新"
    if (elapsed < 3_600_000L) return (elapsed / 60_000L).toString() + " 分钟前更新"
    val then = Instant.ofEpochMilli(updatedAt).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        then.toLocalDate() == today -> DateTimeFormatter.ofPattern("HH:mm").format(then) + " 更新"
        then.toLocalDate() == today.minusDays(1) -> "昨天 " + DateTimeFormatter.ofPattern("HH:mm").format(then)
        then.year == today.year -> DateTimeFormatter.ofPattern("MM-dd HH:mm").format(then) + " 更新"
        else -> DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(then) + " 更新"
    }
}

fun formatMonthDay(date: String): String {
    val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
    return DateTimeFormatter.ofPattern("MM/dd").format(parsed)
}
