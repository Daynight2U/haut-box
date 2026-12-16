package cn.edu.haut.hautbox

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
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
import androidx.core.content.ContextCompat
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.HautRepository
import cn.edu.haut.hautbox.data.store.ThemeSetting
import cn.edu.haut.hautbox.ui.components.AuroraBackdrop
import cn.edu.haut.hautbox.ui.components.FloatingGlassNavBar
import cn.edu.haut.hautbox.ui.components.NavTabItem
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.screens.ExamScreen
import cn.edu.haut.hautbox.ui.screens.GradeScreen
import cn.edu.haut.hautbox.ui.screens.LoginScreen
import cn.edu.haut.hautbox.ui.screens.MoreScreen
import cn.edu.haut.hautbox.ui.screens.PeriodEditorScreen
import cn.edu.haut.hautbox.ui.screens.ScheduleScreen
import cn.edu.haut.hautbox.ui.screens.WifiScreen
import cn.edu.haut.hautbox.ui.theme.HautBoxTheme
import cn.edu.haut.hautbox.wifi.WifiAuthService
import cn.edu.haut.hautbox.wifi.WifiGuardState
import kotlinx.coroutines.launch

private enum class SubRoute {
    NONE,
    WIFI,
    PERIODS,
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
    val scope = rememberCoroutineScope()
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }

    val navItems = remember {
        listOf(
            NavTabItem("课表", HautIcons.Calendar),
            NavTabItem("考试", HautIcons.Exam),
            NavTabItem("成绩", HautIcons.Grade),
            NavTabItem("更多", HautIcons.More),
        )
    }

    BackHandler(enabled = subRoute != SubRoute.NONE) {
        subRoute = SubRoute.NONE
    }

    AuroraBackdrop {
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
                    onShowToast("已恢复默认作息时间")
                },
            )

            SubRoute.NONE -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    Crossfade(targetState = tabIndex, label = "mainTabs") { idx ->
                        when (idx) {
                            0 -> ScheduleScreen(
                                state = state,
                                onRefresh = { scope.launch { repo.refreshAll(force = true) } },
                                onSwitchTerm = { term -> scope.launch { repo.switchTerm(term) } },
                                onAddCustomCourse = { n, r, tc, d, s, e, w, rw ->
                                    repo.addCustomCourse(n, r, tc, d, s, e, w, rw)
                                    onShowToast("已添加到课表")
                                },
                                onDeleteCustomCourse = { id ->
                                    repo.removeCustomCourse(id)
                                    onShowToast("已删除自定义课程")
                                },
                            )

                            1 -> ExamScreen(
                                state = state,
                                onRefresh = { scope.launch { repo.refreshAll(force = true) } },
                            )

                            2 -> GradeScreen(
                                state = state,
                                onLoadTerm = { term, force ->
                                    scope.launch { repo.loadGrades(term, force = force) }
                                },
                                onLoadAll = { scope.launch { repo.loadAllGrades() } },
                            )

                            else -> MoreScreen(
                                state = state,
                                wifiGuard = wifiGuard,
                                onOpenWifi = { subRoute = SubRoute.WIFI },
                                onOpenPeriods = { subRoute = SubRoute.PERIODS },
                                onQuickWifiAuth = {
                                    if (state.wifiUser.isBlank() || state.wifiPass.isBlank()) {
                                        subRoute = SubRoute.WIFI
                                    } else {
                                        scope.launch {
                                            val r = repo.authWifiNow()
                                            onShowToast(r.message)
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
                                    onShowToast("已载入演示数据")
                                },
                                onClearCache = {
                                    repo.clearCache()
                                    onShowToast("本地报文缓存已清除")
                                },
                                onLogout = { repo.logout() },
                            )
                        }
                    }

                    FloatingGlassNavBar(
                        selectedIndex = tabIndex,
                        items = navItems,
                        onSelect = { tabIndex = it },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}
