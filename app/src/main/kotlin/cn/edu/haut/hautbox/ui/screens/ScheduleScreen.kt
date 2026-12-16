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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.PracticalCourse
import cn.edu.haut.hautbox.data.model.ScheduleData
import cn.edu.haut.hautbox.data.model.Term
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.data.store.HautRepository
import cn.edu.haut.hautbox.ui.components.EmptyStateCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.GlassPickerSheet
import cn.edu.haut.hautbox.ui.components.GlassPillButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PickerOption
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.HautTokens
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

private data class PlacedCourse(
    val course: Course,
    val lane: Int,
    val lanes: Int,
)

private sealed interface NextGlance {
    data class Ongoing(val course: Course, val remainMinutes: Long, val timeRange: String) : NextGlance
    data class UpcomingToday(val course: Course, val inMinutes: Long, val timeRange: String) : NextGlance
    data class AllDone(val tomorrowFirst: Course?, val tomorrowRange: String?) : NextGlance
}

@Composable
fun ScheduleScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSwitchTerm: (Term) -> Unit,
    onAddCustomCourse: (name: String, room: String, teacher: String, day: Int, start: Int, end: Int, weeks: Set<Int>, rawWeeks: String) -> Unit,
    onDeleteCustomCourse: (String) -> Unit,
    nowDate: LocalDate = LocalDate.now(),
    nowTime: LocalTime = LocalTime.now(),
) {
    val t = LocalHautTokens.current
    val data = state.schedule
    val totalWeeks = (data?.student?.totalWeeks ?: 20).coerceAtLeast(1)
    val currentWeek = (data?.student?.currentWeek ?: 1).coerceIn(1, totalWeeks)

    var selectedWeek by remember(state.activeTerm?.key, data?.student?.currentWeek) {
        mutableStateOf<Int?>(null)
    }
    var weekDir by remember { mutableIntStateOf(1) }
    var showWeekendOverride by remember { mutableStateOf<Boolean?>(null) }

    var showWeekPicker by remember { mutableStateOf(false) }
    var showTermPicker by remember { mutableStateOf(false) }
    var showPracticalSheet by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var detailCourse by remember { mutableStateOf<Course?>(null) }

    val weekShown = (selectedWeek ?: currentWeek).coerceIn(1, totalWeeks)
    val allCourses = data?.courses.orEmpty()
    val hasWeekend = allCourses.any { it.day >= 6 }
    val showWeekend = showWeekendOverride ?: hasWeekend
    val dayCount = if (showWeekend) 7 else 5
    val shownCourses = remember(allCourses, weekShown, dayCount) {
        allCourses.filter { it.activeIn(weekShown) && it.day <= dayCount }
    }
    val colorMap = remember(allCourses) {
        val names = allCourses.map { it.name }.distinct()
        names.mapIndexed { idx, nm ->
            nm to HautTokens.CoursePalette[idx % HautTokens.CoursePalette.size]
        }.toMap()
    }
    val termStart = remember(data?.student?.termStart) {
        data?.student?.termStart?.let { runCatching { LocalDate.parse(it.replace('/', '-')) }.getOrNull() }
    }
    val nextGlance = remember(allCourses, currentWeek, state.periods, nowDate, nowTime) {
        computeNextGlance(allCourses, currentWeek, state.periods, nowDate, nowTime)
    }

    PageTopPadding {
        // 顶部栏
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 8.dp),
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
                    Icon(
                        imageVector = HautIcons.ChevronDown,
                        contentDescription = null,
                        tint = t.textTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                }
                if (state.demoMode) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "演示模式",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(t.primary.copy(alpha = if (t.isDark) 0.18f else 0.12f))
                            .padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "课表",
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    color = t.textPrimary,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (weekShown != currentWeek) {
                    GlassPillButton(
                        label = "回本周",
                        onClick = {
                            weekDir = if (currentWeek > weekShown) 1 else -1
                            selectedWeek = currentWeek
                        },
                        showArrow = false,
                        accent = true,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                GlassPillButton(
                    label = "第 $weekShown 周",
                    onClick = { showWeekPicker = true },
                )
                Spacer(modifier = Modifier.width(6.dp))
                GlassIconButton(
                    icon = HautIcons.WeekendGrid,
                    contentDescription = if (showWeekend) "仅看工作日" else "显示周末",
                    onClick = { showWeekendOverride = !showWeekend },
                    size = 34.dp,
                    tint = if (showWeekend) t.primary else t.textSecondary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                GlassIconButton(
                    icon = HautIcons.Plus,
                    contentDescription = "添加课程",
                    onClick = { showAddSheet = true },
                    size = 34.dp,
                )
                Spacer(modifier = Modifier.width(6.dp))
                GlassIconButton(
                    icon = HautIcons.Refresh,
                    contentDescription = "刷新",
                    onClick = onRefresh,
                    size = 34.dp,
                )
            }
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
                    subtitle = "点击右上角刷新重新拉取，或前往「更多」检查教务登录状态。",
                    actionLabel = "立即刷新",
                    onAction = onRefresh,
                )
            }
        } else {
            // 下一节课速览条
            NextClassBanner(
                glance = nextGlance,
                practicalCount = data.practicalCourses.size,
                onTapPractical = { showPracticalSheet = true },
                onTapCourse = { detailCourse = it },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))

            // 课表主网格（支持左右滑动切周）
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
                                    weekDir = 1
                                    selectedWeek = weekShown + 1
                                } else if (dragSum > 70f && weekShown > 1) {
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
                        termStart = termStart,
                        today = nowDate,
                        onCourseTap = { detailCourse = it },
                    )
                }
            }

            // 底部同步时间（留出悬浮导航栏高度）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 3.dp, bottom = 78.dp),
                contentAlignment = Alignment.Center,
            ) {
                val age = HautRepository.ageText(state.scheduleAtMillis)
                Text(
                    text = if (state.offline) "$age · 当前离线，显示本地缓存" else age,
                    fontSize = 10.sp,
                    color = t.textTertiary,
                )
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
        CourseDetailSheet(
            course = course,
            accentColor = colorMap[course.name] ?: HautTokens.courseColor(course.name),
            periods = state.periods,
            onDelete = if (course.isCustom) {
                {
                    onDeleteCustomCourse(course.id)
                    detailCourse = null
                }
            } else null,
            onDismiss = { detailCourse = null },
        )
    }

    if (showPracticalSheet && data != null) {
        PracticalCoursesSheet(
            items = data.practicalCourses,
            onDismiss = { showPracticalSheet = false },
        )
    }

    if (showAddSheet) {
        AddCustomCourseSheet(
            defaultWeek = weekShown,
            onConfirm = { n, r, tc, d, s, e, wSet, rw ->
                onAddCustomCourse(n, r, tc, d, s, e, wSet, rw)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false },
        )
    }
}

@Composable
private fun NextClassBanner(
    glance: NextGlance,
    practicalCount: Int,
    onTapPractical: () -> Unit,
    onTapCourse: (Course) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalHautTokens.current
    val (dotColor, statusText, titleText, metaText, clickableCourse) = when (glance) {
        is NextGlance.Ongoing -> GlancePayload(
            dotColor = t.success,
            status = "正在上课 · 距下课 ${glance.remainMinutes} 分钟",
            title = glance.course.name,
            meta = listOfNotNull(glance.timeRange, glance.course.shortRoom).joinToString(" · "),
            course = glance.course,
        )
        is NextGlance.UpcomingToday -> {
            val lead = if (glance.inMinutes >= 60) {
                "下一节 · ${glance.inMinutes / 60} 小时 ${glance.inMinutes % 60} 分后"
            } else {
                "下一节 · ${glance.inMinutes} 分钟后"
            }
            GlancePayload(
                dotColor = t.primary,
                status = lead,
                title = glance.course.name,
                meta = listOfNotNull(glance.timeRange, glance.course.shortRoom).joinToString(" · "),
                course = glance.course,
            )
        }
        is NextGlance.AllDone -> {
            val nextTxt = if (glance.tomorrowFirst != null) {
                "明日首节：${glance.tomorrowFirst.name} ${glance.tomorrowRange.orEmpty()}"
            } else {
                "今日课程已全部结束，享受自由时光"
            }
            GlancePayload(
                dotColor = t.textTertiary,
                status = "今日行程",
                title = if (glance.tomorrowFirst != null) "今日已无更多课程" else "今天没课",
                meta = nextTxt,
                course = glance.tomorrowFirst,
            )
        }
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        radius = 18.dp,
        padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        accentTint = if (glance is NextGlance.Ongoing) t.success else if (glance is NextGlance.UpcomingToday) t.primary else null,
        onClick = clickableCourse?.let { c -> { onTapCourse(c) } },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = dotColor,
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = titleText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = metaText,
                        fontSize = 11.5.sp,
                        color = t.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (practicalCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onTapPractical,
                    shape = CircleShape,
                    color = t.well,
                ) {
                    Text(
                        text = "实践 $practicalCount",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

private data class GlancePayload(
    val dotColor: Color,
    val status: String,
    val title: String,
    val meta: String,
    val course: Course?,
)

@Composable
private fun TimetableGrid(
    week: Int,
    dayCount: Int,
    courses: List<Course>,
    colorMap: Map<String, Color>,
    termStart: LocalDate?,
    today: LocalDate,
    onCourseTap: (Course) -> Unit,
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
            // 星期与日期表头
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

            // 课程表体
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
                        .height(gridH),
                ) {
                    // 今日整列柔光高亮
                    if (termStart != null) {
                        for (d in 1..dayCount) {
                            val date = termStart.plusDays(((week - 1) * 7 + (d - 1)).toLong())
                            if (date == today) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = timeColW + dayW * (d - 1))
                                        .width(dayW)
                                        .fillMaxHeight()
                                        .background(
                                            t.primary.copy(alpha = if (t.isDark) 0.045f else 0.04f),
                                        ),
                                )
                            }
                        }
                    }

                    // 水平节次网格线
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

                    // 上午 / 下午分隔带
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

                    // 左侧节次序号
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

                    // 课程块
                    for (item in placed) {
                        val c = item.course
                        val topY = periodTop(c.startPeriod, rowH) + 1.5.dp
                        val bottomY = periodTop(c.endPeriod, rowH) + rowH - 1.5.dp
                        val cardW = (dayW / item.lanes) - 2.5.dp
                        val cardX = timeColW + 1.dp + dayW * (c.day - 1) + (dayW / item.lanes) * item.lane

                        CourseBlock(
                            course = c,
                            accent = colorMap[c.name] ?: HautTokens.courseColor(c.name),
                            onClick = { onCourseTap(c) },
                            modifier = Modifier
                                .offset(x = cardX, y = topY)
                                .width(cardW)
                                .height((bottomY - topY).coerceAtLeast(22.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseBlock(
    course: Course,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalHautTokens.current
    val tight = (course.endPeriod - course.startPeriod + 1) <= 1
    val room = course.shortRoom
    val shape = RoundedCornerShape(9.dp)

    Row(
        modifier = modifier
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
                color = t.textPrimary,
                maxLines = if (tight) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (!room.isNullOrBlank() && !tight) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = room,
                    fontSize = 8.sp,
                    lineHeight = 9.5.sp,
                    color = t.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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
                if (overlaps) {
                    maxLane = maxOf(maxLane, laneOf[other] ?: 0)
                }
            }
            out.add(PlacedCourse(c, laneOf[c] ?: 0, (maxLane + 1).coerceIn(1, 3)))
        }
    }
    return out
}

private fun computeNextGlance(
    courses: List<Course>,
    currentWeek: Int,
    periods: List<Pair<String, String>>,
    today: LocalDate,
    nowTime: LocalTime,
): NextGlance {
    val todayDay = today.dayOfWeek.value
    fun periodRange(c: Course): Pair<LocalTime?, LocalTime?> {
        val sStr = periods.getOrNull(c.startPeriod - 1)?.first ?: return null to null
        val eStr = periods.getOrNull(c.endPeriod - 1)?.second ?: return null to null
        val st = runCatching { LocalTime.parse(sStr) }.getOrNull()
        val et = runCatching { LocalTime.parse(eStr) }.getOrNull()
        return st to et
    }

    val todayList = courses
        .filter { it.day == todayDay && it.activeIn(currentWeek) }
        .sortedBy { it.startPeriod }

    for (c in todayList) {
        val (st, et) = periodRange(c)
        if (st == null || et == null) continue
        val rangeTxt = "$st - $et"
        if (!nowTime.isBefore(st) && nowTime.isBefore(et)) {
            val remain = ChronoUnit.MINUTES.between(nowTime, et).coerceAtLeast(1)
            return NextGlance.Ongoing(c, remain, rangeTxt)
        }
        if (nowTime.isBefore(st)) {
            val inMin = ChronoUnit.MINUTES.between(nowTime, st).coerceAtLeast(1)
            return NextGlance.UpcomingToday(c, inMin, rangeTxt)
        }
    }

    val tomorrowDay = if (todayDay == 7) 1 else todayDay + 1
    val tomorrowWeek = if (todayDay == 7) currentWeek + 1 else currentWeek
    val tomorrowFirst = courses
        .filter { it.day == tomorrowDay && it.activeIn(tomorrowWeek) }
        .minByOrNull { it.startPeriod }
    val tRange = tomorrowFirst?.let {
        val (st, et) = periodRange(it)
        if (st != null && et != null) "$st - $et" else null
    }
    return NextGlance.AllDone(tomorrowFirst, tRange)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetailSheet(
    course: Course,
    accentColor: Color,
    periods: List<Pair<String, String>>,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    val accent = accentColor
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
                        .background(accent),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.name,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.textPrimary,
                    )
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

            if (onDelete != null) {
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(onClick = onDelete) {
                    Icon(
                        imageVector = HautIcons.Trash,
                        contentDescription = null,
                        tint = t.danger,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "删除这门自定义课程", color = t.danger, fontSize = 13.5.sp)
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = t.textTertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = text, fontSize = 14.sp, color = t.textPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PracticalCoursesSheet(
    items: List<PracticalCourse>,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "实践环节与线上课程",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = t.textPrimary,
            )
            Text(
                text = "正方未分配固定上课节次的集中实践或慕课",
                fontSize = 12.sp,
                color = t.textTertiary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            for (p in items) {
                GlassCard(
                    radius = 16.dp,
                    padding = PaddingValues(14.dp),
                ) {
                    Text(
                        text = p.name,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = listOfNotNull(p.rawWeeks, p.teacher, p.credits?.let { "$it 学分" }).joinToString(" · "),
                        fontSize = 12.sp,
                        color = t.textSecondary,
                    )
                    if (!p.note.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = p.note, fontSize = 11.5.sp, color = t.textTertiary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomCourseSheet(
    defaultWeek: Int,
    onConfirm: (name: String, room: String, teacher: String, day: Int, start: Int, end: Int, weeks: Set<Int>, rawWeeks: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    var name by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var teacher by remember { mutableStateOf("") }
    var day by remember { mutableIntStateOf(1) }
    var startPeriod by remember { mutableIntStateOf(1) }
    var endPeriod by remember { mutableIntStateOf(2) }
    var rawWeeks by remember { mutableStateOf("1-16周") }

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
            Text(
                text = "添加自定义课程",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = t.textPrimary,
            )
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (d in 1..7) {
                    FilterChip(
                        selected = day == d,
                        onClick = { day = d },
                        label = { Text(PeriodTimes.weekLabels[d - 1], fontSize = 12.sp) },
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (pair in listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10)) {
                        val sel = startPeriod == pair.first && endPeriod == pair.second
                        Surface(
                            onClick = { startPeriod = pair.first; endPeriod = pair.second },
                            shape = CircleShape,
                            color = if (sel) t.primary.copy(alpha = 0.20f) else t.well,
                        ) {
                            Text(
                                text = "${pair.first}-${pair.second}",
                                fontSize = 11.5.sp,
                                color = if (sel) t.primary else t.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            PrimaryGradientButton(
                label = "保存到课表",
                enabled = name.isNotBlank(),
                onClick = {
                    val weeks = Course.parseWeeks(rawWeeks).ifEmpty { setOf(defaultWeek) }
                    onConfirm(name, room, teacher, day, startPeriod, endPeriod, weeks, rawWeeks)
                },
            )
        }
    }
}
