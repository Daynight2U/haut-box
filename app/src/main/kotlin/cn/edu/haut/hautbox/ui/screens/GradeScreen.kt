package cn.edu.haut.hautbox.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.campus.GradeAnalytics
import cn.edu.haut.hautbox.data.campus.GradeAnalyticsSummary
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.GradeSummary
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
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens

@Composable
fun GradeScreen(
    state: AppUiState,
    onLoadTerm: (Term, Boolean) -> Unit,
    onLoadAll: () -> Unit,
    onExportReportPoster: (termTitle: String, items: List<GradeItem>, summary: GradeSummary, gpaScale4: Boolean, privacyMask: Boolean) -> Unit = { _, _, _, _, _ -> },
    onSetGraduationTarget: (Double) -> Unit = {},
    initialAllTerms: Boolean = false,
    embeddedHeader: Boolean = false,
) {
    val t = LocalHautTokens.current
    val options = remember(state.terms, state.activeTerm, state.schedule) { state.gradeTermOptions() }

    var pickedManual by rememberSaveable { mutableStateOf(initialAllTerms) }
    var selectedTermKey by rememberSaveable(state.activeTerm?.key, initialAllTerms) {
        mutableStateOf(if (initialAllTerms) null else (state.activeTerm ?: options.firstOrNull())?.key)
    }
    val selectedTerm = options.firstOrNull { it.key == selectedTermKey }
    var filterMode by rememberSaveable { mutableIntStateOf(0) } // 0 全部 / 1 必修 / 2 选修
    var sortMode by rememberSaveable { mutableIntStateOf(0) } // 0 默认 / 1 成绩高→低 / 2 学分高→低
    var privacyMask by rememberSaveable { mutableStateOf(false) }
    var gpaScale4 by rememberSaveable { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showTermPicker by remember { mutableStateOf(false) }
    var detailItem by remember { mutableStateOf<GradeItem?>(null) }

    val effectiveTerm = if (!pickedManual) state.activeTerm ?: options.firstOrNull() else selectedTerm

    val rawItems = remember(effectiveTerm, state.gradesByTerm, options) {
        if (effectiveTerm == null) state.gradesOf(options)
        else state.gradesByTerm[effectiveTerm.key].orEmpty()
    }

    val filteredItems = remember(rawItems, filterMode, sortMode, searchQuery) {
        val q = searchQuery.trim()
        val base = rawItems.filter { item ->
            val passNature = when (filterMode) {
                1 -> item.nature?.contains("必") == true
                2 -> item.nature?.contains("选") == true
                else -> true
            }
            val passQuery = q.isEmpty() ||
                item.name.contains(q, true) ||
                item.teacher.orEmpty().contains(q, true) ||
                item.courseCode.orEmpty().contains(q, true)
            passNature && passQuery
        }
        when (sortMode) {
            1 -> base.sortedWith(compareByDescending<GradeItem> { it.numericScore ?: -1.0 }.thenByDescending { it.gpa ?: -1.0 })
            2 -> base.sortedByDescending { it.credit ?: -1.0 }
            else -> base
        }
    }

    val summary = remember(filteredItems) { GradeSummary.of(filteredItems) }
    val analytics = remember(filteredItems) { GradeAnalytics.compute(filteredItems) }
    val termPoints = remember(options, state.gradesByTerm) {
        options.reversed().mapNotNull { term ->
            val list = state.gradesByTerm[term.key].orEmpty()
            if (list.isEmpty()) null else term.shortLabel to GradeSummary.of(list).gpa
        }
    }

    val syncTime = effectiveTerm?.let { state.gradeAtByTerm[it.key] } ?: state.gradeAtByTerm.values.maxOrNull()
    val subLine = if (rawItems.isEmpty()) {
        "暂无成绩"
    } else {
        "${summary.count} 门 · ${HautRepository.ageText(syncTime).removePrefix("数据截至 ")}"
    }

    val pillLabel = when {
        effectiveTerm == null -> "全部学期"
        effectiveTerm.key == state.activeTerm?.key -> "本学期"
        else -> effectiveTerm.shortLabel
    }

    val headerAndBody: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 16.dp,
                    top = if (embeddedHeader) 2.dp else 6.dp,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = subLine, fontSize = 12.sp, color = t.textTertiary)
                if (!embeddedHeader) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "成绩",
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = t.textPrimary,
                    )
                }
            }
            GlassIconButton(
                icon = if (privacyMask) HautIcons.EyeOff else HautIcons.Eye,
                contentDescription = if (privacyMask) "显示成绩" else "隐私遮罩",
                onClick = { privacyMask = !privacyMask },
                size = 36.dp,
            )
            Spacer(modifier = Modifier.width(6.dp))
            GlassIconButton(
                icon = HautIcons.Search,
                contentDescription = "搜索成绩",
                onClick = {
                    showSearch = !showSearch
                    if (!showSearch) searchQuery = ""
                },
                size = 36.dp,
            )
            if (filteredItems.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                GlassIconButton(
                    icon = HautIcons.Share,
                    contentDescription = "导出成绩单海报",
                    onClick = {
                        onExportReportPoster(
                            effectiveTerm?.displayLabel ?: "全部学期汇总",
                            filteredItems,
                            summary,
                            gpaScale4,
                            privacyMask,
                        )
                    },
                    size = 36.dp,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            GlassPillButton(
                label = pillLabel,
                onClick = { if (options.isNotEmpty()) showTermPicker = true },
            )
            Spacer(modifier = Modifier.width(8.dp))
            GlassIconButton(
                icon = HautIcons.Refresh,
                contentDescription = "刷新成绩",
                onClick = {
                    if (effectiveTerm == null) onLoadAll() else onLoadTerm(effectiveTerm, true)
                },
                size = 36.dp,
            )
        }

        if (state.gradeLoading && rawItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.primary, strokeWidth = 2.5.dp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (rawItems.isNotEmpty()) {
                    item {
                        GpaHeroCard(
                            summary = summary,
                            trendPoints = if (effectiveTerm == null && termPoints.size >= 2) termPoints else emptyList(),
                            privacyMask = privacyMask,
                            gpaScale4 = gpaScale4,
                            onToggleScale = { gpaScale4 = !gpaScale4 },
                        )
                    }
                    if (analytics.totalNumeric >= 3) {
                        item {
                            GradeAnalyticsCard(
                                analytics = analytics,
                                earnedCredits = summary.credits,
                                graduationTargetCredits = state.graduationTargetCredits,
                                showGraduationProgress = effectiveTerm == null,
                                privacyMask = privacyMask,
                                onCycleTarget = {
                                    val presets = listOf(150.0, 160.0, 170.0, 180.0)
                                    val next = presets.firstOrNull { it > state.graduationTargetCredits + 0.5 } ?: presets.first()
                                    onSetGraduationTarget(next)
                                },
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf("全部", "必修", "选修").forEachIndexed { idx, label ->
                                val sel = filterMode == idx
                                Surface(
                                    onClick = { filterMode = idx },
                                    shape = CircleShape,
                                    color = if (sel) t.primary.copy(alpha = if (t.isDark) 0.22f else 0.13f) else t.panelStrong,
                                    border = androidx.compose.foundation.BorderStroke(
                                        0.8.dp,
                                        if (sel) t.primary.copy(alpha = 0.45f) else t.border,
                                    ),
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (sel) t.primary else t.textSecondary,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            val sortLabel = when (sortMode) {
                                1 -> "成绩↓"
                                2 -> "学分↓"
                                else -> "按学期"
                            }
                            Surface(
                                onClick = { sortMode = (sortMode + 1) % 3 },
                                shape = CircleShape,
                                color = if (sortMode != 0) t.secondary.copy(alpha = 0.18f) else t.panelStrong,
                                border = androidx.compose.foundation.BorderStroke(
                                    0.8.dp,
                                    if (sortMode != 0) t.secondary.copy(alpha = 0.45f) else t.border,
                                ),
                            ) {
                                Text(
                                    text = sortLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (sortMode != 0) t.secondary else t.textSecondary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    if (showSearch) {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { Text("搜索课程名、教师或课程代码", fontSize = 12.5.sp) },
                                leadingIcon = {
                                    Icon(HautIcons.Search, null, tint = t.textTertiary, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(HautIcons.Close, "清除", tint = t.textTertiary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = t.primary,
                                    unfocusedBorderColor = t.border,
                                    focusedTextColor = t.textPrimary,
                                    unfocusedTextColor = t.textPrimary,
                                ),
                            )
                        }
                    }
                }

                if (filteredItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = HautIcons.Grade,
                            title = if (effectiveTerm == null) "还没有成绩记录" else "${effectiveTerm.displayLabel} 暂无成绩",
                            subtitle = "教务系统出分后会按学期保存在本地，点击右上角可强制刷新。",
                            actionLabel = "刷新查分",
                            onAction = {
                                if (effectiveTerm == null) onLoadAll() else onLoadTerm(effectiveTerm, true)
                            },
                        )
                    }
                } else if (effectiveTerm != null || sortMode != 0 || searchQuery.isNotBlank()) {
                    items(filteredItems) { item ->
                        GradeRowCard(
                            item = item,
                            privacyMask = privacyMask,
                            isNewlyPublished = GradeAnalytics.stableKey(item) in state.newlyPublishedGradeKeys,
                            onClick = { detailItem = item },
                        )
                    }
                } else {
                    for (term in options) {
                        val termList = state.gradesByTerm[term.key].orEmpty().let { list ->
                            when (filterMode) {
                                1 -> list.filter { it.nature?.contains("必") == true }
                                2 -> list.filter { it.nature?.contains("选") == true }
                                else -> list
                            }
                        }
                        if (termList.isNotEmpty()) {
                            item { SectionEyebrow(term.displayLabel) }
                            items(termList) { item ->
                                GradeRowCard(
                                    item = item,
                                    privacyMask = privacyMask,
                                    isNewlyPublished = GradeAnalytics.stableKey(item) in state.newlyPublishedGradeKeys,
                                    onClick = { detailItem = item },
                                )
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.navigationBarsPadding()) }
            }
        }
    }

    if (embeddedHeader) {
        Column(modifier = Modifier.fillMaxSize()) { headerAndBody() }
    } else {
        PageTopPadding { headerAndBody() }
    }

    if (showTermPicker) {
        GlassPickerSheet(
            title = "选择学期",
            options = buildList {
                add(
                    PickerOption<Term?>(
                        label = "跳转到本学期",
                        value = state.activeTerm,
                        hint = state.activeTerm?.shortLabel,
                        selected = effectiveTerm?.key == state.activeTerm?.key,
                        dividerAfter = true,
                    ),
                )
                add(
                    PickerOption<Term?>(
                        label = "全部学期（汇总 GPA 与趋势）",
                        value = null,
                        selected = effectiveTerm == null,
                        dividerAfter = true,
                    ),
                )
                for (term in options) {
                    add(
                        PickerOption<Term?>(
                            label = term.displayLabel,
                            value = term,
                            selected = effectiveTerm?.key == term.key,
                        ),
                    )
                }
            },
            onSelect = { picked ->
                pickedManual = true
                selectedTermKey = picked?.key
                showTermPicker = false
                if (picked == null) onLoadAll() else onLoadTerm(picked, false)
            },
            onDismiss = { showTermPicker = false },
        )
    }

    detailItem?.let { item ->
        GradeDetailSheet(item = item, onDismiss = { detailItem = null })
    }
}

@Composable
private fun GpaHeroCard(
    summary: GradeSummary,
    trendPoints: List<Pair<String, Double>>,
    privacyMask: Boolean,
    gpaScale4: Boolean,
    onToggleScale: () -> Unit,
) {
    val t = LocalHautTokens.current
    val shownGpa = if (gpaScale4) (summary.gpa / 5.0 * 4.0).coerceIn(0.0, 4.0) else summary.gpa
    GlassCard(
        radius = 26.dp,
        padding = PaddingValues(20.dp),
        accentTint = t.primary,
        strong = true,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "平均学分绩点",
                    fontSize = 11.5.sp,
                    letterSpacing = 0.8.sp,
                    color = t.textTertiary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (privacyMask) "•.••" else "%.2f".format(shownGpa),
                        fontSize = 40.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.4).sp,
                        color = t.textPrimary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        onClick = onToggleScale,
                        shape = CircleShape,
                        color = t.well,
                        modifier = Modifier.padding(bottom = 5.dp),
                    ) {
                        Text(
                            text = if (gpaScale4) "/ 4.0 换算" else "/ 5.0",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                MetricLine("已修学分", "%.1f".format(summary.credits))
                MetricLine("加权均分", if (privacyMask) "••.•" else summary.averageScore?.let { "%.1f".format(it) } ?: "—")
                MetricLine("课程总数", "${summary.count} 门")
            }
        }

        if (trendPoints.size >= 2) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.well.copy(alpha = if (t.isDark) 0.72f else 0.85f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column {
                    Text(
                        text = "学期 GPA 趋势",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.textTertiary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    GpaSparkline(points = trendPoints)
                }
            }
        }
    }
}

@Composable
private fun GradeAnalyticsCard(
    analytics: GradeAnalyticsSummary,
    earnedCredits: Double,
    graduationTargetCredits: Double,
    showGraduationProgress: Boolean,
    privacyMask: Boolean,
    onCycleTarget: () -> Unit,
) {
    val t = LocalHautTokens.current
    val bandColors = listOf(t.success, t.primary, t.secondary, t.warning, t.danger)
    val bucketColors = listOf(t.primary, t.secondary, t.violet)

    GlassCard(radius = 22.dp, padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "分数段与学分结构", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(t.success.copy(alpha = if (t.isDark) 0.18f else 0.12f))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (privacyMask) "优秀率 ••%" else "优秀率 ${analytics.excellentRate}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = t.success,
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            analytics.bands.forEachIndexed { idx, band ->
                val color = bandColors[idx % bandColors.size]
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = if (privacyMask) "•" else "${band.count}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (band.count > 0) color else t.textTertiary,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height((5 + band.ratio * 28).dp)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(if (band.count > 0) color else t.well),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = band.label, fontSize = 9.5.sp, color = t.textTertiary, maxLines = 1)
                }
            }
        }

        if (analytics.buckets.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(t.well),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                analytics.buckets.forEachIndexed { idx, b ->
                    Box(
                        modifier = Modifier
                            .weight(b.ratio.coerceAtLeast(0.05f))
                            .height(8.dp)
                            .background(bucketColors[idx % bucketColors.size]),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                analytics.buckets.forEachIndexed { idx, b ->
                    val color = bucketColors[idx % bucketColors.size]
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                        Text(
                            text = "${b.label} %.1f".format(b.credits),
                            fontSize = 11.sp,
                            color = t.textSecondary,
                        )
                    }
                }
            }
        }

        if (showGraduationProgress) {
            val pct = GradeAnalytics.graduationProgressPercent(earnedCredits, graduationTargetCredits)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "毕业学分进度（%.1f / %.0f）".format(earnedCredits, graduationTargetCredits),
                    fontSize = 11.5.sp,
                    color = t.textSecondary,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(t.primary.copy(alpha = if (t.isDark) 0.18f else 0.11f))
                        .clickable(onClick = onCycleTarget)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "$pct% · 点改目标",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.primary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(t.well),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((pct / 100f).coerceIn(0.03f, 1f))
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(t.primary, t.success))),
                )
            }
        }
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    val t = LocalHautTokens.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 11.5.sp, color = t.textTertiary)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = t.textPrimary,
        )
    }
}

@Composable
private fun GpaSparkline(points: List<Pair<String, Double>>) {
    val t = LocalHautTokens.current
    val lineColor = t.primary
    val minGpa = (points.minOf { it.second } - 0.3).coerceAtLeast(0.0)
    val maxGpa = (points.maxOf { it.second } + 0.3).coerceAtMost(5.0)
    val span = (maxGpa - minGpa).coerceAtLeast(0.5)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            val stepX = if (points.size <= 1) 0f else size.width / (points.size - 1)
            val coords = points.mapIndexed { idx, (_, gpa) ->
                val x = idx * stepX
                val yNorm = ((gpa - minGpa) / span).toFloat().coerceIn(0f, 1f)
                val y = size.height * (1f - yNorm)
                Offset(x, y)
            }

            val linePath = Path().apply {
                coords.forEachIndexed { i, pt ->
                    if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            for (pt in coords) {
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pt)
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = pt)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            for ((label, gpa) in points) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "%.2f".format(gpa),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.primary,
                    )
                    Text(
                        text = label,
                        fontSize = 9.5.sp,
                        color = t.textTertiary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun GradeRowCard(
    item: GradeItem,
    privacyMask: Boolean,
    isNewlyPublished: Boolean = false,
    onClick: () -> Unit,
) {
    val t = LocalHautTokens.current
    val num = item.score?.toDoubleOrNull()
    val scoreColor = when {
        num == null -> if (item.isPass == false) t.danger else if (item.isPass == true) t.success else t.textSecondary
        num >= 90 -> t.success
        num >= 60 -> t.primary
        else -> t.danger
    }

    GlassCard(
        radius = 18.dp,
        padding = PaddingValues(horizontal = 15.dp, vertical = 13.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isNewlyPublished) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(t.success.copy(alpha = if (t.isDark) 0.24f else 0.14f))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = "新出",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.success,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!item.nature.isNullOrBlank()) {
                        Text(text = item.nature, fontSize = 11.5.sp, color = t.textTertiary)
                    }
                    if (item.credit != null) {
                        val crTxt = if (item.credit % 1.0 == 0.0) item.credit.toInt().toString() else "%.1f".format(item.credit)
                        Text(text = "$crTxt 学分", fontSize = 11.5.sp, color = t.textTertiary)
                    }
                    if (item.gpa != null) {
                        Text(text = "绩点 ${item.gpa}", fontSize = 11.5.sp, color = t.textTertiary)
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(scoreColor.copy(alpha = if (t.isDark) 0.16f else 0.10f))
                    .border(0.6.dp, scoreColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (privacyMask) "••" else item.score ?: "—",
                    fontSize = if (num != null) 18.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = scoreColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradeDetailSheet(
    item: GradeItem,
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
        ) {
            Text(
                text = item.name,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = t.textPrimary,
            )
            if (!item.termLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = item.termLabel, fontSize = 12.sp, color = t.textTertiary)
            }
            Spacer(modifier = Modifier.height(16.dp))
            val rows = listOfNotNull(
                "最终成绩" to (item.score ?: "—"),
                item.gpa?.let { "课程绩点" to it.toString() },
                item.credit?.let { "学分" to it.toString() },
                item.nature?.let { "课程性质" to it },
                item.category?.let { "课程类别" to it },
                item.teacher?.let { "任课教师" to it },
                item.examType?.let { "考核性质" to it },
                item.courseCode?.let { "课程代码" to it },
            )
            for ((k, v) in rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = k, fontSize = 13.sp, color = t.textTertiary)
                    Text(text = v, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = t.textPrimary)
                }
            }
        }
    }
}
