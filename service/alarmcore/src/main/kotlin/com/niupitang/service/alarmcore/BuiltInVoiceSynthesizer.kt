package com.niupitang.service.alarmcore

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 用系统 TTS 把 17 条内置语音文案生成成本地 WAV，供闹钟循环播放。
 *
 * 旧版预录 MP3 里是「好不好呀」这类文案，无法只改字幕不改声音；这里改成
 * 本地合成的中性短句。生成在 App 启动后后台进行，未生成好时调用方会回落到
 * 系统默认闹钟音，不会播放旧语音。
 */
@Singleton
class BuiltInVoiceSynthesizer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<BuiltInReminderSound>()
    private var tts: TextToSpeech? = null
    private var ready = false
    private var generating = false
    private var current: BuiltInReminderSound? = null

    init {
        mainHandler.post { initTts() }
    }

    private fun initTts() {
        val created = runCatching {
            TextToSpeech(context) { status ->
                mainHandler.post {
                    if (status == TextToSpeech.SUCCESS) {
                        val language = runCatching {
                            tts?.setLanguage(Locale.SIMPLIFIED_CHINESE)
                        }.getOrNull()
                        if (language == TextToSpeech.LANG_MISSING_DATA ||
                            language == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            runCatching { tts?.setLanguage(Locale.getDefault()) }
                        }
                        runCatching { tts?.setSpeechRate(0.98f) }
                        ready = tts != null
                        if (!ready) return@post
                        queue.clear()
                        BuiltInReminderSounds.all.forEach { sound ->
                            val file = BuiltInReminderSounds.generatedFile(context, sound)
                            if (!file.exists() || file.length() <= 0L) queue.add(sound)
                        }
                        next()
                    }
                }
            }
        }.getOrNull() ?: return
        created.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (utteranceId == current?.id) {
                        val sound = current
                        current = null
                        if (sound != null) {
                            val temp = tempFile(sound)
                            val finalFile = BuiltInReminderSounds.generatedFile(context, sound)
                            if (temp.exists() && temp.length() > 0L) {
                                runCatching {
                                    finalFile.parentFile?.mkdirs()
                                    if (finalFile.exists()) finalFile.delete()
                                    temp.renameTo(finalFile)
                                }
                            }
                        }
                        generating = false
                        next()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    if (utteranceId == current?.id) {
                        current?.let { tempFile(it).delete() }
                        current = null
                        generating = false
                        next()
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    if (utteranceId == current?.id) {
                        current?.let { tempFile(it).delete() }
                        current = null
                        generating = false
                        next()
                    }
                }
            }
        })
        tts = created
    }

    private fun next() {
        if (!ready || generating) return
        val sound = queue.removeFirstOrNull()
        if (sound == null) {
            generating = false
            return
        }
        val finalFile = BuiltInReminderSounds.generatedFile(context, sound)
        if (finalFile.exists() && finalFile.length() > 0L) {
            next()
            return
        }
        val engine = tts ?: return
        generating = true
        current = sound
        val temp = tempFile(sound).apply {
            parentFile?.mkdirs()
            delete()
        }
        val result = runCatching {
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, sound.id)
            }
            engine.synthesizeToFile(sound.line, params, temp, sound.id)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            temp.delete()
            current = null
            generating = false
            next()
            return
        }
        // 某些引擎不回调时不要永远卡住，跳过这一条继续生成。
        mainHandler.postDelayed({
            if (current?.id == sound.id) {
                temp.delete()
                current = null
                generating = false
                next()
            }
        }, SYNTH_TIMEOUT_MS)
    }

    private fun tempFile(sound: BuiltInReminderSound): File {
        val finalFile = BuiltInReminderSounds.generatedFile(context, sound)
        return File(finalFile.parentFile, "${finalFile.nameWithoutExtension}.tmp.wav")
    }

    private companion object {
        const val SYNTH_TIMEOUT_MS = 20_000L
    }
}
