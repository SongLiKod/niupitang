package com.niupitang.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.niupitang.domain.model.HolidayRepository
import com.niupitang.domain.model.LeavePlan
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.model.importantDueLabel
import com.niupitang.domain.model.isImportantVisibleOn
import com.niupitang.domain.model.nearestImportant
import com.niupitang.domain.usecase.CompleteTaskUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Duration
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
                val state = WidgetState.of(
                    entry.taskRepository(),
                    entry.muteWindowRepository(),
                    entry.leaveRepository(),
                    entry.holidayRepository(),
                    Instant.now(),
                )
                val palette = runCatching {
                    WidgetTheme.resolve(context, entry.settingsRepository().current())
                }.getOrElse { WidgetTheme.resolve(context, com.niupitang.domain.model.AppSettings()) }
                appWidgetIds.forEach { id ->
                    runCatching { appWidgetManager.updateAppWidget(id, render(context, state, palette)) }
                }
                if (state.hasTask && !state.due) {
                    // 没有“天”时显示时/分/秒，需要秒级刷新；有“天”时时/分即可。
                    WidgetUpdateScheduler.schedule(
                        context,
                        intervalMillis = if (state.days == 0L) 1_000L else 60_000L,
                    )
                } else {
                    WidgetUpdateScheduler.cancel(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdateScheduler.cancel(context)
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
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }

        private fun render(context: Context, state: WidgetState, palette: WidgetPalette): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.today_widget)
            applyPalette(views, palette)
            views.setTextViewText(R.id.widget_title, state.title)
            views.setTextViewText(R.id.widget_meta, state.meta)
            val note = state.note?.takeIf { it.isNotBlank() }
            views.setViewVisibility(
                R.id.widget_note,
                if (note != null) android.view.View.VISIBLE else android.view.View.GONE,
            )
            if (note != null) {
                views.setTextViewText(R.id.widget_note, "备注：$note")
            }
            val important = state.importantLine?.takeIf { it.isNotBlank() }
            views.setViewVisibility(
                R.id.widget_important,
                if (important != null) android.view.View.VISIBLE else android.view.View.GONE,
            )
            if (important != null) {
                views.setTextViewText(R.id.widget_important, important)
            }
            views.setTextViewText(R.id.widget_time, state.time)
            views.setViewVisibility(
                R.id.widget_time,
                if (state.hasTask) android.view.View.VISIBLE else android.view.View.GONE,
            )
            views.setViewVisibility(
                R.id.widget_countdown_row,
                if (state.hasTask) android.view.View.VISIBLE else android.view.View.GONE,
            )
            if (state.hasTask) {
                val blocksVisible = !state.due
                views.setViewVisibility(
                    R.id.widget_count_blocks,
                    if (blocksVisible) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_countdown_suffix,
                    if (blocksVisible) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_now,
                    if (state.due) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_count_days_block,
                    if (blocksVisible && state.days > 0) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_count_sep1,
                    if (blocksVisible && state.days > 0) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_count_seconds_block,
                    if (blocksVisible && state.days == 0L) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_count_sep3,
                    if (blocksVisible && state.days == 0L) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setTextViewText(R.id.widget_count_days_value, state.days.toString())
                views.setTextViewText(
                    R.id.widget_count_hours_value,
                    state.hours.toString().padStart(2, '0'),
                )
                views.setTextViewText(
                    R.id.widget_count_minutes_value,
                    state.minutes.toString().padStart(2, '0'),
                )
                views.setTextViewText(
                    R.id.widget_count_seconds_value,
                    state.seconds.toString().padStart(2, '0'),
                )
            }

            // 整张卡片可以点开 App；没有可见按钮。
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
            return views
        }

        private fun applyPalette(views: RemoteViews, palette: WidgetPalette) {
            views.setInt(R.id.widget_root, "setBackgroundResource", palette.background)
            views.setInt(R.id.widget_time, "setBackgroundResource", palette.timePill)

            val blocks = intArrayOf(
                R.id.widget_count_days_block,
                R.id.widget_count_hours_block,
                R.id.widget_count_minutes_block,
                R.id.widget_count_seconds_block,
                R.id.widget_now,
            )
            val threads = intArrayOf(
                R.id.widget_count_sep1,
                R.id.widget_count_sep2,
                R.id.widget_count_sep3,
            )
            blocks.forEach { views.setInt(it, "setBackgroundResource", palette.countdownBlock) }
            threads.forEach { views.setInt(it, "setBackgroundResource", palette.thread) }

            views.setTextColor(R.id.widget_brand, palette.caramel)
            views.setTextColor(R.id.widget_time, palette.caramelDeep)
            views.setTextColor(R.id.widget_title, palette.ink)
            views.setTextColor(R.id.widget_meta, palette.ink2)
            views.setTextColor(R.id.widget_note, palette.ink2)
            views.setTextColor(R.id.widget_important, palette.caramel)
            views.setTextColor(R.id.widget_countdown_suffix, palette.ink2)
            views.setTextColor(R.id.widget_now, palette.onCaramel)

            intArrayOf(
                R.id.widget_count_days_value,
                R.id.widget_count_hours_value,
                R.id.widget_count_minutes_value,
                R.id.widget_count_seconds_value,
                R.id.widget_count_days_unit,
                R.id.widget_count_hours_unit,
                R.id.widget_count_minutes_unit,
                R.id.widget_count_seconds_unit,
            ).forEach { views.setTextColor(it, palette.onCaramel) }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                palette.tintBackground?.let {
                    views.setColorStateList(
                        R.id.widget_root,
                        "setBackgroundTintList",
                        android.content.res.ColorStateList.valueOf(it),
                    )
                }
                palette.tintTimePill?.let {
                    views.setColorStateList(
                        R.id.widget_time,
                        "setBackgroundTintList",
                        android.content.res.ColorStateList.valueOf(it),
                    )
                }
                palette.tintCountdownBlock?.let { tint ->
                    blocks.forEach {
                        views.setColorStateList(
                            it,
                            "setBackgroundTintList",
                            android.content.res.ColorStateList.valueOf(tint),
                        )
                    }
                }
                palette.tintThread?.let { tint ->
                    threads.forEach {
                        views.setColorStateList(
                            it,
                            "setBackgroundTintList",
                            android.content.res.ColorStateList.valueOf(tint),
                        )
                    }
                }
            }
        }
    }
}

/** 桌面显示：品牌、任务、具体时间、规则，以及与今日页同款的倒计时糖块。 */
data class WidgetState(
    val title: String = "今天干净，糖没黏上任何事",
    val meta: String = "新建一件事，到点我会一直催",
    val note: String? = null,
    val importantLine: String? = null,
    val time: String = "--:--",
    val hasTask: Boolean = false,
    val due: Boolean = false,
    val days: Long = 0L,
    val hours: Int = 0,
    val minutes: Int = 0,
    val seconds: Int = 0,
) {
    companion object {
        fun of(
            repo: TaskRepository,
            muteRepo: MuteWindowRepository,
            leaveRepo: LeaveRepository,
            holidayRepo: HolidayRepository,
            now: Instant,
        ): WidgetState {
            val tasks = repo.getEnabledSyncSafe()
            val pending = tasks.firstOrNull { it.state == TaskState.AWAITING_ACK }
            val upcoming = tasks
                .filter { it.state == TaskState.SCHEDULED || it.state == TaskState.SNOOZED }
                .mapNotNull { task -> task.nextFireAt?.let { task to it } }
                .filter { it.second.isAfter(now) }
                .minByOrNull { it.second }
                ?.first
            val zone = ZoneId.systemDefault()
            val today = now.atZone(zone).toLocalDate()
            val holiday = runCatching {
                kotlinx.coroutines.runBlocking { holidayRepo.calendar() }
            }.getOrNull()
            val leavePlans = runCatching {
                kotlinx.coroutines.runBlocking { leaveRepo.getAll() }
            }.getOrDefault(emptyList())
            // 只显示最近一条重要任务；暂停、请假、节假日不提醒时与其他任务一样隐藏。
            val importantTask = tasks
                .filter { task ->
                    val ranges = leavePlans.filter { task.id in it.taskIds }
                        .map { it.startDate..it.endDate }
                    task.isImportantVisibleOn(today, holiday, ranges)
                }
                .nearestImportant()
            val importantLine = importantTask?.let { task ->
                val due = task.importantDueLabel(now, zone)?.let { " · $it" }.orEmpty()
                "重要 · ${task.title}$due"
            }
            val task = pending ?: upcoming ?: return WidgetState(importantLine = importantLine)

            val target = task.nextFireAt
            val time = if (pending != null) {
                "现在"
            } else {
                target?.atZone(zone)?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "待定"
            }
            val remaining = target
                ?.let { Duration.between(now, it).seconds.coerceAtLeast(0) }
                ?: 0L
            val days = remaining / 86_400L
            val hours = ((remaining % 86_400L) / 3_600L).toInt()
            val minutes = ((remaining % 3_600L) / 60L).toInt()
            val seconds = (remaining % 60L).toInt()
            val due = pending != null || target == null || remaining <= 0L
            val rule = task.ruleSummary().takeIf { it.isNotBlank() } ?: "定时提醒"
            val activeMute = runCatching {
                kotlinx.coroutines.runBlocking { muteRepo.activeAt(now) }
            }.getOrDefault(emptyList()).maxByOrNull { it.endAt }
            val leavePlan = runCatching {
                kotlinx.coroutines.runBlocking { leaveRepo.getByTask(task.id) }
            }.getOrDefault(emptyList())
                .filter { !it.endDate.isBefore(now.atZone(zone).toLocalDate()) }
                .let { plans ->
                    plans.firstOrNull { it.contains(now.atZone(zone).toLocalDate()) }
                        ?: plans.minByOrNull { it.startDate }
                }
            val statusParts = buildList {
                if (task.muted) add("本任务静音")
                activeMute?.let { window ->
                    val until = window.endAt.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
                    add("静音中 · 至 $until 不出声")
                }
                leavePlan?.let { plan ->
                    val prefix = if (plan.contains(now.atZone(zone).toLocalDate())) "暂停中" else "已安排暂停"
                    val range = if (plan.startDate == plan.endDate) {
                        "${plan.startDate.monthValue}月${plan.startDate.dayOfMonth}日"
                    } else {
                        "${plan.startDate.monthValue}月${plan.startDate.dayOfMonth}日–" +
                            "${plan.endDate.monthValue}月${plan.endDate.dayOfMonth}日"
                    }
                    add("$prefix · $range · 期间不响铃")
                }
            }
            val meta = if (statusParts.isEmpty()) rule else statusParts.joinToString(" · ") + " · $rule"

            return WidgetState(
                title = task.title,
                meta = meta,
                note = task.note?.trim()?.takeIf { it.isNotEmpty() },
                importantLine = importantLine,
                time = time,
                hasTask = true,
                due = due,
                days = days,
                hours = hours,
                minutes = minutes,
                seconds = seconds,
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
    fun settingsRepository(): com.niupitang.domain.model.SettingsRepository
    fun muteWindowRepository(): MuteWindowRepository
    fun leaveRepository(): LeaveRepository
    fun holidayRepository(): HolidayRepository
    fun completeTask(): CompleteTaskUseCase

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
