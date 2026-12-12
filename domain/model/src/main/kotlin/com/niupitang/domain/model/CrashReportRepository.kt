package com.niupitang.domain.model

import java.time.Instant

/** 一条本地崩溃记录。只保存在应用私有目录，不会自动上传。 */
data class CrashReport(
    val createdAt: Instant,
    val fileName: String,
    val content: String,
)

/**
 * 崩溃记录仓库。用户开启「崩溃上报」后，未捕获异常会落盘到本地；
 * 导出诊断信息时由用户手动带走，应用本身不联网上传。
 */
interface CrashReportRepository {
    /** 安装全局未捕获异常处理器；只应在 Application 启动时调用一次。 */
    fun install()

    /** 跟随用户设置开关是否记录崩溃。 */
    fun setEnabled(enabled: Boolean)

    /** 最近的崩溃记录，按时间倒序。 */
    suspend fun reports(): List<CrashReport>

    suspend fun latest(): CrashReport?

    suspend fun clear()
}
