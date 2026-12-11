package com.niupitang.service.launcher

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import com.niupitang.domain.engine.Scene
import com.niupitang.domain.engine.SceneDetector
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SceneDetectorImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SceneDetector {
    override suspend fun current(): Scene {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val inCall = audio != null &&
            (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION)
        if (inCall) return Scene.CALLING

        // 只把「车载模式」当成场景豁免。不能把普通蓝牙耳机 (A2DP) 也当成车载，
        // 否则通勤时所有提醒都会被无故延后 60 秒。
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiMode?.currentModeType == Configuration.UI_MODE_TYPE_CAR) return Scene.CAR_BT
        if (audio?.isBluetoothScoOn == true) return Scene.CAR_BT
        return Scene.NORMAL
    }
}
