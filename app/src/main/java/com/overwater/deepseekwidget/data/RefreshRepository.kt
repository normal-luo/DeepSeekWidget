package com.overwater.deepseekwidget.data

import android.content.Context
import com.overwater.deepseekwidget.core.ApiErrorType
import com.overwater.deepseekwidget.core.ApiException
import com.overwater.deepseekwidget.core.BalanceSource
import com.overwater.deepseekwidget.core.OfficialBalanceResponse
import com.overwater.deepseekwidget.core.PlatformUser
import com.overwater.deepseekwidget.core.RefreshErrorKind
import com.overwater.deepseekwidget.core.WidgetSnapshot
import com.overwater.deepseekwidget.core.aggregateUsage
import com.overwater.deepseekwidget.core.buildUsageWindow
import com.overwater.deepseekwidget.core.chooseWallet
import com.overwater.deepseekwidget.core.cleanManualToken
import com.overwater.deepseekwidget.widget.WidgetUpdate

/**
 * Single place that turns credentials + network responses into a snapshot,
 * saves it and refreshes all widgets. Credentials never go into WorkManager
 * input data or the snapshot file.
 */
class RefreshRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val credentials = CredentialStore(appContext)
    private val snapshots = SnapshotStore(appContext)
    private val settings = SettingsStore(appContext)
    private val client = PlatformClient()

    @Synchronized
    fun refreshBlocking(): WidgetSnapshot {
        val start = System.currentTimeMillis()
        settings.refreshingSince = start
        var result: WidgetSnapshot
        try {
            result = doRefresh(start)
        } catch (e: Exception) {
            val old = snapshots.load()
            val hasCredentials = credentials.hasAny()
            result = if (!hasCredentials) {
                WidgetSnapshot()
            } else {
                old.copy(
                    configured = true,
                    lastAttemptAt = start,
                    errorKind = if (old.errorKind == RefreshErrorKind.NONE) RefreshErrorKind.PLATFORM_API else old.errorKind,
                    errorMessage = old.errorMessage.ifBlank { "刷新失败，请稍后重试" },
                )
            }
        }
        try {
            if (credentials.hasAny()) snapshots.save(result) else snapshots.clear()
        } finally {
            settings.refreshingSince = 0L
            runCatching { WidgetUpdate.updateAll(appContext) }
        }
        return result
    }

    private fun doRefresh(start: Long): WidgetSnapshot {
        val old = snapshots.load()
        val userToken = credentials.getPlatformToken()
        val apiKey = credentials.getApiKey()
        if (userToken == null && apiKey == null) return WidgetSnapshot()

        var next = old.copy(configured = true, lastAttemptAt = start)

        if (userToken == null) {
            // API Key only: platform data cannot be fetched.
            next = next.copy(
                todayTokens = null,
                todayCost = null,
                monthTokens = null,
                monthCost = null,
                daily = emptyList(),
                monthDaily = emptyList(),
                models = emptyList(),
                email = "",
                tokenEstimation = null,
                needsRelogin = false,
            )
            if (next.balanceSource == BalanceSource.PLATFORM) {
                next = next.copy(balance = null, granted = null, toppedUp = null, balanceSource = BalanceSource.NONE)
            }
        }

        var usageOk = false
        var balanceOk = false
        var platformError: ApiException? = null
        var apiKeyError: ApiException? = null

        if (userToken != null) {
            if (old.needsRelogin) {
                // Do not hammer the platform with a token we already know is expired.
                next = next.copy(needsRelogin = true)
            } else {
                try {
                    val user = client.fetchCurrentUser(userToken)
                    val currency = user.currency.ifBlank { "CNY" }
                    val summary = client.fetchSummary(userToken, currency)
                    val window = buildUsageWindow(System.currentTimeMillis())
                    val amount = client.fetchUsageAmount(userToken, window)
                    val cost = client.fetchUsageCost(userToken, window)
                    val usage = aggregateUsage(amount, cost, currency, window)
                    var updated = next.copy(
                        configured = true,
                        email = user.email,
                        currency = currency,
                        todayTokens = usage.todayTokens,
                        todayCost = usage.todayCost,
                        monthTokens = usage.monthTokens,
                        monthCost = usage.monthCost,
                        daily = usage.daily,
                        monthDaily = usage.monthDaily,
                        models = usage.models,
                        tokenEstimation = summary.tokenEstimation,
                    )
                    if (apiKey == null) {
                        updated = updated.copy(
                            balance = summary.balance,
                            granted = summary.granted,
                            toppedUp = summary.toppedUp,
                            balanceSource = if (summary.balance != null) BalanceSource.PLATFORM else BalanceSource.NONE,
                        )
                    }
                    next = updated
                    usageOk = true
                } catch (e: ApiException) {
                    platformError = e
                    if (e.type == ApiErrorType.AUTH) next = next.copy(needsRelogin = true)
                } catch (e: Exception) {
                    platformError = ApiException(ApiErrorType.API, "获取平台数据失败：${e.message ?: "未知错误"}")
                }
            }
        }

        if (apiKey != null) {
            try {
                val official = client.fetchOfficialBalance(apiKey)
                if (!official.isAvailable) throw ApiException(ApiErrorType.API, "DeepSeek 账户当前不可用")
                val wallet = chooseWallet(official.wallets, next.currency)
                    ?: throw ApiException(ApiErrorType.API, "余额接口未返回钱包信息")
                next = next.copy(
                    currency = wallet.currency.ifBlank { next.currency },
                    balance = wallet.total,
                    granted = wallet.granted,
                    toppedUp = wallet.toppedUp,
                    balanceSource = BalanceSource.OFFICIAL,
                )
                balanceOk = true
            } catch (e: ApiException) {
                apiKeyError = e
            } catch (e: Exception) {
                apiKeyError = ApiException(ApiErrorType.API, "获取余额失败：${e.message ?: "未知错误"}")
            }
        }

        val updatedAt = if (usageOk || balanceOk) start else next.updatedAt
        val platformAuthPending = next.needsRelogin && userToken != null
        val errorKind: RefreshErrorKind
        val errorMessage: String
        when {
            platformAuthPending -> {
                errorKind = RefreshErrorKind.PLATFORM_AUTH
                errorMessage = "平台登录已过期，请重新登录"
            }
            platformError != null -> {
                errorKind = platformErrorKind(platformError)
                errorMessage = platformError.message
            }
            apiKeyError != null -> {
                errorKind = apiKeyErrorKind(apiKeyError)
                errorMessage = apiKeyError.message
            }
            else -> {
                errorKind = RefreshErrorKind.NONE
                errorMessage = ""
            }
        }
        return next.copy(
            configured = true,
            updatedAt = updatedAt,
            errorKind = errorKind,
            errorMessage = errorMessage,
        )
    }

    private fun platformErrorKind(error: ApiException): RefreshErrorKind = when (error.type) {
        ApiErrorType.AUTH, ApiErrorType.EMPTY_TOKEN -> RefreshErrorKind.PLATFORM_AUTH
        ApiErrorType.NETWORK -> RefreshErrorKind.PLATFORM_NETWORK
        else -> RefreshErrorKind.PLATFORM_API
    }

    private fun apiKeyErrorKind(error: ApiException): RefreshErrorKind = when (error.type) {
        ApiErrorType.AUTH, ApiErrorType.EMPTY_TOKEN -> RefreshErrorKind.API_KEY_AUTH
        ApiErrorType.NETWORK -> RefreshErrorKind.API_KEY_NETWORK
        else -> RefreshErrorKind.API_KEY_API
    }

    // ---- Credential management (all blocking, call from IO) ----

    /** Validates a platform userToken with a lightweight current-user call. */
    fun validatePlatformToken(token: String): PlatformUser {
        val cleaned = cleanManualToken(token)
        if (cleaned.isBlank()) throw ApiException(ApiErrorType.EMPTY_TOKEN, "Token 不能为空")
        return client.fetchCurrentUser(cleaned)
    }

    /** Validates an API Key against the official balance API. */
    fun validateApiKey(apiKey: String): OfficialBalanceResponse {
        val cleaned = cleanManualToken(apiKey)
        if (cleaned.isBlank()) throw ApiException(ApiErrorType.EMPTY_TOKEN, "API Key 不能为空")
        return client.fetchOfficialBalance(cleaned)
    }

    @Synchronized
    fun saveValidatedPlatformToken(token: String, user: PlatformUser) {
        val cleaned = cleanManualToken(token)
        val current = snapshots.load()
        val sameAccount = current.configured && current.email.isNotBlank() &&
            current.email.equals(user.email, ignoreCase = true)
        credentials.savePlatformToken(cleaned)
        val currency = user.currency.ifBlank { current.currency.ifBlank { "CNY" } }
        val next = if (sameAccount) {
            // Re-login for the same account: keep existing data visible until the refresh finishes.
            current.copy(
                configured = true,
                email = user.email,
                currency = currency,
                needsRelogin = false,
                errorKind = RefreshErrorKind.NONE,
                errorMessage = "",
            )
        } else {
            current.clearedData(configured = true, email = user.email, currency = currency)
        }
        snapshots.save(next)
        settings.refreshingSince = 0L
        RefreshScheduler.sync(appContext)
        runCatching { WidgetUpdate.updateAll(appContext) }
    }

    @Synchronized
    fun saveValidatedApiKey(apiKey: String, official: OfficialBalanceResponse) {
        val cleaned = cleanManualToken(apiKey)
        val current = snapshots.load()
        credentials.saveApiKey(cleaned)
        val wallet = chooseWallet(official.wallets, current.currency)
        val currency = wallet?.currency?.ifBlank { null } ?: current.currency.ifBlank { "CNY" }
        // An API Key can belong to a different account: drop old fetched data.
        val next = current.clearedData(configured = true, currency = currency)
        snapshots.save(next)
        settings.refreshingSince = 0L
        RefreshScheduler.sync(appContext)
        runCatching { WidgetUpdate.updateAll(appContext) }
    }

    @Synchronized
    fun removePlatformToken() {
        credentials.removePlatformToken()
        clearOneCredential()
    }

    @Synchronized
    fun removeApiKey() {
        credentials.removeApiKey()
        clearOneCredential()
    }

    private fun clearOneCredential() {
        if (credentials.hasAny()) {
            snapshots.save(snapshots.load().clearedData(configured = true))
        } else {
            snapshots.clear()
            settings.refreshingSince = 0L
            RefreshScheduler.cancelAll(appContext)
        }
        RefreshScheduler.sync(appContext)
        runCatching { WidgetUpdate.updateAll(appContext) }
    }

    @Synchronized
    fun logout() {
        credentials.clearAll()
        snapshots.clear()
        settings.refreshingSince = 0L
        RefreshScheduler.cancelAll(appContext)
        runCatching { WidgetUpdate.updateAll(appContext) }
    }

    companion object {
        @Volatile
        private var instance: RefreshRepository? = null

        fun get(context: Context): RefreshRepository {
            val app = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: RefreshRepository(app).also { instance = it }
            }
        }
    }
}
