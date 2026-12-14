package com.niupitang.widget

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.niupitang.core.common.QuickCaptureContract
import com.niupitang.domain.model.TaskState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant

class SugarTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = Intent().apply {
            setClassName(packageName, "com.niupitang.app.MainActivity")
            putExtra(QuickCaptureContract.EXTRA_QUICK_CAPTURE, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    3100,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        scope.launch {
            val tasks = runCatching { WidgetEntryPoint.resolve(this@SugarTileService).taskRepository().getEnabled() }
                .getOrDefault(emptyList())
            val pending = tasks.count { it.state == TaskState.AWAITING_ACK }
            val next = tasks
                .filter { it.state == TaskState.SCHEDULED || it.state == TaskState.SNOOZED }
                .mapNotNull { task -> task.nextFireAt?.let { task to it } }
                .filter { it.second.isAfter(Instant.now()) }
                .minByOrNull { it.second }
                ?.first
            val subtitle = when {
                pending > 0 -> "$pending 件正在催"
                next != null -> "下一次：${next.title}"
                else -> "今天干净"
            }
            withMain {
                tile.label = "牛皮糖"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = subtitle
                }
                tile.state = if (pending > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                runCatching {
                    tile.icon = Icon.createWithResource(this@SugarTileService, R.drawable.ic_tile_sugar)
                }
                tile.updateTile()
            }
        }
    }

    private fun withMain(block: () -> Unit) {
        android.os.Handler(mainLooper).post(block)
    }
}
