package com.niupitang.feature.tasks

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.engine.CHANNEL_ONGOING
import com.niupitang.domain.model.StrengthLevel

/**
 * 拉丝/糊住档依赖系统「全屏通知」权限；Android 14+ 默认不授予。
 * 没有它时后台只能响铃 + 常驻通知，无法自动弹出提醒页。
 */
@Composable
fun ReminderReliabilityCard(
    level: StrengthLevel,
    modifier: Modifier = Modifier,
) {
    if (level < StrengthLevel.L3) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val fullScreen = remember(refresh) { fullScreenAllowed(context) }
    val overlay = remember(refresh) { Settings.canDrawOverlays(context) }
    val notifications = remember(refresh) {
        androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val channelHigh = remember(refresh) { strongChannelHigh(context) }
    if (fullScreen && overlay && notifications && channelHigh) return

    val colors = LocalSugarColors.current
    SugarCard(
        modifier.fillMaxWidth(),
    ) {
        Text("提醒通路还没完全放行", style = SugarText.topTitle, color = colors.alert)
        Spacer(Modifier.height(6.dp))
        Text(
            "拉丝、糊住档要自动弹出提醒页。Android 14 起「全屏通知」默认关闭，只响铃不弹页；没有悬浮窗兜底时，后台也无法自动拉起目标应用。",
            color = colors.ink2,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!notifications || !channelHigh) {
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }) {
                    Text(if (!notifications) "开启通知" else "调高渠道重要性", color = colors.caramel, fontSize = 12.sp)
                }
            }
            if (!fullScreen) {
                TextButton(onClick = { openFullScreenSettings(context) }) {
                    Text("开启全屏提醒", color = colors.caramel, fontSize = 12.sp)
                }
            }
            if (!overlay) {
                TextButton(onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }) {
                    Text("开启悬浮窗兜底", color = colors.caramel, fontSize = 12.sp)
                }
            }
        }
        if (notifications) {
            Text("通知权限：已开启", color = colors.success, fontSize = 11.sp)
        }
        if (channelHigh) {
            Text("提醒渠道：高重要性", color = colors.success, fontSize = 11.sp)
        } else {
            Text("提醒渠道：重要性不足，全屏通知会被系统忽略", color = colors.alert, fontSize = 11.sp)
        }
        if (fullScreen) {
            Text("全屏提醒：已开启", color = colors.success, fontSize = 11.sp)
        }
        if (overlay) {
            Text("悬浮窗兜底：已开启", color = colors.success, fontSize = 11.sp)
        }
    }
}

fun fullScreenAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .canUseFullScreenIntent()

private fun fullScreenSettings(pkg: String): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg"))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    }

private fun strongChannelHigh(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = nm.getNotificationChannel(CHANNEL_ONGOING) ?: return false
    return channel.importance >= NotificationManager.IMPORTANCE_HIGH
}

fun openFullScreenSettings(context: Context) {
    val intent = fullScreenSettings(context.packageName)
    val resolved = intent.resolveActivity(context.packageManager) != null
    runCatching {
        context.startActivity(
            if (resolved) {
                intent
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            },
        )
    }
}
