package com.niupitang.service.alarmcore

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import com.niupitang.domain.engine.SoundMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** USAGE_ALARM + STREAM_ALARM 播放闹钟音；40% 起，每 10s +15% 到 100%。 */
@Singleton
class RingtonePlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var player: MediaPlayer? = null
    private var volumeJob: Job? = null
    private var vibrator: Vibrator? = null
    private var currentMode: SoundMode = SoundMode.NONE

    fun play(mode: SoundMode, soundUri: String?, scope: CoroutineScope, forceLoud: Boolean = false) {
        stop()
        currentMode = mode
        when (mode) {
            SoundMode.NONE -> Unit
            SoundMode.VIBRATE -> startVibration()
            SoundMode.ALARM_GRADUAL -> startSound(soundUri, scope, startVolume = if (forceLoud) 1f else 0.4f, gradual = true)
            SoundMode.ALARM_FULL -> startSound(soundUri, scope, startVolume = 1f, gradual = false)
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun stop() {
        volumeJob?.cancel()
        volumeJob = null
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        currentMode = SoundMode.NONE
    }

    private fun startSound(soundUri: String?, scope: CoroutineScope, startVolume: Float, gradual: Boolean) {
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
        player = mp
        runCatching {
            mp.setVolume(startVolume, startVolume)
            mp.start()
        }
        if (gradual) {
            volumeJob = scope.launch {
                var volume = startVolume
                while (isActive && player === mp) {
                    delay(10_000)
                    if (volume >= 1f) break
                    volume = (volume + 0.15f).coerceAtMost(1f)
                    runCatching { mp.setVolume(volume, volume) }
                }
            }
        }
    }

    private fun resolveSoundUri(soundUri: String?): Uri {
        BuiltInReminderSounds.fromSelection(soundUri)?.let { sound ->
            return BuiltInReminderSounds.uri(context, sound)
        }
        return soundUri
            ?.takeIf { it.isNotBlank() }
            ?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun startVibration() {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        vibrator = v
        val pattern = longArrayOf(0, 350, 220, 350, 900)
        runCatching {
            v.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }
}
