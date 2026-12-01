package com.lapseclock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.lapseclock.GoldUi
import com.lapseclock.Screen
import com.lapseclock.calendar.dayInfoOf
import com.lapseclock.capture.CaptureStatus
import com.lapseclock.capture.PhotoStore
import com.lapseclock.settings.AppSettings
import com.lapseclock.video.ExportState
import com.lapseclock.weather.WeatherUi
import com.lapseclock.ui.theme.resolveClockTheme
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun LapseApp(
    screen: Screen,
    settings: AppSettings,
    status: CaptureStatus,
    permissionNeeded: Boolean,
    exportState: ExportState,
    weather: WeatherUi?,
    gold: GoldUi?,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExport: () -> Unit,
    onEnterSleep: () -> Unit,
    onWakeUp: () -> Unit,
    onTakeShot: () -> Unit,
    onCycleTheme: () -> Unit,
    onFortuneSeen: () -> Unit,
    onBack: () -> Unit,
    onSetInterval: (Int) -> Unit,
    onSetResolution: (Int, Int) -> Unit,
    onSetUse24h: (Boolean) -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onSetSoftBrightness: (Boolean) -> Unit,
    onSetBurnShiftLevel: (Int) -> Unit,
    onSetWatermarkEnabled: (Boolean) -> Unit,
    onSetWatermarkText: (String) -> Unit,
    onSetWatermarkShowTime: (Boolean) -> Unit,
    onSetWeatherCity: (String) -> Unit,
    onSetUseLocation: (Boolean) -> Unit,
    onSetThemeId: (String) -> Unit,
    onSetAutoExport: (Boolean) -> Unit,
    store: PhotoStore,
    onStartExport: (Collection<LocalDate>, Int, Int, Int) -> Unit,
    onCancelExport: () -> Unit,
    onResetExport: () -> Unit,
    onDeleteSources: (Collection<LocalDate>) -> Unit,
) {
    // 第二屏只是时钟的一个「页」，不进 Screen 枚举——它不改变 App 的导航状态
    var infoOpen by remember { mutableStateOf(false) }

    // 番茄钟：状态挂在这一层，右滑回主页后计时继续走
    val pomodoro = rememberPomodoro()
    var pomodoroOpen by remember { mutableStateOf(false) }
    val clockTheme = remember(settings.themeId, weather?.text) {
        val now = LocalDateTime.now()
        resolveClockTheme(
            settings.themeId,
            now,
            weather?.text,
            dayInfoOf(now.toLocalDate()).specialText,
        )
    }
    LaunchedEffect(screen) {
        if (screen != Screen.Clock) infoOpen = false
    }

    // 当前该盖在时钟上面的是哪一页；null 表示回到时钟
    val overlayPage = when {
        screen == Screen.Settings -> Overlay.Settings
        screen == Screen.Export -> Overlay.Export
        infoOpen -> Overlay.Info
        pomodoroOpen -> Overlay.Pomodoro
        else -> null
    }
    // 退场动画期间 overlayPage 已经变回 null，但帘子还得继续显示旧页面
    var lastOverlay by remember { mutableStateOf<Overlay?>(null) }
    if (overlayPage != null) lastOverlay = overlayPage

    val overlayVisible = remember { MutableTransitionState(false) }
    overlayVisible.targetState = overlayPage != null
    // 帘子完全拉开后底层时钟不再参与组合，省掉每秒空转；
    // 进入 / 退出的动画期间必须留着它，否则帘子移动时露出来的是黑底而不是时钟
    val curtainFullyOpen = overlayVisible.currentState && overlayVisible.targetState

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        BackHandler(enabled = overlayPage != null) {
            when (overlayPage) {
                Overlay.Pomodoro -> pomodoroOpen = false
                Overlay.Info -> infoOpen = false
                Overlay.Settings, Overlay.Export -> onBack()
                null -> Unit
            }
        }

        if (!curtainFullyOpen) {
            ClockScreen(
                settings = settings,
                status = status,
                permissionNeeded = permissionNeeded,
                onRequestPermission = onRequestPermission,
                onOpenSettings = onOpenSettings,
                onOpenExport = onOpenExport,
                onEnterSleep = onEnterSleep,
                onWakeUp = onWakeUp,
                onCycleTheme = onCycleTheme,
                onSwipeLeft = { infoOpen = true },
                onSwipeDown = { pomodoroOpen = true },
                onFortuneSeen = onFortuneSeen,
                // 专注进行中时在主页底部留一行，回来只看时间也知道还剩多久
                pomodoroText = if (pomodoro.running) "${pomodoro.label} ${pomodoro.clockText}" else null,
                weather = weather,
                gold = gold,
                // 帘子盖着的时候不准底层时钟接手势，避免点设置时顺手切了主题
                interactive = overlayPage == null,
            )
        }

        // 拉帘：新页面从顶部整屏罩下来，关的时候再向上卷回去；
        // 下面的时钟原地不动，帘子移动时能看见它被逐渐盖住 / 逐渐露出
        AnimatedVisibility(
            visibleState = overlayVisible,
            modifier = Modifier.fillMaxSize(),
            enter = slideInVertically(
                animationSpec = tween(CURTAIN_MS, easing = FastOutSlowInEasing),
                initialOffsetY = { -it },
            ),
            exit = slideOutVertically(
                animationSpec = tween(CURTAIN_MS, easing = FastOutSlowInEasing),
                targetOffsetY = { -it },
            ),
        ) {
            when (lastOverlay) {
                Overlay.Info -> InfoScreen(
                    store = store,
                    settings = settings,
                    status = status,
                    weather = weather,
                    onBack = { infoOpen = false },
                )

                Overlay.Pomodoro -> PomodoroScreen(
                    pomodoro = pomodoro,
                    theme = clockTheme,
                    onDismiss = { pomodoroOpen = false },
                )

                Overlay.Settings -> SettingsSheet(
                    settings = settings,
                    status = status,
                    store = store,
                    onDismiss = onBack,
                    onTakeShot = onTakeShot,
                    onSetInterval = onSetInterval,
                    onSetResolution = onSetResolution,
                    onSetUse24h = onSetUse24h,
                    onSetPaused = onSetPaused,
                    onSetSoftBrightness = onSetSoftBrightness,
                    onSetBurnShiftLevel = onSetBurnShiftLevel,
                    onSetWatermarkEnabled = onSetWatermarkEnabled,
                    onSetWatermarkText = onSetWatermarkText,
                    onSetWatermarkShowTime = onSetWatermarkShowTime,
                    onSetWeatherCity = onSetWeatherCity,
                    onSetUseLocation = onSetUseLocation,
                    onSetThemeId = onSetThemeId,
                    onSetAutoExport = onSetAutoExport,
                )

                Overlay.Export -> ExportScreen(
                    store = store,
                    state = exportState,
                    onDismiss = onBack,
                    onStart = onStartExport,
                    onCancel = onCancelExport,
                    onReset = onResetExport,
                    onDeleteSources = onDeleteSources,
                )

                null -> Unit
            }
        }
    }
}

/** 盖在时钟上的整屏页面。没进 Screen 枚举的岁月屏 / 番茄钟也留在这里统一做转场 */
private enum class Overlay { Info, Pomodoro, Settings, Export }

/** 拉帘时长：足够看清动作，又不会让点设置后有明显的等待感 */
private const val CURTAIN_MS = 320
