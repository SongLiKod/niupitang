package com.niupitang.data.repository

import android.content.Context
import android.os.Build
import com.niupitang.core.common.AppVersion
import com.niupitang.domain.model.CrashReport
import com.niupitang.domain.model.CrashReportRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CrashReportRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : CrashReportRepository {

    private val directory: File
        get() = File(context.filesDir, "crash-reports")

    @Volatile
    private var enabled: Boolean = false

    private val installed = AtomicBoolean(false)

    override fun install() {
        if (!installed.compareAndSet(false, true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // 崩溃处理器里绝不能再抛异常，否则会覆盖原始崩溃原因。
            runCatching { if (enabled) writeReport(thread, error) }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override suspend fun reports(): List<CrashReport> = withContext(Dispatchers.IO) {
        crashFiles()
            .mapNotNull { file ->
                runCatching {
                    CrashReport(
                        createdAt = Instant.ofEpochMilli(file.lastModified()),
                        fileName = file.name,
                        content = file.readText(),
                    )
                }.getOrNull()
            }
    }

    override suspend fun latest(): CrashReport? = reports().firstOrNull()

    override suspend fun clear() = withContext(Dispatchers.IO) {
        crashFiles().forEach { runCatching { it.delete() } }
    }

    private fun crashFiles(): List<File> {
        val files = directory.listFiles { file -> file.isFile && file.name.endsWith(".log") }
            ?: return emptyList()
        return files.sortedByDescending { it.lastModified() }
    }

    private fun writeReport(thread: Thread, throwable: Throwable) {
        val dir = directory
        if (!dir.exists() && !dir.mkdirs()) return
        val now = Instant.now()
        val stamp = now.toEpochMilli()
        val file = File(dir, "crash-$stamp.log")
        val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault())
            .format(now)
        val text = buildString {
            appendLine("牛皮糖崩溃报告")
            appendLine("时间：$time")
            appendLine("版本：${AppVersion.NAME} (${AppVersion.CODE})")
            appendLine("设备：${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("系统：Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("线程：${thread.name}")
            appendLine()
            appendLine(throwable.stackTraceToString())
        }
        file.writeText(text)
        prune(dir)
    }

    /** 最多保留最近 5 条，且只留 90 天，避免崩溃文件长期堆积。 */
    private fun prune(dir: File) {
        val files = dir.listFiles { file -> file.isFile && file.name.endsWith(".log") }
            ?: return
        val sorted = files.sortedByDescending { it.lastModified() }
        sorted.drop(MAX_REPORTS).forEach { runCatching { it.delete() } }
        val cutoff = System.currentTimeMillis() - MAX_AGE_MILLIS
        sorted.filter { it.lastModified() < cutoff }.forEach { runCatching { it.delete() } }
    }

    private companion object {
        const val MAX_REPORTS = 5
        const val MAX_AGE_MILLIS = 90L * 24L * 60L * 60L * 1000L
    }
}
