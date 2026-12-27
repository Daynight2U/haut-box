package cn.edu.haut.hautbox.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.PracticalCourse
import cn.edu.haut.hautbox.data.model.Term
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.CourseOverride
import cn.edu.haut.hautbox.data.store.HautRepository
import cn.edu.haut.hautbox.ui.components.EmptyStateCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.GlassPickerSheet
import cn.edu.haut.hautbox.ui.components.GlassPillButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PickerOption
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.components.SegmentedTabBar
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.HautTokens
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import java.time.LocalDate
import java.time.LocalTime

private data class PlacedCourse(
    val course: Course,
    val lane: Int,
    val lanes: Int,
)

@Composable
fun ScheduleScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSwitchTerm: (Term) -> Unit,
    onAddCustomCourse: (name: String, room: String, teacher: String, day: Int, start: Int, end: Int, weeks: Set<Int>, rawWeeks: String) -> Unit,
    onSaveOverride: (CourseOverride) -> Unit,
    onResetOverride: (String) -> Unit,
    onToggleSkip: (LocalDate, Course) -> Unit,
    onSchedulePractical: (PracticalCourse, Int, Int, Int, String, Set<Int>, String) -> Unit,
    onDeleteCustomCourse: (String) -> Unit,
    onShareText: (week: Int) -> Unit,
    onExportIcs: () -> Unit,
    onExportPoster: (week: Int) -> Unit = {},
    nowDate: LocalDate = LocalDate.now(),
    nowTime: LocalTime = LocalTime.now(),
) {
    val t = LocalHautTokens.current
    val haptic = LocalHapticFeedback.current
    val data = state.schedule
    val totalWeeks = (data?.student?.totalWeeks ?: 20).coerceAtLeast(1)
    val currentWeek = (data?.student?.currentWeek ?: 1).coerceIn(1, totalWeeks)

    var viewMode by rememberSaveable { mutableIntStateOf(0) } // 0=周网格 / 1=周清单 / 2=课程与实践
    var selectedWeek by rememberSaveable(state.activeTerm?.key, data?.student?.currentWeek) {
        mutableStateOf<Int?>(null)
    }
    var weekDir by remember { mutableIntStateOf(1) }
    var showWeekendOverride by remember { mutableStateOf<Boolean?>(null) }

    var showWeekPicker by remember { mutableStateOf(false) }
    var showTermPicker by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var prefillSlot by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    var detailCourse by remember { mutableStateOf<Course?>(null) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }
    var schedulingPractical by remember { mutableStateOf<PracticalCourse?>(null) }

    val weekShown = (selectedWeek ?: currentWeek).coerceIn(1, totalWeeks)
    val allCourses = data?.courses.orEmpty()
    val hasWeekend = allCourses.any { it.day >= 6 }
    val showWeekend = showWeekendOverride ?: hasWeekend
    val dayCount = if (showWeekend) 7 else 5
    val shownCourses = remember(allCourses, weekShown, dayCount) {
        allCourses.filter { it.activeIn(weekShown) && it.day <= dayCount }
    }
    val colorMap = remember(allCourses) {
        allCourses.map { it.name }.distinct()
            .mapIndexed { idx, nm -> nm to HautTokens.CoursePalette[idx % HautTokens.CoursePalette.size] }
            .toMap()
    }
    val termStart = remember(data?.student?.termStart) {
        data?.student?.termStart?.let { runCatching { LocalDate.parse(it.replace('/', '-')) }.getOrNull() }
    }

    PageTopPadding {
        // 顶部栏
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = state.terms.isNotEmpty()) { showTermPicker = true }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = data?.student?.termName ?: state.activeTerm?.displayLabel ?: "当前学期",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = t.textTertiary,
                )
                if (state.terms.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(HautIcons.ChevronDown, null, tint = t.textTertiary, modifier = Modifier.size(13.dp))
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "课表",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    color = t.textPrimary,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (weekShown != currentWeek && viewMode != 2) {
                    GlassPillButton(
                        label = "回本周",
                        onClick = {
                            weekDir = if (currentWeek > weekShown) 1 else -1
                            selectedWeek = currentWeek
                        },
                        showArrow = false,
                        accent = true,
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                if (viewMode != 2) {
                    GlassPillButton(label = "第 $weekShown 周", onClick = { showWeekPicker = true })
                    Spacer(modifier = Modifier.width(5.dp))
                }
                GlassIconButton(
                    icon = HautIcons.WeekendGrid,
                    contentDescription = if (showWeekend) "仅看工作日" else "显示周末",
                    onClick = { showWeekendOverride = !showWeekend },
                    size = 33.dp,
                    tint = if (showWeekend) t.primary else t.textSecondary,
                )
                Spacer(modifier = Modifier.width(5.dp))
                GlassIconButton(
                    icon = HautIcons.Plus,
                    contentDescription = "添加课程",
                    onClick = { showAddSheet = true },
                    size = 33.dp,
                )
                Spacer(modifier = Modifier.width(5.dp))
                GlassIconButton(
                    icon = HautIcons.Share,
                    contentDescription = "分享或导出日历",
                    onClick = { showShareSheet = true },
                    size = 33.dp,
                )
                Spacer(modifier = Modifier.width(5.dp))
                GlassIconButton(
                    icon = HautIcons.Refresh,
                    contentDescription = "刷新",
                    onClick = onRefresh,
                    size = 33.dp,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            SegmentedTabBar(
                tabs = listOf("周网格", "周清单", "课程与实践"),
                selectedIndex = viewMode,
                onSelect = { viewMode = it },
            )
        }

        if (data == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 24.dp),
            ) {
                EmptyStateCard(
                    icon = HautIcons.Calendar,
                    title = "还没有课表数据",
                    subtitle = "点击右上角刷新重新拉取，或前往「校园」检查教务登录状态。",
                    actionLabel = "立即刷新",
                    onAction = onRefresh,
                )
            }
        } else {
            when (viewMode) {
                0 -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(weekShown, totalWeeks) {
                                var dragSum = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { dragSum = 0f },
                                    onHorizontalDrag = { _, amount -> dragSum += amount },
                                    onDragEnd = {
                                        if (dragSum < -70f && weekShown < totalWeeks) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            weekDir = 1
                                            selectedWeek = weekShown + 1
                                        } else if (dragSum > 70f && weekShown > 1) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            weekDir = -1
                                            selectedWeek = weekShown - 1
                                        }
                                    },
                                )
                            },
                    ) {
                        AnimatedContent(
                            targetState = weekShown to dayCount,
                            transitionSpec = {
                                val offsetSign = if (weekDir >= 0) 1 else -1
                                (slideInHorizontally { it / 6 * offsetSign } + fadeIn()) togetherWith
                                    (slideOutHorizontally { -it / 6 * offsetSign } + fadeOut())
                            },
                            label = "weekSwitch",
                        ) { (wk, dCount) ->
                            TimetableGrid(
                                week = wk,
                                dayCount = dCount,
                                courses = shownCourses,
                                colorMap = colorMap,
                                periods = state.periods,
                                termStart = termStart,
                                today = nowDate,
                                nowTime = nowTime,
                                isSkipped = { d, cid -> state.isSkippedOn(d, cid) },
                                onCourseTap = { detailCourse = it },
                                onEmptySlotTap = { d, s, e ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    prefillSlot = Triple(d, s, e)
                                    showAddSheet = true
                                },
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(top = 3.dp, bottom = 78.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val age = HautRepository.ageText(state.scheduleAtMillis)
                        Text(
                            text = if (state.offline) "$age · 离线缓存" else age,
                            fontSize = 10.sp,
                            color = t.textTertiary,
                        )
                    }
                }

                1 -> {
                    WeekAgendaList(
                        week = weekShown,
                        dayCount = dayCount,
                        courses = shownCourses,
                        colorMap = colorMap,
                        periods = state.periods,
                        termStart = termStart,
                        today = nowDate,
                        isSkipped = { d, cid -> state.isSkippedOn(d, cid) },
                        onCourseTap = { detailCourse = it },
                    )
                }

                else -> {
                    MasterCoursesAndPracticalView(
                        courses = allCourses,
                        practicals = data.practicalCourses,
                        colorMap = colorMap,
                        overriddenIds = state.overriddenCourseIds,
                        onCourseTap = { detailCourse = it },
                        onSchedulePractical = { schedulingPractical = it },
                    )
                }
            }
        }
    }

    if (showWeekPicker) {
        GlassPickerSheet(
            title = "选择周次",
            options = buildList {
                add(
                    PickerOption(
                        label = "跳转到本周",
                        value = currentWeek,
                        hint = "第 $currentWeek 周",
                        selected = weekShown == currentWeek,
                        dividerAfter = true,
                    ),
                )
                for (w in 1..totalWeeks) {
                    add(
                        PickerOption(
                            label = "第 $w 周",
                            value = w,
                            hint = if (w == currentWeek) "本周" else null,
                            selected = w == weekShown,
                        ),
                    )
                }
            },
            onSelect = { w ->
                weekDir = if (w >= weekShown) 1 else -1
                selectedWeek = w
                showWeekPicker = false
            },
            onDismiss = { showWeekPicker = false },
        )
    }

    if (showTermPicker) {
        GlassPickerSheet(
            title = "切换学期",
            options = state.terms.map { term ->
                PickerOption(
                    label = term.displayLabel,
                    value = term,
                    hint = if (term.key == state.activeTerm?.key) "当前" else null,
                    selected = term.key == state.activeTerm?.key,
                )
            },
            onSelect = { term ->
                selectedWeek = null
                showTermPicker = false
                onSwitchTerm(term)
            },
            onDismiss = { showTermPicker = false },
        )
    }

    detailCourse?.let { course ->
        val dateForCourse = termStart?.plusDays(((weekShown - 1) * 7 + (course.day - 1)).toLong())
        val isSkippedToday = dateForCourse != null && state.isSkippedOn(dateForCourse, course.id)
        CourseDetailSheet(
            course = course,
            accentColor = colorMap[course.name] ?: HautTokens.courseColor(course.name),
            periods = state.periods,
            dateLabel = dateForCourse?.let { "${it.monthValue}月${it.dayOfMonth}日" },
            isSkipped = isSkippedToday,
            isOverridden = state.overriddenCourseIds.contains(course.id),
            onToggleSkip = dateForCourse?.let { d ->
                {
                    onToggleSkip(d, course)
                    detailCourse = null
                }
            },
            onEdit = {
                detailCourse = null
                editingCourse = course
            },
            onResetOverride = if (state.overriddenCourseIds.contains(course.id)) {
                {
                    onResetOverride(course.id)
                    detailCourse = null
                }
            } else null,
            onDelete = if (course.isCustom) {
                {
                    onDeleteCustomCourse(course.id)
                    detailCourse = null
                }
            } else null,
            onDismiss = { detailCourse = null },
        )
    }

    editingCourse?.let { course ->
        EditOrAddCourseSheet(
            title = "编辑课程（仅改本地）",
            initialName = course.name,
            initialRoom = course.room.orEmpty(),
            initialTeacher = course.teacher.orEmpty(),
            initialDay = course.day,
            initialStart = course.startPeriod,
            initialEnd = course.endPeriod,
            initialWeeks = course.rawWeeks ?: "1-16周",
            buttonLabel = "保存修改",
            onConfirm = { n, r, tc, d, s, e, wSet, rw ->
                onSaveOverride(
                    CourseOverride(
                        courseId = course.id,
                        name = n,
                        room = r.ifBlank { null },
                        teacher = tc.ifBlank { null },
                        day = d,
                        startPeriod = s,
                        endPeriod = e,
                        weeks = wSet,
                        rawWeeks = rw.ifBlank { null },
                    ),
                )
                editingCourse = null
            },
            onDismiss = { editingCourse = null },
        )
    }

    if (showAddSheet) {
        val slot = prefillSlot
        EditOrAddCourseSheet(
            title = if (slot != null) "在 ${PeriodTimes.weekFull[slot.first - 1]} 第${slot.second}-${slot.third}节添加" else "添加自定义课程",
            initialName = "",
            initialRoom = "",
            initialTeacher = "",
            initialDay = slot?.first ?: 1,
            initialStart = slot?.second ?: 1,
            initialEnd = slot?.third ?: 2,
            initialWeeks = "1-16周",
            buttonLabel = "保存到课表",
            onConfirm = { n, r, tc, d, s, e, wSet, rw ->
                onAddCustomCourse(n, r, tc, d, s, e, wSet, rw)
                showAddSheet = false
                prefillSlot = null
            },
            onDismiss = {
                showAddSheet = false
                prefillSlot = null
            },
        )
    }

    schedulingPractical?.let { p ->
        EditOrAddCourseSheet(
            title = "排入实践课到周课表",
            initialName = p.name,
            initialRoom = "",
            initialTeacher = p.teacher.orEmpty(),
            initialDay = 5,
            initialStart = 5,
            initialEnd = 6,
            initialWeeks = p.rawWeeks ?: "17-18周",
            buttonLabel = "加入周课表",
            onConfirm = { _, r, _, d, s, e, wSet, rw ->
                onSchedulePractical(p, d, s, e, r, wSet, rw)
                schedulingPractical = null
            },
            onDismiss = { schedulingPractical = null },
        )
    }

    if (showShareSheet) {
        ShareScheduleSheet(
            week = weekShown,
            onShareText = {
                showShareSheet = false
                onShareText(weekShown)
            },
            onExportPoster = {
                showShareSheet = false
                onExportPoster(weekShown)
            },
            onExportIcs = {
                showShareSheet = false
                onExportIcs()
            },
            onDismiss = { showShareSheet = false },
        )
    }
}

@Composable
private fun TimetableGrid(
    week: Int,
    dayCount: Int,
    courses: List<Course>,
    colorMap: Map<String, Color>,
    periods: List<Pair<String, String>>,
    termStart: LocalDate?,
    today: LocalDate,
    nowTime: LocalTime,
    isSkipped: (LocalDate, String) -> Boolean,
    onCourseTap: (Course) -> Unit,
    onEmptySlotTap: (day: Int, startPeriod: Int, endPeriod: Int) -> Unit = { _, _, _ -> },
) {
    val t = LocalHautTokens.current
    val totalPeriods = PeriodTimes.count
    val timeColW = 24.dp
    val bandH = 11.dp
    val bandAfter1 = 4
    val bandAfter2 = 8
    val placed = remember(courses) { layoutCourses(courses) }

    fun periodTop(period: Int, rowH: Dp): Dp {
        var bands = 0
        if (period > bandAfter1) bands++
        if (period > bandAfter2) bands++
        return rowH * (period - 1) + bandH * bands
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp),
    ) {
        val headerH = 28.dp
        val availH = (maxHeight - headerH).coerceAtLeast(240.dp)
        val rowH = ((availH - bandH * 2) / totalPeriods).coerceIn(28.dp, 54.dp)
        val dayW = (maxWidth - timeColW) / dayCount
        val gridH = rowH * totalPeriods + bandH * 2

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerH),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(timeColW))
                for (d in 1..dayCount) {
                    val date = termStart?.plusDays(((week - 1) * 7 + (d - 1)).toLong())
                    val isToday = date == today
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isToday) t.primary.copy(alpha = if (t.isDark) 0.22f else 0.13f)
                                else Color.Transparent,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "周${PeriodTimes.weekLabels[d - 1]}",
                            fontSize = 11.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) t.primary else t.textSecondary,
                        )
                        if (date != null) {
                            Text(
                                text = "${date.monthValue}/${date.dayOfMonth}",
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                color = if (isToday) t.primary else t.textTertiary,
                            )
                        }
                    }
                }
            }

            val scrollModifier = if (gridH <= availH + 1.dp) Modifier else Modifier.verticalScroll(rememberScrollState())
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(scrollModifier),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridH)
                        .pointerInput(dayCount, rowH, dayW) {
                            val timeColPx = timeColW.toPx()
                            val dayWPx = dayW.toPx()
                            val rowHPx = rowH.toPx()
                            val bandHPx = bandH.toPx()
                            detectTapGestures { offset ->
                                val x = offset.x - timeColPx
                                if (x < 0f || dayWPx <= 0f) return@detectTapGestures
                                val day = (x / dayWPx).toInt() + 1
                                if (day !in 1..dayCount) return@detectTapGestures
                                val y = offset.y
                                val adjY = when {
                                    y < bandAfter1 * rowHPx -> y
                                    y < bandAfter1 * rowHPx + bandHPx -> return@detectTapGestures
                                    y < bandAfter2 * rowHPx + bandHPx -> y - bandHPx
                                    y < bandAfter2 * rowHPx + bandHPx * 2 -> return@detectTapGestures
                                    else -> y - bandHPx * 2
                                }
                                val period = (adjY / rowHPx).toInt() + 1
                                if (period !in 1..totalPeriods) return@detectTapGestures
                                val s = ((period - 1) / 2) * 2 + 1
                                val e = (s + 1).coerceAtMost(totalPeriods)
                                onEmptySlotTap(day, s, e)
                            }
                        },
                ) {
                    var todayCol = -1
                    if (termStart != null) {
                        for (d in 1..dayCount) {
                            val date = termStart.plusDays(((week - 1) * 7 + (d - 1)).toLong())
                            if (date == today) {
                                todayCol = d
                                Box(
                                    modifier = Modifier
                                        .offset(x = timeColW + dayW * (d - 1))
                                        .width(dayW)
                                        .fillMaxHeight()
                                        .background(t.primary.copy(alpha = if (t.isDark) 0.045f else 0.04f)),
                                )
                            }
                        }
                    }

                    for (p in 1..totalPeriods) {
                        Box(
                            modifier = Modifier
                                .padding(start = timeColW)
                                .offset(y = periodTop(p, rowH))
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(t.border.copy(alpha = if (p == 1) 0.4f else 0.2f)),
                        )
                    }

                    for (band in listOf(bandAfter1, bandAfter2)) {
                        Box(
                            modifier = Modifier
                                .offset(y = periodTop(band, rowH) + rowH)
                                .fillMaxWidth()
                                .height(bandH)
                                .background(
                                    if (t.isDark) Color.White.copy(alpha = 0.03f)
                                    else Color.Black.copy(alpha = 0.024f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (band == bandAfter1) "上午" else "下午",
                                fontSize = 7.5.sp,
                                lineHeight = 9.sp,
                                letterSpacing = 2.sp,
                                color = t.textTertiary.copy(alpha = 0.8f),
                            )
                        }
                    }

                    for (p in 1..totalPeriods) {
                        Box(
                            modifier = Modifier
                                .offset(y = periodTop(p, rowH))
                                .width(timeColW - 2.dp)
                                .height(rowH),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$p",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = t.textTertiary,
                            )
                        }
                    }

                    for (item in placed) {
                        val c = item.course
                        val date = termStart?.plusDays(((week - 1) * 7 + (c.day - 1)).toLong())
                        val skipped = date != null && isSkipped(date, c.id)
                        val topY = periodTop(c.startPeriod, rowH) + 1.5.dp
                        val bottomY = periodTop(c.endPeriod, rowH) + rowH - 1.5.dp
                        val cardW = (dayW / item.lanes) - 2.5.dp
                        val cardX = timeColW + 1.dp + dayW * (c.day - 1) + (dayW / item.lanes) * item.lane

                        CourseBlock(
                            course = c,
                            accent = colorMap[c.name] ?: HautTokens.courseColor(c.name),
                            skipped = skipped,
                            onClick = { onCourseTap(c) },
                            modifier = Modifier
                                .offset(x = cardX, y = topY)
                                .width(cardW)
                                .height((bottomY - topY).coerceAtLeast(22.dp)),
                        )
                    }

                    // 当前时间线指示（仅今日列显示）
                    if (todayCol in 1..dayCount) {
                        val currentPos = computeCurrentTimeY(periods, nowTime, rowH, ::periodTop)
                        if (currentPos != null) {
                            Row(
                                modifier = Modifier
                                    .offset(x = timeColW + dayW * (todayCol - 1) - 3.dp, y = currentPos - 3.dp)
                                    .width(dayW + 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(t.danger),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(1.4.dp)
                                        .background(t.danger.copy(alpha = 0.85f)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun computeCurrentTimeY(
    periods: List<Pair<String, String>>,
    nowTime: LocalTime,
    rowH: Dp,
    periodTop: (Int, Dp) -> Dp,
): Dp? {
    for (idx in periods.indices) {
        val st = runCatching { LocalTime.parse(periods[idx].first) }.getOrNull() ?: continue
        val et = runCatching { LocalTime.parse(periods[idx].second) }.getOrNull() ?: continue
        if (!nowTime.isBefore(st) && !nowTime.isAfter(et)) {
            val frac = (java.time.Duration.between(st, nowTime).toMinutes().toFloat() /
                java.time.Duration.between(st, et).toMinutes().coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            return periodTop(idx + 1, rowH) + rowH * frac
        }
    }
    return null
}

@Composable
private fun CourseBlock(
    course: Course,
    accent: Color,
    skipped: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalHautTokens.current
    val tight = (course.endPeriod - course.startPeriod + 1) <= 1
    val room = course.shortRoom
    val shape = RoundedCornerShape(9.dp)

    Row(
        modifier = modifier
            .alpha(if (skipped) 0.45f else 1f)
            .clip(shape)
            .background(accent.copy(alpha = if (t.isDark) 0.22f else 0.14f))
            .border(0.7.dp, accent.copy(alpha = if (t.isDark) 0.42f else 0.34f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight()
                .padding(vertical = 2.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Spacer(modifier = Modifier.width(3.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = course.name,
                fontSize = if (tight) 9.sp else 9.8.sp,
                lineHeight = if (tight) 10.5.sp else 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (skipped) TextDecoration.LineThrough else TextDecoration.None,
                color = t.textPrimary,
                maxLines = if (tight) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (!room.isNullOrBlank() && !tight) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (skipped) "已停课" else room,
                    fontSize = 8.sp,
                    lineHeight = 9.5.sp,
                    color = if (skipped) t.danger else t.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WeekAgendaList(
    week: Int,
    dayCount: Int,
    courses: List<Course>,
    colorMap: Map<String, Color>,
    periods: List<Pair<String, String>>,
    termStart: LocalDate?,
    today: LocalDate,
    isSkipped: (LocalDate, String) -> Boolean,
    onCourseTap: (Course) -> Unit,
) {
    val t = LocalHautTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (d in 1..dayCount) {
            val dayList = courses.filter { it.day == d }.sortedBy { it.startPeriod }
            if (dayList.isEmpty()) continue
            val date = termStart?.plusDays(((week - 1) * 7 + (d - 1)).toLong())
            val isToday = date == today
            item {
                val dateTxt = date?.let { " · ${it.monthValue}/${it.dayOfMonth}" }.orEmpty()
                SectionEyebrow(
                    text = "${PeriodTimes.weekFull[d - 1]}$dateTxt" + if (isToday) " · 今天" else "",
                )
            }
            items(dayList) { c ->
                val accent = colorMap[c.name] ?: HautTokens.courseColor(c.name)
                val skipped = date != null && isSkipped(date, c.id)
                val sTime = periods.getOrNull(c.startPeriod - 1)?.first ?: "--:--"
                val eTime = periods.getOrNull(c.endPeriod - 1)?.second ?: "--:--"
                GlassCard(
                    radius = 18.dp,
                    padding = PaddingValues(14.dp),
                    onClick = { onCourseTap(c) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = c.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (skipped) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (skipped) t.textTertiary else t.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = listOfNotNull(
                                    "第${c.startPeriod}-${c.endPeriod}节 ($sTime-$eTime)",
                                    c.room,
                                    c.teacher,
                                ).joinToString(" · "),
                                fontSize = 12.sp,
                                color = t.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (skipped) {
                            Text(
                                text = "已停课",
                                fontSize = 11.sp,
                                color = t.danger,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(t.danger.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.navigationBarsPadding()) }
    }
}

@Composable
private fun MasterCoursesAndPracticalView(
    courses: List<Course>,
    practicals: List<PracticalCourse>,
    colorMap: Map<String, Color>,
    overriddenIds: Set<String>,
    onCourseTap: (Course) -> Unit,
    onSchedulePractical: (PracticalCourse) -> Unit,
) {
    val t = LocalHautTokens.current
    var search by rememberSaveable { mutableStateOf("") }
    val q = search.trim()
    val filteredPracticals = remember(practicals, q) {
        if (q.isEmpty()) practicals
        else practicals.filter {
            it.name.contains(q, true) || it.teacher.orEmpty().contains(q, true)
        }
    }
    val filteredCourses = remember(courses, q) {
        if (q.isEmpty()) courses
        else courses.filter {
            it.name.contains(q, true) || it.teacher.orEmpty().contains(q, true) || it.room.orEmpty().contains(q, true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("搜索课程名、教师或教室", fontSize = 12.5.sp) },
                leadingIcon = { Icon(HautIcons.Search, null, tint = t.textTertiary, modifier = Modifier.size(16.dp)) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        androidx.compose.material3.IconButton(onClick = { search = "" }) {
                            Icon(HautIcons.Close, "清除", tint = t.textTertiary, modifier = Modifier.size(15.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = t.primary,
                    unfocusedBorderColor = t.border,
                    focusedTextColor = t.textPrimary,
                    unfocusedTextColor = t.textPrimary,
                ),
            )
        }
        if (filteredPracticals.isNotEmpty()) {
            item { SectionEyebrow("待排实践与线上课（${filteredPracticals.size}）") }
            items(filteredPracticals) { p ->
                GlassCard(radius = 18.dp, padding = PaddingValues(14.dp), accentTint = t.secondary) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = p.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = listOfNotNull(p.rawWeeks, p.teacher, p.credits?.let { "$it 学分" }).joinToString(" · "),
                                fontSize = 12.sp,
                                color = t.textSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = { onSchedulePractical(p) },
                            shape = CircleShape,
                            color = t.primary.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "排入课表",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = t.primary,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        item { SectionEyebrow("全学期已排课程时段（${filteredCourses.size}）") }
        items(filteredCourses.sortedWith(compareBy<Course> { it.day }.thenBy { it.startPeriod })) { c ->
            val accent = colorMap[c.name] ?: HautTokens.courseColor(c.name)
            val isEdited = overriddenIds.contains(c.id)
            GlassCard(
                radius = 18.dp,
                padding = PaddingValues(14.dp),
                onClick = { onCourseTap(c) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(32.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = c.name,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = t.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (c.isCustom || isEdited) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (c.isCustom) "自添" else "已改",
                                    fontSize = 10.sp,
                                    color = t.primary,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(t.primary.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = listOfNotNull(
                                "${PeriodTimes.weekFull[c.day - 1]} ${c.startPeriod}-${c.endPeriod}节",
                                c.rawWeeks,
                                c.shortRoom ?: c.room,
                            ).joinToString(" · "),
                            fontSize = 12.sp,
                            color = t.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(HautIcons.Edit, contentDescription = "编辑", tint = t.textTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }
        item { Spacer(modifier = Modifier.navigationBarsPadding()) }
    }
}

private fun layoutCourses(courses: List<Course>): List<PlacedCourse> {
    val out = ArrayList<PlacedCourse>(courses.size)
    for (d in 1..7) {
        val list = courses.filter { it.day == d }.sortedBy { it.startPeriod }
        val laneEnds = ArrayList<Int>()
        val laneOf = HashMap<Course, Int>()
        for (c in list) {
            var lane = laneEnds.indexOfFirst { it < c.startPeriod }
            if (lane == -1) {
                laneEnds.add(c.endPeriod)
                lane = laneEnds.lastIndex
            } else {
                laneEnds[lane] = c.endPeriod
            }
            laneOf[c] = lane
        }
        for (c in list) {
            var maxLane = laneOf[c] ?: 0
            for (other in list) {
                if (other === c) continue
                val overlaps = !(other.endPeriod < c.startPeriod || other.startPeriod > c.endPeriod)
                if (overlaps) maxLane = maxOf(maxLane, laneOf[other] ?: 0)
            }
            out.add(PlacedCourse(c, laneOf[c] ?: 0, (maxLane + 1).coerceIn(1, 3)))
        }
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetailSheet(
    course: Course,
    accentColor: Color,
    periods: List<Pair<String, String>>,
    dateLabel: String?,
    isSkipped: Boolean,
    isOverridden: Boolean,
    onToggleSkip: (() -> Unit)?,
    onEdit: () -> Unit,
    onResetOverride: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    val startStr = periods.getOrNull(course.startPeriod - 1)?.first
    val endStr = periods.getOrNull(course.endPeriod - 1)?.second
    val timeDetail = buildString {
        append("${PeriodTimes.weekFull[course.day - 1]} 第 ${course.startPeriod}-${course.endPeriod} 节")
        if (startStr != null && endStr != null) append("  ($startStr - $endStr)")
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
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = course.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
                    if (!course.nature.isNullOrBlank() || !course.credits.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = listOfNotNull(course.nature, course.credits?.let { "$it 学分" }).joinToString(" · "),
                            fontSize = 12.sp,
                            color = t.textTertiary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            DetailRow(HautIcons.Clock, timeDetail)
            if (!course.room.isNullOrBlank()) DetailRow(HautIcons.Location, course.room)
            if (!course.teacher.isNullOrBlank()) DetailRow(HautIcons.User, course.teacher)
            if (!course.rawWeeks.isNullOrBlank()) DetailRow(HautIcons.Repeat, course.rawWeeks)

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onToggleSkip != null && dateLabel != null) {
                    Surface(
                        onClick = onToggleSkip,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSkipped) t.primary.copy(alpha = 0.16f) else t.well,
                    ) {
                        Text(
                            text = if (isSkipped) "恢复 $dateLabel 上课" else "$dateLabel 停课一次",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSkipped) t.primary else t.textPrimary,
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                        )
                    }
                }
                Surface(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = t.primary.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "编辑时间/教室",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.primary,
                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                    )
                }
            }

            if (isOverridden && onResetOverride != null) {
                TextButton(onClick = onResetOverride) {
                    Text(text = "还原教务原始排课", fontSize = 13.sp, color = t.textSecondary)
                }
            }
            if (onDelete != null) {
                TextButton(onClick = onDelete) {
                    Icon(HautIcons.Trash, null, tint = t.danger, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "删除这门课程", color = t.danger, fontSize = 13.5.sp)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(icon: ImageVector, text: String) {
    val t = LocalHautTokens.current
    Row(
        modifier = Modifier.padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = t.textTertiary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = text, fontSize = 14.sp, color = t.textPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditOrAddCourseSheet(
    title: String,
    initialName: String,
    initialRoom: String,
    initialTeacher: String,
    initialDay: Int,
    initialStart: Int,
    initialEnd: Int,
    initialWeeks: String,
    buttonLabel: String,
    onConfirm: (name: String, room: String, teacher: String, day: Int, start: Int, end: Int, weeks: Set<Int>, rawWeeks: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    var name by remember { mutableStateOf(initialName) }
    var room by remember { mutableStateOf(initialRoom) }
    var teacher by remember { mutableStateOf(initialTeacher) }
    var day by remember { mutableIntStateOf(initialDay) }
    var startPeriod by remember { mutableIntStateOf(initialStart) }
    var endPeriod by remember { mutableIntStateOf(initialEnd) }
    var rawWeeks by remember { mutableStateOf(initialWeeks) }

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
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Spacer(modifier = Modifier.height(14.dp))
            GlassInputField(value = name, onValueChange = { name = it }, placeholder = "课程名称（必填）")
            Spacer(modifier = Modifier.height(10.dp))
            GlassInputField(value = room, onValueChange = { room = it }, placeholder = "上课地点（如 莲4-214）")
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    GlassInputField(value = teacher, onValueChange = { teacher = it }, placeholder = "任课教师")
                }
                Box(modifier = Modifier.weight(1f)) {
                    GlassInputField(value = rawWeeks, onValueChange = { rawWeeks = it }, placeholder = "周次如 1-16周")
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "星期", fontSize = 12.sp, color = t.textTertiary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (d in 1..7) {
                    FilterChip(
                        selected = day == d,
                        onClick = { day = d },
                        label = { Text(PeriodTimes.weekLabels[d - 1], fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = t.primary.copy(alpha = 0.22f),
                            selectedLabelColor = t.primary,
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "节次：第 $startPeriod - $endPeriod 节",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = t.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (pair in listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10)) {
                        val sel = startPeriod == pair.first && endPeriod == pair.second
                        Surface(
                            onClick = { startPeriod = pair.first; endPeriod = pair.second },
                            shape = CircleShape,
                            color = if (sel) t.primary.copy(alpha = 0.20f) else t.well,
                        ) {
                            Text(
                                text = "${pair.first}-${pair.second}",
                                fontSize = 11.sp,
                                color = if (sel) t.primary else t.textSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            PrimaryGradientButton(
                label = buttonLabel,
                enabled = name.isNotBlank(),
                onClick = {
                    val weeks = Course.parseWeeks(rawWeeks).ifEmpty { (1..16).toSet() }
                    onConfirm(name, room, teacher, day, startPeriod, endPeriod, weeks, rawWeeks)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareScheduleSheet(
    week: Int,
    onShareText: () -> Unit,
    onExportPoster: () -> Unit,
    onExportIcs: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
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
            Text(text = "分享与导出课表", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(text = "可生成高清课表长图、发文本给好友，或导出标准 .ics 导入手机系统日历。", fontSize = 12.sp, color = t.textTertiary)
            Spacer(modifier = Modifier.height(4.dp))
            GlassCard(radius = 18.dp, padding = PaddingValues(15.dp), accentTint = t.secondary, onClick = onExportPoster) {
                Text(text = "生成高清周课表海报 (.png)", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = t.secondary)
                Text(text = "1080P 竖版纯净海报（无导航栏），可直接存相册或发朋友圈", fontSize = 12.sp, color = t.textSecondary)
            }
            GlassCard(radius = 18.dp, padding = PaddingValues(15.dp), onClick = onShareText) {
                Text(text = "分享第 $week 周文本课表", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                Text(text = "生成整洁的每日节次与教室清单，一键发送微信 / QQ", fontSize = 12.sp, color = t.textSecondary)
            }
            GlassCard(radius = 18.dp, padding = PaddingValues(15.dp), accentTint = t.primary, onClick = onExportIcs) {
                Text(text = "导出整学期日历 (.ics)", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = t.primary)
                Text(text = "标准 RFC 5545 日历文件（含课程/考试/DDL 与提前提醒）", fontSize = 12.sp, color = t.textSecondary)
            }
        }
    }
}
