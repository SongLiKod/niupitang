package com.niupitang.domain.engine

import java.time.Clock
import java.time.LocalTime

object QuietHours {
    const val DEFAULT_START_MINUTE = 23 * 60 + 30
    const val DEFAULT_END_MINUTE = 7 * 60

    /** 支持跨午夜区间；start == end 视为全天不静默。 */
    fun isNow(clock: Clock, startMinute: Int, endMinute: Int): Boolean {
        if (startMinute == endMinute) return false
        val now = LocalTime.now(clock)
        val minutes = now.hour * 60 + now.minute
        return if (startMinute < endMinute) {
            minutes in startMinute until endMinute
        } else {
            minutes >= startMinute || minutes < endMinute
        }
    }
}
