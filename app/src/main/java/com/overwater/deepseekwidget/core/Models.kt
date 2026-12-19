package com.overwater.deepseekwidget.core

import java.math.BigDecimal

enum class BalanceSource {
    OFFICIAL, PLATFORM, NONE;

    companion object {
        fun fromName(value: String?): BalanceSource =
            entries.firstOrNull { it.name.equals(value, true) } ?: NONE
    }
}

enum class RefreshErrorKind {
    NONE, PLATFORM_AUTH, PLATFORM_NETWORK, PLATFORM_API,
    API_KEY_AUTH, API_KEY_NETWORK, API_KEY_API
}

enum class ApiErrorType {
    EMPTY_TOKEN, NETWORK, AUTH, HTTP, API, DECODING
}

/** Thrown by clients for every network / protocol failure. Never carries credentials. */
class ApiException(
    val type: ApiErrorType,
    override val message: String,
    val httpCode: Int? = null,
    val apiCode: Long? = null,
) : Exception(message)

data class PlatformUser(
    val email: String,
    val currency: String,
)

data class WalletBalance(
    val currency: String,
    val total: BigDecimal,
    val granted: BigDecimal,
    val toppedUp: BigDecimal,
    val tokenEstimation: Long? = null,
    val isAvailable: Boolean = true,
)

data class OfficialBalanceResponse(
    val isAvailable: Boolean,
    val wallets: List<WalletBalance>,
)

data class PlatformSummary(
    val currency: String,
    val balance: BigDecimal?,
    val granted: BigDecimal,
    val toppedUp: BigDecimal,
    val tokenEstimation: Long?,
    val totalCost: BigDecimal?,
)

data class DailyUsage(
    val date: String,
    val tokens: Long,
    val cost: BigDecimal,
)

data class ModelUsage(
    val model: String,
    val tokens: Long,
    val cost: BigDecimal,
    val requests: Long,
)

data class UsageSummary(
    val todayTokens: Long,
    val monthTokens: Long,
    val todayCost: BigDecimal,
    val monthCost: BigDecimal,
    val daily: List<DailyUsage>,
    val models: List<ModelUsage>,
    val monthDaily: List<DailyUsage> = emptyList(),
)
