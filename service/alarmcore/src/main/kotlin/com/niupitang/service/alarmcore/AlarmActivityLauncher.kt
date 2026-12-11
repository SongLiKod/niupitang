package com.niupitang.service.alarmcore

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
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startSafely(intent)
        // 给系统 Activity 一个很短的抢前台窗口；没抢到就立刻改用悬浮窗，
        // 不能让用户对着声音干等。
        pendingOverlay.remove(task.id)?.let { handler.removeCallbacks(it) }
        val fallback = Runnable {
            pendingOverlay.remove(task.id)
            if (!AlarmDisplayState.isShown(task.id) && !AlarmDisplayState.isDismissed(task.id)) {
                overlayController.show(task, attempt)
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
