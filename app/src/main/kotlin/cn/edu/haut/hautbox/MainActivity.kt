package cn.edu.haut.hautbox

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import cn.edu.haut.hautbox.data.campus.ScheduleExporter
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.HautRepository
import cn.edu.haut.hautbox.data.store.ThemeSetting
import cn.edu.haut.hautbox.ui.components.AuroraBackdrop
import cn.edu.haut.hautbox.ui.components.FloatingGlassNavBar
import cn.edu.haut.hautbox.ui.components.NavTabItem
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.screens.AcademicScreen
import cn.edu.haut.hautbox.ui.screens.CampusGuideScreen
import cn.edu.haut.hautbox.ui.screens.CampusHubScreen
import cn.edu.haut.hautbox.ui.screens.DormUtilityScreen
import cn.edu.haut.hautbox.ui.screens.FocusTimerScreen
import cn.edu.haut.hautbox.ui.screens.LibraryScreen
import cn.edu.haut.hautbox.ui.screens.LoginScreen
import cn.edu.haut.hautbox.ui.screens.PeriodEditorScreen
import cn.edu.haut.hautbox.ui.screens.ScheduleScreen
import cn.edu.haut.hautbox.ui.screens.TodayScreen
import cn.edu.haut.hautbox.ui.screens.WifiScreen
import cn.edu.haut.hautbox.ui.theme.HautBoxTheme
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import cn.edu.haut.hautbox.wifi.WifiAuthService
import cn.edu.haut.hautbox.wifi.WifiGuardState
import kotlinx.coroutines.launch
import java.io.File

private enum class SubRoute {
    NONE,
    WIFI,
    PERIODS,
    LIBRARY,
    DORM,
    FOCUS,
    GUIDE,
}

class MainActivity : ComponentActivity() {

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as HautBoxApp).repository

        setContent {
            val state by repo.state.collectAsState()
            val wifiGuard by WifiAuthService.state.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (state.themeSetting) {
                ThemeSetting.SYSTEM -> systemDark
                ThemeSetting.LIGHT -> false
                ThemeSetting.DARK -> true
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            val scope = rememberCoroutineScope()

            HautBoxTheme(
                themeSetting = state.themeSetting,
                visualStyle = state.visualStyle,
                blurTier = state.blurTier,
            ) {
                if (!state.hasSessionOrDemo) {
                    LoginScreen(
                        loading = state.loading,
                        error = state.error,
                        onLogin = { u, p -> scope.launch { repo.login(u, p) } },
                        onDemoMode = { repo.enterDemoMode() },
                    )
                } else {
                    HautMainShell(
                        state = state,
                        wifiGuard = wifiGuard,
                        repo = repo,
                        onRequestNotificationPermission = ::requestNotificationsIfNeeded,
                        onShowToast = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
                        onOpenBatterySettings = { repo.openBatteryOptimizationSettings(this) },
                    )
                }
            }
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
fun HautMainShell(
    state: AppUiState,
    wifiGuard: WifiGuardState,
    repo: HautRepository,
    onRequestNotificationPermission: () -> Unit,
    onShowToast: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var academicInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }

    val navItems = remember {
        listOf(
            NavTabItem("今天", HautIcons.TodaySun),
            NavTabItem("课表", HautIcons.Calendar),
            NavTabItem("学业", HautIcons.Grade),
            NavTabItem("校园", HautIcons.More),
        )
    }

    BackHandler(enabled = subRoute != SubRoute.NONE) {
        subRoute = SubRoute.NONE
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    fun shareText(text: String, chooserTitle: String = "分享课表") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun exportIcs(currentState: AppUiState) {
        val data = currentState.schedule
        if (data == null || data.courses.isEmpty()) {
            showMessage("当前暂无课表数据可导出")
            return
        }
        runCatching {
            val ics = ScheduleExporter.buildIcs(
                data = data,
                periods = currentState.periods,
                termStartOverride = currentState.termStartOverride,
            )
            val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "haut-schedule.ics")
            file.writeText(ics, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "HAUT BOX 学期课表")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "导出或导入到系统日历 (.ics)"))
        }.onFailure {
            showMessage("导出 .ics 失败：${it.message ?: "未知错误"}")
        }
    }

    fun copyToClipboard(text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("HAUT BOX", text))
        showMessage("已复制：$text")
    }

    fun dialPhone(phone: String) {
        val clean = phone.replace(Regex("""[^0-9+]"""), "")
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
        }.onFailure {
            onShowToast("无法打开拨号界面")
        }
    }

    AuroraBackdrop {
        val t = LocalHautTokens.current
        Box(modifier = Modifier.fillMaxSize()) {
            when (subRoute) {
                SubRoute.WIFI -> WifiScreen(
                    state = state,
                    wifiGuard = wifiGuard,
                    batteryOptimized = repo.isBatteryOptimized(),
                    portalUrl = repo.getPortalUrl(),
                    onBack = { subRoute = SubRoute.NONE },
                    onSaveConfig = { ssid, u, p, h, port, acId, autoDiscover ->
                        repo.updateWifiConfig(ssid, u, p, h, port, acId, autoDiscover)
                    },
                    onToggleAutoAuth = { on ->
                        if (on) onRequestNotificationPermission()
                        repo.setWifiAutoAuth(on)
                    },
                    onDetectGateway = { repo.detectWifiGateway() },
                    onAuthNow = { repo.authWifiNow() },
                    onRequestIgnoreBattery = onOpenBatterySettings,
                )

                SubRoute.PERIODS -> PeriodEditorScreen(
                    periods = state.periods,
                    onBack = { subRoute = SubRoute.NONE },
                    onUpdatePeriod = { idx, s, e -> repo.setPeriod(idx, s, e) },
                    onReset = {
                        repo.resetPeriods()
                        showMessage("已恢复默认作息时间")
                    },
                )

                SubRoute.LIBRARY -> LibraryScreen(
                    onBack = { subRoute = SubRoute.NONE },
                )

                SubRoute.DORM -> DormUtilityScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onAddRecord = { room, elec, water ->
                        repo.addUtilityRecord(room, elec, water)
                        showMessage("已记录 $room 当前电量 $elec kWh")
                    },
                    onRemoveRecord = { id ->
                        repo.removeUtilityRecord(id)
                        showMessage("已删除水电记录")
                    },
                    onQueryOnline = { account -> repo.queryUtilityOnline(account) },
                )

                SubRoute.FOCUS -> FocusTimerScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onRecordSession = { course, mins ->
                        repo.recordFocusSession(course, mins)
                        showMessage("已记录专注「$course」+$mins 分钟")
                    },
                )

                SubRoute.GUIDE -> CampusGuideScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onCopyText = ::copyToClipboard,
                    onDialPhone = ::dialPhone,
                )

                SubRoute.NONE -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Crossfade(targetState = tabIndex, label = "mainTabs") { idx ->
                            when (idx) {
                                0 -> TodayScreen(
                                    state = state,
                                    wifiGuard = wifiGuard,
                                    onRefresh = { scope.launch { repo.refreshAll(force = true) } },
                                    onToggleSkip = { date, course ->
                                        val nowSkipped = repo.toggleSkipClass(date, course.id)
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val msg = if (nowSkipped) "已标记今日停课 · ${course.name}" else "已恢复上课 · ${course.name}"
                                            val res = snackbarHostState.showSnackbar(
                                                message = msg,
                                                actionLabel = if (nowSkipped) "撤销" else null,
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                repo.toggleSkipClass(date, course.id)
                                            }
                                        }
                                    },
                                    onOpenSchedule = { tabIndex = 1 },
                                    onOpenAcademicExams = {
                                        academicInitialTab = 1
                                        tabIndex = 2
                                    },
                                    onOpenLibrary = { subRoute = SubRoute.LIBRARY },
                                    onOpenDorm = { subRoute = SubRoute.DORM },
                                    onOpenFocus = { subRoute = SubRoute.FOCUS },
                                    onOpenGuide = { subRoute = SubRoute.GUIDE },
                                    onOpenWifi = { subRoute = SubRoute.WIFI },
                                )

                                1 -> ScheduleScreen(
                                    state = state,
                                    onRefresh = { scope.launch { repo.refreshAll(force = true) } },
                                    onSwitchTerm = { term -> scope.launch { repo.switchTerm(term) } },
                                    onAddCustomCourse = { n, r, tc, d, s, e, w, rw ->
                                        repo.addCustomCourse(n, r, tc, d, s, e, w, rw)
                                        showMessage("已添加到课表")
                                    },
                                    onSaveOverride = { ov ->
                                        repo.saveCourseOverride(ov)
                                        showMessage("已保存本地修改（重新同步保留）")
                                    },
                                    onResetOverride = { id ->
                                        repo.resetCourseOverride(id)
                                        showMessage("已还原教务原课程")
                                    },
                                    onToggleSkip = { date, course ->
                                        val nowSkipped = repo.toggleSkipClass(date, course.id)
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val msg = if (nowSkipped) "已标记今日停课 · ${course.name}" else "已恢复上课 · ${course.name}"
                                            val res = snackbarHostState.showSnackbar(
                                                message = msg,
                                                actionLabel = if (nowSkipped) "撤销" else null,
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                repo.toggleSkipClass(date, course.id)
                                            }
                                        }
                                    },
                                    onSchedulePractical = { practical, day, s, e, room, weeks, raw ->
                                        repo.schedulePracticalCourse(practical, day, s, e, room, weeks, raw)
                                        showMessage("已将「${practical.name}」排入课表")
                                    },
                                    onDeleteCustomCourse = { id ->
                                        repo.removeCustomCourse(id)
                                        showMessage("已删除自定义课程")
                                    },
                                    onShareText = { week ->
                                        val data = state.schedule
                                        if (data != null) {
                                            shareText(ScheduleExporter.buildTextSummary(data, week))
                                        } else {
                                            showMessage("当前暂无课表数据")
                                        }
                                    },
                                    onExportIcs = { exportIcs(state) },
                                )

                                2 -> AcademicScreen(
                                    state = state,
                                    initialTab = academicInitialTab,
                                    onLoadTerm = { term, force ->
                                        scope.launch { repo.loadGrades(term, force = force) }
                                    },
                                    onLoadAll = { scope.launch { repo.loadAllGrades() } },
                                    onRefreshExams = { scope.launch { repo.refreshAll(force = true) } },
                                )

                                else -> CampusHubScreen(
                                    state = state,
                                    wifiGuard = wifiGuard,
                                    onOpenWifi = { subRoute = SubRoute.WIFI },
                                    onOpenPeriods = { subRoute = SubRoute.PERIODS },
                                    onOpenLibrary = { subRoute = SubRoute.LIBRARY },
                                    onOpenDorm = { subRoute = SubRoute.DORM },
                                    onOpenFocus = { subRoute = SubRoute.FOCUS },
                                    onOpenGuide = { subRoute = SubRoute.GUIDE },
                                    onExportIcs = { exportIcs(state) },
                                    onQuickWifiAuth = {
                                        if (state.wifiUser.isBlank() || state.wifiPass.isBlank()) {
                                            subRoute = SubRoute.WIFI
                                        } else {
                                            scope.launch {
                                                val r = repo.authWifiNow()
                                                showMessage(r.message)
                                            }
                                        }
                                    },
                                    onSetTheme = { repo.setThemeSetting(it) },
                                    onSetStyle = { repo.setVisualStyle(it) },
                                    onSetBlurTier = { repo.setBlurTier(it) },
                                    onSetClassRemind = { on ->
                                        if (on) onRequestNotificationPermission()
                                        repo.setClassRemind(on)
                                    },
                                    onSetTermStartOverride = { repo.setTermStartOverride(it) },
                                    onLoadDemo = {
                                        repo.enterDemoMode()
                                        tabIndex = 0
                                        showMessage("已载入演示数据")
                                    },
                                    onClearCache = {
                                        repo.clearCache()
                                        showMessage("本地报文缓存已清除")
                                    },
                                    onLogout = { repo.logout() },
                                )
                            }
                        }

                        FloatingGlassNavBar(
                            selectedIndex = tabIndex,
                            items = navItems,
                            onSelect = {
                                if (it == 2 && tabIndex != 2) academicInitialTab = 0
                                tabIndex = it
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        bottom = if (subRoute == SubRoute.NONE) 90.dp else 20.dp,
                        start = 18.dp,
                        end = 18.dp,
                    ),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = t.panelStrong,
                    contentColor = t.textPrimary,
                    actionColor = t.primary,
                )
            }
        }
    }
}
