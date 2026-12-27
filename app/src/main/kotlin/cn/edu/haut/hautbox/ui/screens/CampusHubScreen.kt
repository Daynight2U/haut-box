package cn.edu.haut.hautbox.ui.screens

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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.campus.FocusAnalyzer
import cn.edu.haut.hautbox.data.campus.WanxiaoUtilityClient
import cn.edu.haut.hautbox.data.model.Term
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.ThemeSetting
import cn.edu.haut.hautbox.data.store.VisualStyle
import cn.edu.haut.hautbox.ui.components.BentoTileCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import cn.edu.haut.hautbox.wifi.WifiGuardState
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
    onExportIcs: () -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onQuickWifiAuth: () -> Unit,
    onSetTheme: (ThemeSetting) -> Unit,
    onSetStyle: (VisualStyle) -> Unit,
    onSetBlurTier: (Int) -> Unit,
    onSetClassRemind: (Boolean) -> Unit,
    onSetTermStartOverride: (LocalDate?) -> Unit,
    onLoadDemo: () -> Unit,
    onClearCache: () -> Unit,
    onLogout: () -> Unit,
    nowDate: LocalDate = LocalDate.now(),
) {
    val t = LocalHautTokens.current
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showWidgetGuide by remember { mutableStateOf(false) }
    var showCalendarSheet by remember { mutableStateOf(false) }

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
                            subtitle = "零登录查书 · 索书号定位",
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
                    NavActionRow(
                        icon = HautIcons.Exam,
                        title = "DDL 作业与待办倒计时",
                        subtitle = "待完成 ${state.deadlines.count { !it.done }} 项 · 自动同步至 .ics 日历导出",
                        onClick = onOpenDeadlines,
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
                        subtitle = "2×2 下一节课 · 4×2 今日课表",
                        onClick = { showWidgetGuide = true },
                    )
                }
            }

            // 6. 数据与关于
            item {
                SectionEyebrow("数据与关于")
                GlassCard(radius = 22.dp, padding = PaddingValues(vertical = 4.dp)) {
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
            text = { Text("将清除本机保存的会话 Cookie 与缓存，回到登录页。") },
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
        "通用步骤" to "长按手机桌面空白处 -> 小组件 -> 找到「HAUT BOX」-> 拖出 2×2 或 4×2 卡片。",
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
