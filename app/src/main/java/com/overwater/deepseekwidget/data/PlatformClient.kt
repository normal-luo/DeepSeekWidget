package com.overwater.deepseekwidget.data

import com.overwater.deepseekwidget.core.ApiErrorType
import com.overwater.deepseekwidget.core.ApiException
import com.overwater.deepseekwidget.core.OfficialBalanceResponse
import com.overwater.deepseekwidget.core.PlatformSummary
import com.overwater.deepseekwidget.core.PlatformUser
import com.overwater.deepseekwidget.core.UsageWindow
import com.overwater.deepseekwidget.core.chooseWallet
import com.overwater.deepseekwidget.core.parseOfficialBalance
import com.overwater.deepseekwidget.core.parsePlatformEnvelope
import com.overwater.deepseekwidget.core.parsePlatformSummary
import com.overwater.deepseekwidget.core.parsePlatformUser
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Blocking client for the two allowed hosts only:
 *  - platform.deepseek.com (private web APIs, userToken Bearer)
 *  - api.deepseek.com (public balance API, API Key Bearer)
 * Callers are responsible for running it off the main thread.
 */
class PlatformClient(
    private val http: OkHttpClient = defaultHttpClient(),
) {
    fun fetchCurrentUser(userToken: String): PlatformUser {
        val body = platformGet(userToken, "/auth-api/v0/users/current")
        return try {
            parsePlatformUser(parsePlatformEnvelope(body))
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(ApiErrorType.DECODING, "平台用户信息解析失败")
        }
    }

    fun fetchSummary(userToken: String, preferredCurrency: String?): PlatformSummary {
        val body = platformGet(userToken, "/api/v0/users/get_user_summary")
        return try {
            parsePlatformSummary(parsePlatformEnvelope(body), preferredCurrency)
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(ApiErrorType.DECODING, "余额摘要解析失败")
        }
    }

    fun fetchUsageAmount(userToken: String, window: UsageWindow): JSONObject {
        val path = "/api/v0/usage/by_api_key/amount?start=${window.startSec}&end=${window.endSec}" +
            "&tz=${window.tzOffsetSeconds}&bucket=86400"
        val body = platformGet(userToken, path)
        return try {
            parsePlatformEnvelope(body)
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(ApiErrorType.DECODING, "用量数据解析失败")
        }
    }

    fun fetchUsageCost(userToken: String, window: UsageWindow): JSONObject {
        val path = "/api/v0/usage/by_api_key/cost?start=${window.startSec}&end=${window.endSec}" +
            "&tz=${window.tzOffsetSeconds}&bucket=86400"
        val body = platformGet(userToken, path)
        return try {
            parsePlatformEnvelope(body)
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(ApiErrorType.DECODING, "消费数据解析失败")
        }
    }

    fun fetchOfficialBalance(apiKey: String): OfficialBalanceResponse {
        if (apiKey.isBlank()) throw ApiException(ApiErrorType.EMPTY_TOKEN, "API Key 为空")
        val request = Request.Builder()
            .url("$OFFICIAL_BASE/user/balance")
            .get()
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .header("User-Agent", "DeepSeekWidget/1.0 (Android)")
            .build()
        val (code, body) = execute(request, "无法连接 DeepSeek，请检查网络")
        if (code == 401 || code == 403) {
            throw ApiException(ApiErrorType.AUTH, "API Key 无效或已过期", code)
        }
        if (code !in 200..299) {
            throw ApiException(ApiErrorType.HTTP, "余额请求失败（HTTP $code）", code)
        }
        return try {
            parseOfficialBalance(body)
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(ApiErrorType.DECODING, "余额数据解析失败")
        }
    }

    private fun platformGet(userToken: String, pathAndQuery: String): String {
        if (userToken.isBlank()) throw ApiException(ApiErrorType.EMPTY_TOKEN, "登录信息为空，请重新登录")
        val request = Request.Builder()
            .url("$PLATFORM_BASE$pathAndQuery")
            .get()
            .header("Authorization", "Bearer $userToken")
            .header("Accept", "application/json, text/plain, */*")
            .header("User-Agent", MOBILE_UA)
            .header("Referer", "https://platform.deepseek.com/usage")
            .header("Origin", "https://platform.deepseek.com")
            .build()
        val (code, body) = execute(request, "无法连接 DeepSeek 平台，请检查网络")
        if (code == 401 || code == 403 || bodyHasExpiredCode(body)) {
            throw ApiException(ApiErrorType.AUTH, "平台登录已过期，请重新登录", code, 40002L)
        }
        if (code !in 200..299) {
            throw ApiException(ApiErrorType.HTTP, "平台请求失败（HTTP $code）", code)
        }
        return body
    }

    /** Checks top-level code and data.biz_code for 40002/40003 without trusting the HTTP status. */
    private fun bodyHasExpiredCode(body: String): Boolean {
        return try {
            val root = JSONObject(body)
            val top = root.optLong("code", -1L)
            val data = root.optJSONObject("data")
            val biz = data?.optLong("biz_code", -1L) ?: -1L
            top in EXPIRED_CODES || biz in EXPIRED_CODES
        } catch (_: Exception) {
            false
        }
    }

    private fun execute(request: Request, networkMessage: String): Pair<Int, String> {
        return try {
            http.newCall(request).execute().use { response: Response ->
                response.code to (response.body?.string().orEmpty())
            }
        } catch (_: IOException) {
            throw ApiException(ApiErrorType.NETWORK, networkMessage)
        } catch (e: ApiException) {
            throw e
        } catch (_: Exception) {
            throw ApiException(ApiErrorType.NETWORK, networkMessage)
        }
    }

    companion object {
        private const val PLATFORM_BASE = "https://platform.deepseek.com"
        private const val OFFICIAL_BASE = "https://api.deepseek.com"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private val EXPIRED_CODES = setOf(40002L, 40003L)

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
