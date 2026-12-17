package com.niupitang.domain.model

import java.time.Duration
import java.time.Instant

/** 临时静音窗口的来源，仅用于展示与排查。 */
enum class MuteSource(val label: String) {
    QUICK("快捷静音"),
    CUSTOM("自定义静音"),
    CALENDAR("会议静音"),
}

/**
 * 一段全局静音窗口：落在 [startAt, endAt) 内的提醒触发会被跳过并重排到窗口之后。
 * 使用 Instant 存储，天然支持跨天；结束后无需常驻任务，任务已排在窗口之后。
 */
data class MuteWindow(
    val id: Long = 0L,
    val startAt: Instant,
    val endAt: Instant,
    val label: String? = null,
    val source: MuteSource = MuteSource.CUSTOM,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
) {
    val duration: Duration get() = Duration.between(startAt, endAt)

    fun isActiveAt(now: Instant): Boolean = contains(now)

    /** 语义为左闭右开：恰好结束于 endAt 的触发不受影响。 */
    fun contains(instant: Instant): Boolean = !instant.isBefore(startAt) && instant.isBefore(endAt)
}
