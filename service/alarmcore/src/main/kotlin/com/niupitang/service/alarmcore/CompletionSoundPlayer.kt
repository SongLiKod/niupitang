package com.niupitang.service.alarmcore

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.usecase.TaskCompletionAnnouncer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 完成播报只响一次，不走提醒铃声的循环与渐强。 */
@Singleton
class CompletionSoundPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null

    fun play() {
        mainHandler.post { startInternal() }
    }

    fun stop() {
        mainHandler.post { stopInternal() }
    }

    private fun startInternal() {
        stopInternal()
        val clip = BuiltInReminderSounds.completion
        val mp = MediaPlayer()
        val started = runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            mp.setDataSource(context, BuiltInReminderSounds.uri(context, clip))
            mp.prepare()
            mp.start()
        }.isSuccess
        if (!started) {
            runCatching { mp.release() }
            return
        }
        player = mp
        mp.setOnCompletionListener {
            if (player === mp) player = null
            runCatching { mp.release() }
        }
    }

    private fun stopInternal() {
        val current = player ?: return
        player = null
        runCatching { current.stop() }
        runCatching { current.release() }
    }
}

@Singleton
class SugarTaskCompletionAnnouncer @Inject constructor(
    private val player: CompletionSoundPlayer,
    private val settingsRepository: SettingsRepository,
) : TaskCompletionAnnouncer {
    override suspend fun announce(task: Task) {
        val enabled = runCatching {
            settingsRepository.current().completionSoundEnabled
        }.getOrDefault(true)
        if (enabled) player.play()
    }
}
