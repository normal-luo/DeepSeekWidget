package com.overwater.deepseekwidget.core

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

fun jsonLongOrNull(obj: JSONObject?, key: String): Long? {
    if (obj == null || !obj.has(key) || obj.isNull(key)) return null
    return when (val value = obj.opt(key)) {
        is Number -> value.toLong()
        is String -> value.trim().toLongOrNull()
        else -> null
    }
}

fun jsonIntOrNull(obj: JSONObject?, key: String): Int? =
    jsonLongOrNull(obj, key)?.let { if (it in Int.MIN_VALUE..Int.MAX_VALUE) it.toInt() else null }

fun jsonDecimalOrNull(obj: JSONObject?, key: String): BigDecimal? {
    if (obj == null || !obj.has(key) || obj.isNull(key)) return null
    return when (val value = obj.opt(key)) {
        is BigDecimal -> value
        is Number -> runCatching { BigDecimal(value.toString()) }.getOrNull()
        is String -> value.trim().takeIf { it.isNotEmpty() }?.let { runCatching { BigDecimal(it) }.getOrNull() }
        else -> null
    }
}

fun jsonDecimalOrNull(value: Any?): BigDecimal? = when (value) {
    is BigDecimal -> value
    is Number -> runCatching { BigDecimal(value.toString()) }.getOrNull()
    is String -> value.trim().takeIf { it.isNotEmpty() }?.let { runCatching { BigDecimal(it) }.getOrNull() }
    else -> null
}

fun JSONObject.optObjectList(key: String): List<JSONObject> {
    val array: JSONArray = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<JSONObject>(array.length())
    for (i in 0 until array.length()) {
        array.optJSONObject(i)?.let { out.add(it) }
    }
    return out
}
