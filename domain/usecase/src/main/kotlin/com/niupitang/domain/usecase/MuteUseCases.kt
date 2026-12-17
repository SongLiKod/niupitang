package com.niupitang.domain.usecase

import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.ReminderMuteScheduler
import com.niupitang.domain.model.ReminderScheduler
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

sealed interface MuteSaveResult {
    data class Valid(val id: Long) : MuteSaveResult
    data class Invalid(val message: String) : MuteSaveResult
}

/**
 * 通知提醒服务按最新静音窗口重新呈现当前正在进行的提醒。
 * 静音窗口不改变任务排期：到点仍照常提醒，只是静音期间不出声、不弹全屏。
 */
class MuteStateRefresher @Inject constructor(
    private val scheduler: ReminderScheduler,
) {
    fun refresh() {
        runCatching { scheduler.refreshActivePresentation() }
    }
}

/** 创建或修改静音窗口：保存、注册开始/结束系统闹钟，并立即刷新正在响的提醒。 */
class SaveMuteWindowUseCase @Inject constructor(
    private val muteWindowRepository: MuteWindowRepository,
    private val muteScheduler: ReminderMuteScheduler,
    private val refresher: MuteStateRefresher,
    private val clock: Clock,
) {
    suspend operator fun invoke(window: MuteWindow): MuteSaveResult {
        val now = Instant.now(clock)
        if (!window.endAt.isAfter(window.startAt)) {
            return MuteSaveResult.Invalid("结束时间必须晚于开始时间")
        }
        if (!window.endAt.isAfter(now)) {
            return MuteSaveResult.Invalid("结束时间已经过去")
        }
        val old = window.id.takeIf { it > 0L }?.let { muteWindowRepository.get(it) }
        val normalized = window.copy(
            startAt = if (window.startAt.isBefore(now)) now else window.startAt,
            label = window.label?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = old?.createdAt ?: now,
            updatedAt = now,
        )
        if (!normalized.endAt.isAfter(normalized.startAt)) {
            return MuteSaveResult.Invalid("结束时间必须晚于开始时间")
        }
        val id = muteWindowRepository.save(normalized)
        val saved = normalized.copy(id = id)
        if (old != null) muteScheduler.cancel(old)
        muteScheduler.schedule(saved)
        if (saved.isActiveAt(now)) refresher.refresh()
        return MuteSaveResult.Valid(id)
    }
}

/** 结束单个静音窗口：删除窗口并让正在进行的提醒立刻恢复声音。 */
class CancelMuteWindowUseCase @Inject constructor(
    private val muteWindowRepository: MuteWindowRepository,
    private val muteScheduler: ReminderMuteScheduler,
    private val refresher: MuteStateRefresher,
) {
    suspend operator fun invoke(id: Long): Boolean {
        val window = muteWindowRepository.get(id) ?: return false
        muteWindowRepository.delete(id)
        muteScheduler.cancel(window)
        refresher.refresh()
        return true
    }
}

/** 结束全部静音窗口。 */
class CancelAllMuteWindowsUseCase @Inject constructor(
    private val muteWindowRepository: MuteWindowRepository,
    private val muteScheduler: ReminderMuteScheduler,
    private val refresher: MuteStateRefresher,
) {
    suspend operator fun invoke() {
        val windows = muteWindowRepository.getAll()
        muteWindowRepository.deleteAll()
        windows.forEach { muteScheduler.cancel(it) }
        refresher.refresh()
    }
}

/** 窗口开始时兜底：刷新正在进行的提醒，让声音按最新静音状态停下。 */
class ApplyActiveMutesUseCase @Inject constructor(
    private val muteWindowRepository: MuteWindowRepository,
    private val refresher: MuteStateRefresher,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        val now = Instant.now(clock)
        if (muteWindowRepository.activeAt(now).isNotEmpty()) {
            refresher.refresh()
        }
    }
}

/** 启动/开机后清理过期窗口并重新注册开始/结束系统闹钟。 */
class RestoreMuteWindowsUseCase @Inject constructor(
    private val muteWindowRepository: MuteWindowRepository,
    private val muteScheduler: ReminderMuteScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        val now = Instant.now(clock)
        muteWindowRepository.deleteEnded(now)
        muteWindowRepository.getAll().forEach { muteScheduler.schedule(it) }
    }
}
