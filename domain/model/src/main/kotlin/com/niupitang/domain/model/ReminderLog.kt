package com.niupitang.domain.model

import java.time.Instant

/** 一条提醒记录。action 为空表示已触发但用户尚未响应。 */
data class ReminderLog(
    val id: Long = 0L,
    val taskId: Long,
    val firedAt: Instant,
    val expectedAt: Instant? = null,
    val channel: ReminderChannel,
    val strength: StrengthLevel,
    val action: ReminderAction? = null,
    val attemptNo: Int = 1,
    val launchResult: LaunchResult? = null,
    val ackAt: Instant? = null,
) {
    /** 实际触发与预期触发相差超过 10 秒记为延迟。 */
    val delayed: Boolean
        get() = expectedAt != null && kotlin.math.abs(firedAt.toEpochMilli() - expectedAt.toEpochMilli()) > 10_000
}
