package com.niupitang.core.common

import java.util.Locale

/** 经纬度展示统一格式：固定保留 6 位小数。 */
object CoordinateText {
    fun value(value: Double): String = String.format(Locale.US, "%.6f", value)

    fun pair(lat: Double, lng: Double): String = "${value(lat)}, ${value(lng)}"
}
