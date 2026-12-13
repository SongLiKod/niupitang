package com.niupitang.service.alarmcore

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.niupitang.core.common.AppLogger
import com.niupitang.core.common.VoiceWakeContract
import com.niupitang.core.common.VoiceWakePhrase
import com.niupitang.domain.model.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 可选的后台语音唤醒。
 *
 * 用系统 [SpeechRecognizer] 做轻量常驻监听，不引入第三方热词模型：
 * - 只匹配句首的自定义唤醒词（默认「小唐小唐」），避免聊天误唤醒；
 * - App 在前台时暂停并释放麦克风，回到后台再监听；
 * - 前台服务常驻通知随时可关；
 * - 听到唤醒词后启动主界面，并把唤醒词后面的任务文本一起带过去。
 *
 * 这是系统语音服务的能力，不是低功耗硬件热词；耗电、锁屏限制和国产 ROM
 * 后台限制都可能影响可用性，因此默认关闭。
 */
@AndroidEntryPoint
class VoiceWakeService : Service(), DefaultLifecycleObserver {

    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var logger: AppLogger
    @Inject lateinit var settingsRepository: SettingsRepository

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var disableOnDevice = false
    private var paused = true
    private var foregroundStarted = false
    private var listening = false
    private var destroyed = false
    private var appForeground = true
    private var restartToken = 0
    private var pauseWatchdogToken = 0
    private var lastError: String? = null
    private var notifiedState: String? = null
    private var wakePhrase = VoiceWakeContract.DEFAULT_WAKE_PHRASE
    private var partialWakeText: String? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ackToken = 0
    private var ackLaunched = false
    private var ackUtteranceId: String? = null
    private var ackCommand: String? = null

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: android.os.Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            if (paused || destroyed || !listening) return
            listening = false

            // 系统已经识别出包含唤醒词的半截结果时，先用它，避免最后结果被
            // 「没听清 / 超时 / 忙」吞掉。
            val partialHit = partialWakeText
            if (partialHit != null) {
                partialWakeText = null
                handleWake(partialHit)
                return
            }

            // 离线识别不支持中文/不可用时，自动切回系统语音服务。
            if (usingOnDevice && error in 9..14) {
                disableOnDevice = true
                usingOnDevice = false
                destroyRecognizer()
                scheduleRestart(400L)
                return
            }

            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                -> scheduleRestart(200L)

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    lastError = "系统语音服务没有麦克风权限，去权限自检里检查"
                    updateNotification()
                    scheduleRestart(15_000L)
                }

                SpeechRecognizer.ERROR_AUDIO -> {
                    // 麦克风可能刚被语音页/其它 App 释放，销毁识别器后重建更稳。
                    destroyRecognizer()
                    lastError = "麦克风被占用或系统麦克风开关关闭，稍后自动重试"
                    updateNotification()
                    scheduleRestart(1_500L)
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    destroyRecognizer()
                    scheduleRestart(1_500L)
                }

                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER,
                -> scheduleRestart(5_000L)

                SpeechRecognizer.ERROR_CLIENT -> {
                    destroyRecognizer()
                    scheduleRestart(1_000L)
                }

                else -> scheduleRestart(2_000L)
            }
        }

        override fun onResults(results: android.os.Bundle?) {
            if (paused || destroyed || !listening) return
            listening = false
            val texts = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                .orEmpty()
            val finalHit = bestWakeHit(texts)
            val hit = listOfNotNull(finalHit, partialWakeText)
                .maxByOrNull { commandLength(it) }
            partialWakeText = null
            if (hit != null) {
                handleWake(hit)
            } else {
                scheduleRestart(200L)
            }
        }

        override fun onPartialResults(partialResults: android.os.Bundle?) {
            if (paused || destroyed || !listening) return
            val texts = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                .orEmpty()
            val hit = bestWakeHit(texts) ?: return
            val previous = partialWakeText
            if (previous == null || commandLength(hit) > commandLength(previous)) {
                partialWakeText = hit
            }
        }
        override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
    }

    override fun onCreate() {
        super<Service>.onCreate()
        runCatching { notificationFactory.createChannels() }
        appForeground = ProcessLifecycleOwner.get().lifecycle.currentState
            .isAtLeast(Lifecycle.State.STARTED)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        initTts()
        serviceScope.launch {
            settingsRepository.settings.collect { settings ->
                val next = settings.voiceWakePhrase
                    .takeIf { VoiceWakePhrase.isValidPhrase(it) }
                    ?: VoiceWakeContract.DEFAULT_WAKE_PHRASE
                if (next != wakePhrase) {
                    wakePhrase = next
                    notifiedState = null
                    updateNotification()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!startForegroundIfNeeded()) return START_NOT_STICKY

        when (intent?.action) {
            ACTION_PAUSE -> pauseListening()
            else -> if (appForeground) pauseListening() else resumeListening()
        }
        return START_STICKY
    }

    override fun onStart(owner: LifecycleOwner) {
        appForeground = true
        notificationFactory.cancelVoiceWakeAlert()
        cancelWakeAck()
        pauseListening()
    }

    override fun onStop(owner: LifecycleOwner) {
        appForeground = false
        // 前台服务还没真正建立时不要抢麦克风；START_STICKY 后台重建会走失败停止路径。
        if (!foregroundStarted) return
        // 语音页可能还在释放自己的 SpeechRecognizer；稍等片刻再抢麦克风，
        // 避免第一次唤醒后服务一直收到 ERROR_AUDIO/BUSY，后面叫不应。
        mainHandler.postDelayed({
            if (!appForeground && !destroyed) resumeListening()
        }, BACKGROUND_RESUME_DELAY_MS)
    }

    override fun onDestroy() {
        destroyed = true
        paused = true
        restartToken++
        mainHandler.removeCallbacksAndMessages(null)
        cancelWakeAck()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        serviceScope.cancel()
        runCatching { ProcessLifecycleOwner.get().lifecycle.removeObserver(this) }
        cancelListening()
        destroyRecognizer()
        runCatching { notificationFactory.cancelVoiceWakeAlert() }
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        super<Service>.onDestroy()
    }

    private fun startForegroundIfNeeded(): Boolean {
        if (foregroundStarted) return true
        if (!notificationsEnabled(this)) {
            logger.w(TAG, "voice wake notification disabled, stopping")
            stopSelf()
            return false
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        return runCatching {
            ServiceCompat.startForeground(
                this,
                VoiceWakeContract.NOTIFICATION_ID,
                notificationFactory.voiceWakeNotification(
                    paused = paused,
                    message = lastError,
                    phrase = wakePhrase,
                ),
                type,
            )
            foregroundStarted = true
            notifiedState = notificationStateKey()
        }.onFailure {
            logger.e(TAG, "voice wake startForeground failed", it)
            stopSelf()
        }.isSuccess
    }

    private fun resumeListening() {
        if (destroyed) return
        paused = false
        if (!micPermissionGranted()) {
            lastError = "缺少麦克风权限，去 App 里重新开启语音唤醒"
            updateNotification()
            scheduleResumeCheck()
            return
        }
        if (!micAppOpAllowed()) {
            lastError = "系统麦克风总开关关闭，打开后再试"
            updateNotification()
            scheduleResumeCheck()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            lastError = "系统语音识别不可用"
            updateNotification()
            scheduleResumeCheck()
            return
        }
        lastError = null
        startListening()
    }

    private fun pauseListening() {
        if (destroyed) return
        paused = true
        restartToken++
        cancelListening()
        destroyRecognizer()
        updateNotification()
        schedulePauseWatchdog()
    }

    private fun startListening() {
        if (destroyed || paused) return
        if (listening) return
        val speech = ensureRecognizer() ?: run {
            lastError = "语音识别启动失败，稍后自动重试"
            updateNotification()
            scheduleRestart(5_000L)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 300L)
            if (usingOnDevice) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        lastError = null
        listening = true
        partialWakeText = null
        updateNotification()
        val watchdogToken = restartToken
        runCatching { speech.startListening(intent) }
            .onSuccess {
                // 个别系统语音服务出错后不回调；超时主动取消，避免永久卡在「正在听」。
                mainHandler.postDelayed({
                    if (!paused && !destroyed && listening && watchdogToken == restartToken) {
                        val partialHit = partialWakeText
                        if (partialHit != null) {
                            logger.w(TAG, "speech listen watchdog timeout, using partial wake text")
                            handleWake(partialHit)
                        } else {
                            logger.w(TAG, "speech listen watchdog timeout, restarting")
                            cancelListening()
                            destroyRecognizer()
                            scheduleRestart(200L)
                        }
                    }
                }, LISTEN_WATCHDOG_MS)
            }
            .onFailure {
                listening = false
                lastError = "语音识别启动失败，稍后自动重试"
                updateNotification()
                scheduleRestart(3_000L)
            }
    }

    private fun cancelListening() {
        listening = false
        partialWakeText = null
        restartToken++
        runCatching { recognizer?.cancel() }
    }

    private fun scheduleRestart(delayMillis: Long) {
        val token = ++restartToken
        mainHandler.postDelayed({
            if (token == restartToken && !paused && !destroyed) {
                startListening()
            }
        }, delayMillis)
    }

    /** 权限/系统服务暂时不可用时，低频重查，用户改完系统设置后能自己恢复。 */
    private fun scheduleResumeCheck(delayMillis: Long = 30_000L) {
        val token = ++restartToken
        mainHandler.postDelayed({
            if (token == restartToken && !paused && !destroyed) {
                resumeListening()
            }
        }, delayMillis)
    }

    /**
     * 兜底：万一某些 ROM 没正确回调 ProcessLifecycle 的 onStop，服务会一直停在暂停态。
     * 定时用真实前台状态校正；只有确认 App 不在前台才恢复监听。
     */
    private fun schedulePauseWatchdog() {
        val token = ++pauseWatchdogToken
        mainHandler.postDelayed({
            if (token != pauseWatchdogToken || destroyed) return@postDelayed
            val foregroundNow = ProcessLifecycleOwner.get().lifecycle.currentState
                .isAtLeast(Lifecycle.State.STARTED)
            appForeground = foregroundNow
            if (!foregroundNow && paused) {
                logger.w(TAG, "wake paused too long while app background, resuming")
                resumeListening()
            } else if (paused) {
                schedulePauseWatchdog()
            }
        }, PAUSE_WATCHDOG_MS)
    }

    private fun bestWakeHit(texts: List<String>): String? =
        texts
            .filter { VoiceWakePhrase.containsWakeWord(it, wakePhrase) }
            .maxByOrNull { commandLength(it) }

    private fun commandLength(text: String): Int =
        VoiceWakePhrase.commandAfterWakeWord(text, wakePhrase).length

    private fun handleWake(text: String) {
        val command = VoiceWakePhrase.commandAfterWakeWord(text, wakePhrase)
        logger.d(TAG, "wake word detected, commandLength=${command.length}")
        paused = true
        restartToken++
        cancelListening()
        destroyRecognizer()
        lastError = null
        updateNotification()
        schedulePauseWatchdog()
        speakAckThenLaunch(command)
        // 如果系统没让 Activity 起来，至少恢复监听，避免服务一直停在「已唤醒」。
        mainHandler.postDelayed({
            if (!appForeground && paused) {
                notificationFactory.cancelVoiceWakeAlert()
                resumeListening()
            }
        }, WAKE_LAUNCH_TIMEOUT_MS)
    }

    /** 先回应「我在」，说完再拉起语音页；TTS 不可用时退回静默拉起。 */
    private fun speakAckThenLaunch(command: String) {
        cancelWakeAck()
        val token = ++ackToken
        ackCommand = command
        ackLaunched = false
        val engine = tts
        if (!ttsReady || engine == null) {
            launchAfterAck(token, command, ACK_FALLBACK_GAP_MS)
            return
        }
        val utteranceId = "voice-wake-ack-$token"
        ackUtteranceId = utteranceId
        val result = runCatching {
            engine.speak(ACK_TEXT, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            ackUtteranceId = null
            launchAfterAck(token, command, ACK_FALLBACK_GAP_MS)
            return
        }
        // 极少数 TTS 引擎不回调 onDone；超时后照常打开语音页。
        mainHandler.postDelayed({
            if (token == ackToken && !ackLaunched) {
                launchAfterAck(token, command, 0L)
            }
        }, ACK_TIMEOUT_MS)
    }

    private fun onAckFinished(utteranceId: String?, success: Boolean) {
        if (destroyed || appForeground) return
        if (utteranceId == null || utteranceId != ackUtteranceId) return
        val token = ackToken
        val command = ackCommand.orEmpty()
        ackUtteranceId = null
        launchAfterAck(token, command, if (success) ACK_GAP_MS else 0L)
    }

    private fun launchAfterAck(token: Int, command: String, delayMillis: Long) {
        if (destroyed || appForeground || token != ackToken || ackLaunched) return
        ackLaunched = true
        mainHandler.postDelayed({
            if (token == ackToken && !destroyed) {
                ackUtteranceId = null
                ackCommand = null
                launchVoicePage(command)
            }
        }, delayMillis)
    }

    private fun cancelWakeAck() {
        ackToken++
        ackLaunched = false
        ackUtteranceId = null
        ackCommand = null
        runCatching { tts?.stop() }
    }

    private fun initTts() {
        if (tts != null) return
        val created = runCatching {
            TextToSpeech(this) { status ->
                mainHandler.post {
                    if (destroyed) return@post
                    if (status == TextToSpeech.SUCCESS) {
                        val language = runCatching {
                            tts?.setLanguage(Locale.SIMPLIFIED_CHINESE)
                        }.getOrNull()
                        if (language == TextToSpeech.LANG_MISSING_DATA ||
                            language == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            runCatching { tts?.setLanguage(Locale.getDefault()) }
                        }
                        runCatching { tts?.setSpeechRate(1.02f) }
                        runCatching { tts?.setPitch(1.0f) }
                        ttsReady = tts != null
                    } else {
                        ttsReady = false
                        logger.w(TAG, "TTS init failed: $status")
                    }
                }
            }
        }.getOrNull()
        if (created == null) {
            ttsReady = false
            logger.w(TAG, "TTS create failed")
            return
        }
        runCatching {
            created.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    mainHandler.post { onAckFinished(utteranceId, success = true) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post { onAckFinished(utteranceId, success = false) }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    mainHandler.post { onAckFinished(utteranceId, success = false) }
                }
            })
        }
        tts = created
    }

    private fun launchVoicePage(command: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent().setClassName(packageName, "com.niupitang.app.MainActivity")
        val intent = launch.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(VoiceWakeContract.EXTRA_VOICE_WAKE, true)
            putExtra(VoiceWakeContract.EXTRA_VOICE_TEXT, command)
        }
        runCatching { startActivity(intent) }
            .onFailure { logger.w(TAG, "startActivity from voice wake failed", it) }
        // 后台启动 Activity 可能被 ROM 拦截；稍等片刻仍未回前台，再用高优先级通知兜底。
        mainHandler.postDelayed({
            if (!appForeground && !destroyed) {
                runCatching { notificationFactory.showVoiceWakeAlert(command, wakePhrase) }
                    .onFailure { logger.w(TAG, "voice wake alert notification failed", it) }
            }
        }, WAKE_ALERT_DELAY_MS)
    }

    private fun updateNotification() {
        if (!foregroundStarted) return
        val state = notificationStateKey()
        if (state == notifiedState) return
        runCatching {
            notificationFactory.notify(
                VoiceWakeContract.NOTIFICATION_ID,
                notificationFactory.voiceWakeNotification(
                    paused = paused,
                    message = lastError,
                    phrase = wakePhrase,
                ),
            )
        }.onSuccess {
            notifiedState = state
        }
    }

    private fun notificationStateKey(): String {
        val phase = when {
            lastError != null -> "error:$lastError"
            paused -> "paused"
            else -> "listening"
        }
        return "$wakePhrase|$phase"
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        recognizer?.let { return it }
        val onDeviceAvailable = !disableOnDevice &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(this) }.getOrDefault(false)
        val created = runCatching {
            if (onDeviceAvailable) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this).also { usingOnDevice = true }
            } else {
                SpeechRecognizer.createSpeechRecognizer(this).also { usingOnDevice = false }
            }
        }.getOrElse {
            usingOnDevice = false
            runCatching { SpeechRecognizer.createSpeechRecognizer(this) }.getOrNull()
        } ?: return null
        created.setRecognitionListener(listener)
        recognizer = created
        return created
    }

    private fun destroyRecognizer() {
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun micPermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun micAppOpAllowed(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_RECORD_AUDIO,
                Process.myUid(),
                packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_RECORD_AUDIO,
                Process.myUid(),
                packageName,
            )
        }
        return mode != AppOpsManager.MODE_IGNORED && mode != AppOpsManager.MODE_ERRORED
    }

    companion object {
        private const val TAG = "VoiceWakeService"
        private const val WAKE_LAUNCH_TIMEOUT_MS = 20_000L
        private const val WAKE_ALERT_DELAY_MS = 1_200L
        private const val LISTEN_WATCHDOG_MS = 15_000L
        private const val ACK_TEXT = "我在"
        private const val ACK_TIMEOUT_MS = 2_500L
        private const val ACK_GAP_MS = 350L
        private const val ACK_FALLBACK_GAP_MS = 120L
        private const val BACKGROUND_RESUME_DELAY_MS = 300L
        private const val PAUSE_WATCHDOG_MS = 6_000L
        private const val ACTION_START = "com.niupitang.action.START_VOICE_WAKE"
        private const val ACTION_PAUSE = "com.niupitang.action.PAUSE_VOICE_WAKE"
        private const val ACTION_STOP = "com.niupitang.action.STOP_VOICE_WAKE"

        /** 只允许在主界面/设置页可见时调用；确保麦克风前台服务满足 while-in-use 限制。 */
        fun start(context: Context) {
            if (!ready(context)) {
                stop(context)
                return
            }
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, VoiceWakeService::class.java).setAction(ACTION_START),
                )
            }
        }

        /** App 回到前台时暂停监听，但保留服务与常驻通知。 */
        fun pause(context: Context) {
            if (!ready(context)) {
                stop(context)
                return
            }
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, VoiceWakeService::class.java).setAction(ACTION_PAUSE),
                )
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, VoiceWakeService::class.java))
            }
            runCatching {
                NotificationManagerCompat.from(context)
                    .cancel(VoiceWakeContract.ALERT_NOTIFICATION_ID)
            }
        }

        private fun ready(context: Context): Boolean {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            return notificationsEnabled(context)
        }

        /** 常驻通知是麦克风前台服务的可见性和关闭入口；渠道被单独关掉时也不允许开启。 */
        fun notificationsEnabled(context: Context): Boolean {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return true
                val channel = runCatching {
                    manager.getNotificationChannel(VoiceWakeContract.CHANNEL_ONGOING)
                }.getOrNull()
                if (channel?.importance == NotificationManager.IMPORTANCE_NONE) return false
            }
            return true
        }
    }
}
