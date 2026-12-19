package com.overwater.deepseekwidget.core

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/**
 * Non-sensitive widget snapshot. Credentials never enter this object or the
 * file it is serialized to. All monetary values are kept as strings on disk
 * so BigDecimal precision survives a round trip.
 */
data class WidgetSnapshot(
    val configured: Boolean = false,
    val balance: BigDecimal? = null,
    val currency: String = "CNY",
    val granted: BigDecimal? = null,
    val toppedUp: BigDecimal? = null,
    val tokenEstimation: Long? = null,
    val balanceSource: BalanceSource = BalanceSource.NONE,
    val todayTokens: Long? = null,
    val todayCost: BigDecimal? = null,
    val monthTokens: Long? = null,
    val monthCost: BigDecimal? = null,
    val email: String = "",
    val daily: List<DailyUsage> = emptyList(),
    val monthDaily: List<DailyUsage> = emptyList(),
    val models: List<ModelUsage> = emptyList(),
    val updatedAt: Long = 0L,
    val lastAttemptAt: Long = 0L,
    val errorKind: RefreshErrorKind = RefreshErrorKind.NONE,
    val errorMessage: String = "",
    val needsRelogin: Boolean = false,
) {
    val hasAnyData: Boolean
        get() = balance != null || todayTokens != null || monthTokens != null

    val usageAvailable: Boolean
        get() = todayTokens != null && monthTokens != null && todayCost != null && monthCost != null

    /** Keeps account identity but forgets every fetched data point. */
    fun clearedData(
        configured: Boolean = this.configured,
        email: String = this.email,
        currency: String = this.currency,
    ): WidgetSnapshot = WidgetSnapshot(configured = configured, email = email, currency = currency)

    fun toJson(): String {
        val root = JSONObject()
        root.put("v", 2)
        root.put("configured", configured)
        putNullable(root, "balance", balance?.toPlainString())
        root.put("currency", currency)
        putNullable(root, "granted", granted?.toPlainString())
        putNullable(root, "toppedUp", toppedUp?.toPlainString())
        putNullable(root, "tokenEstimation", tokenEstimation)
        root.put("balanceSource", balanceSource.name)
        putNullable(root, "todayTokens", todayTokens)
        putNullable(root, "todayCost", todayCost?.toPlainString())
        putNullable(root, "monthTokens", monthTokens)
        putNullable(root, "monthCost", monthCost?.toPlainString())
        root.put("email", email)

        val dailyArray = JSONArray()
        daily.forEach { day ->
            val item = JSONObject()
            item.put("date", day.date)
            item.put("tokens", day.tokens)
            item.put("cost", day.cost.toPlainString())
            dailyArray.put(item)
        }
        root.put("daily", dailyArray)

        val monthDailyArray = JSONArray()
        monthDaily.forEach { day ->
            val item = JSONObject()
            item.put("date", day.date)
            item.put("tokens", day.tokens)
            item.put("cost", day.cost.toPlainString())
            monthDailyArray.put(item)
        }
        root.put("monthDaily", monthDailyArray)

        val modelsArray = JSONArray()
        models.forEach { model ->
            val item = JSONObject()
            item.put("model", model.model)
            item.put("tokens", model.tokens)
            item.put("cost", model.cost.toPlainString())
            item.put("requests", model.requests)
            modelsArray.put(item)
        }
        root.put("models", modelsArray)
        root.put("updatedAt", updatedAt)
        root.put("lastAttemptAt", lastAttemptAt)
        root.put("errorKind", errorKind.name)
        root.put("errorMessage", errorMessage)
        root.put("needsRelogin", needsRelogin)
        return root.toString()
    }

    companion object {
        private fun putNullable(obj: JSONObject, key: String, value: Any?) {
            if (value == null) obj.put(key, JSONObject.NULL) else obj.put(key, value)
        }

        private fun optDecimal(obj: JSONObject, key: String): BigDecimal? {
            if (!obj.has(key) || obj.isNull(key)) return null
            val raw = obj.opt(key)
            return jsonDecimalOrNull(raw)
        }

        private fun optLong(obj: JSONObject, key: String): Long? {
            if (!obj.has(key) || obj.isNull(key)) return null
            return jsonLongOrNull(obj, key)
        }

        fun fromJson(raw: String?): WidgetSnapshot {
            if (raw.isNullOrBlank()) return WidgetSnapshot()
            return try {
                val root = JSONObject(raw)
                val dailyArray = root.optJSONArray("daily") ?: JSONArray()
                val daily = ArrayList<DailyUsage>()
                for (i in 0 until dailyArray.length()) {
                    val item = dailyArray.optJSONObject(i) ?: continue
                    daily.add(
                        DailyUsage(
                            date = item.optString("date", ""),
                            tokens = jsonLongOrNull(item, "tokens") ?: 0L,
                            cost = optDecimal(item, "cost") ?: BigDecimal.ZERO,
                        )
                    )
                }
                val monthDailyArray = root.optJSONArray("monthDaily") ?: JSONArray()
                val monthDaily = ArrayList<DailyUsage>()
                for (i in 0 until monthDailyArray.length()) {
                    val item = monthDailyArray.optJSONObject(i) ?: continue
                    monthDaily.add(
                        DailyUsage(
                            date = item.optString("date", ""),
                            tokens = jsonLongOrNull(item, "tokens") ?: 0L,
                            cost = optDecimal(item, "cost") ?: BigDecimal.ZERO,
                        )
                    )
                }
                val modelsArray = root.optJSONArray("models") ?: JSONArray()
                val models = ArrayList<ModelUsage>()
                for (i in 0 until modelsArray.length()) {
                    val item = modelsArray.optJSONObject(i) ?: continue
                    models.add(
                        ModelUsage(
                            model = item.optString("model", ""),
                            tokens = jsonLongOrNull(item, "tokens") ?: 0L,
                            cost = optDecimal(item, "cost") ?: BigDecimal.ZERO,
                            requests = jsonLongOrNull(item, "requests") ?: 0L,
                        )
                    )
                }
                WidgetSnapshot(
                    configured = root.optBoolean("configured", false),
                    balance = optDecimal(root, "balance"),
                    currency = root.optString("currency", "CNY").ifBlank { "CNY" },
                    granted = optDecimal(root, "granted"),
                    toppedUp = optDecimal(root, "toppedUp"),
                    tokenEstimation = optLong(root, "tokenEstimation"),
                    balanceSource = BalanceSource.fromName(root.optString("balanceSource", "NONE")),
                    todayTokens = optLong(root, "todayTokens"),
                    todayCost = optDecimal(root, "todayCost"),
                    monthTokens = optLong(root, "monthTokens"),
                    monthCost = optDecimal(root, "monthCost"),
                    email = root.optString("email", ""),
                    daily = daily,
                    monthDaily = monthDaily,
                    models = models,
                    updatedAt = root.optLong("updatedAt", 0L),
                    lastAttemptAt = root.optLong("lastAttemptAt", 0L),
                    errorKind = runCatching { RefreshErrorKind.valueOf(root.optString("errorKind", "NONE")) }
                        .getOrDefault(RefreshErrorKind.NONE),
                    errorMessage = root.optString("errorMessage", ""),
                    needsRelogin = root.optBoolean("needsRelogin", false),
                )
            } catch (_: Exception) {
                WidgetSnapshot()
            }
        }
    }
}
