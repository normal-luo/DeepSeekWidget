package com.overwater.deepseekwidget.core

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.max

data class UsageWindow(
    val startSec: Long,
    val endSec: Long,
    val tzOffsetSeconds: Int,
    val monthStartSec: Long,
    val monthEndSec: Long,
    val todayStartSec: Long,
    val todayEndSec: Long,
    val todayKey: String,
    val last7Keys: List<String>,
    val monthKeys: List<String>,
)

/**
 * One query window covers both the current calendar month and the last seven
 * days (Asia/Shanghai by default). The platform buckets are daily; days are
 * labeled using a fixed tz offset (the platform UI does the same).
 */
fun buildUsageWindow(nowMillis: Long, zone: ZoneId = ZoneId.of("Asia/Shanghai"), days: Int = 7): UsageWindow {
    val instant = Instant.ofEpochMilli(nowMillis)
    val today = instant.atZone(zone).toLocalDate()
    val monthStartDate = today.withDayOfMonth(1)
    val nextMonthStart = monthStartDate.plusMonths(1)
    val requestedDays = max(1, days)
    val sevenStart = today.minusDays((requestedDays - 1).toLong())
    val startDate = if (sevenStart.isBefore(monthStartDate)) sevenStart else monthStartDate
    fun startOfDay(date: LocalDate): Long = date.atStartOfDay(zone).toEpochSecond()
    val offset = zone.rules.getOffset(instant).totalSeconds
    val keys = (0 until requestedDays).map { today.minusDays((requestedDays - 1 - it).toLong()).toString() }
    val monthKeys = ArrayList<String>()
    var cursor = monthStartDate
    while (!cursor.isAfter(today)) {
        monthKeys.add(cursor.toString())
        cursor = cursor.plusDays(1)
    }
    return UsageWindow(
        startSec = startOfDay(startDate),
        endSec = startOfDay(nextMonthStart),
        tzOffsetSeconds = offset,
        monthStartSec = startOfDay(monthStartDate),
        monthEndSec = startOfDay(nextMonthStart),
        todayStartSec = startOfDay(today),
        todayEndSec = startOfDay(today.plusDays(1)),
        todayKey = today.toString(),
        last7Keys = keys,
        monthKeys = monthKeys,
    )
}

private data class ParsedBucket(
    val timeSec: Long,
    val tokens: Long,
    val requests: Long,
    val cost: BigDecimal?,
)

private data class ParsedSeries(
    val model: String,
    val buckets: List<ParsedBucket>,
)

private data class SeriesGroup(
    val currency: String,
    val series: List<ParsedSeries>,
)

private fun normalizeEpochSeconds(time: Long): Long = if (time > 100_000_000_000L) time / 1000L else time

private fun dayKey(epochSec: Long, tzOffsetSeconds: Int): String =
    LocalDate.ofEpochDay(
        Math.floorDiv(epochSec + tzOffsetSeconds.toLong(), 86400L)
    ).toString()

private fun readGroups(bizData: JSONObject, fallbackCurrency: String): List<SeriesGroup> {
    val groups = ArrayList<SeriesGroup>()
    val data = bizData.optJSONArray("data")
    if (data != null) {
        for (i in 0 until data.length()) {
            val group = data.optJSONObject(i) ?: continue
            groups.add(readGroup(group, group.optString("currency", fallbackCurrency).ifBlank { fallbackCurrency }))
        }
    } else {
        val topSeries = bizData.optJSONArray("series")
        if (topSeries != null) groups.add(readGroup(bizData, fallbackCurrency))
    }
    return groups
}

private fun readGroup(obj: JSONObject, currency: String): SeriesGroup =
    SeriesGroup(currency, readSeries(obj.optJSONArray("series")))

private fun readSeries(array: JSONArray?): List<ParsedSeries> {
    if (array == null) return emptyList()
    val result = ArrayList<ParsedSeries>()
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val model = item.optString("model", "").trim().ifBlank { "未知模型" }
        val bucketsArray = item.optJSONArray("buckets") ?: continue
        val buckets = ArrayList<ParsedBucket>()
        for (j in 0 until bucketsArray.length()) {
            val bucket = bucketsArray.optJSONObject(j) ?: continue
            val time = jsonLongOrNull(bucket, "time") ?: continue
            val usage = bucket.optJSONObject("usage")
            var tokens = 0L
            var requests = 0L
            if (usage != null) {
                tokens = listOf("RESPONSE_TOKEN", "PROMPT_CACHE_HIT_TOKEN", "PROMPT_CACHE_MISS_TOKEN")
                    .sumOf { jsonLongOrNull(usage, it) ?: 0L }
                requests = jsonLongOrNull(usage, "REQUEST") ?: 0L
            }
            val cost = when {
                bucket.has("cost") && !bucket.isNull("cost") -> jsonDecimalOrNull(bucket.opt("cost"))
                usage != null && usage.has("COST") -> jsonDecimalOrNull(usage.opt("COST"))
                else -> null
            }
            buckets.add(ParsedBucket(normalizeEpochSeconds(time), tokens, requests, cost))
        }
        result.add(ParsedSeries(model, buckets))
    }
    return result
}

private fun chooseGroup(groups: List<SeriesGroup>, preferredCurrency: String): SeriesGroup? =
    groups.firstOrNull { it.currency.equals(preferredCurrency, true) } ?: groups.firstOrNull()

/**
 * Aggregates amount + cost responses into today / calendar-month / last-7-days
 * numbers and per-model month rows. Total tokens intentionally excludes
 * PROMPT_TOKEN (which overlaps cache hit + cache miss tokens).
 */
fun aggregateUsage(
    amountBizData: JSONObject,
    costBizData: JSONObject,
    accountCurrency: String,
    window: UsageWindow,
): UsageSummary {
    val amountGroups = readGroups(amountBizData, accountCurrency)
    val costGroups = readGroups(costBizData, accountCurrency)
    val amountGroup = chooseGroup(amountGroups, accountCurrency)
    val costGroup = chooseGroup(costGroups, accountCurrency)

    val dailyTokens = HashMap<String, Long>()
    val dailyCost = HashMap<String, BigDecimal>()
    val monthModelTokens = HashMap<String, Long>()
    val monthModelCost = HashMap<String, BigDecimal>()
    val monthModelRequests = HashMap<String, Long>()
    var todayTokens = 0L
    var todayCost = BigDecimal.ZERO
    var monthTokens = 0L
    var monthCost = BigDecimal.ZERO

    amountGroup?.series?.forEach { series ->
        series.buckets.forEach { bucket ->
            if (bucket.timeSec < window.startSec || bucket.timeSec >= window.endSec) return@forEach
            val key = dayKey(bucket.timeSec, window.tzOffsetSeconds)
            dailyTokens[key] = (dailyTokens[key] ?: 0L) + bucket.tokens
            if (bucket.timeSec >= window.todayStartSec && bucket.timeSec < window.todayEndSec) {
                todayTokens += bucket.tokens
            }
            if (bucket.timeSec >= window.monthStartSec && bucket.timeSec < window.monthEndSec) {
                monthTokens += bucket.tokens
                monthModelTokens[series.model] = (monthModelTokens[series.model] ?: 0L) + bucket.tokens
                monthModelRequests[series.model] = (monthModelRequests[series.model] ?: 0L) + bucket.requests
            }
        }
    }

    costGroup?.series?.forEach { series ->
        series.buckets.forEach { bucket ->
            if (bucket.timeSec < window.startSec || bucket.timeSec >= window.endSec) return@forEach
            val cost = bucket.cost ?: BigDecimal.ZERO
            val key = dayKey(bucket.timeSec, window.tzOffsetSeconds)
            dailyCost[key] = (dailyCost[key] ?: BigDecimal.ZERO) + cost
            if (bucket.timeSec >= window.todayStartSec && bucket.timeSec < window.todayEndSec) {
                todayCost += cost
            }
            if (bucket.timeSec >= window.monthStartSec && bucket.timeSec < window.monthEndSec) {
                monthCost += cost
                monthModelCost[series.model] = (monthModelCost[series.model] ?: BigDecimal.ZERO) + cost
            }
        }
    }

    val daily = window.last7Keys.map { key ->
        DailyUsage(key, dailyTokens[key] ?: 0L, dailyCost[key] ?: BigDecimal.ZERO)
    }
    val monthDaily = window.monthKeys.map { key ->
        DailyUsage(key, dailyTokens[key] ?: 0L, dailyCost[key] ?: BigDecimal.ZERO)
    }
    val models = monthModelTokens.keys.map { model ->
        ModelUsage(
            model = model,
            tokens = monthModelTokens[model] ?: 0L,
            cost = monthModelCost[model] ?: BigDecimal.ZERO,
            requests = monthModelRequests[model] ?: 0L,
        )
    }.sortedWith(compareByDescending<ModelUsage> { it.tokens }.thenBy { it.model })

    return UsageSummary(todayTokens, monthTokens, todayCost, monthCost, daily, models, monthDaily)
}
