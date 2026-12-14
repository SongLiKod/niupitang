package com.niupitang.service.alarmcore

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.niupitang.domain.engine.SoundMode
import com.niupitang.domain.model.SoundSelection
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * USAGE_ALARM + STREAM_ALARM 播放闹钟音；40% 起，每 10s +15% 到 100%。
 *
 * 并发提醒下每个任务都有自己独立的播放器与振动器，避免 B 任务的 `play()`
 * 把 A 任务正在响的声音抢掉。完成/稍后/跳过时只停对应 taskId。
 */
@Singleton
class RingtonePlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private data class Playback(
        val player: MediaPlayer? = null,
        val volumeJob: Job? = null,
        val vibrator: Vibrator? = null,
    )

    private val playbacks = ConcurrentHashMap<Long, Playback>()

    @Synchronized
    fun play(
        taskId: Long,
        mode: SoundMode,
        soundUri: String?,
        scope: CoroutineScope,
        forceLoud: Boolean = false,
    ) {
        stopInternal(taskId)
        when (mode) {
            SoundMode.NONE -> Unit
            SoundMode.VIBRATE -> playbacks[taskId] = Playback(vibrator = startVibration())
            SoundMode.ALARM_GRADUAL -> startSound(
                taskId = taskId,
                soundUri = soundUri,
                scope = scope,
                startVolume = if (forceLoud) 1f else 0.4f,
                gradual = true,
            )
            SoundMode.ALARM_FULL -> startSound(
                taskId = taskId,
                soundUri = soundUri,
                scope = scope,
                startVolume = 1f,
                gradual = false,
            )
        }
    }

    @Synchronized
    fun stop(taskId: Long) {
        stopInternal(taskId)
    }

    @Synchronized
    fun stopAll() {
        playbacks.keys.toList().forEach(::stopInternal)
    }

    private fun stopInternal(taskId: Long) {
        val playback = playbacks.remove(taskId) ?: return
        playback.volumeJob?.cancel()
        runCatching { playback.player?.stop() }
        runCatching { playback.player?.release() }
        runCatching { playback.vibrator?.cancel() }
    }

    private fun startSound(
        taskId: Long,
        soundUri: String?,
        scope: CoroutineScope,
        startVolume: Float,
        gradual: Boolean,
    ) {
        val uri = resolveSoundUri(soundUri)
        val mp = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
            }
        }.getOrNull() ?: return
        runCatching {
            mp.setVolume(startVolume, startVolume)
            mp.start()
        }
        playbacks[taskId] = Playback(player = mp)
        if (gradual) {
            val job = scope.launch {
                var volume = startVolume
                while (isActive && playbacks[taskId]?.player === mp) {
                    delay(10_000)
                    if (volume >= 1f) break
                    volume = (volume + 0.15f).coerceAtMost(1f)
                    runCatching { mp.setVolume(volume, volume) }
                }
            }
            playbacks[taskId] = Playback(player = mp, volumeJob = job)
        }
    }

    private fun resolveSoundUri(soundUri: String?): Uri {
        BuiltInReminderSounds.fromSelection(soundUri)?.let { sound ->
            return BuiltInReminderSounds.uri(context, sound)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        }
        // 内置语音还没生成好时回落到系统闹钟音；未知 builtin:* 也走这里，避免静音。
        if (SoundSelection.isBuiltIn(soundUri) || soundUri == SoundSelection.SYSTEM_DEFAULT) {
            return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        }
        return soundUri
            ?.takeIf { it.isNotBlank() }
            ?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun startVibration(): Vibrator? {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return null
        val pattern = longArrayOf(0, 350, 220, 350, 900)
        runCatching {
            v.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
        return v
    }
}
