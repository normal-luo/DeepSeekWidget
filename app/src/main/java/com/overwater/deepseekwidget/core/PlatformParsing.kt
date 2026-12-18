package com.overwater.deepseekwidget.core

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

private fun apiMessage(code: Long, msg: String): String {
    if (code == 40002L || code == 40003L) return "平台登录已过期，请重新登录"
    val suffix = msg.trim()
    return if (suffix.isEmpty()) "平台接口错误（$code）" else "平台接口错误（$code）：$suffix"
}

/**
 * Unwraps the platform response envelope. It validates both the outer code and
 * data.biz_code, and maps 40002/40003 and HTTP 401/403 to an auth failure.
 */
fun parsePlatformEnvelope(body: String, httpCode: Int = 200): JSONObject {
    val root: JSONObject = try {
        JSONObject(body)
    } catch (_: Exception) {
        if (httpCode == 401 || httpCode == 403) {
            throw ApiException(ApiErrorType.AUTH, "平台登录已过期，请重新登录", httpCode = httpCode)
        }
        throw ApiException(ApiErrorType.DECODING, "平台响应解析失败", httpCode = httpCode)
    }
    val outerCode = jsonLongOrNull(root, "code")
    val data = root.optJSONObject("data")
    val bizCode = jsonLongOrNull(data, "biz_code")
    val effectiveCode = outerCode?.takeIf { it != 0L } ?: bizCode?.takeIf { it != 0L }
    if (httpCode == 401 || httpCode == 403 || effectiveCode == 40002L || effectiveCode == 40003L) {
        throw ApiException(
            ApiErrorType.AUTH, "平台登录已过期，请重新登录",
            httpCode = httpCode, apiCode = effectiveCode,
        )
    }
    if (outerCode != null && outerCode != 0L) {
        throw ApiException(
            ApiErrorType.API, apiMessage(outerCode, root.optString("msg")),
            httpCode = httpCode, apiCode = outerCode,
        )
    }
    if (httpCode !in 200..299) {
        throw ApiException(ApiErrorType.HTTP, "平台请求失败（HTTP $httpCode）", httpCode = httpCode)
    }
    if (data == null) throw ApiException(ApiErrorType.API, "平台响应缺少数据", httpCode = httpCode)
    if (bizCode != null && bizCode != 0L) {
        throw ApiException(
            ApiErrorType.API, apiMessage(bizCode, data.optString("biz_msg")),
            httpCode = httpCode, apiCode = bizCode,
        )
    }
    return data.optJSONObject("biz_data")
        ?: throw ApiException(ApiErrorType.API, "平台数据为空", httpCode = httpCode, apiCode = bizCode)
}

fun parsePlatformUser(bizData: JSONObject): PlatformUser = PlatformUser(
    email = bizData.optString("email", "").trim(),
    currency = bizData.optString("currency", "CNY").trim().ifBlank { "CNY" },
)

fun parsePlatformSummary(bizData: JSONObject, preferredCurrency: String? = null): PlatformSummary {
    val normalWallets = bizData.optObjectList("normal_wallets")
    val bonusWallets = bizData.optObjectList("bonus_wallets")
    val totalCosts = bizData.optObjectList("total_costs")

    val preferred = preferredCurrency?.takeIf { it.isNotBlank() }
    val baseCurrency = preferred
        ?: normalWallets.firstOrNull()?.optString("currency")?.takeIf { it.isNotBlank() }
        ?: "CNY"
    val wallet = normalWallets.firstOrNull { it.optString("currency").equals(baseCurrency, true) }
        ?: normalWallets.firstOrNull()
    val currency = wallet?.optString("currency")?.takeIf { it.isNotBlank() } ?: baseCurrency
    val total = jsonDecimalOrNull(wallet, "balance")

    val bonusMatching = bonusWallets.filter {
        val c = it.optString("currency")
        c.isBlank() || c.equals(currency, true)
    }
    val rawGranted = bonusMatching.fold(BigDecimal.ZERO) { acc, w -> acc + (jsonDecimalOrNull(w, "balance") ?: BigDecimal.ZERO) }
    val granted = if (total != null) rawGranted.min(total).max(BigDecimal.ZERO) else rawGranted.max(BigDecimal.ZERO)
    val toppedUp = if (total != null) (total - granted).max(BigDecimal.ZERO) else BigDecimal.ZERO
    val tokenEstimation = wallet?.let { w ->
        jsonLongOrNull(w, "token_estimation") ?: jsonDecimalOrNull(w, "token_estimation")
            ?.setScale(0, RoundingMode.DOWN)?.toLong()
    }
    val totalCost = totalCosts.firstOrNull { it.optString("currency").equals(currency, true) }
        ?.let { jsonDecimalOrNull(it, "amount") }
        ?: totalCosts.firstOrNull()?.let { jsonDecimalOrNull(it, "amount") }

    return PlatformSummary(currency, total, granted, toppedUp, tokenEstimation, totalCost)
}

fun parseOfficialBalance(body: String): OfficialBalanceResponse {
    val root: JSONObject = try {
        JSONObject(body)
    } catch (_: Exception) {
        throw ApiException(ApiErrorType.DECODING, "余额响应解析失败")
    }
    val infos = root.optJSONArray("balance_infos") ?: JSONArray()
    val wallets = ArrayList<WalletBalance>()
    for (i in 0 until infos.length()) {
        val info = infos.optJSONObject(i) ?: continue
        val total = jsonDecimalOrNull(info, "total_balance") ?: continue
        val granted = jsonDecimalOrNull(info, "granted_balance") ?: BigDecimal.ZERO
        val toppedUp = jsonDecimalOrNull(info, "topped_up_balance") ?: (total - granted).max(BigDecimal.ZERO)
        wallets.add(
            WalletBalance(
                currency = info.optString("currency", "CNY").trim().ifBlank { "CNY" },
                total = total,
                granted = granted,
                toppedUp = toppedUp,
                tokenEstimation = null,
                isAvailable = root.optBoolean("is_available", true),
            )
        )
    }
    return OfficialBalanceResponse(root.optBoolean("is_available", true), wallets)
}

fun chooseWallet(wallets: List<WalletBalance>, preferredCurrency: String?): WalletBalance? {
    val preferred = preferredCurrency?.takeIf { it.isNotBlank() }
    return wallets.firstOrNull { preferred != null && it.currency.equals(preferred, true) }
        ?: wallets.firstOrNull()
}
