package com.niupitang.service.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.niupitang.domain.model.AppLinkConfigRepository
import com.niupitang.domain.model.LaunchResult
import com.niupitang.domain.model.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 目标应用拉起：深链 → 应用主入口 → 仅本应用全屏页。
 * 每步 800ms 超时；失败不崩溃，结果写 reminder_log。
 */
@Singleton
class AppLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val configRepository: AppLinkConfigRepository,
) {
    suspend fun launch(task: Task): LaunchResult {
        val pkg = task.appPackage ?: return LaunchResult.NONE
        val config = runCatching { configRepository.config().apps.firstOrNull { it.pkg == pkg } }.getOrNull()

        val candidates = buildList {
            task.appDeeplink?.takeIf { it.isNotBlank() }?.let { add(it) }
            config?.primary?.let { add(it) }
            config?.fallbacks?.forEach { add(it) }
        }.distinct()

        for (link in candidates) {
            val resolved = resolvePlaceholders(link, task) ?: continue
            val uri = Uri.parse(resolved)
            if (tryStart(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg))) {
                return LaunchResult.DEEPLINK_OK
            }
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (tryStart(launchIntent)) return LaunchResult.APP_OK
        return LaunchResult.FALLBACK
    }

    /**
     * 替换 `{encoded_xxx}` 占位符；无法解析的链接直接跳过，避免拉起无效 URI。
     * 支持 encoded_title / encoded_note / encoded_deeplink。
     */
    private fun resolvePlaceholders(link: String, task: Task): String? {
        val values = mapOf(
            "encoded_title" to Uri.encode(task.title),
            "encoded_note" to Uri.encode(task.note.orEmpty()),
            "encoded_deeplink" to Uri.encode(task.appDeeplink.orEmpty()),
        )
        var resolved = link
        values.forEach { (key, value) -> resolved = resolved.replace("{$key}", value) }
        return resolved.takeIf { !it.contains('{') }
    }

    private suspend fun tryStart(intent: Intent?): Boolean {
        intent ?: return false
        return withTimeoutOrNull(800L) {
            runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                withContext(Dispatchers.Main) { context.startActivity(intent) }
            }.isSuccess
        } ?: false
    }

    fun labelOf(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)).toString()
    }.getOrDefault(pkg)
}
