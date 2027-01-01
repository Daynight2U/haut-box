package cn.edu.haut.hautbox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import cn.edu.haut.hautbox.data.campus.DeadlineStore
import cn.edu.haut.hautbox.data.campus.FocusSession
import cn.edu.haut.hautbox.data.campus.GradeAnalytics
import cn.edu.haut.hautbox.data.campus.HautLibraryOpacClient
import cn.edu.haut.hautbox.data.campus.LibraryHomeOverview
import cn.edu.haut.hautbox.data.campus.PeerScheduleMatcher
import cn.edu.haut.hautbox.data.campus.UtilityMeterRecord
import cn.edu.haut.hautbox.data.demo.DemoData
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.ThemeSetting
import cn.edu.haut.hautbox.data.store.VisualStyle
import cn.edu.haut.hautbox.ui.components.AuroraBackdrop
import cn.edu.haut.hautbox.ui.components.FloatingGlassNavBar
import cn.edu.haut.hautbox.ui.components.NavTabItem
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.screens.AcademicScreen
import cn.edu.haut.hautbox.ui.screens.CampusGuideScreen
import cn.edu.haut.hautbox.ui.screens.CampusHubScreen
import cn.edu.haut.hautbox.ui.screens.DeadlineScreen
import cn.edu.haut.hautbox.ui.screens.DormUtilityScreen
import cn.edu.haut.hautbox.ui.screens.FocusTimerScreen
import cn.edu.haut.hautbox.ui.screens.LibraryScreen
import cn.edu.haut.hautbox.ui.screens.LoginScreen
import cn.edu.haut.hautbox.ui.screens.PeerScheduleScreen
import cn.edu.haut.hautbox.ui.screens.ScheduleScreen
import cn.edu.haut.hautbox.ui.screens.TodayScreen
import cn.edu.haut.hautbox.ui.screens.WifiScreen
import cn.edu.haut.hautbox.ui.state.FocusTimerController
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
        val dayMs = 86_400_000L

        val demoUtility = listOf(
            UtilityMeterRecord("d1", nowMs - dayMs * 6, "莲花街2号楼-408", 112.4, 15.6, "完美校园"),
            UtilityMeterRecord("d2", nowMs - dayMs * 3, "莲花街2号楼-408", 97.8, 13.8, "完美校园"),
            UtilityMeterRecord("d3", nowMs - dayMs, "莲花街2号楼-408", 88.2, 12.6, "完美校园"),
            UtilityMeterRecord("d4", nowMs, "莲花街2号楼-408", 84.6, 12.3, "在线同步"),
        )
        val demoFocus = listOf(
            FocusSession("f1", "算法与数据结构", 45, nowMs - dayMs * 3),
            FocusSession("f2", "计算机网络", 25, nowMs - dayMs * 2),
            FocusSession("f3", "概率论与数理统计", 50, nowMs - dayMs),
            FocusSession("f4", "面向对象程序设计", 25, nowMs - 3_600_000L),
            FocusSession("f5", "大学英语（四）", 25, nowMs - 600_000L),
        )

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
            utilityAccount = sch.student.id.orEmpty(),
            utilityRecords = demoUtility,
            focusSessions = demoFocus,
            deadlines = DeadlineStore.demoDeadlines(nowMs),
            peerSchedule = PeerScheduleMatcher.demoPeerSchedule(),
            newlyPublishedGradeKeys = gradesMap[term.key].orEmpty().take(1).map { GradeAnalytics.stableKey(it) }.toSet(),
            librarySearchHistory = listOf("数据结构", "操作系统", "算法导论"),
            savedBooks = HautLibraryOpacClient.demoBooks().take(1),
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
            NavTabItem("今天", HautIcons.TodaySun),
            NavTabItem("课表", HautIcons.Calendar),
            NavTabItem("学业", HautIcons.Grade),
            NavTabItem("校园", HautIcons.More),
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

    @Test fun todayDark() = snap("today_dark", ThemeSetting.DARK, navTab = 0) { s ->
        TodayScreen(
            state = s,
            wifiGuard = wifiGuard,
            onRefresh = {},
            onToggleSkip = { _, _ -> },
            onOpenSchedule = {},
            onOpenAcademicExams = {},
            onOpenLibrary = {},
            onOpenDorm = {},
            onOpenFocus = {},
            onOpenGuide = {},
            onOpenWifi = {},
            nowDate = fixedDate,
            nowTime = fixedTime,
        )
    }

    @Test fun todayLight() = snap("today_light", ThemeSetting.LIGHT, navTab = 0) { s ->
        TodayScreen(
            state = s,
            wifiGuard = wifiGuard,
            onRefresh = {},
            onToggleSkip = { _, _ -> },
            onOpenSchedule = {},
            onOpenAcademicExams = {},
            onOpenLibrary = {},
            onOpenDorm = {},
            onOpenFocus = {},
            onOpenGuide = {},
            onOpenWifi = {},
            nowDate = fixedDate,
            nowTime = fixedTime,
        )
    }

    @Test fun scheduleDark() = snap("schedule_dark", ThemeSetting.DARK, navTab = 1) { s ->
        ScheduleScreen(
            state = s,
            onRefresh = {},
            onSwitchTerm = {},
            onAddCustomCourse = { _, _, _, _, _, _, _, _ -> },
            onSaveOverride = {},
            onResetOverride = {},
            onToggleSkip = { _, _ -> },
            onSchedulePractical = { _, _, _, _, _, _, _ -> },
            onDeleteCustomCourse = {},
            onShareText = {},
            onExportIcs = {},
            nowDate = fixedDate,
            nowTime = fixedTime,
        )
    }

    @Test fun scheduleLight() = snap("schedule_light", ThemeSetting.LIGHT, navTab = 1) { s ->
        ScheduleScreen(
            state = s,
            onRefresh = {},
            onSwitchTerm = {},
            onAddCustomCourse = { _, _, _, _, _, _, _, _ -> },
            onSaveOverride = {},
            onResetOverride = {},
            onToggleSkip = { _, _ -> },
            onSchedulePractical = { _, _, _, _, _, _, _ -> },
            onDeleteCustomCourse = {},
            onShareText = {},
            onExportIcs = {},
            nowDate = fixedDate,
            nowTime = fixedTime,
        )
    }

    @Test fun academicGradeDark() = snap("academic_grade_dark", ThemeSetting.DARK, navTab = 2) { s ->
        AcademicScreen(
            state = s,
            initialTab = 0,
            initialAllTerms = true,
            onLoadTerm = { _, _ -> },
            onLoadAll = {},
            onRefreshExams = {},
            nowMillis = fixedMillis,
        )
    }

    @Test fun academicExamDark() = snap("academic_exam_dark", ThemeSetting.DARK, navTab = 2) { s ->
        AcademicScreen(
            state = s,
            initialTab = 1,
            initialAllTerms = true,
            onLoadTerm = { _, _ -> },
            onLoadAll = {},
            onRefreshExams = {},
            nowMillis = fixedMillis,
        )
    }

    @Test fun campusDark() = snap("campus_dark", ThemeSetting.DARK, navTab = 3) { s ->
        CampusHubScreen(
            state = s,
            wifiGuard = wifiGuard,
            onOpenWifi = {},
            onOpenPeriods = {},
            onOpenLibrary = {},
            onOpenDorm = {},
            onOpenFocus = {},
            onOpenGuide = {},
            onExportIcs = {},
            onQuickWifiAuth = {},
            onSetTheme = {},
            onSetStyle = {},
            onSetBlurTier = {},
            onSetClassRemind = {},
            onSetTermStartOverride = {},
            onLoadDemo = {},
            onClearCache = {},
            onLogout = {},
            nowDate = fixedDate,
        )
    }

    @Test fun campusLight() = snap("campus_light", ThemeSetting.LIGHT, navTab = 3) { s ->
        CampusHubScreen(
            state = s,
            wifiGuard = wifiGuard,
            onOpenWifi = {},
            onOpenPeriods = {},
            onOpenLibrary = {},
            onOpenDorm = {},
            onOpenFocus = {},
            onOpenGuide = {},
            onExportIcs = {},
            onQuickWifiAuth = {},
            onSetTheme = {},
            onSetStyle = {},
            onSetBlurTier = {},
            onSetClassRemind = {},
            onSetTermStartOverride = {},
            onLoadDemo = {},
            onClearCache = {},
            onLogout = {},
            nowDate = fixedDate,
        )
    }

    @Test fun libraryResumesSameSearchAfterLogin() {
        val searches = java.util.concurrent.CopyOnWriteArrayList<String>()
        snap("library_session_start", ThemeSetting.DARK) {
            LibraryScreen(
                onBack = {},
                initialOverview = LibraryHomeOverview(listOf("建筑"), emptyList()),
                connectLibrary = { connected, _ -> androidx.compose.runtime.LaunchedEffect(Unit) { connected() } },
                search = { keyword, field, page, _ ->
                    searches.add("$keyword/$field/$page")
                    if (searches.size == 1) Result.failure(cn.edu.haut.hautbox.data.campus.LibraryAuthRequired())
                    else Result.success(HautLibraryOpacClient.parseSearchResponse(
                        """{"code":0,"data":{"total":1,"dataList":[{"title":"中国建筑史","bibId":"test"}]}}""", keyword, field,
                    ))
                },
            )
        }
        composeRule.onNodeWithText("建筑").performClick()
        composeRule.waitUntil(6000) { composeRule.onAllNodesWithText("中国建筑史").fetchSemanticsNodes().isNotEmpty() }
        org.junit.Assert.assertEquals(listOf("建筑/ALL/1", "建筑/ALL/1"), searches.toList())
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/library_resumed.png")
    }

    @Test fun libraryAuthentication() {
        var opened = ""
        snap("library_before_auth", ThemeSetting.DARK) {
            LibraryScreen(
                onBack = {},
                initialOverview = LibraryHomeOverview(listOf("数据结构"), emptyList()),
                onOpenWebUrl = { opened = it },
                connectLibrary = { _, cancel -> androidx.compose.runtime.LaunchedEffect(Unit) { cancel() } },
                search = { keyword, field, _, _ ->
                    runCatching {
                        HautLibraryOpacClient.parseSearchResponse(
                            "<html><body>统一认证中心跳转中... const urlParams = new URLSearchParams</body></html>",
                            keyword, field,
                        )
                    }
                },
            )
        }
        composeRule.onNodeWithText("数据结构").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("继续检索").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("urlParams", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("共 0 册", substring = true).assertDoesNotExist()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/library_auth.png")
        composeRule.onNodeWithText("浏览器查书").performClick()
        org.junit.Assert.assertTrue(opened.contains("/mspace/searchList?strSearchType=keyword&strText=%E6%95%B0%E6%8D%AE%E7%BB%93%E6%9E%84&optr="))
    }

    @Test fun libraryDark() = snap("library_dark", ThemeSetting.DARK) { s ->
        LibraryScreen(
            onBack = {},
            initialOverview = LibraryHomeOverview(
                hotKeywords = HautLibraryOpacClient.defaultKeywords,
                hotBooks = HautLibraryOpacClient.demoBooks(),
                isDemoFallback = false,
            ),
            searchHistory = s.librarySearchHistory,
            savedBooks = s.savedBooks,
        )
    }

    @Test fun deadlinesDark() = snap("deadlines_dark", ThemeSetting.DARK) { s ->
        DeadlineScreen(
            state = s,
            onBack = {},
            onAddDeadline = { _, _, _, _ -> },
            onToggleDone = {},
            onRemove = {},
            nowMillis = fixedMillis,
        )
    }

    @Test fun peerDark() = snap("peer_dark", ThemeSetting.DARK) { s ->
        PeerScheduleScreen(
            state = s,
            onBack = {},
            onShareMyCompactJson = {},
            onImportPeerJson = { Result.success("ok") },
            onLoadDemoPeer = {},
            onClearPeer = {},
        )
    }

    @Test fun dormDark() = snap("dorm_dark", ThemeSetting.DARK) { s ->
        DormUtilityScreen(
            state = s,
            onBack = {},
            onAddRecord = { _, _, _ -> },
            onRemoveRecord = {},
            onQueryOnline = { Result.success(s.utilityRecords.last()) },
        )
    }

    @Test fun focusDark() = snap("focus_dark", ThemeSetting.DARK) { s ->
        FocusTimerScreen(
            state = s,
            timer = FocusTimerController(clock = { fixedMillis }),
            onBack = {},
            onFinishNow = {},
            noisePreset = cn.edu.haut.hautbox.data.campus.AmbientNoisePreset.RAIN,
            nowDate = fixedDate,
        )
    }

    @Test fun guideDark() = snap("guide_dark", ThemeSetting.DARK) { s ->
        CampusGuideScreen(
            state = s,
            onBack = {},
            onCopyText = {},
            onDialPhone = {},
            nowDate = fixedDate,
        )
    }

    @Test fun loginDark() = snap("login_dark", ThemeSetting.DARK) {
        LoginScreen(loading = false, error = null, onLogin = { _, _, _ -> }, onDemoMode = {}, initialUsername = "202414070108")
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
}
