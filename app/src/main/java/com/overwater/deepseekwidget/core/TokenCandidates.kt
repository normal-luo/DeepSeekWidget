package com.overwater.deepseekwidget.core

import org.json.JSONObject

/**
 * Extracts likely DeepSeek platform userToken values from localStorage pairs.
 * Order matches the reference implementation: userToken first, then token-like
 * keys, then any long value. Values are only ever validated against
 * platform.deepseek.com and are never logged or sent elsewhere.
 */
fun extractTokenCandidates(entries: Map<String, String>): List<String> {
    fun unwrap(raw: String): String = try {
        val obj = JSONObject(raw)
        val value = obj.optString("value", "")
        if (value.isNotEmpty()) value else raw
    } catch (_: Exception) {
        raw
    }
    val result = LinkedHashSet<String>()
    fun add(value: String) {
        val trimmed = value.trim()
        if (trimmed.isNotEmpty()) result.add(trimmed)
    }
    entries["userToken"]?.takeIf { it.isNotEmpty() }?.let { add(unwrap(it)) }
    for ((key, value) in entries) {
        if (value.isNotEmpty() && key.lowercase().contains("token") && value.length >= 20) {
            add(unwrap(value))
        }
    }
    for (value in entries.values) {
        if (value.length in 40..512) add(unwrap(value))
    }
    return result.toList()
}

fun cleanManualToken(raw: String): String {
    var value = raw.trim()
    if (value.startsWith("Bearer ", ignoreCase = true)) value = value.substring(7).trim()
    if (value.length >= 2) {
        val quoted = (value.startsWith("\"") && value.endsWith("\"")) ||
            (value.startsWith("'") && value.endsWith("'"))
        if (quoted) value = value.substring(1, value.length - 1).trim()
    }
    return value
}

/** Only platform.deepseek.com (or its official subdomains) is trusted with login state. */
fun isDeepSeekHost(host: String?): Boolean {
    if (host.isNullOrBlank()) return false
    val normalized = host.trim().trimEnd('.').lowercase()
    return normalized == "deepseek.com" || normalized.endsWith(".deepseek.com")
}
