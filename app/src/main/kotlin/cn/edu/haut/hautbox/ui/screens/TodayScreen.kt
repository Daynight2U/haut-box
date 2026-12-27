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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.campus.CampusDirectory
import cn.edu.haut.hautbox.data.campus.DateRemapStore
import cn.edu.haut.hautbox.data.campus.DeadlineStore
import cn.edu.haut.hautbox.data.campus.DeadlineUrgency
import cn.edu.haut.hautbox.data.campus.FocusAnalyzer
import cn.edu.haut.hautbox.data.campus.WanxiaoUtilityClient
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.BentoTileCard
import cn.edu.haut.hautbox.ui.components.EmptyStateCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.HautTokens
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import cn.edu.haut.hautbox.wifi.WifiGuardState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: AppUiState,
    wifiGuard: WifiGuardState,
    onRefresh: () -> Unit,
    onToggleSkip: (LocalDate, Course) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenAcademicExams: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenDorm: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenWifi: () -> Unit,
    onStartFocusForCourse: (String) -> Unit = {},
    onOpenDeadlines: () -> Unit = {},
    onToggleDeadlineDone: (String) -> Unit = {},
    nowDate: LocalDate = LocalDate.now(),
    nowTime: LocalTime = LocalTime.now(),
) {
    val t = LocalHautTokens.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var selectedDateEpoch by rememberSaveable(nowDate) { mutableLongStateOf(nowDate.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedDateEpoch)
    val dateRibbonState = rememberLazyListState()
    var quickCourse by remember { mutableStateOf<Course?>(null) }

    LaunchedEffect(Unit) {
        dateRibbonState.scrollToItem(1)
    }

    val term = state.activeTerm ?: TermCalendar.currentTerm(nowDate)
    val dateWindow = remember(nowDate) { (-3L..10L).map { nowDate.plusDays(it) } }
    val selectedWeek = TermCalendar.weekOf(term, now = selectedDate, override = state.termStartOverride) ?: 1
    val allCourses = state.schedule?.courses.orEmpty()

    val selectedRemap = remember(selectedDate, state.dateRemaps) {
        DateRemapStore.findFor(selectedDate, state.dateRemaps)
    }
    val selectedDayCourses = remember(allCourses, selectedDate, selectedWeek, state.dateRemaps) {
        val dow = DateRemapStore.effectiveWeekday(selectedDate, state.dateRemaps) ?: return@remember emptyList()
        allCourses.filter { it.day == dow && it.activeIn(selectedWeek) }.sortedBy { it.startPeriod }
    }
    val activeSelectedCourses = remember(selectedDayCourses, state.skippedClassKeys, selectedDate) {
        selectedDayCourses.filterNot { state.isSkippedOn(selectedDate, it.id) }
    }
    val skippedSelectedCourses = remember(selectedDayCourses, state.skippedClassKeys, selectedDate) {
        selectedDayCourses.filter { state.isSkippedOn(selectedDate, it.id) }
    }

    val colorMap = remember(allCourses) {
        allCourses.map { it.name }.distinct()
            .mapIndexed { idx, nm -> nm to HautTokens.CoursePalette[idx % HautTokens.CoursePalette.size] }
            .toMap()
    }

    // 今日实况英雄状态（仅当选中今天或今日课表有正在上/即将开始的课程）
    val todayWeek = TermCalendar.weekOf(term, now = nowDate, override = state.termStartOverride) ?: 1
    val todayActiveCourses = remember(allCourses, nowDate, todayWeek, state.skippedClassKeys, state.dateRemaps) {
        val dow = DateRemapStore.effectiveWeekday(nowDate, state.dateRemaps) ?: return@remember emptyList()
        allCourses.filter { it.day == dow && it.activeIn(todayWeek) && !state.isSkippedOn(nowDate, it.id) }
            .sortedBy { it.startPeriod }
    }

    val utilitySummary = remember(state.utilityRecords) { WanxiaoUtilityClient.analyze(state.utilityRecords) }
    val focusStats = remember(state.focusSessions, nowDate) { FocusAnalyzer.summarize(state.focusSessions, nowDate) }
    val nextExam = remember(state.exams, nowDate) {
        val nowMs = LocalDateTime.of(nowDate, nowTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        state.exams.firstOrNull { it.startAtMillis == null || it.startAtMillis >= nowMs }
    }

    val greeting = when (nowTime.hour) {
        in 5..10 -> "早安"
        in 11..13 -> "午安"
        in 14..17 -> "下午好"
        else -> "晚上好"
    }

    PageTopPadding {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${nowDate.monthValue}月${nowDate.dayOfMonth}日 ${PeriodTimes.weekFull[nowDate.dayOfWeek.value - 1]} · 第 $todayWeek 周",
                    fontSize = 12.sp,
                    color = t.textTertiary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$greeting，${state.studentName ?: "同学"}",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = t.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selectedDate != nowDate) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedDateEpoch = nowDate.toEpochDay()
                        scope.launch { dateRibbonState.animateScrollToItem(1) }
                    },
                    shape = CircleShape,
                    color = t.primary.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = "回今天",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.primary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            GlassIconButton(
                icon = HautIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
                size = 36.dp,
            )
        }

        // 14 天横向滑动日期条
        LazyRow(
            state = dateRibbonState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(dateWindow) { d ->
                val isSelected = d == selectedDate
                val isToday = d == nowDate
                val wk = TermCalendar.weekOf(term, now = d, override = state.termStartOverride) ?: 1
                val effDow = DateRemapStore.effectiveWeekday(d, state.dateRemaps)
                val count = if (effDow == null) 0 else allCourses.count {
                    it.day == effDow && it.activeIn(wk) && !state.isSkippedOn(d, it.id)
                }
                val shape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .width(48.dp)
                        .clip(shape)
                        .background(
                            when {
                                isSelected -> t.primary
                                isToday -> t.primary.copy(alpha = if (t.isDark) 0.20f else 0.12f)
                                else -> t.panelStrong
                            },
                        )
                        .border(0.7.dp, if (isSelected) t.primary else t.border, shape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedDateEpoch = d.toEpochDay()
                        }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (isToday) "今" else PeriodTimes.weekLabels[d.dayOfWeek.value - 1],
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) Color.White else if (isToday) t.primary else t.textTertiary,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${d.dayOfMonth}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.White else t.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val dots = count.coerceAtMost(3)
                        for (i in 0 until dots) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color.White.copy(alpha = 0.9f) else t.primary),
                            )
                        }
                        if (dots == 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. 正在上课 / 下节课程进度卡（选中今天时展示实况进度与换楼提示）
                if (selectedDate == nowDate && todayActiveCourses.isNotEmpty()) {
                    item {
                        HeroLiveClassCard(
                            courses = todayActiveCourses,
                            periods = state.periods,
                            nowTime = nowTime,
                            onOpenSchedule = onOpenSchedule,
                        )
                    }
                }

                // 2. 选中日期当日课表卡片（支持单日停课与恢复）
                item {
                    val dayTitle = if (selectedDate == nowDate) {
                        "今日课程（${activeSelectedCourses.size}）"
                    } else {
                        "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日 ${PeriodTimes.weekFull[selectedDate.dayOfWeek.value - 1]}（${activeSelectedCourses.size}）"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionEyebrow(dayTitle)
                            selectedRemap?.let { rm ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(t.warning.copy(alpha = if (t.isDark) 0.18f else 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = rm.summaryLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = t.warning,
                                    )
                                }
                            }
                        }
                        TextButton(onClick = onOpenSchedule) {
                            Text(text = "周课表 ›", fontSize = 12.sp, color = t.primary)
                        }
                    }

                    if (selectedDayCourses.isEmpty()) {
                        EmptyStateCard(
                            icon = HautIcons.TodaySun,
                            title = if (selectedDate == nowDate) "今天没有排课" else "当日无课程安排",
                            subtitle = "适合去图书馆自习，或点下方「自习专注」开启一段番茄钟。",
                            actionLabel = "开始专注",
                            onAction = onOpenFocus,
                        )
                    } else {
                        GlassCard(radius = 22.dp, padding = PaddingValues(14.dp), strong = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (c in activeSelectedCourses) {
                                    val accent = colorMap[c.name] ?: HautTokens.courseColor(c.name)
                                    TodayCourseRow(
                                        course = c,
                                        periods = state.periods,
                                        accent = accent,
                                        isSkipped = false,
                                        onClick = { quickCourse = c },
                                        onToggleSkip = { onToggleSkip(selectedDate, c) },
                                    )
                                }
                                if (skippedSelectedCourses.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(t.well)
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "当日已停课（${skippedSelectedCourses.size}）",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = t.textTertiary,
                                        )
                                        for (c in skippedSelectedCourses) {
                                            TodayCourseRow(
                                                course = c,
                                                periods = state.periods,
                                                accent = t.textTertiary,
                                                isSkipped = true,
                                                onClick = { quickCourse = c },
                                                onToggleSkip = { onToggleSkip(selectedDate, c) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2.5 近期 DDL 紧迫提醒（有待完成 DDL 时显示）
                val pendingDdls = state.deadlines.filter { !it.done }.sortedBy { it.dueMillis }
                if (pendingDdls.isNotEmpty()) {
                    val nowMs = LocalDateTime.of(nowDate, nowTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionEyebrow("近期 DDL（${pendingDdls.size}）")
                            TextButton(onClick = onOpenDeadlines, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                Text("全部 ›", fontSize = 12.sp, color = t.primary)
                            }
                        }
                        GlassCard(radius = 20.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (d in pendingDdls.take(2)) {
                                    val urg = DeadlineStore.urgencyOf(d, nowMs)
                                    val badgeColor = when (urg) {
                                        DeadlineUrgency.OVERDUE, DeadlineUrgency.CRITICAL -> t.danger
                                        DeadlineUrgency.SOON -> t.warning
                                        else -> t.primary
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .border(1.5.dp, badgeColor, CircleShape)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleDeadlineDone(d.id)
                                                },
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onOpenDeadlines() },
                                        ) {
                                            Text(
                                                text = d.title,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = t.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            d.courseName?.let { cn ->
                                                Text(text = cn, fontSize = 11.sp, color = t.textTertiary, maxLines = 1)
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(badgeColor.copy(alpha = if (t.isDark) 0.18f else 0.12f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = DeadlineStore.formatCountdown(d.dueMillis, nowMs),
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = badgeColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. 2×2 校园服务实况 Bento 矩阵
                item {
                    SectionEyebrow("校园服务速览")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BentoTileCard(
                                icon = HautIcons.Bolt,
                                title = "宿舍电费",
                                value = utilitySummary.latest?.let { "%.1f 度".format(it.electricKwh) } ?: "未记录",
                                subtitle = utilitySummary.estimatedDaysLeft?.let { "预计可用约 $it 天" }
                                    ?: "点击录入或同步水电",
                                badge = if (utilitySummary.isLowBalance) "余额偏低" else null,
                                accent = if (utilitySummary.isLowBalance) t.warning else t.success,
                                onClick = onOpenDorm,
                                modifier = Modifier.weight(1f),
                            )
                            BentoTileCard(
                                icon = HautIcons.Book,
                                title = "馆藏检索",
                                value = "HAUT 图书馆",
                                subtitle = "搜书名 · 索书号 · 实时可借",
                                accent = t.primary,
                                onClick = onOpenLibrary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BentoTileCard(
                                icon = HautIcons.Timer,
                                title = "今日专注",
                                value = "${focusStats.todayMinutes} 分钟",
                                subtitle = "累计 ${focusStats.totalSessions} 次番茄自习",
                                accent = t.violet,
                                onClick = onOpenFocus,
                                modifier = Modifier.weight(1f),
                            )
                            BentoTileCard(
                                icon = HautIcons.Building,
                                title = "校园指南",
                                value = "莲花街 · 嵩山路",
                                subtitle = "空教室参考 · 食堂 · 热线",
                                accent = t.secondary,
                                onClick = onOpenGuide,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 4. 近期考试 & 校园网快捷条
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            radius = 18.dp,
                            padding = PaddingValues(14.dp),
                            onClick = onOpenAcademicExams,
                        ) {
                            Text(text = "最近考试", fontSize = 11.5.sp, color = t.textTertiary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = nextExam?.name ?: "暂无待考",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = nextExam?.let { e ->
                                    val days = e.startAtMillis?.let {
                                        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()).toLocalDate()
                                        ChronoUnit.DAYS.between(nowDate, dt)
                                    }
                                    val seat = e.seat?.let { " · 座 $it" }.orEmpty()
                                    if (days != null) "${days}天后$seat" else e.timeRangeText
                                } ?: "查看本学期考场",
                                fontSize = 11.sp,
                                color = t.primary,
                                maxLines = 1,
                            )
                        }
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            radius = 18.dp,
                            padding = PaddingValues(14.dp),
                            onClick = onOpenWifi,
                        ) {
                            Text(text = "校园网守护", fontSize = 11.5.sp, color = t.textTertiary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (wifiGuard.running) "已开启守护" else "未启动守护",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (wifiGuard.running) t.success else t.textPrimary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = wifiGuard.lastStatus,
                                fontSize = 11.sp,
                                color = t.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.navigationBarsPadding()) }
            }
        }
    }

    quickCourse?.let { course ->
        TodayCourseQuickSheet(
            course = course,
            periods = state.periods,
            isSkipped = state.isSkippedOn(selectedDate, course.id),
            onStartFocus = {
                quickCourse = null
                onStartFocusForCourse(course.name)
            },
            onToggleSkip = {
                quickCourse = null
                onToggleSkip(selectedDate, course)
            },
            onDismiss = { quickCourse = null },
        )
    }
}

@Composable
private fun HeroLiveClassCard(
    courses: List<Course>,
    periods: List<Pair<String, String>>,
    nowTime: LocalTime,
    onOpenSchedule: () -> Unit,
) {
    val t = LocalHautTokens.current
    fun range(c: Course): Pair<LocalTime, LocalTime>? {
        val s = periods.getOrNull(c.startPeriod - 1)?.first ?: return null
        val e = periods.getOrNull(c.endPeriod - 1)?.second ?: return null
        return runCatching { LocalTime.parse(s) to LocalTime.parse(e) }.getOrNull()
    }

    var ongoingIdx = -1
    var upcomingIdx = -1
    for (i in courses.indices) {
        val (st, et) = range(courses[i]) ?: continue
        if (!nowTime.isBefore(st) && nowTime.isBefore(et)) {
            ongoingIdx = i
            break
        }
        if (nowTime.isBefore(st) && upcomingIdx == -1) {
            upcomingIdx = i
        }
    }

    val activeIdx = if (ongoingIdx >= 0) ongoingIdx else upcomingIdx
    if (activeIdx < 0) return
    val current = courses[activeIdx]
    val (st, et) = range(current) ?: return
    val next = courses.getOrNull(activeIdx + 1)
    val switchHint = CampusDirectory.detectBuildingSwitch(current, next)

    val isOngoing = ongoingIdx >= 0
    val totalMin = ChronoUnit.MINUTES.between(st, et).coerceAtLeast(1)
    val elapsedMin = ChronoUnit.MINUTES.between(st, nowTime).coerceIn(0, totalMin)
    val progress = if (isOngoing) (elapsedMin.toFloat() / totalMin.toFloat()).coerceIn(0f, 1f) else 0f
    val statusText = if (isOngoing) {
        "正在上课 · 还剩 ${ChronoUnit.MINUTES.between(nowTime, et).coerceAtLeast(1)} 分钟"
    } else {
        val lead = ChronoUnit.MINUTES.between(nowTime, st).coerceAtLeast(1)
        if (lead >= 60) "下一节 · ${lead / 60} 小时 ${lead % 60} 分后" else "下一节 · $lead 分钟后"
    }

    GlassCard(
        radius = 22.dp,
        padding = PaddingValues(16.dp),
        accentTint = if (isOngoing) t.success else t.primary,
        strong = true,
        onClick = onOpenSchedule,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isOngoing) t.success else t.primary),
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = statusText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isOngoing) t.success else t.primary,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "$st - $et",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = t.textSecondary,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = current.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = t.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = listOfNotNull(current.room, current.teacher).joinToString(" · ").ifEmpty { "第 ${current.startPeriod}-${current.endPeriod} 节" },
            fontSize = 12.5.sp,
            color = t.textSecondary,
        )
        if (isOngoing) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = t.success,
                trackColor = t.well,
            )
        }
        if (switchHint != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(t.warning.copy(alpha = if (t.isDark) 0.16f else 0.12f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = HautIcons.Location,
                    contentDescription = null,
                    tint = t.warning,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = switchHint.message,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = t.warning,
                )
            }
        }
    }
}

@Composable
private fun TodayCourseRow(
    course: Course,
    periods: List<Pair<String, String>>,
    accent: Color,
    isSkipped: Boolean,
    onClick: () -> Unit,
    onToggleSkip: () -> Unit,
) {
    val t = LocalHautTokens.current
    val sTime = periods.getOrNull(course.startPeriod - 1)?.first ?: "--:--"
    val eTime = periods.getOrNull(course.endPeriod - 1)?.second ?: "--:--"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.width(48.dp)) {
            Text(
                text = sTime,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isSkipped) t.textTertiary else t.textPrimary,
            )
            Text(
                text = eTime,
                fontSize = 10.5.sp,
                color = t.textTertiary,
            )
        }
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(32.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = course.name,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (isSkipped) TextDecoration.LineThrough else TextDecoration.None,
                color = if (isSkipped) t.textTertiary else t.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    "第${course.startPeriod}-${course.endPeriod}节",
                    course.shortRoom ?: course.room,
                ).joinToString(" · "),
                fontSize = 11.5.sp,
                color = t.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            onClick = onToggleSkip,
            shape = CircleShape,
            color = if (isSkipped) t.primary.copy(alpha = 0.14f) else t.well,
        ) {
            Text(
                text = if (isSkipped) "恢复" else "停课",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isSkipped) t.primary else t.textSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayCourseQuickSheet(
    course: Course,
    periods: List<Pair<String, String>>,
    isSkipped: Boolean,
    onStartFocus: () -> Unit,
    onToggleSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    val sTime = periods.getOrNull(course.startPeriod - 1)?.first ?: "--:--"
    val eTime = periods.getOrNull(course.endPeriod - 1)?.second ?: "--:--"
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = course.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(
                text = listOfNotNull(
                    "第${course.startPeriod}-${course.endPeriod}节 ($sTime - $eTime)",
                    course.room,
                    course.teacher,
                    course.rawWeeks,
                ).joinToString(" · "),
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = t.textSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            PrimaryGradientButton(
                label = "以此课程开始专注",
                height = 46.dp,
                onClick = onStartFocus,
            )
            Surface(
                onClick = onToggleSkip,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = if (isSkipped) t.primary.copy(alpha = 0.14f) else t.well,
            ) {
                Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isSkipped) "恢复当日上课" else "标记当日停课一次",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSkipped) t.primary else t.textPrimary,
                    )
                }
            }
        }
    }
}
