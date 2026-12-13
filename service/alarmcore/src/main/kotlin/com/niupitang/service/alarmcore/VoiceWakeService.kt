package com.niupitang.service.alarmcore

import android.Manifest
import android.app.AppOpsManager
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
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * 可选的后台语音唤醒。
 *
 * 用系统 [SpeechRecognizer] 做轻量常驻监听，不引入第三方热词模型：
 * - 只匹配句首的「牛皮糖 / 小牛皮糖」，避免聊天误唤醒；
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

    private val mainHandler = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var disableOnDevice = false
    private var paused = true
    private var foregroundStarted = false
    private var listening = false
    private var destroyed = false
    private var appForeground = true
    private var restartToken = 0
    private var lastError: String? = null
    private var notifiedState: String? = null

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: android.os.Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            listening = false
            if (paused || destroyed) return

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
                -> scheduleRestart(250L)

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    lastError = "系统语音服务没有麦克风权限，去权限自检里检查"
                    updateNotification()
                    scheduleRestart(15_000L)
                }

                SpeechRecognizer.ERROR_AUDIO -> {
                    lastError = "麦克风被占用或系统麦克风开关关闭，稍后自动重试"
                    updateNotification()
                    scheduleRestart(3_000L)
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleRestart(2_000L)
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER,
                -> scheduleRestart(5_000L)

                SpeechRecognizer.ERROR_CLIENT -> scheduleRestart(1_000L)
                else -> scheduleRestart(2_000L)
            }
        }

        override fun onResults(results: android.os.Bundle?) {
            listening = false
            if (paused || destroyed) return
            val texts = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                .orEmpty()
            val hit = texts.firstOrNull { VoiceWakePhrase.containsWakeWord(it) }
            if (hit != null) {
                handleWake(hit)
            } else {
                scheduleRestart(300L)
            }
        }

        override fun onPartialResults(partialResults: android.os.Bundle?) = Unit
        override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
    }

    override fun onCreate() {
        super<Service>.onCreate()
        runCatching { notificationFactory.createChannels() }
        appForeground = ProcessLifecycleOwner.get().lifecycle.currentState
            .isAtLeast(Lifecycle.State.STARTED)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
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
        pauseListening()
    }

    override fun onStop(owner: LifecycleOwner) {
        appForeground = false
        // 前台服务还没真正建立时不要抢麦克风；START_STICKY 后台重建会走失败停止路径。
        if (foregroundStarted) resumeListening()
    }

    override fun onDestroy() {
        destroyed = true
        paused = true
        restartToken++
        mainHandler.removeCallbacksAndMessages(null)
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
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        return runCatching {
            ServiceCompat.startForeground(
                this,
                VoiceWakeContract.NOTIFICATION_ID,
                notificationFactory.voiceWakeNotification(paused = paused, message = lastError),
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
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 500L)
            if (usingOnDevice) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        lastError = null
        listening = true
        updateNotification()
        val watchdogToken = restartToken
        runCatching { speech.startListening(intent) }
            .onSuccess {
                // 个别系统语音服务出错后不回调；超时主动取消，避免永久卡在「正在听」。
                mainHandler.postDelayed({
                    if (!paused && !destroyed && listening && watchdogToken == restartToken) {
                        logger.w(TAG, "speech listen watchdog timeout, restarting")
                        cancelListening()
                        scheduleRestart(400L)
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

    private fun handleWake(text: String) {
        val command = VoiceWakePhrase.commandAfterWakeWord(text)
        logger.d(TAG, "wake word detected, commandLength=${command.length}")
        paused = true
        restartToken++
        cancelListening()
        destroyRecognizer()
        lastError = null
        updateNotification()
        launchVoicePage(command)
        // 如果系统没让 Activity 起来，至少恢复监听，避免服务一直停在「已唤醒」。
        mainHandler.postDelayed({
            if (!appForeground && paused) {
                notificationFactory.cancelVoiceWakeAlert()
                resumeListening()
            }
        }, WAKE_LAUNCH_TIMEOUT_MS)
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
                runCatching { notificationFactory.showVoiceWakeAlert(command) }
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
                notificationFactory.voiceWakeNotification(paused = paused, message = lastError),
            )
        }.onSuccess {
            notifiedState = state
        }
    }

    private fun notificationStateKey(): String = when {
        lastError != null -> "error:$lastError"
        paused -> "paused"
        else -> "listening"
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
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
}
