package com.niupitang.feature.settings

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import com.niupitang.domain.engine.CHANNEL_ONGOING
import com.niupitang.service.alarmcore.NotificationFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

enum class PermissionState { OK, MISSING, MANUAL }

data class PermissionStatus(
    val key: String,
    val title: String,
    val human: String,
    val state: PermissionState,
)

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationFactory: NotificationFactory,
) : ViewModel() {
    private val _statuses = MutableStateFlow(emptyList<PermissionStatus>())
    val statuses: StateFlow<List<PermissionStatus>> = _statuses.asStateFlow()

    init { refresh() }

    fun refresh() {
        // 用户可能刚授予「勿扰访问权限」，此时补建穿透渠道。
        runCatching { notificationFactory.createChannels() }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val notifications = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        val fullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            nm.canUseFullScreenIntent()
        } else true
        val overlay = Settings.canDrawOverlays(context)
        val battery = pm.isIgnoringBatteryOptimizations(context.packageName)
        val dnd = runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
        val channel = nm.getNotificationChannel(CHANNEL_ONGOING)
        // 全屏 Intent 只有在渠道重要性为 HIGH 时才会被系统放行；
        // 仅「未关闭」还不够，必须明确检查 >= HIGH。
        val channelOk = channel != null && channel.importance >= NotificationManager.IMPORTANCE_HIGH
        val location = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val microphone = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val calendar = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        val backgroundLocation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        _statuses.value = listOf(
            PermissionStatus(
                "notifications",
                "允许通知",
                "不让提醒在通知栏里消失；强提醒还要靠它兜底。",
                if (notifications) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "channel",
                "强提醒渠道为高重要性",
                "「提醒进行中」渠道必须是高重要性，否则全屏提醒会被系统忽略。",
                if (channelOk) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "exact",
                "精确闹钟",
                "到点准不准就看它。拒绝后会降级，误差可能变大。",
                if (exact) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "fullscreen",
                "锁屏全屏提醒",
                "锁屏时也能把提醒页弹出来；没有时仍会保留常驻通知。",
                if (fullScreen) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "overlay",
                "悬浮窗兜底",
                "系统拦截后台弹页时，直接把完整提醒页画在屏幕上；拉丝/糊住档建议开启。",
                if (overlay) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "dnd",
                "勿扰穿透（糊住档）",
                "糊住档会申请穿透勿扰；未授权时降级为普通高重要性提醒，不会静默失败。",
                if (dnd) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "battery",
                "电池白名单",
                "不让系统半夜把闹钟掐掉；国产 ROM 还需手动允许自启动。",
                if (battery) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "microphone",
                "麦克风（语音加任务 / 语音唤醒）",
                "语音加任务只在你点麦克风时录音；开启可选语音唤醒后，离开 App 会用系统语音服务听自定义唤醒词（默认「小唐小唐」）。",
                if (microphone) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "calendar",
                "日历（日历联动）",
                "只读取事件标题和起止时间，用于会前 10 分钟建议和会议中静默；默认关闭。",
                if (calendar) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "background_location",
                "后台位置（位置提醒）",
                "到公司/到家/离开某地触发提醒需要「始终允许」定位；只在保存地点附近判断，不上传位置。",
                if (backgroundLocation) PermissionState.OK else PermissionState.MISSING,
            ),
            PermissionStatus(
                "location",
                "定位权限（实验室）",
                "仅模拟定位模块需要；不开实验室可以忽略。",
                if (location) PermissionState.OK else PermissionState.MANUAL,
            ),
            PermissionStatus(
                "autostart",
                "自启动 / 后台运行",
                "系统不提供统一查询，请在厂商设置里允许牛皮糖自启动、后台运行。",
                PermissionState.MANUAL,
            ),
            PermissionStatus(
                "boot",
                "重启后重排",
                "已声明 RECEIVE_BOOT_COMPLETED；被「强行停止」后需手动打开一次。",
                PermissionState.OK,
            ),
        )
    }
}
