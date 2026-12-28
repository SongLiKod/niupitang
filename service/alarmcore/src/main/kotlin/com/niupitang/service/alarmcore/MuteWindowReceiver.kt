package com.niupitang.service.alarmcore

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.niupitang.core.common.AppLogger
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.usecase.ApplyActiveMutesUseCase
import com.niupitang.domain.usecase.MuteStateRefresher
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@AndroidEntryPoint
class MuteWindowReceiver : BroadcastReceiver() {

    @Inject lateinit var applyActiveMutes: ApplyActiveMutesUseCase
    @Inject lateinit var muteWindowRepository: MuteWindowRepository
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var muteStateRefresher: MuteStateRefresher
    @Inject lateinit var logger: AppLogger

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_START && action != ACTION_END) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_START -> {
                        runCatching { applyActiveMutes() }
                            .onFailure { logger.e(TAG, "apply mute start failed", it) }
                    }
                    ACTION_END -> {
                        val removed = runCatching {
                            muteWindowRepository.deleteEnded(Instant.now())
                        }.onFailure {
                            logger.e(TAG, "prune mute windows failed", it)
                        }.getOrDefault(0)
                        if (removed > 0) {
                            notificationFactory.notify(
                                MUTE_ENDED_NOTIFICATION_ID,
                                notificationFactory.muteEndedNotification(),
                            )
                        }
                        // 静音结束：仍在催办的提醒立刻恢复声音（若还有重叠窗口则由闸门继续静音）。
                        runCatching { muteStateRefresher.refresh() }
                            .onFailure { logger.e(TAG, "refresh mute end failed", it) }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "MuteWindowReceiver"
        const val ACTION_START = "com.niupitang.action.MUTE_START"
        const val ACTION_END = "com.niupitang.action.MUTE_END"
        const val EXTRA_WINDOW_ID = "mute_window_id"
        const val MUTE_ENDED_NOTIFICATION_ID = 7200
    }
}
