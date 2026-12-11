package com.niupitang.app

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarThread
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import kotlinx.coroutines.delay
import java.time.LocalTime

private enum class OnboardingPage { BRAND, VALUES, PERMISSIONS, TEMPLATE, TEST }

@Composable
fun OnboardingScreen(
    onCreateTemplate: (OnboardingTemplate) -> Unit,
    onSendTest: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by remember { mutableStateOf(OnboardingPage.BRAND) }
    var valueStep by remember { mutableIntStateOf(0) }
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    var notificationGranted by remember { mutableStateOf(notificationsEnabled(context)) }
    var exactGranted by remember { mutableStateOf(exactAlarmGranted(context)) }
    var batteryGranted by remember { mutableStateOf(batteryIgnored(context)) }
    var selectedTemplate by remember { mutableStateOf<OnboardingTemplate?>(null) }
    var testSent by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationGranted = granted
        if (!granted) Toast.makeText(context, "没通知也能用，但强提醒的兜底会弱很多", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(Unit) {
        delay(1200)
        if (page == OnboardingPage.BRAND) page = OnboardingPage.VALUES
    }

    SugarPageFullBackground(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    (slideInHorizontally(spring(stiffness = 320f, dampingRatio = 0.85f)) { it / 3 } + fadeIn())
                        .togetherWith(slideOutHorizontally { -it / 4 } + fadeOut())
                },
                label = "onboarding",
            ) { target ->
                when (target) {
                    OnboardingPage.BRAND -> BrandPage()
                    OnboardingPage.VALUES -> ValuesPage(
                        step = valueStep,
                        onNext = {
                            if (valueStep < 2) valueStep++ else page = OnboardingPage.PERMISSIONS
                        },
                        onSkip = { page = OnboardingPage.PERMISSIONS },
                    )
                    OnboardingPage.PERMISSIONS -> PermissionsPage(
                        notificationGranted = notificationGranted,
                        exactGranted = exactGranted,
                        batteryGranted = batteryGranted,
                        onRequestNotification = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                notificationGranted = notificationsEnabled(context)
                                context.startActivity(notificationSettings(context.packageName))
                            }
                        },
                        onRequestExact = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                )
                            }
                            exactGranted = exactAlarmGranted(context)
                        },
                        onRequestBattery = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                )
                            }
                            batteryGranted = batteryIgnored(context)
                        },
                        onNext = {
                            notificationGranted = notificationsEnabled(context)
                            exactGranted = exactAlarmGranted(context)
                            batteryGranted = batteryIgnored(context)
                            page = OnboardingPage.TEMPLATE
                        },
                    )
                    OnboardingPage.TEMPLATE -> TemplatePage(
                        selected = selectedTemplate,
                        onSelect = { selectedTemplate = it },
                        onNext = {
                            val chosen = selectedTemplate
                            if (chosen != null) {
                                onCreateTemplate(chosen)
                                page = OnboardingPage.TEST
                            }
                        },
                        onSkip = { page = OnboardingPage.TEST },
                    )
                    OnboardingPage.TEST -> TestPage(
                        sent = testSent,
                        onSendTest = {
                            testSent = true
                            onSendTest()
                        },
                        onFinish = onFinish,
                    )
                }
            }
            TextButton(
                onClick = onFinish,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 8.dp),
            ) {
                Text("跳过", color = colors.ink2, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun BrandPage() {
    val colors = LocalSugarColors.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = SugarSpacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MascotSugar(stretch = 1.6f, modifier = Modifier.width(240.dp).height(150.dp))
        Spacer(Modifier.height(24.dp))
        Text("牛皮糖", style = SugarText.largeTitle.copy(fontSize = 48.sp), color = colors.ink)
        Spacer(Modifier.height(8.dp))
        Text("黏住了，就甩不掉", color = colors.caramel, fontSize = 15.sp)
        Spacer(Modifier.height(18.dp))
        SugarThread(modifier = Modifier.fillMaxWidth().height(34.dp), animated = true, progress = 0.7f)
        Spacer(Modifier.height(18.dp))
        Text(
            "不点完成，它不走。",
            color = colors.ink2,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ValuesPage(step: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val colors = LocalSugarColors.current
    val values = listOf(
        Triple("划不掉", "只有完成、稍后、跳过今天能让它闭嘴。系统息屏、解锁、断网都不算回应。", SugarIcons.Bell),
        Triple("一直催", "按间隔反复提醒，自动升级到全屏与渐强闹钟。到上限也不自动完成，只转常驻通知。", SugarIcons.Clock),
        Triple("送到门口", "到点尝试打开钉钉/企微/飞书；失败会降级到 App 首页，并把结果记进日志。", SugarIcons.Apps),
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val value = values[step]
        Box(
            Modifier.size(86.dp).background(colors.caramel.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(value.third, null, tint = colors.caramel, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(26.dp))
        Text(value.first, style = SugarText.largeTitle, color = colors.ink)
        Spacer(Modifier.height(12.dp))
        Text(value.second, color = colors.ink2, fontSize = 14.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { index ->
                Box(
                    Modifier
                        .width(if (index == step) 22.dp else 7.dp)
                        .height(7.dp)
                        .background(if (index == step) colors.caramel else colors.line, CircleShape)
                )
            }
        }
        Spacer(Modifier.height(30.dp))
        SugarPrimaryButton(
            text = if (step == 2) "去设置权限" else "继续",
            onClick = onNext,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = onSkip) { Text("跳过价值说明", color = colors.ink2, fontSize = 12.sp) }
    }
}

@Composable
private fun PermissionsPage(
    notificationGranted: Boolean,
    exactGranted: Boolean,
    batteryGranted: Boolean,
    onRequestNotification: () -> Unit,
    onRequestExact: () -> Unit,
    onRequestBattery: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = LocalSugarColors.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = SugarSpacing.page).verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(26.dp))
        Text("先给它三把钥匙", style = SugarText.largeTitle, color = colors.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "逐项解释、逐项申请；拒绝任何一项都能继续用，只是提醒会降级。",
            color = colors.ink2,
            fontSize = 12.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(20.dp))
        PermissionStep(
            title = "允许通知",
            human = "不让提醒在通知栏里消失；全屏页失败时靠它兜底。",
            granted = notificationGranted,
            action = "去允许",
            onClick = onRequestNotification,
        )
        PermissionStep(
            title = "精确闹钟",
            human = "到点准不准就看它。拒绝后系统可能晚几分钟才叫醒。",
            granted = exactGranted,
            action = "去开启",
            onClick = onRequestExact,
        )
        PermissionStep(
            title = "电池白名单",
            human = "别让系统半夜把你的闹钟掐掉；不授权也能用，但厂商 ROM 可能杀后台。",
            granted = batteryGranted,
            action = "去设置",
            onClick = onRequestBattery,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "还有两项在正式使用时按需申请：锁屏全屏提醒、悬浮窗兜底。创建强提醒任务时会单独解释。",
            color = colors.ink2,
            fontSize = 11.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(24.dp))
        SugarPrimaryButton("下一步：选第一个任务", onNext, Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermissionStep(
    title: String,
    human: String,
    granted: Boolean,
    action: String,
    onClick: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(24.dp).background(
                    if (granted) colors.success.copy(alpha = 0.15f) else colors.surface2,
                    CircleShape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (granted) {
                    Icon(SugarIcons.Check, null, tint = colors.success, modifier = Modifier.size(14.dp))
                } else {
                    Box(Modifier.size(7.dp).background(colors.alert, CircleShape))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = colors.ink, fontSize = 15.sp)
                Text(human, color = colors.ink2, fontSize = 11.sp, lineHeight = 17.sp)
            }
            if (!granted) {
                Text(
                    action,
                    color = colors.caramel,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
                )
            } else {
                Text("已开启", color = colors.success, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun TemplatePage(
    selected: OnboardingTemplate?,
    onSelect: (OnboardingTemplate) -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = LocalSugarColors.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = SugarSpacing.page).verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(26.dp))
        Text("先黏上一件事", style = SugarText.largeTitle, color = colors.ink)
        Spacer(Modifier.height(6.dp))
        Text("模板只是起点，之后随时能改时间、强度和规则。", color = colors.ink2, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        OnboardingTemplate.entries.forEach { template ->
            val isSelected = selected == template
            SugarCard(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .border(
                        if (isSelected) 1.5.dp else 0.dp,
                        if (isSelected) colors.caramel else Color.Transparent,
                        RoundedCornerShape(18.dp),
                    )
                    .clickable { onSelect(template) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(template.title, style = SugarText.topTitle, color = colors.ink)
                        Text(template.subtitle, color = colors.ink2, fontSize = 11.sp, lineHeight = 17.sp)
                    }
                    Box(
                        Modifier.size(18.dp).border(1.5.dp, if (isSelected) colors.caramel else colors.line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) Box(Modifier.size(9.dp).background(colors.caramel, CircleShape))
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        SugarPrimaryButton(
            text = if (selected == null) "选一个模板" else "就它了",
            onClick = onNext,
            enabled = selected != null,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = onSkip) { Text("先不建，直接试一次", color = colors.ink2, fontSize = 12.sp) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TestPage(sent: Boolean, onSendTest: () -> Unit, onFinish: () -> Unit) {
    val colors = LocalSugarColors.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MascotSugar(stretch = 1.4f, modifier = Modifier.width(150.dp).height(90.dp))
        Spacer(Modifier.height(20.dp))
        Text(if (sent) "糖已经甩过来了" else "最后，试一次真的", style = SugarText.largeTitle, color = colors.ink)
        Spacer(Modifier.height(8.dp))
        Text(
            if (sent) {
                "如果 1 分钟内没有看到提醒，去「设置 → 权限自检」逐项检查。测试提醒不会算进你的正式任务记录。"
            } else {
                "创建一条 1 分钟后触发的测试提醒，走一遍：闹钟 → 前台服务 → 常驻通知 / 全屏页。你可以完成、稍后或跳过它。"
            },
            color = colors.ink2,
            fontSize = 13.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        if (!sent) {
            SugarPrimaryButton("发一条测试提醒", onSendTest, Modifier.fillMaxWidth())
        } else {
            SugarPrimaryButton("进入牛皮糖", onFinish, Modifier.fillMaxWidth())
        }
        TextButton(onClick = onFinish) {
            Text(if (sent) "先不测了" else "跳过测试，直接进入", color = colors.ink2, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SugarPageFullBackground(modifier: Modifier, content: @Composable () -> Unit) {
    val colors = LocalSugarColors.current
    Box(modifier.background(colors.bg)) { content() }
}

private fun notificationsEnabled(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun exactAlarmGranted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return am.canScheduleExactAlarms()
}

private fun batteryIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

private fun notificationSettings(pkg: String): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
