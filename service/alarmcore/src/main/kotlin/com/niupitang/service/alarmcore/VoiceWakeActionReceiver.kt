package com.niupitang.service.alarmcore

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.niupitang.core.common.VoiceWakeContract
import com.niupitang.domain.model.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 常驻通知里的「关闭」动作：先落盘关闭设置，再停止前台服务。 */
@AndroidEntryPoint
class VoiceWakeActionReceiver : BroadcastReceiver() {

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != VoiceWakeContract.ACTION_DISABLE) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching {
                    settingsRepository.update { it.copy(voiceWakeEnabled = false) }
                }
            } finally {
                VoiceWakeService.stop(appContext)
                pending.finish()
            }
        }
    }
}
