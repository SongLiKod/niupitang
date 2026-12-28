package com.niupitang.service.alarmcore

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.niupitang.core.common.AlarmDisplayState
import com.niupitang.domain.model.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 三层策略：Full-Screen Intent（通知侧）→ 直接 startActivity → 完整提醒悬浮窗。
 * 系统允许 FSI/后台启动时会看到 Activity；被 MIUI/HyperOS 拦截时，
 * 1.6 秒后由 [AlarmOverlayController] 把提醒页直接画到屏幕上。
 */
@Singleton
class AlarmActivityLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val overlayController: AlarmOverlayController,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val pendingOverlay = ConcurrentHashMap<Long, Runnable>()

    fun show(task: Task, attempt: Int) {
        // 新一轮提醒：清掉上一轮的「已处理」标记，否则新 Activity 会被误判为过期。
        AlarmDisplayState.clearDismissed(task.id)
        if (AlarmDisplayState.isShown(task.id)) return
        val intent = Intent().apply {
            setClassName(context.packageName, "com.niupitang.feature.alarm.AlarmActivity")
            putExtra("taskId", task.id)
            putExtra("attempt", attempt)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION,
            )
        }
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val locked = keyguard?.isKeyguardLocked == true || keyguard?.isDeviceLocked == true

        // 锁屏时先点亮屏幕，让锁屏通知可见；真正的全屏页由通知 fullScreenIntent 交给系统拉起。
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            @Suppress("DEPRECATION")
            pm.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "niupitang:alarm_show",
            ).apply {
                setReferenceCounted(false)
                acquire(5_000L)
            }
        }

        // 只有解锁状态才自己 startActivity。锁屏时应用直接启动的后台 Activity 会被系统
        // 拦截或压到锁屏下面，等解锁后才露出来；必须依赖通知的 fullScreenIntent。
        if (!locked) {
            handler.post { startSafely(intent) }
        }

        pendingOverlay.remove(task.id)?.let { handler.removeCallbacks(it) }
        val fallback = object : Runnable {
            override fun run() {
                if (AlarmDisplayState.isShown(task.id) || AlarmDisplayState.isDismissed(task.id)) {
                    pendingOverlay.remove(task.id)
                    return
                }
                val lockedNow = keyguard?.isKeyguardLocked == true || keyguard?.isDeviceLocked == true
                if (lockedNow) {
                    // 悬浮窗 TYPE_APPLICATION_OVERLAY 会被系统压在锁屏下面，锁屏期间不要叠；
                    // 保持检查，解锁后再接管，或等待系统 fullScreenIntent 把 Activity 拉到锁屏上。
                    handler.postDelayed(this, 800L)
                    return
                }
                pendingOverlay.remove(task.id)
                // 解锁后还没显示：再试一次直接启动，短延迟后仍无页面再用悬浮窗兜底。
                handler.post { startSafely(intent) }
                handler.postDelayed({
                    if (!AlarmDisplayState.isShown(task.id) &&
                        !AlarmDisplayState.isDismissed(task.id)
                    ) {
                        overlayController.show(task, attempt)
                    }
                }, 600L)
            }
        }
        pendingOverlay[task.id] = fallback
        handler.postDelayed(fallback, 800L)
    }

    /**
     * 完成/稍后/跳过/删除时调用。除了关掉当前悬浮窗，还要取消尚未执行的
     * 800ms 兜底任务，避免用户已经处理完提醒后，页面又「诈尸」弹出来。
     */
    fun cancel(taskId: Long) {
        AlarmDisplayState.markDismissed(taskId)
        pendingOverlay.remove(taskId)?.let { handler.removeCallbacks(it) }
        overlayController.hide(taskId)
    }

    fun cancelAll() {
        pendingOverlay.keys.toList().forEach { cancel(it) }
        overlayController.hide()
    }

    private fun startSafely(intent: Intent) {
        runCatching { context.startActivity(intent) }
    }
}
