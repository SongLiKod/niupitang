package com.niupitang.feature.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText

@Composable
fun PermissionsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PermissionsViewModel = hiltViewModel(),
) {
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refresh() }
    val microphoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refresh() }
    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refresh() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("权限自检", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    SugarCard(Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page)) {
                        Text("逐项解释、逐项申请、拒绝后降级不崩溃。", style = SugarText.topTitle, color = colors.ink)
                        Text(
                            "牛皮糖不是系统级闹钟，能不能准点，取决于下面这些开关。红色项点进去开。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
                items(statuses.size) { index ->
                    val status = statuses[index]
                    val tint = when (status.state) {
                        PermissionState.OK -> colors.success
                        PermissionState.MISSING -> colors.alert
                        PermissionState.MANUAL -> colors.caramel
                    }
                    SugarCard(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SugarSpacing.page)
                            .clickableCompat {
                                when (status.key) {
                                    "notifications" -> {
                                        if (Build.VERSION.SDK_INT >= 33) {
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            context.startActivity(notificationSettings(context.packageName))
                                        }
                                    }
                                    "channel" -> context.startActivity(notificationSettings(context.packageName))
                                    "exact" -> context.startActivity(exactAlarmSettings(context.packageName))
                                    "fullscreen" -> startActivitySafely(context, fullScreenSettings(context.packageName))
                                    "overlay" -> context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    )
                                    "dnd" -> startActivitySafely(
                                        context,
                                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                                    )
                                    "battery" -> context.startActivity(batterySettings(context.packageName))
                                    "microphone" -> microphoneLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    "calendar" -> calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                                    "background_location" -> context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    )
                                    "location" -> context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    )
                                    "autostart", "boot" -> context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    )
                                }
                            },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(tint, CircleShape))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(status.title, color = colors.ink, fontSize = 15.sp)
                                Text(status.human, color = colors.ink2, fontSize = 11.sp, lineHeight = 17.sp)
                            }
                            Text(
                                when (status.state) {
                                    PermissionState.OK -> "已开启"
                                    PermissionState.MISSING -> "去开启"
                                    PermissionState.MANUAL -> "手动确认"
                                },
                                color = tint,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
                item {
                    Text(
                        "原理说明：精确闹钟负责到点唤醒；后台守护服务降低被清理概率并定期重排；前台提醒服务负责响铃与催办；Full-Screen Intent + 悬浮窗 + 常驻通知三层兜底。普通划掉后台通常仍会触发；但在系统设置里手动「强行停止」会冻结应用并清空所有闹钟，这是 Android 固有行为，任何 App 都无法绕过。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

private fun Modifier.clickableCompat(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))

private fun notificationSettings(pkg: String) =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)

private fun exactAlarmSettings(pkg: String): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$pkg"))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    }

private fun fullScreenSettings(pkg: String): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg"))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    }

private fun batterySettings(pkg: String): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg"))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    }

private fun startActivitySafely(context: android.content.Context, intent: Intent) {
    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    val target = if (intent.resolveActivity(context.packageManager) != null) intent else fallback
    runCatching { context.startActivity(target) }
}
