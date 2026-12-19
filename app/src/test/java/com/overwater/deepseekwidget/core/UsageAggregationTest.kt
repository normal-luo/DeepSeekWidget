package com.overwater.deepseekwidget.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.time.ZoneId

class UsageAggregationTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun sec(iso: String): Long = OffsetDateTime.parse(iso).toEpochSecond()
    private fun ms(iso: String): Long = OffsetDateTime.parse(iso).toInstant().toEpochMilli()

    private fun usageJson(vararg pairs: Pair<String, Any>): JSONObject {
        val obj = JSONObject()
        pairs.forEach { (key, value) -> obj.put(key, value) }
        return obj
    }

    private fun bucket(iso: String, usage: JSONObject? = null, cost: String? = null): JSONObject {
        val obj = JSONObject().put("time", sec(iso))
        if (usage != null) obj.put("usage", usage)
        if (cost != null) obj.put("cost", cost)
        return obj
    }

    private fun series(model: String, vararg buckets: JSONObject): JSONObject =
        JSONObject().put("model", model).put("buckets", JSONArray().apply { buckets.forEach { put(it) } })

    private fun groups(vararg entries: Pair<String, JSONArray>): JSONObject =
        JSONObject().put("data", JSONArray().apply {
            entries.forEach { (currency, series) ->
                put(JSONObject().put("currency", currency).put("series", series))
            }
        })

    @Test
    fun windowCoversMonthAndLastSevenDays() {
        val window = buildUsageWindow(ms("2026-12-18T21:00:00+08:00"), zone)
        assertEquals(sec("2026-12-01T00:00:00+08:00"), window.startSec)
        assertEquals(sec("2026-12-01T00:00:00+08:00"), window.monthStartSec)
        assertEquals(sec("2027-01-01T00:00:00+08:00"), window.monthEndSec)
        assertEquals(sec("2027-01-01T00:00:00+08:00"), window.endSec)
        assertEquals(sec("2026-12-18T00:00:00+08:00"), window.todayStartSec)
        assertEquals(sec("2026-12-19T00:00:00+08:00"), window.todayEndSec)
        assertEquals("2026-12-18", window.todayKey)
        assertEquals(listOf("2026-12-12", "2026-12-13", "2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18"), window.last7Keys)
        assertEquals((1..18).map { "2026-12-%02d".format(it) }, window.monthKeys)
        assertEquals(28800, window.tzOffsetSeconds)
    }

    @Test
    fun windowStartsAtSevenDaysAgoEarlyInMonth() {
        val window = buildUsageWindow(ms("2026-12-03T10:00:00+08:00"), zone)
        assertEquals("2026-11-27", window.last7Keys.first())
        assertEquals("2026-12-03", window.last7Keys.last())
        assertEquals(sec("2026-11-27T00:00:00+08:00"), window.startSec)
        assertEquals(sec("2026-12-01T00:00:00+08:00"), window.monthStartSec)
        assertEquals(sec("2027-01-01T00:00:00+08:00"), window.endSec)
    }

    @Test
    fun aggregatesTodayMonthWeekAndModels() {
        val window = buildUsageWindow(ms("2026-12-18T21:00:00+08:00"), zone)

        val todayUsage = usageJson(
            "RESPONSE_TOKEN" to 100L,
            "PROMPT_CACHE_HIT_TOKEN" to 200L,
            "PROMPT_CACHE_MISS_TOKEN" to 50L,
            "PROMPT_TOKEN" to 300L,
            "REQUEST" to 2L,
        )
        val dec15Usage = usageJson(
            "RESPONSE_TOKEN" to 100L,
            "PROMPT_CACHE_HIT_TOKEN" to 50L,
            "PROMPT_CACHE_MISS_TOKEN" to 25L,
            "PROMPT_TOKEN" to 200L,
            "REQUEST" to 1L,
        )
        val monthOnlyUsage = usageJson("RESPONSE_TOKEN" to 1000L, "REQUEST" to 1L)
        val outOfWindowUsage = usageJson("RESPONSE_TOKEN" to 999L, "REQUEST" to 9L)

        val amount = groups(
            "CNY" to JSONArray()
                .put(
                    series(
                        "deepseek-chat",
                        bucket("2026-12-18T10:00:00+08:00", todayUsage),
                        bucket("2026-12-15T09:00:00+08:00", dec15Usage),
                        bucket("2026-12-01T08:00:00+08:00", usageJson("RESPONSE_TOKEN" to 10L, "REQUEST" to 1L)),
                        bucket("2026-11-30T09:00:00+08:00", outOfWindowUsage),
                        bucket("2027-01-01T00:00:00+08:00", outOfWindowUsage),
                    ),
                )
                .put(series("deepseek-reasoner", bucket("2026-12-01T09:00:00+08:00", monthOnlyUsage)))
                .put(series("future-model", bucket("2027-02-01T00:00:00+08:00", outOfWindowUsage))),
            "USD" to JSONArray().put(series("deepseek-chat", bucket("2026-12-18T10:00:00+08:00", usageJson("RESPONSE_TOKEN" to 777L)))),
        )

        val cost = groups(
            "CNY" to JSONArray()
                .put(
                    series(
                        "deepseek-chat",
                        bucket("2026-12-18T10:00:00+08:00", cost = "0.12"),
                        bucket("2026-12-15T09:00:00+08:00", cost = "0.34"),
                        bucket("2026-12-01T08:00:00+08:00", cost = "0.01"),
                    ),
                )
                .put(series("deepseek-reasoner", bucket("2026-12-01T09:00:00+08:00", cost = "1.23")))
                .put(series("future-model", bucket("2027-02-01T00:00:00+08:00", cost = "99.00"))),
            "USD" to JSONArray().put(series("deepseek-chat", bucket("2026-12-18T10:00:00+08:00", cost = "9.99"))),
        )

        val summary = aggregateUsage(amount, cost, "CNY", window)
        assertEquals(350L, summary.todayTokens)
        assertEquals(1535L, summary.monthTokens)
        assertEquals(0, BigDecimal("0.12").compareTo(summary.todayCost))
        assertEquals(0, BigDecimal("1.70").compareTo(summary.monthCost))

        assertEquals(7, summary.daily.size)
        assertEquals(listOf("2026-12-12", "2026-12-13", "2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18"), summary.daily.map { it.date })
        val byDate = summary.daily.associateBy { it.date }
        assertEquals(0L, byDate.getValue("2026-12-12").tokens)
        assertEquals(175L, byDate.getValue("2026-12-15").tokens)
        assertEquals(350L, byDate.getValue("2026-12-18").tokens)
        assertEquals(0, BigDecimal("0.34").compareTo(byDate.getValue("2026-12-15").cost))
        assertEquals(0, BigDecimal("0.12").compareTo(byDate.getValue("2026-12-18").cost))
        assertEquals(0, BigDecimal.ZERO.compareTo(byDate.getValue("2026-12-12").cost))

        assertEquals(18, summary.monthDaily.size)
        assertEquals("2026-12-01", summary.monthDaily.first().date)
        assertEquals("2026-12-18", summary.monthDaily.last().date)
        val monthByDate = summary.monthDaily.associateBy { it.date }
        assertEquals(1010L, monthByDate.getValue("2026-12-01").tokens)
        assertEquals(0, BigDecimal("1.24").compareTo(monthByDate.getValue("2026-12-01").cost))
        assertEquals(175L, monthByDate.getValue("2026-12-15").tokens)
        assertEquals(350L, monthByDate.getValue("2026-12-18").tokens)
        assertEquals(0L, monthByDate.getValue("2026-12-12").tokens)
        assertEquals(0, BigDecimal.ZERO.compareTo(monthByDate.getValue("2026-12-12").cost))

        assertEquals(2, summary.models.size)
        assertEquals("deepseek-reasoner", summary.models[0].model)
        assertEquals(1000L, summary.models[0].tokens)
        assertEquals(0, BigDecimal("1.23").compareTo(summary.models[0].cost))
        assertEquals(1L, summary.models[0].requests)
        assertEquals("deepseek-chat", summary.models[1].model)
        assertEquals(535L, summary.models[1].tokens)
        assertEquals(0, BigDecimal("0.47").compareTo(summary.models[1].cost))
        assertEquals(4L, summary.models[1].requests)
    }

    @Test
    fun msTimestampsAreNormalized() {
        val window = buildUsageWindow(ms("2026-12-18T21:00:00+08:00"), zone)
        val t = sec("2026-12-16T10:00:00+08:00") * 1000L
        val amount = JSONObject().put(
            "data",
            JSONArray().put(
                JSONObject().put("currency", "CNY").put(
                    "series",
                    JSONArray().put(
                        JSONObject().put("model", "m").put(
                            "buckets",
                            JSONArray().put(
                                JSONObject().put("time", t).put(
                                    "usage",
                                    usageJson("RESPONSE_TOKEN" to 10L, "PROMPT_CACHE_HIT_TOKEN" to 5L),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val cost = JSONObject().put(
            "data",
            JSONArray().put(
                JSONObject().put("currency", "CNY").put(
                    "series",
                    JSONArray().put(
                        JSONObject().put("model", "m").put(
                            "buckets",
                            JSONArray().put(JSONObject().put("time", t).put("cost", "0.05")),
                        ),
                    ),
                ),
            ),
        )
        val summary = aggregateUsage(amount, cost, "CNY", window)
        assertEquals(0L, summary.todayTokens)
        assertEquals(15L, summary.monthTokens)
        assertEquals(15L, summary.daily.first { it.date == "2026-12-16" }.tokens)
        assertEquals(0, BigDecimal("0.05").compareTo(summary.daily.first { it.date == "2026-12-16" }.cost))
    }

    @Test
    fun earlyMonthWindowIncludesPreviousMonthOnlyInDaily() {
        val window = buildUsageWindow(ms("2026-12-03T10:00:00+08:00"), zone)
        val amount = groups(
            "CNY" to JSONArray().put(
                series(
                    "deepseek-chat",
                    bucket("2026-11-29T10:00:00+08:00", usageJson("RESPONSE_TOKEN" to 100L, "REQUEST" to 1L)),
                    bucket("2026-12-02T10:00:00+08:00", usageJson("RESPONSE_TOKEN" to 40L, "REQUEST" to 1L)),
                ),
            ),
        )
        val cost = groups(
            "CNY" to JSONArray().put(
                series(
                    "deepseek-chat",
                    bucket("2026-11-29T10:00:00+08:00", cost = "0.10"),
                    bucket("2026-12-02T10:00:00+08:00", cost = "0.04"),
                ),
            ),
        )
        val summary = aggregateUsage(amount, cost, "CNY", window)
        assertEquals(0L, summary.todayTokens)
        assertEquals(40L, summary.monthTokens)
        assertEquals(0, BigDecimal("0.04").compareTo(summary.monthCost))
        assertEquals(100L, summary.daily.first { it.date == "2026-11-29" }.tokens)
        assertEquals(40L, summary.daily.first { it.date == "2026-12-02" }.tokens)
        assertEquals(40L, summary.models.single().tokens)
        assertEquals((1..3).map { "2026-12-%02d".format(it) }, summary.monthDaily.map { it.date })
        assertEquals(0L, summary.monthDaily.first().tokens)
        assertEquals(40L, summary.monthDaily.first { it.date == "2026-12-02" }.tokens)
    }

    @Test
    fun topLevelSeriesWithoutCurrencyGroupsAreSupported() {
        val window = buildUsageWindow(ms("2026-12-18T21:00:00+08:00"), zone)
        val amount = JSONObject().put(
            "series",
            JSONArray().put(
                series(
                    "deepseek-chat",
                    JSONObject().put("time", sec("2026-12-18T10:00:00+08:00"))
                        .put("usage", usageJson("RESPONSE_TOKEN" to 7L, "REQUEST" to 1L)),
                ),
            ),
        )
        val cost = JSONObject().put(
            "series",
            JSONArray().put(
                series(
                    "deepseek-chat",
                    bucket("2026-12-18T10:00:00+08:00", cost = "0.02"),
                ),
            ),
        )
        val summary = aggregateUsage(amount, cost, "CNY", window)
        assertEquals(7L, summary.todayTokens)
        assertEquals(7L, summary.monthTokens)
        assertEquals(0, BigDecimal("0.02").compareTo(summary.todayCost))
        assertEquals(7L, summary.models.single().tokens)
        assertEquals(1L, summary.models.single().requests)
    }

    @Test
    fun emptyResponsesProduceZeroFilledWeek() {
        val window = buildUsageWindow(ms("2026-12-18T21:00:00+08:00"), zone)
        val summary = aggregateUsage(JSONObject(), JSONObject(), "CNY", window)
        assertEquals(0L, summary.todayTokens)
        assertEquals(0L, summary.monthTokens)
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.todayCost))
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.monthCost))
        assertEquals(7, summary.daily.size)
        assertTrue(summary.daily.all { it.tokens == 0L && it.cost.compareTo(BigDecimal.ZERO) == 0 })
        assertEquals(18, summary.monthDaily.size)
        assertTrue(summary.monthDaily.all { it.tokens == 0L && it.cost.compareTo(BigDecimal.ZERO) == 0 })
        assertTrue(summary.models.isEmpty())
    }
}
