package cn.edu.haut.hautbox.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.campus.GpaSimulator
import cn.edu.haut.hautbox.data.campus.PlannedCourse
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.GradeSummary
import cn.edu.haut.hautbox.data.model.Term
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.SegmentedTabBar
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens

/**
 * 合并「成绩与 GPA 模拟器」与「本学期考试安排」的一体化学业中心。
 */
@Composable
fun AcademicScreen(
    state: AppUiState,
    initialTab: Int = 0, // 0 = 成绩与 GPA / 1 = 考试安排
    selectedTab: Int? = null,
    onSelectTab: ((Int) -> Unit)? = null,
    initialAllTerms: Boolean = false,
    onLoadTerm: (Term, Boolean) -> Unit,
    onLoadAll: () -> Unit,
    onRefreshExams: () -> Unit,
    onExportGradePoster: (termTitle: String, items: List<GradeItem>, summary: GradeSummary, gpaScale4: Boolean, privacyMask: Boolean) -> Unit = { _, _, _, _, _ -> },
    onSetGraduationTarget: (Double) -> Unit = {},
    nowMillis: Long = System.currentTimeMillis(),
) {
    val t = LocalHautTokens.current
    var localTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    val subTab = selectedTab ?: localTab
    val setSubTab: (Int) -> Unit = onSelectTab ?: { localTab = it }
    var showSimulator by remember { mutableStateOf(false) }

    val allGrades = remember(state.terms, state.activeTerm, state.gradesByTerm) {
        val opts = state.gradeTermOptions()
        val list = state.gradesOf(opts)
        if (list.isNotEmpty()) list else state.grades
    }
    val baseSummary = remember(allGrades) { GradeSummary.of(allGrades) }

    PageTopPadding {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.activeTerm?.displayLabel ?: "当前学期",
                    fontSize = 12.sp,
                    color = t.textTertiary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "学业",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    color = t.textPrimary,
                )
            }
            if (subTab == 0) {
                Surface(
                    onClick = { showSimulator = true },
                    shape = CircleShape,
                    color = t.primary.copy(alpha = if (t.isDark) 0.22f else 0.12f),
                    border = androidx.compose.foundation.BorderStroke(0.8.dp, t.primary.copy(alpha = 0.42f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(HautIcons.Calculator, null, tint = t.primary, modifier = Modifier.size(14.dp))
                        Text(
                            text = "GPA 测算",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.primary,
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)) {
            SegmentedTabBar(
                tabs = listOf("成绩与 GPA", "考试安排"),
                selectedIndex = subTab,
                onSelect = setSubTab,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (subTab == 0) {
                GradeScreen(
                    state = state,
                    onLoadTerm = onLoadTerm,
                    onLoadAll = onLoadAll,
                    onExportReportPoster = onExportGradePoster,
                    onSetGraduationTarget = onSetGraduationTarget,
                    initialAllTerms = initialAllTerms,
                    embeddedHeader = true,
                )
            } else {
                ExamScreen(
                    state = state,
                    onRefresh = onRefreshExams,
                    nowMillis = nowMillis,
                    embeddedHeader = true,
                )
            }
        }
    }

    if (showSimulator) {
        val gradedNames = remember(allGrades) { allGrades.map { it.name.trim() }.toSet() }
        GpaSimulatorSheet(
            baseSummary = baseSummary,
            currentScheduleCourses = state.schedule?.courses.orEmpty(),
            gradedCourseNames = gradedNames,
            onDismiss = { showSimulator = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GpaSimulatorSheet(
    baseSummary: GradeSummary,
    currentScheduleCourses: List<Course>,
    gradedCourseNames: Set<String>,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    var plannedList by remember {
        mutableStateOf(
            listOf(
                PlannedCourse("p1", "新修课程 1", 3.0, 90),
                PlannedCourse("p2", "新修课程 2", 2.0, 85),
            ),
        )
    }
    var targetGpa by remember { mutableFloatStateOf((baseSummary.gpa + 0.15).coerceIn(2.0, 4.9).toFloat()) }
    var targetCredits by remember { mutableFloatStateOf(12f) }

    val proj = remember(baseSummary, plannedList) { GpaSimulator.project(baseSummary, plannedList) }
    val req = remember(baseSummary, targetGpa, targetCredits) {
        GpaSimulator.requiredForTarget(
            currentGpa = baseSummary.gpa,
            currentCredits = baseSummary.credits,
            remainingCredits = targetCredits.toDouble(),
            targetGpa = targetGpa.toDouble(),
        )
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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "GPA 模拟测算器", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)

            // 投影结果卡
            GlassCard(radius = 20.dp, padding = PaddingValues(16.dp), accentTint = t.primary, strong = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "测算后总绩点", fontSize = 11.5.sp, color = t.textTertiary)
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "%.2f".format(proj.projectedGpa),
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.textPrimary,
                            )
                            val sign = if (proj.delta >= 0) "+" else ""
                            Text(
                                text = "  $sign%.2f".format(proj.delta),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (proj.delta >= 0) t.success else t.danger,
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = "当前 %.2f".format(proj.currentGpa), fontSize = 12.sp, color = t.textSecondary)
                        Text(text = "总学分 %.1f".format(proj.totalCreditsAfter), fontSize = 12.sp, color = t.textTertiary)
                    }
                }
            }

            val importable = remember(currentScheduleCourses, gradedCourseNames) {
                currentScheduleCourses
                    .distinctBy { it.name.trim() }
                    .filter { it.name.trim() !in gradedCourseNames }
                    .take(10)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "模拟新修课程", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = t.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (importable.isNotEmpty()) {
                        TextButton(onClick = {
                            plannedList = importable.mapIndexed { idx, c ->
                                PlannedCourse(
                                    id = "imp-$idx-${c.id}",
                                    name = c.name,
                                    credits = c.credits?.toDoubleOrNull()?.coerceIn(0.5, 10.0) ?: 2.0,
                                    expectedScore = 88,
                                )
                            }
                        }) {
                            Text(text = "导入在修课(${importable.size})", fontSize = 12.sp, color = t.secondary)
                        }
                    }
                    TextButton(onClick = {
                        val idx = plannedList.size + 1
                        plannedList = plannedList + PlannedCourse("p-$idx-${System.currentTimeMillis()}", "新修课程 $idx", 2.0, 88)
                    }) {
                        Text(text = "+ 加一门", fontSize = 12.5.sp, color = t.primary)
                    }
                }
            }

            for (item in plannedList) {
                GlassCard(radius = 16.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.name,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "%.1f 学分 · 预估 %d 分 (%.1f)".format(item.credits, item.expectedScore, item.expectedGpa),
                            fontSize = 12.sp,
                            color = t.primary,
                        )
                        if (plannedList.size > 1) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                onClick = { plannedList = plannedList.filterNot { it.id == item.id } },
                                shape = CircleShape,
                                color = t.well,
                            ) {
                                Icon(
                                    HautIcons.Close,
                                    null,
                                    tint = t.textTertiary,
                                    modifier = Modifier.padding(4.dp).size(13.dp),
                                )
                            }
                        }
                    }
                    Slider(
                        value = item.expectedScore.toFloat(),
                        onValueChange = { sc ->
                            plannedList = plannedList.map {
                                if (it.id == item.id) it.copy(expectedScore = sc.toInt()) else it
                            }
                        },
                        valueRange = 60f..100f,
                        colors = SliderDefaults.colors(thumbColor = t.primary, activeTrackColor = t.primary),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (cr in listOf(1.0, 2.0, 3.0, 4.0, 5.0)) {
                            val sel = item.credits == cr
                            Surface(
                                onClick = {
                                    plannedList = plannedList.map { if (it.id == item.id) it.copy(credits = cr) else it }
                                },
                                shape = CircleShape,
                                color = if (sel) t.primary.copy(alpha = 0.2f) else t.well,
                            ) {
                                Text(
                                    text = "${cr.toInt()}学分",
                                    fontSize = 10.5.sp,
                                    color = if (sel) t.primary else t.textSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 目标 GPA 反推器
            GlassCard(radius = 18.dp, padding = PaddingValues(14.dp)) {
                Text(text = "目标 GPA 反推", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "目标总 GPA：%.2f · 再修学分：%.0f".format(targetGpa, targetCredits),
                    fontSize = 12.sp,
                    color = t.textSecondary,
                )
                Slider(
                    value = targetGpa,
                    onValueChange = { targetGpa = it },
                    valueRange = 2.0f..4.9f,
                    colors = SliderDefaults.colors(thumbColor = t.secondary, activeTrackColor = t.secondary),
                )
                Slider(
                    value = targetCredits,
                    onValueChange = { targetCredits = it },
                    valueRange = 2f..40f,
                    colors = SliderDefaults.colors(thumbColor = t.violet, activeTrackColor = t.violet),
                )
                val msg = if (req == null) {
                    "请输入有效学分"
                } else if (req.first > 5.0) {
                    "这 ${targetCredits.toInt()} 学分需要均绩 %.2f（超过满分 5.0，可适当增加后续学分）".format(req.first)
                } else if (req.first <= 0.0) {
                    "当前已超过目标 GPA，保持及格即可"
                } else {
                    "后续 ${targetCredits.toInt()} 学分平均需达到 GPA %.2f（约百分制 %d 分）".format(
                        req.first,
                        req.second ?: 60,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(t.well)
                        .border(0.6.dp, t.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(text = msg, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = t.primary)
                }
            }
        }
    }
}
