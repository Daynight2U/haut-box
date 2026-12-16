package cn.edu.haut.hautbox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import cn.edu.haut.hautbox.data.demo.DemoData
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.ThemeSetting
import cn.edu.haut.hautbox.data.store.VisualStyle
import cn.edu.haut.hautbox.ui.components.AuroraBackdrop
import cn.edu.haut.hautbox.ui.components.FloatingGlassNavBar
import cn.edu.haut.hautbox.ui.components.NavTabItem
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.screens.ExamScreen
import cn.edu.haut.hautbox.ui.screens.GradeScreen
import cn.edu.haut.hautbox.ui.screens.LoginScreen
import cn.edu.haut.hautbox.ui.screens.MoreScreen
import cn.edu.haut.hautbox.ui.screens.ScheduleScreen
import cn.edu.haut.hautbox.ui.screens.WifiScreen
import cn.edu.haut.hautbox.ui.theme.HautBoxTheme
import cn.edu.haut.hautbox.ui.theme.LocalFontFamilyOverride
import cn.edu.haut.hautbox.wifi.SrunAuth
import cn.edu.haut.hautbox.wifi.WifiGuardState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi", sdk = [34])
class UiScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val fixedDate = LocalDate.of(2026, 11, 4)
    private val fixedTime = LocalTime.of(9, 45)
    private val fixedMillis = LocalDateTime.of(fixedDate, fixedTime)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val wifiGuard = WifiGuardState(running = true, lastOk = true, lastStatus = "已认证 · 08:42")

    private val cjkFontFamily: FontFamily? by lazy {
        val reg = File("C:/Windows/Fonts/Deng.ttf")
        val bold = File("C:/Windows/Fonts/Dengb.ttf")
        val fallback = File("C:/Windows/Fonts/simhei.ttf")
        when {
            reg.exists() && bold.exists() -> FontFamily(
                Font(reg, FontWeight.Normal),
                Font(reg, FontWeight.Medium),
                Font(bold, FontWeight.SemiBold),
                Font(bold, FontWeight.Bold),
            )
            fallback.exists() -> FontFamily(
                Font(fallback, FontWeight.Normal),
                Font(fallback, FontWeight.Medium),
                Font(fallback, FontWeight.SemiBold),
                Font(fallback, FontWeight.Bold),
            )
            else -> null
        }
    }

    private fun demoState(theme: ThemeSetting): AppUiState {
        val term = DemoData.currentTerm
        val fixedNow = LocalDateTime.of(fixedDate, fixedTime)
        val sch = DemoData.schedule(term, now = fixedDate)
        val exams = DemoData.exams(now = fixedNow)
        val gradesMap = DemoData.gradesByTerm()
        val nowMs = fixedMillis

        return AppUiState(
            initialized = true,
            demoMode = true,
            studentName = sch.student.name,
            studentId = sch.student.id,
            schedule = sch,
            exams = exams,
            grades = gradesMap[term.key].orEmpty(),
            gradesByTerm = gradesMap,
            terms = DemoData.terms,
            activeTerm = term,
            scheduleAtMillis = nowMs,
            examAtMillis = nowMs,
            gradeAtByTerm = DemoData.terms.associate { it.key to nowMs },
            themeSetting = theme,
            visualStyle = VisualStyle.LIQUID_GLASS,
            blurTier = 1,
            wifiSsid = "STU_HAUT",
            wifiUser = sch.student.id.orEmpty(),
            wifiHost = "172.16.154.130",
            wifiPort = "69",
            wifiAcId = "1",
            wifiAutoAuth = true,
        )
    }

    private fun snap(
        name: String,
        theme: ThemeSetting,
        navTab: Int? = null,
        content: @Composable (AppUiState) -> Unit,
    ) {
        val state = demoState(theme)
        val navItems = listOf(
            NavTabItem("课表", HautIcons.Calendar),
            NavTabItem("考试", HautIcons.Exam),
            NavTabItem("成绩", HautIcons.Grade),
            NavTabItem("更多", HautIcons.More),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalFontFamilyOverride provides cjkFontFamily) {
                HautBoxTheme(
                    themeSetting = theme,
                    visualStyle = state.visualStyle,
                    blurTier = state.blurTier,
                ) {
                    AuroraBackdrop {
                        Box(modifier = Modifier.fillMaxSize()) {
                            content(state)
                            if (navTab != null) {
                                FloatingGlassNavBar(
                                    selectedIndex = navTab,
                                    items = navItems,
                                    onSelect = {},
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun loginDark() = snap("login_dark", ThemeSetting.DARK) {
        LoginScreen(loading = false, error = null, onLogin = { _, _ -> }, onDemoMode = {})
    }

    @Test fun loginLight() = snap("login_light", ThemeSetting.LIGHT) {
        LoginScreen(loading = false, error = null, onLogin = { _, _ -> }, onDemoMode = {})
    }

    @Test fun scheduleDark() = snap("schedule_dark", ThemeSetting.DARK, navTab = 0) { s ->
        ScheduleScreen(
            state = s,
            onRefresh = {},
            onSwitchTerm = {},
            onAddCustomCourse = { _, _, _, _, _, _, _, _ -> },
            onDeleteCustomCourse = {},
            nowDate = fixedDate,
            nowTime = fixedTime,
        )
    }

    @Test fun scheduleLight() = snap("schedule_light", ThemeSetting.LIGHT, navTab = 0) { s ->
        ScheduleScreen(
            state = s,
            onRefresh = {},
            onSwitchTerm = {},
            onAddCustomCourse = { _, _, _, _, _, _, _, _ -> },
            onDeleteCustomCourse = {},
            nowDate = fixedDate,
            nowTime = fixedTime,
        )
    }

    @Test fun examDark() = snap("exam_dark", ThemeSetting.DARK, navTab = 1) { s ->
        ExamScreen(state = s, onRefresh = {}, nowMillis = fixedMillis)
    }

    @Test fun examLight() = snap("exam_light", ThemeSetting.LIGHT, navTab = 1) { s ->
        ExamScreen(state = s, onRefresh = {}, nowMillis = fixedMillis)
    }

    @Test fun gradeDark() = snap("grade_dark", ThemeSetting.DARK, navTab = 2) { s ->
        GradeScreen(state = s, onLoadTerm = { _, _ -> }, onLoadAll = {}, initialAllTerms = true)
    }

    @Test fun gradeLight() = snap("grade_light", ThemeSetting.LIGHT, navTab = 2) { s ->
        GradeScreen(state = s, onLoadTerm = { _, _ -> }, onLoadAll = {}, initialAllTerms = true)
    }

    @Test fun moreDark() = snap("more_dark", ThemeSetting.DARK, navTab = 3) { s ->
        MoreScreen(
            state = s,
            wifiGuard = wifiGuard,
            onOpenWifi = {},
            onOpenPeriods = {},
            onQuickWifiAuth = {},
            onSetTheme = {},
            onSetStyle = {},
            onSetBlurTier = {},
            onSetClassRemind = {},
            onSetTermStartOverride = {},
            onLoadDemo = {},
            onClearCache = {},
            onLogout = {},
        )
    }

    @Test fun moreLight() = snap("more_light", ThemeSetting.LIGHT, navTab = 3) { s ->
        MoreScreen(
            state = s,
            wifiGuard = wifiGuard,
            onOpenWifi = {},
            onOpenPeriods = {},
            onQuickWifiAuth = {},
            onSetTheme = {},
            onSetStyle = {},
            onSetBlurTier = {},
            onSetClassRemind = {},
            onSetTermStartOverride = {},
            onLoadDemo = {},
            onClearCache = {},
            onLogout = {},
        )
    }

    @Test fun wifiDark() = snap("wifi_dark", ThemeSetting.DARK) { s ->
        WifiScreen(
            state = s,
            wifiGuard = wifiGuard,
            batteryOptimized = true,
            portalUrl = "http://172.16.154.130:69",
            onBack = {},
            onSaveConfig = { _, _, _, _, _, _, _ -> },
            onToggleAutoAuth = { true to null },
            onDetectGateway = { null },
            onAuthNow = { SrunAuth.Result(true, "认证成功") },
            onRequestIgnoreBattery = {},
        )
    }

    @Test fun wifiLight() = snap("wifi_light", ThemeSetting.LIGHT) { s ->
        WifiScreen(
            state = s,
            wifiGuard = wifiGuard,
            batteryOptimized = true,
            portalUrl = "http://172.16.154.130:69",
            onBack = {},
            onSaveConfig = { _, _, _, _, _, _, _ -> },
            onToggleAutoAuth = { true to null },
            onDetectGateway = { null },
            onAuthNow = { SrunAuth.Result(true, "认证成功") },
            onRequestIgnoreBattery = {},
        )
    }
}
