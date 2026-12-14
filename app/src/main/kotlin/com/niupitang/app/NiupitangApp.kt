package com.niupitang.app

import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.niupitang.core.design.component.FloatingSugarNavBar
import com.niupitang.core.design.component.LocalNavCollapsed
import com.niupitang.core.design.component.NavItem
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.feature.log.LogScreen
import com.niupitang.feature.settings.AboutScreen
import com.niupitang.feature.settings.AlarmStyleScreen
import com.niupitang.feature.settings.GeoReminderScreen
import com.niupitang.feature.settings.LabScreen
import com.niupitang.feature.settings.PermissionsScreen
import com.niupitang.feature.settings.SettingsScreen
import com.niupitang.feature.tasks.LevelInfoScreen
import com.niupitang.feature.tasks.LevelWizardScreen
import com.niupitang.feature.tasks.TaskDetailScreen
import com.niupitang.feature.tasks.TaskEditorScreen
import com.niupitang.feature.tasks.TasksScreen
import com.niupitang.feature.tasks.VoiceTaskScreen
import com.niupitang.feature.today.TodayScreen

private object Routes {
    const val TODAY = "today"
    const val TASKS = "tasks"
    const val LOG = "log"
    const val SETTINGS = "settings"
    const val DETAIL = "task/{taskId}"
    const val EDITOR = "editor?taskId={taskId}"
    const val VOICE = "voice"
    const val WIZARD = "wizard"
    const val LEVEL_INFO = "level-info"
    const val PERMISSIONS = "permissions"
    const val LAB = "lab"
    const val GEO = "geo-reminders"
    const val ABOUT = "about"
    const val ALARM_STYLE = "alarm-style"

    fun detail(id: Long) = "task/$id"
    fun editor(id: Long? = null) = if (id == null || id <= 0L) "editor?taskId=-1" else "editor?taskId=$id"
}

private val topLevelRoutes = listOf(Routes.TODAY, Routes.TASKS, Routes.LOG, Routes.SETTINGS)

@Composable
fun NiupitangApp(
    modifier: Modifier = Modifier,
    voiceWakeRequestId: Long = 0L,
    quickCaptureRequestId: Long = 0L,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val selected = topLevelRoutes.indexOf(route).coerceAtLeast(0)
    val showNav = route in topLevelRoutes
    val collapsed = remember { mutableStateOf(false) }
    val navItems = listOf(
        NavItem(SugarIcons.Today, "今日"),
        NavItem(SugarIcons.Tasks, "任务"),
        NavItem(SugarIcons.Log, "记录"),
        NavItem(SugarIcons.Settings, "设置"),
    )
    val springSpec = spring<androidx.compose.ui.unit.IntOffset>(stiffness = 320f, dampingRatio = 0.9f)

    // 语音唤醒可能把 App 从后台拉起；每次请求都重建语音页，让 ViewModel 消费新文本。
    LaunchedEffect(voiceWakeRequestId) {
        if (voiceWakeRequestId <= 0L) return@LaunchedEffect
        navController.navigate(Routes.VOICE) {
            popUpTo(Routes.VOICE) { inclusive = true }
            launchSingleTop = true
        }
    }

    // 分享面板 / 快捷设置磁贴 / 小组件“新建”都进入新建任务页。
    LaunchedEffect(quickCaptureRequestId) {
        if (quickCaptureRequestId <= 0L) return@LaunchedEffect
        navController.navigate(Routes.editor()) {
            launchSingleTop = true
        }
    }

    CompositionLocalProvider(LocalNavCollapsed provides collapsed) {
        Box(modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.TODAY,
                enterTransition = {
                    slideInHorizontally(springSpec) { it / 6 } + fadeIn() +
                        scaleIn(initialScale = 0.98f)
                },
                exitTransition = {
                    slideOutHorizontally(springSpec) { -it / 8 } + fadeOut() +
                        scaleOut(targetScale = 0.99f)
                },
                popEnterTransition = {
                    slideInHorizontally(springSpec) { -it / 6 } + fadeIn() +
                        scaleIn(initialScale = 0.98f)
                },
                popExitTransition = {
                    slideOutHorizontally(springSpec) { it / 8 } + fadeOut() +
                        scaleOut(targetScale = 0.99f)
                },
            ) {
                composable(Routes.TODAY) {
                    TodayScreen(
                        onCreateTask = { navController.navigate(Routes.editor()) },
                        onVoiceCreate = { navController.navigate(Routes.VOICE) },
                        onOpenTask = { navController.navigate(Routes.detail(it)) },
                        onOpenLog = {
                            navController.navigate(Routes.LOG) {
                                popUpTo(Routes.TODAY) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    )
                }
                composable(Routes.TASKS) {
                    TasksScreen(
                        onCreateTask = { navController.navigate(Routes.editor()) },
                        onVoiceCreate = { navController.navigate(Routes.VOICE) },
                        onOpenTask = { navController.navigate(Routes.detail(it)) },
                    )
                }
                composable(Routes.LOG) {
                    LogScreen()
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onPermissions = { navController.navigate(Routes.PERMISSIONS) },
                        onLevelInfo = { navController.navigate(Routes.LEVEL_INFO) },
                        onLab = { navController.navigate(Routes.LAB) },
                        onGeoReminders = { navController.navigate(Routes.GEO) },
                        onAbout = { navController.navigate(Routes.ABOUT) },
                        onAlarmStyle = { navController.navigate(Routes.ALARM_STYLE) },
                    )
                }
                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("taskId") { type = NavType.LongType }),
                ) {
                    TaskDetailScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.editor(it)) },
                        onOpenTask = { navController.navigate(Routes.detail(it)) },
                    )
                }
                composable(
                    route = Routes.EDITOR,
                    arguments = listOf(
                        navArgument("taskId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                    ),
                ) { entry ->
                    val wizardLevel by entry.savedStateHandle
                        .getStateFlow<String?>("wizard_level", null)
                        .collectAsStateWithLifecycle()
                    TaskEditorScreen(
                        wizardLevelName = wizardLevel,
                        onWizardConsumed = { entry.savedStateHandle.remove<String>("wizard_level") },
                        onOpenWizard = { navController.navigate(Routes.WIZARD) },
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }
                composable(Routes.VOICE) {
                    VoiceTaskScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                        onOpenEditor = {
                            navController.navigate(Routes.editor()) {
                                popUpTo(Routes.VOICE) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.WIZARD) {
                    LevelWizardScreen(
                        onBack = { navController.popBackStack() },
                        onConfirm = { level ->
                            navController.previousBackStackEntry
                                ?.savedStateHandle
                                ?.set("wizard_level", level.name)
                            navController.popBackStack()
                        },
                    )
                }
                composable(Routes.LEVEL_INFO) {
                    LevelInfoScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.PERMISSIONS) {
                    PermissionsScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.LAB) {
                    LabScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.GEO) {
                    GeoReminderScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ABOUT) {
                    AboutScreen(
                        onBack = { navController.popBackStack() },
                        onPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    )
                }
                composable(Routes.ALARM_STYLE) {
                    AlarmStyleScreen(onBack = { navController.popBackStack() })
                }
            }
            FloatingSugarNavBar(
                items = navItems,
                selected = selected,
                onSelect = { index ->
                    collapsed.value = false
                    val target = topLevelRoutes[index]
                    navController.navigate(target) {
                        popUpTo(Routes.TODAY) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
                hidden = !showNav,
                collapsed = collapsed.value,
            )
        }
    }
}
