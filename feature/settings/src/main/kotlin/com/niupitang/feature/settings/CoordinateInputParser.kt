package com.niupitang.feature.settings

import kotlin.math.abs

data class ParsedCoordinatePair(
    val latText: String,
    val lngText: String,
)

private val NUMBER = Regex("""[+-]?(?:\d+(?:\.\d*)?|\.\d+)""")
private val ALLOWED_SEPARATORS = setOf(
    ' ', '\t', '\n', '\r', ',', '，', ';', '；',
    '(', ')', '（', '）', '[', ']',
)
private const val MAX_LAT = 90.0
private const val MAX_LNG = 180.0

/**
 * 解析粘贴进来的「经度, 纬度」或「纬度, 经度」。
 *
 * 有且只有一个数能当纬度时按范围判断；两个数都落在 ±90 内无法区分时，
 * 默认按 giskit.online 的「经度, 纬度」顺序处理。
 */
fun parseCoordinatePair(raw: String): ParsedCoordinatePair? {
    val text = raw.trim()
    if (text.isEmpty() || NUMBER.replace(text, "").any { it !in ALLOWED_SEPARATORS }) return null
    val matches = NUMBER.findAll(text).toList()
    if (matches.size != 2) return null
    val first = matches[0].value.toDoubleOrNull() ?: return null
    val second = matches[1].value.toDoubleOrNull() ?: return null
    if (!first.isFinite() || !second.isFinite()) return null
    if (abs(first) > MAX_LNG || abs(second) > MAX_LNG) return null

    val firstCanLat = abs(first) <= MAX_LAT
    val secondCanLat = abs(second) <= MAX_LAT
    val (latMatch, lngMatch) = when {
        firstCanLat && !secondCanLat -> matches[0] to matches[1]
        !firstCanLat && secondCanLat -> matches[1] to matches[0]
        firstCanLat && secondCanLat -> matches[1] to matches[0]
        else -> return null
    }
    return ParsedCoordinatePair(latText = latMatch.value, lngText = lngMatch.value)
}
