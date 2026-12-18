package com.overwater.deepseekwidget.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class PlatformParsingTest {
    @Test
    fun successEnvelopeReturnsBizDataAndParsesUser() {
        val body = """{"code":0,"msg":"","data":{"biz_code":0,"biz_msg":"","biz_data":{"email":"user@example.com","currency":"CNY"}}}"""
        val biz = parsePlatformEnvelope(body)
        val user = parsePlatformUser(biz)
        assertEquals("user@example.com", user.email)
        assertEquals("CNY", user.currency)
    }

    @Test
    fun missingCurrencyDefaultsToCny() {
        assertEquals("CNY", parsePlatformUser(JSONObject().put("email", " a@b.com ")).currency)
        assertEquals("a@b.com", parsePlatformUser(JSONObject().put("email", " a@b.com ")).email)
    }

    @Test
    fun outerAuthCodesMeanRelogin() {
        for (code in listOf(40002, 40003)) {
            val ex = assertThrows(ApiException::class.java) {
                parsePlatformEnvelope("""{"code":$code,"msg":"expired","data":{}}""")
            }
            assertEquals(ApiErrorType.AUTH, ex.type)
            assertEquals("平台登录已过期，请重新登录", ex.message)
            assertEquals(code.toLong(), ex.apiCode)
        }
    }

    @Test
    fun innerBizAuthCodeMeansRelogin() {
        val ex = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":0,"data":{"biz_code":40003,"biz_msg":"expired"}}""")
        }
        assertEquals(ApiErrorType.AUTH, ex.type)
    }

    @Test
    fun httpAuthFailureMeansReloginEvenWithoutJson() {
        val ex = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("unauthorized", httpCode = 401)
        }
        assertEquals(ApiErrorType.AUTH, ex.type)
        assertEquals(401, ex.httpCode)
        val ex403 = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":0,"data":{"biz_code":0,"biz_data":{}}}""", httpCode = 403)
        }
        assertEquals(ApiErrorType.AUTH, ex403.type)
    }

    @Test
    fun apiErrorsCarryCodeAndMessage() {
        val ex = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":10001,"msg":"bad request","data":{}}""")
        }
        assertEquals(ApiErrorType.API, ex.type)
        assertEquals("平台接口错误（10001）：bad request", ex.message)
        assertEquals(10001L, ex.apiCode)

        val noMsg = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":10002,"msg":"  ","data":{}}""")
        }
        assertEquals("平台接口错误（10002）", noMsg.message)

        val biz = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":0,"data":{"biz_code":500,"biz_msg":"nope","biz_data":{}}}""")
        }
        assertEquals(ApiErrorType.API, biz.type)
        assertEquals("平台接口错误（500）：nope", biz.message)
        assertEquals(500L, biz.apiCode)
    }

    @Test
    fun badEnvelopeShapes() {
        val noData = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":0,"msg":""}""")
        }
        assertEquals("平台响应缺少数据", noData.message)

        val noBizData = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":0,"data":{"biz_code":0}}""")
        }
        assertEquals("平台数据为空", noBizData.message)

        val decoding = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("not json")
        }
        assertEquals(ApiErrorType.DECODING, decoding.type)
        assertEquals("平台响应解析失败", decoding.message)

        val http = assertThrows(ApiException::class.java) {
            parsePlatformEnvelope("""{"code":0,"data":{"biz_code":0,"biz_data":{}}}""", httpCode = 500)
        }
        assertEquals(ApiErrorType.HTTP, http.type)
        assertEquals("平台请求失败（HTTP 500）", http.message)
    }

    @Test
    fun summaryChoosesPreferredCurrencyAndComputesGrantedAndToppedUp() {
        val biz = JSONObject()
            .put(
                "normal_wallets",
                JSONArray()
                    .put(JSONObject().put("currency", "CNY").put("balance", "123.45").put("token_estimation", 1000000))
                    .put(JSONObject().put("currency", "USD").put("balance", "20.00")),
            )
            .put(
                "bonus_wallets",
                JSONArray()
                    .put(JSONObject().put("currency", "CNY").put("balance", "30.00"))
                    .put(JSONObject().put("currency", "CNY").put("balance", "5.00"))
                    .put(JSONObject().put("currency", "USD").put("balance", "4.00")),
            )
            .put(
                "total_costs",
                JSONArray()
                    .put(JSONObject().put("currency", "USD").put("amount", "7.00"))
                    .put(JSONObject().put("currency", "CNY").put("amount", "88.80")),
            )
        val cny = parsePlatformSummary(biz, preferredCurrency = "CNY")
        assertEquals("CNY", cny.currency)
        assertEquals(0, BigDecimal("123.45").compareTo(cny.balance))
        assertEquals(0, BigDecimal("35.00").compareTo(cny.granted))
        assertEquals(0, BigDecimal("88.45").compareTo(cny.toppedUp))
        assertEquals(1000000L, cny.tokenEstimation)
        assertEquals(0, BigDecimal("88.80").compareTo(cny.totalCost))

        val usd = parsePlatformSummary(biz, preferredCurrency = "usd")
        assertEquals("USD", usd.currency)
        assertEquals(0, BigDecimal("20.00").compareTo(usd.balance))
        assertEquals(0, BigDecimal("4.00").compareTo(usd.granted))
        assertEquals(0, BigDecimal("16.00").compareTo(usd.toppedUp))
        assertNull(usd.tokenEstimation)
        assertEquals(0, BigDecimal("7.00").compareTo(usd.totalCost))
    }

    @Test
    fun summaryClampsGrantedAndHandlesMissingValues() {
        val biz = JSONObject()
            .put("normal_wallets", JSONArray().put(JSONObject().put("currency", "CNY").put("balance", "20.00")))
            .put("bonus_wallets", JSONArray().put(JSONObject().put("currency", "CNY").put("balance", "30.00")))
        val clamped = parsePlatformSummary(biz)
        assertEquals(0, BigDecimal("20.00").compareTo(clamped.granted))
        assertEquals(0, BigDecimal.ZERO.compareTo(clamped.toppedUp))

        val empty = parsePlatformSummary(JSONObject())
        assertEquals("CNY", empty.currency)
        assertNull(empty.balance)
        assertNull(empty.tokenEstimation)
        assertNull(empty.totalCost)
        assertEquals(0, BigDecimal.ZERO.compareTo(empty.granted))
        assertEquals(0, BigDecimal.ZERO.compareTo(empty.toppedUp))
    }

    @Test
    fun officialBalanceParsing() {
        val body = """{"is_available":true,"balance_infos":[{"currency":"CNY","total_balance":"12.50","granted_balance":"2.50","topped_up_balance":"10.00"},{"currency":"USD","total_balance":"3.00","granted_balance":"0.00","topped_up_balance":"3.00"}]}"""
        val parsed = parseOfficialBalance(body)
        assertTrue(parsed.isAvailable)
        assertEquals(2, parsed.wallets.size)
        val cny = parsed.wallets[0]
        assertEquals("CNY", cny.currency)
        assertEquals(0, BigDecimal("12.50").compareTo(cny.total))
        assertEquals(0, BigDecimal("2.50").compareTo(cny.granted))
        assertEquals(0, BigDecimal("10.00").compareTo(cny.toppedUp))

        val unavailable = parseOfficialBalance("""{"is_available":false,"balance_infos":[]}""")
        assertFalse(unavailable.isAvailable)
        assertTrue(unavailable.wallets.isEmpty())

        val dynamic = parseOfficialBalance("""{"balance_infos":[{"currency":"CNY","total_balance":5.5}]}""")
        assertTrue(dynamic.isAvailable)
        assertEquals(0, BigDecimal("5.5").compareTo(dynamic.wallets.single().total))
        assertEquals(0, BigDecimal.ZERO.compareTo(dynamic.wallets.single().granted))
        assertEquals(0, BigDecimal("5.5").compareTo(dynamic.wallets.single().toppedUp))
    }

    @Test
    fun officialBalanceRejectsGarbage() {
        val ex = assertThrows(ApiException::class.java) { parseOfficialBalance("<html>") }
        assertEquals(ApiErrorType.DECODING, ex.type)
        assertEquals("余额响应解析失败", ex.message)
    }

    @Test
    fun chooseWalletPrefersCurrencyThenFallsBack() {
        val wallets = listOf(
            WalletBalance("CNY", BigDecimal("1.00"), BigDecimal.ZERO, BigDecimal("1.00")),
            WalletBalance("USD", BigDecimal("2.00"), BigDecimal.ZERO, BigDecimal("2.00")),
        )
        assertEquals("USD", chooseWallet(wallets, "usd")?.currency)
        assertEquals("CNY", chooseWallet(wallets, "EUR")?.currency)
        assertEquals("CNY", chooseWallet(wallets, null)?.currency)
        assertNull(chooseWallet(emptyList(), "CNY"))
        assertNotNull(chooseWallet(wallets, "CNY"))
    }
}
