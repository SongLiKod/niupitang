package com.niupitang.service.alarmcore

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.niupitang.core.common.VoiceWakeContract
import com.niupitang.domain.engine.Presentation
import com.niupitang.domain.engine.SoundMode
import com.niupitang.domain.engine.CHANNEL_ONGOING
import com.niupitang.domain.engine.CHANNEL_ONGOING_SILENT
import com.niupitang.domain.engine.CHANNEL_PRE
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.GeoReminder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationFactory @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createChannels() {
        val ongoing = ongoingChannel(CHANNEL_ONGOING, "提醒进行中")
        val ongoingSilent = ongoingChannel(CHANNEL_ONGOING_SILENT, "提醒进行中（静音）").apply {
            description = "静音窗口内仍保留全屏与常驻提醒，但不出声、不振动"
            enableVibration(false)
            vibrationPattern = null
        }
        val fullscreenAlert = NotificationChannel(
            CHANNEL_FULLSCREEN_ALERT,
            "全屏提醒拉起",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "锁屏时用系统全屏通知拉起全屏提醒页；不出声、不重复振动"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val pre = NotificationChannel(
            CHANNEL_PRE,
            "预提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "提前几分钟的轻提醒，可划掉、无声"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val digest = NotificationChannel(
            DIGEST_CHANNEL_L1,
            "今日概览（糖霜）",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "每日概览：低优先级静默通知，不打扰"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val digestL2 = NotificationChannel(
            DIGEST_CHANNEL_L2,
            "今日概览（粘手）",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "每日概览：顶部弹出并振动，不出声"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 220, 350)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val digestL3 = NotificationChannel(
            DIGEST_CHANNEL_L3,
            "今日概览（拉丝）",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "每日概览：全屏唤起并响系统闹钟音"
            setSound(alarmSound, alarmAttributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 220, 350)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val digestL4 = NotificationChannel(
            DIGEST_CHANNEL_L4,
            "今日概览（糊住）",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "每日概览：全屏唤起、闹钟音；获得授权时尝试穿透勿扰"
            setSound(alarmSound, alarmAttributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 220, 350)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val health = NotificationChannel(
            "system_health",
            "权限提醒",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "白名单失效、节假日数据过期等系统健康提示"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val guard = NotificationChannel(
            CHANNEL_GUARD,
            "后台守护",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "常驻低优先级通知；让提醒服务在划掉后台后仍尽量活着"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val muteStatus = NotificationChannel(
            CHANNEL_MUTE_STATUS,
            "临时静音",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "临时静音结束时提示提醒已恢复"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val voiceWake = NotificationChannel(
            VoiceWakeContract.CHANNEL_ONGOING,
            "语音唤醒",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "开启语音唤醒后常驻；提醒你麦克风正在等待自定义唤醒词"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val voiceWakeAlert = NotificationChannel(
            VoiceWakeContract.CHANNEL_ALERT,
            "语音唤醒提示",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "听到唤醒词后，尝试把语音页带到前台"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val geoReminder = NotificationChannel(
            GEO_CHANNEL,
            "位置提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "到达或离开保存地点时提醒；只在本地判断位置"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val reminderGroup = NotificationChannel(
            GROUP_CHANNEL,
            "催办汇总",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "多条提醒同时催办时的汇总与批量处理；不额外发声"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannels(
            listOf(
                ongoing,
                ongoingSilent,
                fullscreenAlert,
                pre,
                digest,
                digestL2,
                digestL3,
                digestL4,
                health,
                guard,
                muteStatus,
                voiceWake,
                voiceWakeAlert,
                geoReminder,
                reminderGroup,
            ),
        )
        // 穿透勿扰渠道需要「勿扰访问权限」。权限拿到后再创建，避免渠道在
        // 无权限时以 bypassDnd=false 固化，之后无法调高。
        ensureBypassChannel()
        ensureDigestBypassChannel()
        // 老版本使用 alarm_ongoing；它的重要性可能已被设为非 HIGH，导致
        // Full-Screen Intent 被系统静默忽略。清掉旧渠道，避免两套同名渠道。
        runCatching { manager.deleteNotificationChannel("alarm_ongoing") }
    }

    private fun ongoingChannel(id: String, title: String): NotificationChannel =
        NotificationChannel(id, title, NotificationManager.IMPORTANCE_HIGH).apply {
            description = "不可划掉的强提醒；只有完成、稍后或跳过才会停止"
            setShowBadge(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 220, 350)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

    private fun ensureBypassChannel() {
        if (!dndAccessGranted()) return
        if (manager.getNotificationChannel(CHANNEL_ONGOING_BYPASS) != null) return
        runCatching {
            manager.createNotificationChannel(
                ongoingChannel(CHANNEL_ONGOING_BYPASS, "提醒进行中（穿透勿扰）").apply {
                    setBypassDnd(true)
                }
            )
        }
    }

    private fun ensureDigestBypassChannel() {
        if (!dndAccessGranted()) return
        if (manager.getNotificationChannel(DIGEST_CHANNEL_L4_BYPASS) != null) return
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        runCatching {
            manager.createNotificationChannel(
                NotificationChannel(
                    DIGEST_CHANNEL_L4_BYPASS,
                    "今日概览（糊住·穿透勿扰）",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "每日概览：全屏唤起、闹钟音并穿透勿扰"
                    setSound(alarmSound, alarmAttributes)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 350, 220, 350)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                },
            )
        }
    }

    /** 是否已授予「勿扰访问权限」。未授权时 L4 降级为普通高优先级提醒。 */
    fun dndAccessGranted(): Boolean =
        runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)

    private fun canUseBypassChannel(): Boolean {
        if (!dndAccessGranted()) return false
        ensureBypassChannel()
        return runCatching {
            manager.getNotificationChannel(CHANNEL_ONGOING_BYPASS)?.canBypassDnd() == true
        }.getOrDefault(false)
    }

    fun ongoingNotification(task: Task, presentation: Presentation, attempt: Int): Notification {
        val content = alarmPendingIntent(task.id, attempt, 100)
        val channelId = if (presentation.bypassDnd && canUseBypassChannel()) {
            CHANNEL_ONGOING_BYPASS
        } else {
            presentation.channelId
        }
        val status = reminderStatusLine(attempt)
        val detail = buildString {
            append(status)
            task.note?.trim()?.takeIf { it.isNotEmpty() }?.let { note ->
                append('\n')
                append(note)
            }
            append("\n点一下打开提醒页，可完成、稍后或跳过")
        }
        val accent = if (presentation.alertTint) 0xFFC0452F.toInt() else 0xFFC87A33.toInt()
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle(task.title)
            .setContentText(status)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(detail)
                    .setSummaryText("第 $attempt 次提醒"),
            )
            .setContentIntent(content)
            .setOngoing(presentation.ongoing)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(if (presentation.ongoing) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(accent)
            .addAction(action(task.id, ReminderAction.COMPLETE, "完成", 1))
            .addAction(action(task.id, ReminderAction.SNOOZE, "稍后 ${task.snoozeMinutes} 分钟", 2))
            .addAction(action(task.id, ReminderAction.SKIP, "跳过今天", 3))
            .addAction(action(task.id, ReminderAction.GIVE_UP, "今天别再响", 4))
            .setGroup(GROUP_REMINDERS)
        if (presentation.sound == SoundMode.VIBRATE) {
            builder.setVibrate(longArrayOf(0, 350, 220, 350))
        }
        if (presentation.fullScreen) {
            // Android 14+ 若未授予「全屏通知」权限，系统会忽略该字段，但仍保留通知本身。
            builder.setFullScreenIntent(content, true)
        }
        return builder.build()
    }

    /** 锁屏专用：单独一条高重要性通知负责触发系统 fullScreenIntent，避免前台服务通知更新吞掉全屏拉起。 */
    fun fullScreenAlertNotification(task: Task, attempt: Int): Notification {
        val content = alarmPendingIntent(task.id, attempt, 100)
        return NotificationCompat.Builder(context, CHANNEL_FULLSCREEN_ALERT)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle(task.title)
            .setContentText(reminderStatusLine(attempt))
            .setContentIntent(content)
            .setFullScreenIntent(content, true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFC87A33.toInt())
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setGroup(GROUP_REMINDERS)
            .setTimeoutAfter(120_000L)
            .build()
    }

    fun postFullScreenAlert(taskId: Long, task: Task, attempt: Int) {
        notify(fullScreenAlertId(taskId), fullScreenAlertNotification(task, attempt))
    }

    fun fullScreenAlertId(taskId: Long): Int = 0x40000000 or stableId(taskId)

    private fun reminderStatusLine(attempt: Int): String = when {
        attempt <= 1 -> "到点啦 · 别装没看见"
        attempt == 2 -> "还在等你 · 第 2 次提醒"
        attempt == 3 -> "第 3 次了 · 真的该处理了"
        else -> "第 $attempt 次了 · 我还在等你"
    }

    fun preAlertNotification(task: Task): Notification {
        val content = alarmPendingIntent(task.id, 1, 100)
        return NotificationCompat.Builder(context, CHANNEL_PRE)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("提前提醒：${task.title}")
            .setContentText("${task.preAlertMinutes} 分钟后到点，先准备一下")
            .setContentIntent(content)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    fun digestNotification(
        count: Int,
        lines: List<String>,
        level: StrengthLevel = StrengthLevel.L1,
    ): Notification {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setClassName(context.packageName, "com.niupitang.app.MainActivity")
        val contentIntent = PendingIntent.getActivity(
            context,
            REQUEST_DAILY_DIGEST,
            launch.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (count == 0) "今天没有待办，轻松一下" else "今天糖没黏上 $count 件事"
        val shown = lines.take(MAX_DIGEST_LINES)
        val more = count - shown.size
        val inbox = NotificationCompat.InboxStyle().setBigContentTitle(title)
        shown.forEach { inbox.addLine(it) }
        if (more > 0) inbox.addLine("…还有 $more 件")
        val summary = when {
            count == 0 -> "今天干净，糖没黏上任何事。"
            else -> shown.joinToString("；") + if (more > 0) "；等 $count 件" else ""
        }
        val channelId = when (level) {
            StrengthLevel.L1 -> DIGEST_CHANNEL_L1
            StrengthLevel.L2 -> DIGEST_CHANNEL_L2
            StrengthLevel.L3 -> DIGEST_CHANNEL_L3
            StrengthLevel.L4 -> {
                ensureDigestBypassChannel()
                if (manager.getNotificationChannel(DIGEST_CHANNEL_L4_BYPASS)?.canBypassDnd() == true) {
                    DIGEST_CHANNEL_L4_BYPASS
                } else {
                    DIGEST_CHANNEL_L4
                }
            }
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(inbox)
            .setContentIntent(contentIntent)
            .setNumber(count)
            .setAutoCancel(true)
            .setCategory(
                if (level >= StrengthLevel.L3) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_REMINDER
                },
            )
            .setPriority(
                if (level == StrengthLevel.L1) {
                    NotificationCompat.PRIORITY_LOW
                } else {
                    NotificationCompat.PRIORITY_HIGH
                },
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFF9A521F.toInt())
        if (level >= StrengthLevel.L2) {
            builder.setVibrate(longArrayOf(0, 350, 220, 350))
        }
        if (level >= StrengthLevel.L3) {
            builder.setFullScreenIntent(contentIntent, true)
        }
        return builder.build()
    }

    fun healthNotification(message: String): Notification =
        NotificationCompat.Builder(context, "system_health")
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("牛皮糖需要你看一眼")
            .setContentText(message)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

    fun muteEndedNotification(): Notification {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setClassName(context.packageName, "com.niupitang.app.MainActivity")
        val contentIntent = PendingIntent.getActivity(
            context,
            REQUEST_MUTE_STATUS,
            launch.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_MUTE_STATUS)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("静音结束，提醒已恢复")
            .setContentText("接下来按原规则继续提醒你")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFC87A33.toInt())
            .build()
    }

    /**
     * 后台守护服务的常驻通知。低重要性、无声，只负责让用户知道
     * 「牛皮糖还在守」，同时把系统对前台服务的可见性留住。
     */
    fun guardNotification(): Notification {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                7002,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        return NotificationCompat.Builder(context, CHANNEL_GUARD)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("牛皮糖在后台守着")
            .setContentText("到点会自己跳出来；别在系统设置里「强行停止」我。")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "到点会自己跳出来。普通划掉后台也能继续守；" +
                        "但「强行停止」会清空系统闹钟，这是 Android 的限制。"
                )
            )
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFC87A33.toInt())
            .apply { contentIntent?.let(::setContentIntent) }
            .build()
    }

    /** 强提醒到点时发现全屏通道和悬浮窗都没有权限，给用户一个可点击的入口。 */
    fun fullScreenPermissionNotification(): Notification {
        val target = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(
                android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                android.net.Uri.parse("package:${context.packageName}"),
            )
        } else {
            Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:${context.packageName}"),
            )
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(
            context,
            7001,
            target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, "system_health")
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("全屏提醒被系统拦住了")
            .setContentText("点一下开启「全屏通知」；否则强提醒只会响铃。")
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .build()
    }

    /** L4 申请了穿透勿扰但用户还没授权：给一个可点击去授权的入口，不静默失败。 */
    fun dndPermissionNotification(): Notification {        val settingsIntent = Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(
            context,
            REQUEST_DND_PERMISSION,
            settingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, "system_health")
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("糊住档还没拿到「勿扰穿透」权限")
            .setContentText("点一下允许牛皮糖访问勿扰设置；否则只能按普通提醒响铃。")
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .build()
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun notify(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    fun cancel(id: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
    }

    fun cancelAll(taskId: Long) {
        cancel(notificationId(taskId))
        cancel(fullScreenAlertId(taskId))
        cancel(preAlertNotificationId(taskId))
        cancel(permissionNotificationId(taskId))
        cancel(dndPermissionNotificationId(taskId))
        // 兼容旧版本已经发出的通知 ID，升级后也不会残留。
        cancel(9000 + (taskId % 1000).toInt())
        cancel(9100 + taskId.toInt())
        cancel(9500 + (taskId % 100).toInt())
        cancel(9800 + (taskId % 100).toInt())
    }

    /** 语音唤醒前台服务的常驻通知；始终给出可见的关闭入口。 */
    fun voiceWakeNotification(
        paused: Boolean,
        message: String? = null,
        phrase: String = VoiceWakeContract.DEFAULT_WAKE_PHRASE,
    ): Notification {
        val content = voiceWakeActivityPendingIntent(includeWake = false, command = null)
        val disableIntent = Intent(context, VoiceWakeActionReceiver::class.java).apply {
            action = VoiceWakeContract.ACTION_DISABLE
        }
        val disable = PendingIntent.getBroadcast(
            context,
            VoiceWakeContract.NOTIFICATION_ID + 2,
            disableIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = when {
            message != null -> "语音唤醒需要注意"
            paused -> "语音唤醒已开启"
            else -> "正在听「$phrase」"
        }
        val text = message ?: if (paused) {
            "App 在前台时暂停；离开后说「$phrase」就能叫出语音加任务"
        } else {
            "说「$phrase」打开语音加任务；点此进入设置关闭"
        }
        return NotificationCompat.Builder(context, VoiceWakeContract.CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "$text\n\n开启期间会显示这条常驻通知；回到 App 会自动暂停监听。",
                ),
            )
            .setContentIntent(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFC87A33.toInt())
            .addAction(R.drawable.ic_notification_sugar, "关闭", disable)
            .build()
    }

    /** 听到唤醒词后的高一档提示；以全屏 Intent 尝试把语音页带到前台。 */
    fun voiceWakeAlertNotification(
        command: String?,
        phrase: String = VoiceWakeContract.DEFAULT_WAKE_PHRASE,
    ): Notification {
        val content = voiceWakeActivityPendingIntent(includeWake = true, command = command)
        return NotificationCompat.Builder(context, VoiceWakeContract.CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("听到「$phrase」了")
            .setContentText("点一下继续刚才那句")
            .setContentIntent(content)
            .setFullScreenIntent(content, true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(60_000L)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFC87A33.toInt())
            .build()
    }

    fun showVoiceWakeAlert(
        command: String?,
        phrase: String = VoiceWakeContract.DEFAULT_WAKE_PHRASE,
    ) {
        notify(VoiceWakeContract.ALERT_NOTIFICATION_ID, voiceWakeAlertNotification(command, phrase))
    }

    /** 到达/离开保存地点时的本地通知。 */
    fun geoReminderNotification(reminder: GeoReminder): Notification {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setClassName(context.packageName, "com.niupitang.app.MainActivity")
        val content = PendingIntent.getActivity(
            context,
            geoNotificationId(reminder.id),
            launch.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val actionText = if (reminder.trigger.name == "ENTER") "已到达" else "已离开"
        return NotificationCompat.Builder(context, GEO_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle(reminder.title)
            .setContentText(reminder.note?.takeIf { it.isNotBlank() } ?: "${actionText}设定地点")
            .setContentIntent(content)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFC87A33.toInt())
            .build()
    }

    fun geoNotificationId(id: Long): Int = 8200 + (id % 1000).toInt()

    /** 多条提醒同时催办时的通知组汇总。 */
    fun reminderGroupSummary(tasks: List<Task>): Notification {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setClassName(context.packageName, "com.niupitang.app.MainActivity")
        val content = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID,
            launch.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getBroadcast(
            context,
            SUMMARY_NOTIFICATION_ID + 10,
            Intent(context, BulkReminderActionReceiver::class.java).setAction(
                BulkReminderActionReceiver.ACTION_SNOOZE_ALL,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val complete = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID + 11,
            Intent().setClassName(
                context.packageName,
                "com.niupitang.feature.alarm.BulkCompleteActivity",
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val lines = tasks.take(6).map { it.title }
        val more = tasks.size - lines.size
        val inbox = NotificationCompat.InboxStyle()
            .setBigContentTitle("${tasks.size} 条提醒正在催")
        lines.forEach { inbox.addLine(it) }
        if (more > 0) inbox.addLine("还有 $more 条")
        val text = lines.joinToString("、") + if (more > 0) " 等 ${tasks.size} 条" else ""
        return NotificationCompat.Builder(context, GROUP_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_sugar)
            .setContentTitle("${tasks.size} 条提醒正在催")
            .setContentText(text)
            .setStyle(inbox)
            .setContentIntent(content)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFC87A33.toInt())
            .setGroup(GROUP_REMINDERS)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .addAction(R.drawable.ic_notification_sugar, "全部稍后", snooze)
            .addAction(R.drawable.ic_notification_sugar, "全部完成", complete)
            .build()
    }

    fun updateReminderGroupSummary(tasks: List<Task>) {
        if (tasks.size <= 1) {
            cancel(SUMMARY_NOTIFICATION_ID)
        } else {
            notify(SUMMARY_NOTIFICATION_ID, reminderGroupSummary(tasks))
        }
    }

    fun cancelReminderGroupSummary() {
        cancel(SUMMARY_NOTIFICATION_ID)
    }

    fun cancelVoiceWakeAlert() {
        cancel(VoiceWakeContract.ALERT_NOTIFICATION_ID)
    }

    private fun voiceWakeActivityPendingIntent(includeWake: Boolean, command: String?): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setClassName(context.packageName, "com.niupitang.app.MainActivity")
        val intent = launch.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (includeWake) {
                putExtra(VoiceWakeContract.EXTRA_VOICE_WAKE, true)
                putExtra(VoiceWakeContract.EXTRA_VOICE_TEXT, command.orEmpty())
            }
        }
        return PendingIntent.getActivity(
            context,
            if (includeWake) VoiceWakeContract.ALERT_NOTIFICATION_ID else VoiceWakeContract.NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_GUARD = "system_guard"
        const val CHANNEL_ONGOING_BYPASS = "alarm_ongoing_bypass_v1"
        const val CHANNEL_MUTE_STATUS = "mute_status"
        const val CHANNEL_FULLSCREEN_ALERT = "alarm_fullscreen_alert_v1"
        const val DIGEST_CHANNEL_L1 = "daily_digest_l1"
        const val DIGEST_CHANNEL_L2 = "daily_digest_l2"
        const val DIGEST_CHANNEL_L3 = "daily_digest_l3"
        const val DIGEST_CHANNEL_L4 = "daily_digest_l4"
        const val DIGEST_CHANNEL_L4_BYPASS = "daily_digest_l4_bypass"
        const val GEO_CHANNEL = "geo_reminder"
        const val GROUP_CHANNEL = "reminder_group"
        const val GROUP_REMINDERS = "niupitang_reminders"
        const val SUMMARY_NOTIFICATION_ID = 7199
        const val GUARD_NOTIFICATION_ID = 7002
        private const val REQUEST_DND_PERMISSION = 7003
        private const val REQUEST_DAILY_DIGEST = 7004
        private const val REQUEST_MUTE_STATUS = 7005
        private const val MAX_DIGEST_LINES = 8
    }

    fun notificationId(taskId: Long): Int = 0x10000000 or stableId(taskId)

    fun preAlertNotificationId(taskId: Long): Int = 0x20000000 or stableId(taskId)

    /** 全屏/勿扰权限等与任务绑定的健康通知，任务结束后一并清理。 */
    fun permissionNotificationId(taskId: Long): Int = 0x30000000 or stableId(taskId)

    fun dndPermissionNotificationId(taskId: Long): Int = 0x31000000 or stableId(taskId)

    /** 把 Long taskId 稳定折叠成 28 位；避免 taskId % 100 带来的跨任务通知串号。 */
    private fun stableId(taskId: Long): Int {
        var x = taskId xor (taskId ushr 32)
        x *= 0x9E3779B97F4A7C15uL.toLong()
        x = x xor (x ushr 32)
        return x.toInt() and 0x0FFFFFFF
    }

    /**
     * PendingIntent requestCode：任务维度用稳定哈希，再叠加用途槽位，
     * 避免 `taskId % 100` 在任务多时相互覆盖。
     */
    fun requestCode(taskId: Long, slot: Int): Int =
        (stableId(taskId) xor (slot * 0x01000000)) and 0x7FFFFFFF

    private fun alarmPendingIntent(taskId: Long, attempt: Int, requestBase: Int): PendingIntent {
        val intent = Intent().apply {
            setClassName(context.packageName, "com.niupitang.feature.alarm.AlarmActivity")
            putExtra("taskId", taskId)
            putExtra("attempt", attempt)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            requestCode(taskId, requestBase),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun action(taskId: Long, action: ReminderAction, title: String, request: Int): NotificationCompat.Action {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = AlarmReceiver.ACTION_TASK_ACTION
            putExtra(AlarmReceiver.EXTRA_TASK_ID, taskId)
            putExtra(AlarmReceiver.EXTRA_ACTION, action.name)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode(taskId, 10 + request),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(0, title, pi).build()
    }

    private fun canUseFullScreen(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.canUseFullScreenIntent()
        } else {
            true
        }

    fun fullScreenAllowed(): Boolean = canUseFullScreen()
}
