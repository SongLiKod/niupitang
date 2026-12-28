package com.niupitang.domain.engine

import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import java.time.Duration

enum class SoundMode {
    NONE,
    VIBRATE,
    ALARM_GRADUAL,
    ALARM_FULL;

    fun max(other: SoundMode): SoundMode = if (ordinal >= other.ordinal) this else other

    fun escalate(): SoundMode = when (this) {
        NONE, VIBRATE -> ALARM_GRADUAL
        ALARM_GRADUAL, ALARM_FULL -> ALARM_FULL
    }
}

enum class AckMode { TAP, HOLD_600, HOLD_THEN_CONFIRM }

const val CHANNEL_PRE = "alarm_pre_v2"

/**
 * 强提醒渠道。v2 是为了绕开老版本可能创建过的低重要性渠道：
 * Android 的全屏 Intent 只有在渠道重要性为 HIGH 时才会被系统拉起。
 * 通知渠道的重要性一旦被用户或旧版本设定，应用无法自行调高，只能换新 ID。
 */
const val CHANNEL_ONGOING = "alarm_ongoing_v2"

/** 一次提醒的完整外部表现，由策略推导，不持久化。 */
data class Presentation(
    val channelId: String,
    val ongoing: Boolean,
    val fullScreen: Boolean,
    val sound: SoundMode,
    val bypassDnd: Boolean,
    val launchApp: Boolean,
    val ackMode: AckMode,
    val showOnUnlock: Boolean,
    val mascotStretch: Float,
    val alertTint: Boolean = false,
)

object StrengthPolicy {

    fun base(level: StrengthLevel): Presentation = when (level) {
        StrengthLevel.L1 -> Presentation(
            CHANNEL_PRE, false, false, SoundMode.NONE, false, false, AckMode.TAP, false, 1.0f
        )
        StrengthLevel.L2 -> Presentation(
            CHANNEL_ONGOING, true, false, SoundMode.VIBRATE, false, false, AckMode.TAP, false, 1.1f
        )
        StrengthLevel.L3 -> Presentation(
            CHANNEL_ONGOING, true, true, SoundMode.ALARM_GRADUAL, false, true, AckMode.HOLD_600, false, 1.3f
        )
        StrengthLevel.L4 -> Presentation(
            CHANNEL_ONGOING, true, true, SoundMode.ALARM_FULL, true, true,
            AckMode.HOLD_THEN_CONFIRM, true, 1.5f
        )
    }

    /** 第 attempt 次催办时的实际呈现；L1 固定强度，不参与自动升级。 */
    fun presentation(task: Task, attempt: Int): Presentation {
        val b = base(task.strengthLevel)
        if (!task.autoEscalate || task.strengthLevel == StrengthLevel.L1) return b
        if (attempt <= 1) return b
        if (attempt == 2) return b.copy(sound = b.sound.max(SoundMode.VIBRATE))
        if (attempt == 3) return b.copy(fullScreen = true, mascotStretch = b.mascotStretch * 1.15f)
        if (attempt >= 5) {
            return b.copy(
                fullScreen = true,
                sound = b.sound.escalate(),
                alertTint = true,
                mascotStretch = b.mascotStretch * 1.15f * 1.2f,
            )
        }
        return b.copy(fullScreen = true, mascotStretch = b.mascotStretch * 1.15f)
    }

    /** 催办间隔：第 2 次起缩短一档，之后再缩一档并保底 1 分钟。 */
    fun interval(task: Task, attempt: Int): Duration {
        val base = task.repeatIntervalMinutes.coerceAtLeast(1)
        return Duration.ofMinutes(
            when {
                attempt <= 1 -> base
                attempt == 2 -> (base - 2).coerceAtLeast(1)
                else -> (base - 4).coerceAtLeast(1)
            }.toLong()
        )
    }

    fun dailyLimit(level: StrengthLevel): Int = level.dailyNagLimit
}
