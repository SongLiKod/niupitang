package com.niupitang.service.launcher

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import com.niupitang.domain.engine.Scene
import com.niupitang.domain.engine.SceneDetector
import com.niupitang.domain.model.CalendarRepository
import com.niupitang.domain.model.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SceneDetectorImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val calendarRepository: CalendarRepository,
    private val settingsRepository: SettingsRepository,
) : SceneDetector {
    override suspend fun current(): Scene {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val inCall = audio != null &&
            (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION)
        if (inCall) return Scene.CALLING

        // 日历联动开启且正在会议中：保留通知，不出声、不弹全屏。
        val calendarEnabled = runCatching { settingsRepository.current().calendarLinkedEnabled }
            .getOrDefault(false)
        if (calendarEnabled) {
            val meeting = runCatching { calendarRepository.current(Instant.now()) }.getOrNull()
            if (meeting != null) return Scene.CALENDAR_MEETING
        }

        // 只把「车载模式」当成场景豁免。不能把普通蓝牙耳机 (A2DP) 也当成车载，
        // 否则通勤时所有提醒都会被无故延后 60 秒。
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiMode?.currentModeType == Configuration.UI_MODE_TYPE_CAR) return Scene.CAR_BT
        if (audio?.isBluetoothScoOn == true) return Scene.CAR_BT
        return Scene.NORMAL
    }
}
