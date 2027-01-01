package cn.edu.haut.hautbox.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.BuildConfig
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.campus.AppReleaseInfo
import cn.edu.haut.hautbox.data.campus.AppUpdateChecker
import cn.edu.haut.hautbox.data.campus.DateRemap
import cn.edu.haut.hautbox.data.campus.FocusAnalyzer
import cn.edu.haut.hautbox.data.campus.WanxiaoUtilityClient
import cn.edu.haut.hautbox.data.campus.WebDavConfig
import cn.edu.haut.hautbox.data.model.Term
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.ThemeSetting
import cn.edu.haut.hautbox.data.store.VisualStyle
import cn.edu.haut.hautbox.ui.components.BentoTileCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassPillButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import cn.edu.haut.hautbox.wifi.WifiGuardState
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun CampusHubScreen(
    state: AppUiState,
    wifiGuard: WifiGuardState,
    onOpenWifi: () -> Unit,
    onOpenPeriods: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenDorm: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenDeadlines: () -> Unit = {},
    onOpenPeer: () -> Unit = {},
    onExportIcs: () -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onQuickWifiAuth: () -> Unit,
    onSetTheme: (ThemeSetting) -> Unit,
    onSetStyle: (VisualStyle) -> Unit,
    onSetBlurTier: (Int) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit = {},
    onSetClassRemind: (Boolean) -> Unit,
    onSetAutoDnd: (Boolean) -> Unit = {},
    onSetTermStartOverride: (LocalDate?) -> Unit,
    onAddDateRemap: (dateYmd: String, targetDow: Int, note: String) -> Unit = { _, _, _ -> },
    onRemoveDateRemap: (dateYmd: String) -> Unit = {},
    onSaveWebDavConfig: (url: String, user: String, pass: String, path: String) -> Unit = { _, _, _, _ -> },
    onUploadWebDav: suspend () -> Result<String> = { Result.success("已备份") },
    onRestoreWebDav: suspend () -> Result<String> = { Result.success("已恢复") },
    onCheckUpdate: suspend () -> Result<AppReleaseInfo> = { Result.failure(IllegalStateException("未配置检查更新")) },
    onOpenUrl: (String) -> Unit = {},
    onLoadDemo: () -> Unit,
    onClearCache: () -> Unit,
    onLogout: () -> Unit,
    nowDate: LocalDate = LocalDate.now(),
) {
    val t = LocalHautTokens.current
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showWidgetGuide by remember { mutableStateOf(false) }
    var showCalendarSheet by remember { mutableStateOf(false) }
    var showRemapSheet by remember { mutableStateOf(false) }
    var showWebDavSheet by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }

    val displayName = state.studentName ?: if (state.demoMode) "演示同学" else "未登录"
    val studentMeta = buildString {
        append(state.studentId ?: "点击下方载入演示或登录教务")
        state.schedule?.student?.className?.let { append(" · $it") }
    }
    val utilitySummary = remember(state.utilityRecords) { WanxiaoUtilityClient.analyze(state.utilityRecords) }
    val focusStats = remember(state.focusSessions, nowDate) { FocusAnalyzer.summarize(state.focusSessions, today = nowDate) }

    PageTopPadding {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 10.dp),
        ) {
            Text(text = "HAUT BOX v${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = t.textTertiary)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "校园",
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                color = t.textPrimary,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 个人信息卡
            item {
                GlassCard(radius = 24.dp, padding = PaddingValues(16.dp), strong = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF2563EB), Color(0xFF7C3AED)),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = displayName.take(1),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(text = studentMeta, fontSize = 12.sp, color = t.textTertiary)
                        }
                        if (state.hasSessionOrDemo) {
                            TextButton(onClick = { showLogoutConfirm = true }) {
                                Text(
                                    text = if (state.demoMode) "退出演示" else "退出登录",
                                    fontSize = 12.5.sp,
                                    color = t.danger,
                                )
                            }
                        }
                    }
                }
            }

            // 2. 校园网快捷卡
            item {
                GlassCard(
                    radius = 22.dp,
                    padding = PaddingValues(16.dp),
                    accentTint = if (wifiGuard.running) t.success else null,
                    onClick = onOpenWifi,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    (if (wifiGuard.running) t.success else t.primary)
                                        .copy(alpha = if (t.isDark) 0.18f else 0.11f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = HautIcons.Wifi,
                                contentDescription = null,
                                tint = if (wifiGuard.running) t.success else t.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "校园网自动认证",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = t.textPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            (if (wifiGuard.running) t.success else t.textTertiary)
                                                .copy(alpha = 0.16f),
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = if (wifiGuard.running) "守护中" else "未启动",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (wifiGuard.running) t.success else t.textTertiary,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = wifiGuard.lastStatus,
                                fontSize = 11.5.sp,
                                color = t.textTertiary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(t.primary.copy(alpha = if (t.isDark) 0.22f else 0.12f))
                                .clickable(onClick = onQuickWifiAuth)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "认证",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = t.primary,
                            )
                        }
                    }
                }
            }

            // 3. 2×2 校园服务工具箱
            item {
                SectionEyebrow("校园百宝箱")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BentoTileCard(
                            icon = HautIcons.Book,
                            title = "图书馆 OPAC",
                            value = "馆藏检索",
                            subtitle = "查书 · 馆藏位置与借阅状态",
                            accent = t.primary,
                            badge = "直连",
                            onClick = onOpenLibrary,
                            modifier = Modifier.weight(1f),
                        )
                        BentoTileCard(
                            icon = HautIcons.Bolt,
                            title = "宿舍水电",
                            value = utilitySummary.latest?.let {
                                "${String.format(Locale.US, "%.1f", it.electricKwh)} kWh"
                            } ?: "去记一笔",
                            subtitle = utilitySummary.estimatedDaysLeft?.let { "预计可用 $it 天" } ?: "支持完美校园联查",
                            accent = if (utilitySummary.isLowBalance) t.warning else t.success,
                            badge = if (utilitySummary.isLowBalance) "偏低" else null,
                            onClick = onOpenDorm,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BentoTileCard(
                            icon = HautIcons.Timer,
                            title = "自习专注",
                            value = "${focusStats.todayMinutes} 分钟",
                            subtitle = "累计 ${focusStats.totalSessions} 次 · 7 日统计",
                            accent = t.secondary,
                            onClick = onOpenFocus,
                            modifier = Modifier.weight(1f),
                        )
                        BentoTileCard(
                            icon = HautIcons.Building,
                            title = "双校区指南",
                            value = "空课 · 热线",
                            subtitle = "莲花街 / 嵩山路教学楼食堂",
                            accent = t.primary,
                            onClick = onOpenGuide,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 4. 外观与质感
            item {
                SectionEyebrow("外观与质感")
                GlassCard(radius = 22.dp, padding = PaddingValues(vertical = 4.dp)) {
                    SegmentedRow(
                        label = "主题模式",
                        options = ThemeSetting.entries.map { it.label },
                        selectedIndex = ThemeSetting.entries.indexOf(state.themeSetting),
                        onSelect = { onSetTheme(ThemeSetting.entries[it]) },
                    )
                    RowDivider()
                    SegmentedRow(
                        label = "视觉风格",
                        options = VisualStyle.entries.map { it.label },
                        selectedIndex = VisualStyle.entries.indexOf(state.visualStyle),
                        onSelect = { onSetStyle(VisualStyle.entries[it]) },
                    )
                    RowDivider()
                    SegmentedRow(
                        label = "光影强度",
                        options = listOf("关", "轻", "标准"),
                        selectedIndex = state.blurTier.coerceIn(0, 2),
                        onSelect = onSetBlurTier,
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        RowDivider()
                        SwitchActionRow(
                            icon = HautIcons.Sparkles,
                            title = "Material You 动态取色",
                            subtitle = "跟随系统壁纸自动生成强调色与极光背景",
                            checked = state.dynamicColor,
                            onCheckedChange = onSetDynamicColor,
                        )
                    }
                }
            }

            // 5. 课表与桌面服务
            item {
                SectionEyebrow("课表与导出")
                GlassCard(radius = 22.dp, padding = PaddingValues(vertical = 4.dp)) {
                    NavActionRow(
                        icon = HautIcons.Clock,
                        title = "作息时间表",
                        subtitle = "桌面小组件与课前提醒按此时间计算",
                        onClick = onOpenPeriods,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Calendar,
                        title = "开学日期校准",
                        subtitle = state.termStartOverride?.let { "已设为 $it（第 1 周周一）" } ?: "自动按校历推算当前教学周",
                        onClick = { showCalendarSheet = true },
                    )
                    RowDivider(indentStart = 50.dp)
                    SwitchActionRow(
                        icon = HautIcons.Bell,
                        title = "课前 12 分钟提醒",
                        subtitle = "离线本地闹钟调度，不消耗后台流量",
                        checked = state.classRemind,
                        onCheckedChange = onSetClassRemind,
                    )
                    RowDivider(indentStart = 50.dp)
                    SwitchActionRow(
                        icon = HautIcons.Lock,
                        title = "上课自动勿扰（下课恢复）",
                        subtitle = "上课前 1 分钟自动切勿扰，需授予系统勿扰控制权",
                        checked = state.autoDnd,
                        onCheckedChange = onSetAutoDnd,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Repeat,
                        title = "节假日调休与补课规则",
                        subtitle = if (state.dateRemaps.isEmpty()) "支持设置放假停课或「周日补周三课」联动小组件" else "已配置 ${state.dateRemaps.size} 条调休规则",
                        onClick = { showRemapSheet = true },
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Exam,
                        title = "DDL 作业与待办倒计时",
                        subtitle = "待完成 ${state.deadlines.count { !it.done }} 项 · 自动同步至 .ics 日历导出",
                        onClick = onOpenDeadlines,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Calendar,
                        title = "室友 / 情侣共同空课",
                        subtitle = state.peerSchedule?.let { "已载入：${it.label} · 点击查看共同空课矩阵" }
                            ?: "纯离线对比双方课表，一眼找到约饭/自习时段",
                        onClick = onOpenPeer,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Share,
                        title = "导出本学期日历 (.ics)",
                        subtitle = "含课程、考场座位与 DDL 提醒，一键导入系统日历",
                        onClick = onExportIcs,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.More,
                        title = "桌面小组件添加指引",
                        subtitle = "2×2 下一节课 · 4×2 今日课表 · 2×2 DDL · 2×2 宿舍电费",
                        onClick = { showWidgetGuide = true },
                    )
                }
            }

            // 6. 数据与关于
            item {
                SectionEyebrow("数据与关于")
                GlassCard(radius = 22.dp, padding = PaddingValues(vertical = 4.dp)) {
                    NavActionRow(
                        icon = HautIcons.ExternalLink,
                        title = "WebDAV 云端备份（坚果云 / Alist）",
                        subtitle = if (state.webdavUrl.isNotBlank()) "已配置：${state.webdavUrl}" else "零三方服务器，直连你的个人云盘同步",
                        onClick = { showWebDavSheet = true },
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Share,
                        title = "导出本地备份 (.json)",
                        subtitle = "无损备份课表编辑、DDL、水电、专注与收藏书单（不含密码）",
                        onClick = onExportBackup,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Repeat,
                        title = "从备份文件恢复",
                        subtitle = "换机迁移一键还原全部个人数据",
                        onClick = onImportBackup,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Sparkles,
                        title = "载入演示数据",
                        subtitle = "预览完整课表、水电曲线、专注统计与 GPA 模拟",
                        onClick = onLoadDemo,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Trash,
                        title = "清除本地报文缓存",
                        subtitle = "保留登录态与自定义课程，重新拉取最新数据",
                        onClick = onClearCache,
                    )
                    RowDivider(indentStart = 50.dp)
                    NavActionRow(
                        icon = HautIcons.Refresh,
                        title = "检查新版本（国内直连镜像）",
                        subtitle = "当前 v${BuildConfig.VERSION_NAME} · 支持 ghfast / gh-proxy 高速直连下载",
                        onClick = { showUpdateSheet = true },
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "非官方开源工具 · 专为河南工业大学打造。\n所有账密与教务 Cookie 均经本机 AndroidKeyStore AES-GCM 加密保存，绝不上传任何第三方服务器。",
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp,
                    color = t.textTertiary,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(if (state.demoMode) "退出演示模式？" else "退出登录？") },
            text = { Text("将清除本机保存的教务密码、会话和缓存，保留学号供下次登录。") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirm = false
                    onLogout()
                }) { Text("确认退出", color = t.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("取消") }
            },
        )
    }

    if (showWidgetGuide) {
        WidgetGuideSheet(onDismiss = { showWidgetGuide = false })
    }

    if (showCalendarSheet) {
        TermStartCalibrateSheet(
            currentTerm = state.activeTerm ?: TermCalendar.currentTerm(),
            currentOverride = state.termStartOverride,
            onSelect = { d ->
                onSetTermStartOverride(d)
                showCalendarSheet = false
            },
            onDismiss = { showCalendarSheet = false },
        )
    }

    if (showRemapSheet) {
        DateRemapSheet(
            remaps = state.dateRemaps,
            defaultDate = nowDate.toString(),
            onAdd = onAddDateRemap,
            onRemove = onRemoveDateRemap,
            onDismiss = { showRemapSheet = false },
        )
    }

    if (showWebDavSheet) {
        WebDavBackupSheet(
            initialUrl = state.webdavUrl,
            initialUser = state.webdavUser,
            initialPass = state.webdavPass,
            initialPath = state.webdavPath,
            onSave = onSaveWebDavConfig,
            onUpload = onUploadWebDav,
            onRestore = onRestoreWebDav,
            onDismiss = { showWebDavSheet = false },
        )
    }

    if (showUpdateSheet) {
        AppUpdateSheet(
            onCheckUpdate = onCheckUpdate,
            onOpenUrl = onOpenUrl,
            onDismiss = { showUpdateSheet = false },
        )
    }
}

@Composable
private fun RowDivider(indentStart: Dp = 16.dp) {
    val t = LocalHautTokens.current
    HorizontalDivider(
        modifier = Modifier.padding(start = indentStart, end = 16.dp),
        thickness = 0.6.dp,
        color = t.border,
    )
}

@Composable
private fun SegmentedRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val t = LocalHautTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = t.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            options.forEachIndexed { idx, opt ->
                val sel = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (sel) t.primary.copy(alpha = if (t.isDark) 0.24f else 0.14f)
                            else t.well,
                        )
                        .border(
                            0.7.dp,
                            if (sel) t.primary.copy(alpha = 0.48f) else t.border,
                            CircleShape,
                        )
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = opt,
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) t.primary else t.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NavActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val t = LocalHautTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = t.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.5.sp, color = t.textPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 11.5.sp, color = t.textTertiary)
        }
        Icon(imageVector = HautIcons.ChevronRight, contentDescription = null, tint = t.textTertiary, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun SwitchActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val t = LocalHautTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = t.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.5.sp, color = t.textPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 11.5.sp, color = t.textTertiary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetGuideSheet(onDismiss: () -> Unit) {
    val t = LocalHautTokens.current
    val guides = listOf(
        "4 款可用组件" to "2×2 下一节课、4×2 今日课表、2×2 DDL 作业倒计时、2×2 宿舍电费余量。",
        "通用步骤" to "长按手机桌面空白处 -> 小组件 -> 找到「HAUT BOX」-> 拖出所需卡片。",
        "小米 / HyperOS" to "长按桌面 -> 添加小部件 -> 搜索 HAUT BOX；建议在安全中心放开自启动。",
        "vivo / OriginOS" to "长按桌面 -> 原子组件 / 小部件 -> 找到 HAUT BOX。",
        "OPPO / ColorOS" to "长按桌面 -> 添加卡片 / 小部件 -> HAUT BOX。",
        "华为 / 荣耀" to "桌面双指向内捏合 -> 窗口小工具 -> HAUT BOX。",
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (t.isDark) Color(0xFF10192E) else Color(0xFFFDFEFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "添加桌面小组件", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(text = "小组件只读本地快照，零耗电并在上下课时自动刷新。", fontSize = 12.sp, color = t.textTertiary)
            for ((brand, tip) in guides) {
                Column {
                    Text(text = brand, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = t.primary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = tip, fontSize = 13.sp, lineHeight = 19.sp, color = t.textSecondary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TermStartCalibrateSheet(
    currentTerm: Term,
    currentOverride: LocalDate?,
    onSelect: (LocalDate?) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    val autoStart = TermCalendar.startOf(currentTerm).first
    val todayMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val candidates = (-3..3).map { offset ->
        val d = autoStart.plusWeeks(offset.toLong())
        val tag = when (offset) {
            0 -> "默认校历"
            else -> if (offset > 0) "推迟 $offset 周" else "提前 ${-offset} 周"
        }
        d to tag
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (t.isDark) Color(0xFF10192E) else Color(0xFFFDFEFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "开学第一周周一校准", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(
                text = "若教务周次与当前校历差 1 周，可在此一键修正（${currentTerm.displayLabel}）。",
                fontSize = 12.sp,
                color = t.textTertiary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            for ((date, hint) in candidates) {
                val selected = (currentOverride == date) || (currentOverride == null && date == autoStart)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) t.primary.copy(alpha = 0.14f) else t.well)
                        .clickable { onSelect(if (date == autoStart) null else date) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = date.toString(),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) t.primary else t.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(text = hint, fontSize = 12.sp, color = t.textTertiary)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.well)
                    .clickable { onSelect(todayMonday) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "将本周设为第 1 周 ($todayMonday)",
                    fontSize = 13.5.sp,
                    color = t.textSecondary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRemapSheet(
    remaps: List<DateRemap>,
    defaultDate: String,
    onAdd: (dateYmd: String, targetDow: Int, note: String) -> Unit,
    onRemove: (dateYmd: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    var dateInput by remember { mutableStateOf(defaultDate) }
    var targetDow by remember { mutableIntStateOf(0) } // 0=放假, 1..7=按周X
    var noteInput by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (t.isDark) Color(0xFF10192E) else Color(0xFFFDFEFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "节假日调休与补课规则", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(
                text = "设置后将自动同步「今天」、桌面小组件与 12 分钟闹钟（如：周日补周三课，或法定节假日全天停课）。",
                fontSize = 12.sp,
                color = t.textTertiary,
            )
            OutlinedTextField(
                value = dateInput,
                onValueChange = { dateInput = it; err = null },
                label = { Text("日期 (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val opts = listOf(0 to "放假") + (1..7).map { it to "周${PeriodTimes.weekLabels[it - 1]}" }
                for ((v, lbl) in opts.take(4)) {
                    val sel = targetDow == v
                    Surface(
                        onClick = { targetDow = v },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        color = if (sel) t.primary.copy(alpha = 0.2f) else t.well,
                    ) {
                        Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                            Text(text = lbl, fontSize = 11.5.sp, color = if (sel) t.primary else t.textSecondary)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val opts = (4..7).map { it to "周${PeriodTimes.weekLabels[it - 1]}" }
                for ((v, lbl) in opts) {
                    val sel = targetDow == v
                    Surface(
                        onClick = { targetDow = v },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        color = if (sel) t.primary.copy(alpha = 0.2f) else t.well,
                    ) {
                        Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                            Text(text = lbl, fontSize = 11.5.sp, color = if (sel) t.primary else t.textSecondary)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = { Text("备注（如：国庆调休，选填）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            err?.let { Text(text = it, fontSize = 12.sp, color = t.danger) }
            PrimaryGradientButton(
                label = "添加调休规则",
                height = 46.dp,
                onClick = {
                    val parsed = runCatching { LocalDate.parse(dateInput.trim()) }.getOrNull()
                    if (parsed == null) {
                        err = "日期格式应为 YYYY-MM-DD（如 2026-10-10）"
                    } else {
                        onAdd(parsed.toString(), targetDow, noteInput)
                        noteInput = ""
                    }
                },
            )
            if (remaps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "已生效规则（${remaps.size}）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.textSecondary)
                for (r in remaps.take(8)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.well)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "${r.dateYmd} · ${r.summaryLabel}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                            if (r.note.isNotBlank()) {
                                Text(text = r.note, fontSize = 11.sp, color = t.textTertiary)
                            }
                        }
                        IconButton(onClick = { onRemove(r.dateYmd) }, modifier = Modifier.size(30.dp)) {
                            Icon(HautIcons.Trash, "删除", tint = t.textTertiary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebDavBackupSheet(
    initialUrl: String,
    initialUser: String,
    initialPass: String,
    initialPath: String,
    onSave: (url: String, user: String, pass: String, path: String) -> Unit,
    onUpload: suspend () -> Result<String>,
    onRestore: suspend () -> Result<String>,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(initialUrl.ifBlank { "https://dav.jianguoyun.com/dav/" }) }
    var user by remember { mutableStateOf(initialUser) }
    var pass by remember { mutableStateOf(initialPass) }
    var path by remember { mutableStateOf(initialPath.ifBlank { WebDavConfig.DEFAULT_REMOTE_PATH }) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (t.isDark) Color(0xFF10192E) else Color(0xFFFDFEFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "WebDAV 云端备份", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(
                text = "直连坚果云 / Alist / Nextcloud；应用密码经 AndroidKeyStore 加密存储，上传的 JSON 备份绝不含密码或 Cookie。",
                fontSize = 12.sp,
                color = t.textTertiary,
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("服务器地址 (HTTPS)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = user,
                onValueChange = { user = it },
                label = { Text("WebDAV 账号 / 邮箱") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it },
                label = { Text("应用专用密码") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text("远端文件路径") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            feedback?.let { (ok, msg) ->
                Text(text = msg, fontSize = 12.sp, color = if (ok) t.success else t.warning)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryGradientButton(
                    label = if (busy) "同步中..." else "立即备份到云端",
                    enabled = !busy,
                    height = 46.dp,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onSave(url, user, pass, path)
                        busy = true
                        feedback = null
                        scope.launch {
                            val res = onUpload()
                            busy = false
                            feedback = res.fold(
                                onSuccess = { true to it },
                                onFailure = { false to (it.message ?: "上传失败") },
                            )
                        }
                    },
                )
                GlassPillButton(
                    label = "云端恢复",
                    accent = true,
                    showArrow = false,
                    onClick = {
                        if (!busy) {
                            onSave(url, user, pass, path)
                            busy = true
                            feedback = null
                            scope.launch {
                                val res = onRestore()
                                busy = false
                                feedback = res.fold(
                                    onSuccess = { true to it },
                                    onFailure = { false to (it.message ?: "恢复失败") },
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppUpdateSheet(
    onCheckUpdate: suspend () -> Result<AppReleaseInfo>,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var release by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var mirrorIdx by remember { mutableIntStateOf(0) }

    fun triggerCheck() {
        loading = true
        errorMsg = null
        scope.launch {
            val res = onCheckUpdate()
            loading = false
            res.onSuccess { release = it }
                .onFailure { errorMsg = it.message ?: "检查更新失败" }
        }
    }

    LaunchedEffect(Unit) { triggerCheck() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (t.isDark) Color(0xFF10192E) else Color(0xFFFDFEFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "检查更新 · 国内直连加速", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(
                text = "当前版本 v${BuildConfig.VERSION_NAME} · 仓库 ${AppUpdateChecker.REPO}",
                fontSize = 12.sp,
                color = t.textTertiary,
            )

            when {
                loading -> {
                    Text(text = "正在查询 GitHub Release（自动回退国内加速节点）...", fontSize = 13.sp, color = t.textSecondary)
                }
                errorMsg != null -> {
                    Text(text = "查询失败：$errorMsg", fontSize = 13.sp, color = t.warning)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryGradientButton(
                            label = "重试检查",
                            height = 44.dp,
                            modifier = Modifier.weight(1f),
                            onClick = ::triggerCheck,
                        )
                        GlassPillButton(
                            label = "打开 Releases",
                            accent = true,
                            showArrow = false,
                            onClick = { onOpenUrl(AppUpdateChecker.RELEASES_PAGE) },
                        )
                    }
                }
                release != null -> {
                    val info = release!!
                    val sizeMb = info.apkSizeBytes?.let {
                        String.format(Locale.US, "%.2f MB", it / (1024.0 * 1024.0))
                    }
                    GlassCard(
                        radius = 18.dp,
                        padding = PaddingValues(14.dp),
                        accentTint = if (info.hasUpdate) t.primary else t.success,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (info.hasUpdate) "发现新版本 ${info.tagName}" else "已是最新版本 (${info.tagName})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (info.hasUpdate) t.primary else t.success,
                            )
                            if (sizeMb != null) {
                                Text(text = sizeMb, fontSize = 11.5.sp, color = t.textTertiary)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = info.notes.take(360),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = t.textSecondary,
                        )
                    }

                    Text(text = "选择下载通道（推荐国内直连镜像）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.textSecondary)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppUpdateChecker.DOWNLOAD_MIRRORS.forEachIndexed { idx, mirror ->
                            val sel = idx == mirrorIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) t.primary.copy(alpha = 0.16f) else t.well)
                                    .border(0.7.dp, if (sel) t.primary.copy(alpha = 0.5f) else t.border, RoundedCornerShape(12.dp))
                                    .clickable { mirrorIdx = idx }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = mirror.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (sel) t.primary else t.textPrimary,
                                )
                                if (sel) {
                                    Text(text = "已选", fontSize = 11.sp, color = t.primary)
                                }
                            }
                        }
                    }

                    val selectedMirror = AppUpdateChecker.DOWNLOAD_MIRRORS.getOrElse(mirrorIdx) {
                        AppUpdateChecker.DOWNLOAD_MIRRORS.first()
                    }
                    val dlUrl = info.mirroredApkUrl(selectedMirror)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryGradientButton(
                            label = if (dlUrl != null) "直连下载 APK" else "打开 Release 页面",
                            height = 46.dp,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenUrl(dlUrl ?: info.htmlUrl) },
                        )
                        GlassPillButton(
                            label = "GitHub",
                            accent = false,
                            showArrow = false,
                            onClick = { onOpenUrl(info.htmlUrl) },
                        )
                    }
                }
            }
        }
    }
}
