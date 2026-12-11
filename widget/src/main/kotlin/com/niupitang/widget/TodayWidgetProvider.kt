package com.niupitang.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.niupitang.domain.model.ReminderScheduler
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.CompleteTaskUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TodayWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val entry = WidgetEntryPoint.resolve(context)
                val state = WidgetState.of(entry.taskRepository(), Instant.now())
                appWidgetIds.forEach { id ->
                    runCatching { appWidgetManager.updateAppWidget(id, render(context, state)) }
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) updateAll(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.niupitang.widget.REFRESH"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, TodayWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
        }

        private fun render(context: Context, state: WidgetState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.today_widget)
            views.setTextViewText(R.id.widget_kicker, state.kicker)
            views.setTextViewText(R.id.widget_title, state.title)
            views.setTextViewText(R.id.widget_meta, state.meta)
            views.setTextViewText(R.id.widget_time, state.time)

            val open = Intent(context, MainActivityClass.find(context)).apply {
                data = Uri.parse("niupitang://today")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val openPending = PendingIntent.getActivity(
                context,
                1001,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)
            views.setOnClickPendingIntent(R.id.widget_open, openPending)

            val taskId = state.taskId
            if (taskId != null) {
                views.setViewVisibility(R.id.widget_done, android.view.View.VISIBLE)
                val done = Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetActionReceiver.ACTION_COMPLETE
                    putExtra(WidgetActionReceiver.EXTRA_TASK_ID, taskId)
                }
                val donePending = PendingIntent.getBroadcast(
                    context,
                    2000 + (taskId % 1000).toInt(),
                    done,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_done, donePending)
            } else {
                views.setViewVisibility(R.id.widget_done, android.view.View.GONE)
            }
            return views
        }
    }
}

data class WidgetState(
    val taskId: Long? = null,
    val kicker: String = "牛皮糖",
    val title: String = "今天干净，糖没黏上任何事",
    val meta: String = "新建一件事，到点我会一直催",
    val time: String = "--:--",
) {
    companion object {
        fun of(repo: TaskRepository, now: Instant): WidgetState {
            val tasks = repo.getEnabledSyncSafe()
            val pending = tasks.firstOrNull { it.state == TaskState.AWAITING_ACK }
            val upcoming = tasks
                .filter { it.state == TaskState.SCHEDULED || it.state == TaskState.SNOOZED }
                .mapNotNull { task -> task.nextFireAt?.let { task to it } }
                .filter { it.second.isAfter(now) }
                .minByOrNull { it.second }
                ?.first
            val task = pending ?: upcoming
            if (task == null) return WidgetState()
            val zone = ZoneId.systemDefault()
            val time = task.nextFireAt?.atZone(zone)?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "--:--"
            return WidgetState(
                taskId = task.id,
                kicker = if (pending != null) "正在催办" else "下一次",
                title = task.title,
                meta = task.ruleSummary(),
                time = if (pending != null) "现在" else time,
            )
        }
    }
}

private fun TaskRepository.getEnabledSyncSafe(): List<Task> = runCatching {
    kotlinx.coroutines.runBlocking { getEnabled() }
}.getOrDefault(emptyList())

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun taskRepository(): TaskRepository
    fun completeTask(): CompleteTaskUseCase
    fun settingsRepository(): SettingsRepository
    fun reminderScheduler(): ReminderScheduler

    companion object {
        fun resolve(context: Context): WidgetEntryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetEntryPoint::class.java,
            )
    }
}

object MainActivityClass {
    fun find(context: Context): Class<*> =
        runCatching {
            Class.forName("com.niupitang.app.MainActivity")
        }.getOrElse { android.app.Activity::class.java }
}
