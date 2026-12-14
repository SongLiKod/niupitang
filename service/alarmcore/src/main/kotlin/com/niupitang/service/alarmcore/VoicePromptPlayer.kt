package com.niupitang.service.alarmcore

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.niupitang.domain.usecase.VoicePrompt
import com.niupitang.domain.usecase.VoicePromptUsage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全 App 共用的短语音播报器。
 *
 * 用于唤醒回应、语音确认对话和完成播报。TTS 在首次使用时初始化；初始化期间
 * 的请求会短暂排队，避免第一次完成播报直接静音。
 */
@Singleton
class VoicePromptPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) : VoicePrompt {
    private data class Pending(
        val text: String,
        val usage: VoicePromptUsage,
        val callback: (Boolean) -> Unit,
        val id: String,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false
    private var pending: Pending? = null
    private var currentId: String? = null
    private var currentCallback: ((Boolean) -> Unit)? = null
    private var counter = 0

    init {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            initTts()
        } else {
            mainHandler.post { initTts() }
        }
    }

    override fun speak(
        text: String,
        usage: VoicePromptUsage,
        onDone: (Boolean) -> Unit,
    ) {
        mainHandler.post {
            val id = "voice-prompt-${++counter}"
            speakInternal(id, text, usage, onDone)
        }
    }

    override fun stop() {
        mainHandler.post { stopInternal() }
    }

    private fun speakInternal(
        id: String,
        text: String,
        usage: VoicePromptUsage,
        onDone: (Boolean) -> Unit,
    ) {
        if (failed) {
            onDone(false)
            return
        }
        if (!ready) {
            // TTS 还没初始化好：最多等 3 秒，初始化成功后补播。
            pending = Pending(text, usage, onDone, id)
            mainHandler.postDelayed({
                if (pending?.id == id) {
                    pending = null
                    onDone(false)
                }
            }, TTS_INIT_TIMEOUT_MS)
            return
        }
        val engine = tts
        if (engine == null) {
            onDone(false)
            return
        }
        stopInternal()
        currentId = id
        currentCallback = onDone
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(
                        when (usage) {
                            VoicePromptUsage.ASSISTANT -> AudioAttributes.USAGE_ASSISTANT
                            VoicePromptUsage.ALARM -> AudioAttributes.USAGE_ALARM
                        },
                    )
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
        }
        val result = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            finish(id, false)
            return
        }
        // 个别 TTS 引擎不回调 onDone，超时后继续后续动作。
        mainHandler.postDelayed({
            if (currentId == id) finish(id, false)
        }, SPEAK_TIMEOUT_MS)
    }

    private fun finish(id: String, success: Boolean) {
        if (currentId != id) return
        val callback = currentCallback
        currentId = null
        currentCallback = null
        callback?.invoke(success)
    }

    private fun stopInternal() {
        currentId = null
        currentCallback = null
        pending = null
        runCatching { tts?.stop() }
    }

    private fun initTts() {
        val created = runCatching {
            TextToSpeech(context) { status ->
                mainHandler.post { onInit(status) }
            }
        }.getOrNull()
        if (created == null) {
            failed = true
            return
        }
        created.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                mainHandler.post { if (utteranceId != null) finish(utteranceId, true) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post { if (utteranceId != null) finish(utteranceId, false) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post { if (utteranceId != null) finish(utteranceId, false) }
            }
        })
        tts = created
    }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            failed = true
            pending?.let {
                pending = null
                it.callback(false)
            }
            return
        }
        val language = runCatching {
            tts?.setLanguage(Locale.SIMPLIFIED_CHINESE)
        }.getOrNull()
        if (language == TextToSpeech.LANG_MISSING_DATA ||
            language == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            runCatching { tts?.setLanguage(Locale.getDefault()) }
        }
        runCatching { tts?.setSpeechRate(1.0f) }
        runCatching { tts?.setPitch(1.0f) }
        ready = true
        pending?.let {
            pending = null
            speakInternal(it.id, it.text, it.usage, it.callback)
        }
    }

    private companion object {
        const val TTS_INIT_TIMEOUT_MS = 3_000L
        const val SPEAK_TIMEOUT_MS = 15_000L
    }
}
