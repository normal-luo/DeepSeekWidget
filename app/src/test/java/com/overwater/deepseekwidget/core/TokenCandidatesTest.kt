package com.overwater.deepseekwidget.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenCandidatesTest {
    @Test
    fun candidateOrderAndDeduplication() {
        val entries = linkedMapOf(
            "userToken" to "short-token",
            "accessToken" to "a".repeat(25),
            "random" to "b".repeat(45),
            "theme" to "dark",
            "huge" to "c".repeat(600),
            "sameToken" to "short-token",
        )
        assertEquals(
            listOf("short-token", "a".repeat(25), "b".repeat(45)),
            extractTokenCandidates(entries),
        )
    }

    @Test
    fun jsonWrappedValuesAreUnwrapped() {
        val entries = linkedMapOf(
            "userToken" to "{\"value\":\"real-user-token\"}",
            "apiToken" to "{\"value\":\"another-token-value-123456\"}",
        )
        assertEquals(
            listOf("real-user-token", "another-token-value-123456"),
            extractTokenCandidates(entries),
        )
    }

    @Test
    fun nonJsonAndBlankValuesAreHandled() {
        assertTrue(extractTokenCandidates(emptyMap()).isEmpty())
        assertEquals(emptyList<String>(), extractTokenCandidates(mapOf("userToken" to "", "other" to "  ")))
        assertEquals(listOf("plain-token"), extractTokenCandidates(mapOf("userToken" to " plain-token ")))
    }

    @Test
    fun manualTokenCleaning() {
        assertEquals("abc", cleanManualToken("  Bearer abc  "))
        assertEquals("abc", cleanManualToken("bearer abc"))
        assertEquals("abc", cleanManualToken("\"abc\""))
        assertEquals("abc", cleanManualToken("'abc'"))
        assertEquals("abc", cleanManualToken("abc"))
    }

    @Test
    fun hostValidation() {
        assertTrue(isDeepSeekHost("deepseek.com"))
        assertTrue(isDeepSeekHost("platform.deepseek.com"))
        assertTrue(isDeepSeekHost("DEEPSEEK.COM."))
        assertTrue(isDeepSeekHost("a.b.deepseek.com"))
        assertFalse(isDeepSeekHost("evil-deepseek.com"))
        assertFalse(isDeepSeekHost("deepseek.com.evil.com"))
        assertFalse(isDeepSeekHost("notdeepseek.com"))
        assertFalse(isDeepSeekHost(null))
        assertFalse(isDeepSeekHost(""))
    }
}
