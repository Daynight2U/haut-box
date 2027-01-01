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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import cn.edu.haut.hautbox.data.campus.AppUpdateChecker
import cn.edu.haut.hautbox.data.campus.AmbientNoiseEngine
import cn.edu.haut.hautbox.data.campus.AmbientNoisePreset
import cn.edu.haut.hautbox.data.campus.GradeReportRenderer
import cn.edu.haut.hautbox.data.campus.PeerScheduleMatcher
import cn.edu.haut.hautbox.data.campus.ScheduleExporter
import cn.edu.haut.hautbox.data.campus.SchedulePosterRenderer
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.GradeSummary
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
import cn.edu.haut.hautbox.ui.screens.DeadlineScreen
import cn.edu.haut.hautbox.ui.screens.DormUtilityScreen
import cn.edu.haut.hautbox.ui.screens.FocusTimerScreen
import cn.edu.haut.hautbox.ui.screens.LibraryScreen
import cn.edu.haut.hautbox.ui.screens.LoginScreen
import cn.edu.haut.hautbox.ui.screens.PeerScheduleScreen
import cn.edu.haut.hautbox.ui.screens.PeriodEditorScreen
import cn.edu.haut.hautbox.ui.screens.ScheduleScreen
import cn.edu.haut.hautbox.ui.screens.TodayScreen
import cn.edu.haut.hautbox.ui.screens.WifiScreen
import cn.edu.haut.hautbox.ui.state.FocusTimerController
import cn.edu.haut.hautbox.ui.theme.HautBoxTheme
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import cn.edu.haut.hautbox.wifi.WifiAuthService
import cn.edu.haut.hautbox.wifi.WifiGuardState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

private enum class SubRoute {
    NONE,
    WIFI,
    PERIODS,
    LIBRARY,
    DORM,
    FOCUS,
    GUIDE,
    DEADLINES,
    PEER,
}

class MainActivity : ComponentActivity() {

    private val pendingShortcut = MutableStateFlow<String?>(null)
    private val pendingImportFeedback = MutableStateFlow<String?>(null)

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            val repo = (application as HautBoxApp).repository
            runCatching {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("无法读取所选文件")
            }.onSuccess { raw ->
                val msg = repo.importBackupJson(raw).fold(
                    onSuccess = { it },
                    onFailure = { "恢复失败：${it.message ?: "文件格式无效"}" },
                )
                pendingImportFeedback.value = msg
            }.onFailure {
                pendingImportFeedback.value = "读取备份失败：${it.message ?: "未知错误"}"
            }
        }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("haut_shortcut")?.let { pendingShortcut.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as HautBoxApp).repository
        intent?.getStringExtra("haut_shortcut")?.let { pendingShortcut.value = it }

        setContent {
            val state by repo.state.collectAsState()
            val wifiGuard by WifiAuthService.state.collectAsState()
            val shortcut by pendingShortcut.collectAsState()
            val importMsg by pendingImportFeedback.collectAsState()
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
                dynamicColor = state.dynamicColor,
            ) {
                if (!state.hasSessionOrDemo) {
                    LoginScreen(
                        loading = state.loading,
                        error = state.error,
                        onLogin = { u, p, remember -> scope.launch { repo.login(u, p, remember) } },
                        onDemoMode = { repo.enterDemoMode() },
                        initialUsername = repo.lastLoginUser(),
                    )
                } else {
                    HautMainShell(
                        state = state,
                        wifiGuard = wifiGuard,
                        repo = repo,
                        pendingShortcut = shortcut,
                        onShortcutConsumed = { pendingShortcut.value = null },
                        externalMessage = importMsg,
                        onExternalMessageConsumed = { pendingImportFeedback.value = null },
                        onRequestNotificationPermission = ::requestNotificationsIfNeeded,
                        onShowToast = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
                        onOpenBatterySettings = { repo.openBatteryOptimizationSettings(this) },
                        onRequestImportBackup = {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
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
    pendingShortcut: String? = null,
    onShortcutConsumed: () -> Unit = {},
    externalMessage: String? = null,
    onExternalMessageConsumed: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onShowToast: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestImportBackup: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var academicTab by rememberSaveable { mutableIntStateOf(0) }
    var subRouteOrd by rememberSaveable { mutableIntStateOf(SubRoute.NONE.ordinal) }
    val subRoute = SubRoute.entries.getOrElse(subRouteOrd) { SubRoute.NONE }
    fun setSubRoute(r: SubRoute) { subRouteOrd = r.ordinal }

    // 实时分钟级时钟：对准下一分钟整点刷新，零空转开销，驱动倒计时与课表时间线
    val nowDateTime by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            val now = LocalDateTime.now()
            value = now
            val waitMs = ((60 - now.second) * 1000L - now.nano / 1_000_000L).coerceIn(500L, 60_500L)
            delay(waitMs)
        }
    }
    val nowMillis = remember(nowDateTime) {
        nowDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    // 跨页面且抗进程回收的挂钟专注计时器
    val focusTimer = remember {
        FocusTimerController(
            onPersist = { snap -> repo.saveFocusTimerSnapshot(snap) },
        ).also { ctrl ->
            repo.loadFocusTimerSnapshot()?.let { ctrl.restore(it) }
        }
    }

    val navItems = remember {
        listOf(
            NavTabItem("今天", HautIcons.TodaySun),
            NavTabItem("课表", HautIcons.Calendar),
            NavTabItem("学业", HautIcons.Grade),
            NavTabItem("校园", HautIcons.More),
        )
    }

    BackHandler(enabled = subRoute != SubRoute.NONE) {
        setSubRoute(SubRoute.NONE)
    }

    // 环境声场：提升到主壳层，跨页面不中断；专注进行中自动播放，暂停/结束自动停止
    val noiseEngine = remember { AmbientNoiseEngine() }
    var noisePresetOrd by rememberSaveable { mutableIntStateOf(0) }
    var noiseVolume by rememberSaveable { mutableFloatStateOf(0.6f) }
    var noisePreviewTick by remember { mutableIntStateOf(0) }
    var noisePreviewing by remember { mutableStateOf(false) }
    val noisePreset = AmbientNoisePreset.entries.getOrElse(noisePresetOrd) { AmbientNoisePreset.OFF }

    LaunchedEffect(noisePreviewTick, focusTimer.isRunning, subRoute) {
        if (focusTimer.isRunning || subRoute != SubRoute.FOCUS || noisePreset == AmbientNoisePreset.OFF) {
            noisePreviewing = false
        } else if (noisePreviewing) {
            delay(7000)
            noisePreviewing = false
        }
    }
    LaunchedEffect(focusTimer.isRunning, noisePreset, noisePreviewing) {
        if (noisePreset != AmbientNoisePreset.OFF && (focusTimer.isRunning || noisePreviewing)) {
            noiseEngine.setPreset(noisePreset)
        } else {
            noiseEngine.stop()
        }
    }
    LaunchedEffect(noiseVolume) { noiseEngine.setVolume(noiseVolume) }
    DisposableEffect(Unit) {
        onDispose { noiseEngine.stop() }
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    fun showUndoMessage(msg: String, onUndo: () -> Unit) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = "撤销",
                duration = SnackbarDuration.Short,
            )
            if (res == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    // 处理桌面长按快捷方式
    LaunchedEffect(pendingShortcut) {
        when (pendingShortcut) {
            "today" -> { tabIndex = 0; setSubRoute(SubRoute.NONE) }
            "library" -> setSubRoute(SubRoute.LIBRARY)
            "dorm" -> setSubRoute(SubRoute.DORM)
            "focus" -> setSubRoute(SubRoute.FOCUS)
            "deadlines" -> setSubRoute(SubRoute.DEADLINES)
        }
        if (pendingShortcut != null) onShortcutConsumed()
    }

    // 展示来自文件导入等的提示
    LaunchedEffect(externalMessage) {
        if (externalMessage != null) {
            showMessage(externalMessage)
            onExternalMessageConsumed()
        }
    }

    LaunchedEffect(focusTimer.endAtMillis) {
        val endAt = focusTimer.endAtMillis ?: return@LaunchedEffect
        val waitMs = (endAt - focusTimer.now()).coerceAtLeast(0L)
        if (waitMs > 0L) delay(waitMs)
        if (focusTimer.isFinished()) {
            val course = focusTimer.courseName
            val mins = focusTimer.durationMinutes
            focusTimer.reset()
            repo.recordFocusSession(course, mins)
            showMessage("专注完成！已记录「$course」+$mins 分钟")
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
                exams = currentState.exams,
                deadlines = currentState.deadlines,
            )
            val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "haut-schedule.ics")
            file.writeText(ics, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "HAUT BOX 学期课表（含考试与DDL）")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "导出或导入到系统日历 (.ics)"))
        }.onFailure {
            showMessage("导出 .ics 失败：${it.message ?: "未知错误"}")
        }
    }

    fun exportPoster(currentState: AppUiState, week: Int, darkTheme: Boolean) {
        val data = currentState.schedule
        if (data == null || data.courses.isEmpty()) {
            showMessage("当前暂无课表数据可生成海报")
            return
        }
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                runCatching {
                    val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
                    val file = File(exportDir, "haut-schedule-w$week.png")
                    SchedulePosterRenderer.renderToPngFile(
                        data = data,
                        week = week,
                        periods = currentState.periods,
                        termStartOverride = currentState.termStartOverride,
                        isDark = darkTheme,
                        outputFile = file,
                    )
                }
            }
            res.onSuccess { file ->
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "HAUT BOX 第 $week 周课表")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(Intent.createChooser(intent, "保存或分享高清周课表海报"))
            }.onFailure {
                showMessage("生成海报失败：${it.message ?: "未知错误"}")
            }
        }
    }

    fun exportGradePoster(
        studentName: String,
        termTitle: String,
        items: List<GradeItem>,
        summary: GradeSummary,
        gpaScale4: Boolean,
        privacyMask: Boolean,
        darkTheme: Boolean,
    ) {
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                runCatching {
                    val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
                    val file = File(exportDir, "haut-grade-report.png")
                    GradeReportRenderer.renderToPngFile(
                        studentName = studentName,
                        termTitle = termTitle,
                        items = items,
                        summary = summary,
                        gpaScale4 = gpaScale4,
                        privacyMask = privacyMask,
                        isDark = darkTheme,
                        outputFile = file,
                    )
                }
            }
            res.onSuccess { file ->
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "HAUT BOX 成绩单 ($termTitle)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(Intent.createChooser(intent, "保存或分享 1080P 成绩单长图"))
            }.onFailure {
                showMessage("生成成绩单失败：${it.message ?: "未知错误"}")
            }
        }
    }

    fun exportBackup() {
        runCatching {
            val json = repo.exportBackupJson()
            val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "haut-box-backup.json")
            file.writeText(json, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "HAUT BOX 本地备份")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "保存或发送本地备份 (.json)"))
        }.onFailure {
            showMessage("导出备份失败：${it.message ?: "未知错误"}")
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
            AnimatedContent(
                targetState = subRoute,
                transitionSpec = {
                    val enteringSub = targetState != SubRoute.NONE
                    if (enteringSub) {
                        (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(200))) togetherWith
                            fadeOut(tween(150))
                    } else {
                        fadeIn(tween(180)) togetherWith
                            (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(160)))
                    }
                },
                label = "subRouteTransition",
            ) { route ->
                when (route) {
                    SubRoute.WIFI -> WifiScreen(
                        state = state,
                        wifiGuard = wifiGuard,
                        batteryOptimized = repo.isBatteryOptimized(),
                        portalUrl = repo.getPortalUrl(),
                        onBack = { setSubRoute(SubRoute.NONE) },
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
                        onBack = { setSubRoute(SubRoute.NONE) },
                        onUpdatePeriod = { idx, s, e -> repo.setPeriod(idx, s, e) },
                        onReset = {
                            repo.resetPeriods()
                            showMessage("已恢复默认作息时间")
                        },
                    )

                    SubRoute.LIBRARY -> LibraryScreen(
                        onBack = { setSubRoute(SubRoute.NONE) },
                        searchHistory = state.librarySearchHistory,
                        savedBooks = state.savedBooks,
                        onRecordSearch = { repo.recordLibrarySearch(it) },
                        onClearHistory = {
                            repo.clearLibrarySearchHistory()
                            showMessage("已清空馆藏搜索历史")
                        },
                        onToggleSaveBook = { book ->
                            val saved = repo.toggleSaveBook(book)
                            showMessage(if (saved) "已收藏《${book.title}》到离线书单" else "已移出收藏书单")
                        },
                        onOpenWebUrl = { url ->
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                showMessage("无法打开浏览器")
                            }
                        },
                    )

                    SubRoute.DORM -> DormUtilityScreen(
                        state = state,
                        onBack = { setSubRoute(SubRoute.NONE) },
                        onAddRecord = { room, elec, water ->
                            repo.addUtilityRecord(room, elec, water)
                            showMessage("已记录 $room 当前电量 $elec kWh")
                        },
                        onRemoveRecord = { id ->
                            val removed = repo.removeUtilityRecord(id)
                            if (removed != null) {
                                showUndoMessage("已删除「${removed.roomName} · ${removed.electricKwh} kWh」") {
                                    repo.restoreUtilityRecord(removed)
                                }
                            }
                        },
                        onQueryOnline = { account -> repo.queryUtilityOnline(account) },
                    )

                    SubRoute.FOCUS -> FocusTimerScreen(
                        state = state,
                        timer = focusTimer,
                        onBack = { setSubRoute(SubRoute.NONE) },
                        onFinishNow = {
                            val course = focusTimer.courseName
                            val mins = focusTimer.finish()
                            if (mins != null) {
                                repo.recordFocusSession(course, mins)
                                showMessage("已记录专注「$course」+$mins 分钟")
                            } else {
                                showMessage("未满 1 分钟，本轮计时已重置")
                            }
                        },
                        nowDate = nowDateTime.toLocalDate(),
                        noisePreset = noisePreset,
                        noiseVolume = noiseVolume,
                        onNoisePresetChange = { p ->
                            noisePresetOrd = p.ordinal
                            noisePreviewing = !focusTimer.isRunning && p != AmbientNoisePreset.OFF
                            noisePreviewTick++
                        },
                        onNoiseVolumeChange = { noiseVolume = it },
                    )

                    SubRoute.GUIDE -> CampusGuideScreen(
                        state = state,
                        onBack = { setSubRoute(SubRoute.NONE) },
                        onCopyText = ::copyToClipboard,
                        onDialPhone = ::dialPhone,
                        nowDate = nowDateTime.toLocalDate(),
                    )

                    SubRoute.DEADLINES -> DeadlineScreen(
                        state = state,
                        onBack = { setSubRoute(SubRoute.NONE) },
                        onAddDeadline = { title, course, due, note ->
                            repo.addDeadline(title, course, due, note)
                            showMessage("已添加 DDL：$title")
                        },
                        onToggleDone = { id ->
                            val toggled = repo.toggleDeadlineDone(id)
                            if (toggled != null && toggled.done) {
                                showUndoMessage("已完成「${toggled.title}」") {
                                    repo.toggleDeadlineDone(id)
                                }
                            }
                        },
                        onRemove = { id ->
                            val removed = repo.removeDeadline(id)
                            if (removed != null) {
                                showUndoMessage("已删除「${removed.title}」") {
                                    repo.restoreDeadline(removed)
                                }
                            }
                        },
                        nowMillis = nowMillis,
                    )

                    SubRoute.PEER -> PeerScheduleScreen(
                        state = state,
                        onBack = { setSubRoute(SubRoute.NONE) },
                        onShareMyCompactJson = {
                            val data = state.schedule
                            if (data == null || data.courses.isEmpty()) {
                                showMessage("当前暂无课表可分享")
                            } else {
                                val compact = PeerScheduleMatcher.exportCompactJson(data)
                                shareText(compact, chooserTitle = "分享脱敏课表代码（共同空课对比）")
                            }
                        },
                        onImportPeerJson = { raw ->
                            val res = repo.importPeerSchedule(raw)
                            res.onSuccess { showMessage(it) }
                            res
                        },
                        onLoadDemoPeer = {
                            repo.loadDemoPeerSchedule()
                            showMessage("已载入演示室友课表")
                        },
                        onClearPeer = {
                            repo.clearPeerSchedule()
                            showMessage("已清除对方课表对比")
                        },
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
                                            if (nowSkipped) {
                                                showUndoMessage("已标记今日停课 · ${course.name}") {
                                                    repo.toggleSkipClass(date, course.id)
                                                }
                                            } else {
                                                showMessage("已恢复上课 · ${course.name}")
                                            }
                                        },
                                        onOpenSchedule = { tabIndex = 1 },
                                        onOpenAcademicExams = {
                                            academicTab = 1
                                            tabIndex = 2
                                        },
                                        onOpenLibrary = { setSubRoute(SubRoute.LIBRARY) },
                                        onOpenDorm = { setSubRoute(SubRoute.DORM) },
                                        onOpenFocus = { setSubRoute(SubRoute.FOCUS) },
                                        onOpenGuide = { setSubRoute(SubRoute.GUIDE) },
                                        onOpenWifi = { setSubRoute(SubRoute.WIFI) },
                                        onStartFocusForCourse = { name ->
                                            focusTimer.updateCourse(name)
                                            if (!focusTimer.isRunning) focusTimer.start()
                                            setSubRoute(SubRoute.FOCUS)
                                        },
                                        onOpenDeadlines = { setSubRoute(SubRoute.DEADLINES) },
                                        onToggleDeadlineDone = { id ->
                                            val toggled = repo.toggleDeadlineDone(id)
                                            if (toggled != null && toggled.done) {
                                                showUndoMessage("已完成「${toggled.title}」") {
                                                    repo.toggleDeadlineDone(id)
                                                }
                                            }
                                        },
                                        nowDate = nowDateTime.toLocalDate(),
                                        nowTime = nowDateTime.toLocalTime(),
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
                                            val prev = repo.resetCourseOverride(id)
                                            if (prev != null) {
                                                showUndoMessage("已还原教务原课程 · ${prev.name}") {
                                                    repo.saveCourseOverride(prev)
                                                }
                                            }
                                        },
                                        onToggleSkip = { date, course ->
                                            val nowSkipped = repo.toggleSkipClass(date, course.id)
                                            if (nowSkipped) {
                                                showUndoMessage("已标记今日停课 · ${course.name}") {
                                                    repo.toggleSkipClass(date, course.id)
                                                }
                                            } else {
                                                showMessage("已恢复上课 · ${course.name}")
                                            }
                                        },
                                        onSchedulePractical = { practical, day, s, e, room, weeks, raw ->
                                            repo.schedulePracticalCourse(practical, day, s, e, room, weeks, raw)
                                            showMessage("已将「${practical.name}」排入课表")
                                        },
                                        onDeleteCustomCourse = { id ->
                                            val removed = repo.removeCustomCourse(id)
                                            if (removed != null) {
                                                showUndoMessage("已删除「${removed.name}」") {
                                                    repo.restoreCustomCourse(removed)
                                                }
                                            }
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
                                        onExportPoster = { week -> exportPoster(state, week, t.isDark) },
                                        nowDate = nowDateTime.toLocalDate(),
                                        nowTime = nowDateTime.toLocalTime(),
                                    )

                                    2 -> AcademicScreen(
                                        state = state,
                                        selectedTab = academicTab,
                                        onSelectTab = { academicTab = it },
                                        onLoadTerm = { term, force ->
                                            scope.launch { repo.loadGrades(term, force = force) }
                                        },
                                        onLoadAll = { scope.launch { repo.loadAllGrades() } },
                                        onRefreshExams = { scope.launch { repo.refreshAll(force = true) } },
                                        onExportGradePoster = { termTitle, items, summary, gpa4, mask ->
                                            exportGradePoster(
                                                studentName = state.studentName ?: "工大同学",
                                                termTitle = termTitle,
                                                items = items,
                                                summary = summary,
                                                gpaScale4 = gpa4,
                                                privacyMask = mask,
                                                darkTheme = t.isDark,
                                            )
                                        },
                                        onSetGraduationTarget = { target ->
                                            repo.setGraduationTargetCredits(target)
                                            showMessage("毕业目标学分已设为 ${target.toInt()} 学分")
                                        },
                                        nowMillis = nowMillis,
                                    )

                                    else -> CampusHubScreen(
                                        state = state,
                                        wifiGuard = wifiGuard,
                                        onOpenWifi = { setSubRoute(SubRoute.WIFI) },
                                        onOpenPeriods = { setSubRoute(SubRoute.PERIODS) },
                                        onOpenLibrary = { setSubRoute(SubRoute.LIBRARY) },
                                        onOpenDorm = { setSubRoute(SubRoute.DORM) },
                                        onOpenFocus = { setSubRoute(SubRoute.FOCUS) },
                                        onOpenGuide = { setSubRoute(SubRoute.GUIDE) },
                                        onOpenDeadlines = { setSubRoute(SubRoute.DEADLINES) },
                                        onOpenPeer = { setSubRoute(SubRoute.PEER) },
                                        onExportIcs = { exportIcs(state) },
                                        onExportBackup = ::exportBackup,
                                        onImportBackup = onRequestImportBackup,
                                        onQuickWifiAuth = {
                                            if (state.wifiUser.isBlank() || state.wifiPass.isBlank()) {
                                                setSubRoute(SubRoute.WIFI)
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
                                        onSetDynamicColor = { repo.setDynamicColor(it) },
                                        onSetClassRemind = { on ->
                                            if (on) onRequestNotificationPermission()
                                            repo.setClassRemind(on)
                                        },
                                        onSetAutoDnd = { on ->
                                            val ok = repo.setAutoDnd(on)
                                            if (!ok) {
                                                showMessage("请在系统设置中授予 HAUT BOX 勿扰控制权后再开启")
                                            } else {
                                                showMessage(if (on) "已开启上课自动勿扰（下课恢复）" else "已关闭上课自动勿扰")
                                            }
                                        },
                                        onSetTermStartOverride = { repo.setTermStartOverride(it) },
                                        onAddDateRemap = { d, dow, note ->
                                            repo.addDateRemap(d, dow, note)
                                            showMessage("已保存调休规则：$d")
                                        },
                                        onRemoveDateRemap = { d ->
                                            val removed = repo.removeDateRemap(d)
                                            if (removed != null) {
                                                showUndoMessage("已移除调休规则 ${removed.dateYmd}") {
                                                    repo.addDateRemap(removed.dateYmd, removed.targetDayOfWeek, removed.note)
                                                }
                                            }
                                        },
                                        onSaveWebDavConfig = { u, user, p, path ->
                                            repo.saveWebDavConfig(u, user, p, path)
                                        },
                                        onUploadWebDav = { repo.uploadBackupToWebDav() },
                                        onRestoreWebDav = { repo.restoreBackupFromWebDav() },
                                        onCheckUpdate = {
                                            withContext(Dispatchers.IO) {
                                                AppUpdateChecker.checkLatest(BuildConfig.VERSION_NAME)
                                            }
                                        },
                                        onOpenUrl = { url ->
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }.onFailure {
                                                showMessage("无法打开链接：$url")
                                            }
                                        },
                                        onLoadDemo = {
                                            repo.enterDemoMode()
                                            tabIndex = 0
                                            showMessage("已载入演示数据")
                                        },
                                        onClearCache = {
                                            repo.clearCache()
                                            showMessage("本地报文缓存已清除")
                                        },
                                        onLogout = {
                                            cn.edu.haut.hautbox.ui.screens.LibraryCookies.clear()
                                            repo.logout()
                                        },
                                        nowDate = nowDateTime.toLocalDate(),
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = focusTimer.isActive,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 86.dp),
                            ) {
                                ActiveFocusFloatingPill(
                                    timer = focusTimer,
                                    onClick = { setSubRoute(SubRoute.FOCUS) },
                                )
                            }

                            FloatingGlassNavBar(
                                selectedIndex = tabIndex,
                                items = navItems,
                                onSelect = {
                                    if (it == 2 && tabIndex != 2) academicTab = 0
                                    tabIndex = it
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        bottom = when {
                            subRoute != SubRoute.NONE -> 20.dp
                            focusTimer.isActive -> 132.dp
                            else -> 90.dp
                        },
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

@Composable
private fun ActiveFocusFloatingPill(
    timer: FocusTimerController,
    onClick: () -> Unit,
) {
    val t = LocalHautTokens.current
    val nowMs by produceState(initialValue = timer.now(), timer.isRunning) {
        value = timer.now()
        while (timer.isRunning) {
            val rem = timer.remainingMs(value)
            delay((rem % 1000L).coerceIn(16L, 1000L))
            value = timer.now()
        }
    }
    val clock = FocusTimerController.formatClock(timer.remainingMs(nowMs))
    val statusPrefix = if (timer.isRunning) "专注中" else "已暂停"

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = t.panelStrong,
        border = BorderStroke(0.9.dp, t.primary.copy(alpha = 0.45f)),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = HautIcons.Timer,
                contentDescription = null,
                tint = t.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "$statusPrefix $clock · ${timer.courseName}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = t.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
