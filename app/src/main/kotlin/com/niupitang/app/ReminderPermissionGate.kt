package com.niupitang.app

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.domain.engine.CHANNEL_ONGOING

/**
 * 已经有拉丝/糊住任务，但系统全屏通道没开时，启动就提醒一次。
 * 这是提醒链路的前置条件，不是普通设置项。
 */
@Composable
fun ReminderPermissionGate(hasStrongTask: Boolean) {
    if (!hasStrongTask) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalSugarColors.current
    var refresh by remember { mutableIntStateOf(0) }
    var dismissed by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fullScreen = remember(refresh) { fullScreenAllowed(context) }
    val overlay = remember(refresh) { Settings.canDrawOverlays(context) }
    val notifications = remember(refresh) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val channelHigh = remember(refresh) { strongChannelHigh(context) }
    val missing = !fullScreen || !overlay || !notifications || !channelHigh
    if (!missing || dismissed) return

    AlertDialog(
        onDismissRequest = { dismissed = true },
        containerColor = colors.surface,
        title = { Text("强提醒还差一步", color = colors.ink) },
        text = {
            Column {
                Text(
                    "你的拉丝、糊住任务需要自动弹出全屏提醒。Android 14 起系统默认关闭「全屏通知」；部分机型还会拦截后台弹页，所以建议把悬浮窗兜底也打开。",
                    color = colors.ink2,
                    lineHeight = 21.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "小米/红米：如果应用信息里有「后台弹出界面」「锁屏显示」，也一起允许。",
                    color = colors.ink2,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(10.dp))
                if (!notifications) {
                    Text("· 通知权限未开启：到点不会有提醒", color = colors.alert, fontSize = 12.sp)
                }
                if (!channelHigh) {
                    Text("· 强提醒渠道不是高重要性：系统会忽略全屏通知", color = colors.alert, fontSize = 12.sp)
                }
                if (!fullScreen) {
                    Text("· 全屏提醒未开启：后台只响铃，不弹提醒页", color = colors.alert, fontSize = 12.sp)
                }
                if (!overlay) {
                    Text("· 悬浮窗兜底未开启：系统拦截后台弹页时没有后备页面", color = colors.alert, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!fullScreen) {
                        TextButton(onClick = { startSafely(context, fullScreenSettings(context.packageName)) }) {
                            Text("开启全屏", color = colors.caramel, fontSize = 12.sp)
                        }
                    }
                    if (!overlay) {
                        TextButton(onClick = {
                            startSafely(
                                context,
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }) {
                            Text("开启悬浮窗", color = colors.caramel, fontSize = 12.sp)
                        }
                    }
                    if (!notifications || !channelHigh) {
                        TextButton(onClick = {
                            startSafely(
                                context,
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }) {
                            Text(if (!notifications) "开启通知" else "调高渠道", color = colors.caramel, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { dismissed = true }) {
                Text("稍后", color = colors.ink2)
            }
        },
    )
}

private fun fullScreenAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .canUseFullScreenIntent()

private fun strongChannelHigh(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = nm.getNotificationChannel(CHANNEL_ONGOING) ?: return false
    return channel.importance >= NotificationManager.IMPORTANCE_HIGH
}

private fun fullScreenSettings(pkg: String): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg"))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    }

private fun startSafely(context: Context, intent: Intent) {
    val fallback = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    )
    val target = if (intent.resolveActivity(context.packageManager) != null) intent else fallback
    runCatching { context.startActivity(target) }
}
