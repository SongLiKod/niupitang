package com.niupitang.service.alarmcore

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.niupitang.domain.model.TaskState
import java.time.Instant
import java.util.concurrent.TimeUnit

/** 兜底巡检：每 15 分钟检查漏触发任务（不作为主调度）。 */
class RecoveryWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val entry = AlarmCoreEntryPoint.resolve(applicationContext)
        val now = Instant.now()
        entry.taskRepository().getEnabled()
            .filter { task ->
                val next = task.nextFireAt
                task.state != TaskState.AWAITING_ACK &&
                    next != null &&
                    !next.isAfter(now) &&
                    now.toEpochMilli() - next.toEpochMilli() <= 2 * 60 * 60 * 1000
            }
            .forEach { task ->
                ReminderService.start(applicationContext, task.id, 1)
            }
        return Result.success()
    }

    companion object {
        private const val NAME = "niupitang_recovery"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RecoveryWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.NONE)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
