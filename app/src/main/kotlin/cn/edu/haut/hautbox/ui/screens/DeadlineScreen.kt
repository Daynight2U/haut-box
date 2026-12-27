package cn.edu.haut.hautbox.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.campus.DeadlineItem
import cn.edu.haut.hautbox.data.campus.DeadlineStore
import cn.edu.haut.hautbox.data.campus.DeadlineUrgency
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.EmptyStateCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.components.SegmentedTabBar
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DDL_DUE_FMT = DateTimeFormatter.ofPattern("M月d日 HH:mm")

@Composable
fun DeadlineScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onAddDeadline: (title: String, courseName: String?, dueMillis: Long, note: String?) -> Unit,
    onToggleDone: (String) -> Unit,
    onRemove: (String) -> Unit,
    nowMillis: Long = System.currentTimeMillis(),
) {
    val t = LocalHautTokens.current
    val haptic = LocalHapticFeedback.current
    var filterTab by rememberSaveable { mutableIntStateOf(0) } // 0=待完成 / 1=全部 / 2=已完成
    var showAddSheet by remember { mutableStateOf(false) }

    val pendingCount = state.deadlines.count { !it.done }
    val doneCount = state.deadlines.count { it.done }

    val filtered = remember(state.deadlines, filterTab) {
        when (filterTab) {
            0 -> state.deadlines.filter { !it.done }.sortedBy { it.dueMillis }
            2 -> state.deadlines.filter { it.done }.sortedByDescending { it.dueMillis }
            else -> state.deadlines.sortedWith(compareBy<DeadlineItem> { it.done }.thenBy { it.dueMillis })
        }
    }

    val courseNames = remember(state.schedule) {
        state.schedule?.courses.orEmpty().map { it.name }.distinct().take(12)
    }

    PageTopPadding {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                icon = HautIcons.Back,
                contentDescription = "返回",
                onClick = onBack,
                size = 38.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "待完成 $pendingCount 项 · 已完成 $doneCount 项",
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
                Text(
                    text = "DDL 倒计时",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = t.textPrimary,
                )
            }
            GlassIconButton(
                icon = HautIcons.Plus,
                contentDescription = "新增 DDL",
                onClick = { showAddSheet = true },
                size = 38.dp,
            )
        }

        Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
            SegmentedTabBar(
                tabs = listOf("待完成 ($pendingCount)", "全部", "已完成 ($doneCount)"),
                selectedIndex = filterTab,
                onSelect = { filterTab = it },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = HautIcons.Exam,
                        title = if (filterTab == 2) "暂无已完成事项" else "近期没有待交作业 / DDL",
                        subtitle = "点击右上角 + 记录实验报告、作业提交或考试报名截止时间，并可随 .ics 一并导出到系统日历。",
                        actionLabel = "添加一条 DDL",
                        onAction = { showAddSheet = true },
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    DeadlineRowCard(
                        item = item,
                        nowMillis = nowMillis,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleDone(item.id)
                        },
                        onDelete = { onRemove(item.id) },
                    )
                }
            }
            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }

    if (showAddSheet) {
        AddDeadlineSheet(
            courseOptions = courseNames,
            nowMillis = nowMillis,
            onDismiss = { showAddSheet = false },
            onSave = { title, course, due, note ->
                onAddDeadline(title, course, due, note)
                showAddSheet = false
            },
        )
    }
}

@Composable
private fun DeadlineRowCard(
    item: DeadlineItem,
    nowMillis: Long,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val t = LocalHautTokens.current
    val urgency = DeadlineStore.urgencyOf(item, nowMillis)
    val badgeColor = when (urgency) {
        DeadlineUrgency.DONE -> t.textTertiary
        DeadlineUrgency.OVERDUE, DeadlineUrgency.CRITICAL -> t.danger
        DeadlineUrgency.SOON -> t.warning
        DeadlineUrgency.NORMAL -> t.primary
    }
    val dueText = remember(item.dueMillis) {
        Instant.ofEpochMilli(item.dueMillis).atZone(ZoneId.systemDefault()).format(DDL_DUE_FMT)
    }
    val countdown = remember(item.dueMillis, nowMillis, item.done) {
        if (item.done) "已完成" else DeadlineStore.formatCountdown(item.dueMillis, nowMillis)
    }

    GlassCard(
        radius = 20.dp,
        padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        accentTint = if (urgency == DeadlineUrgency.OVERDUE || urgency == DeadlineUrgency.CRITICAL) badgeColor else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (item.done) t.success else Color.Transparent)
                    .border(
                        width = 1.6.dp,
                        color = if (item.done) t.success else badgeColor,
                        shape = CircleShape,
                    )
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                if (item.done) {
                    Icon(HautIcons.Check, "已完成", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.done) t.textTertiary else t.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = if (t.isDark) 0.18f else 0.12f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = countdown,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeColor,
                        )
                    }
                    Text(text = dueText, fontSize = 11.5.sp, color = t.textTertiary)
                }
                if (!item.courseName.isNullOrBlank() || !item.note.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = listOfNotNull(item.courseName, item.note).joinToString(" · "),
                        fontSize = 12.sp,
                        color = t.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(HautIcons.Trash, "删除", tint = t.textTertiary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddDeadlineSheet(
    courseOptions: List<String>,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onSave: (title: String, courseName: String?, dueMillis: Long, note: String?) -> Unit,
) {
    val t = LocalHautTokens.current
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val presets = listOf(
        "今晚 23:59" to today.atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
        "明天 23:59" to today.plusDays(1).atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
        "3 天后 23:59" to today.plusDays(3).atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
        "7 天后 23:59" to today.plusDays(7).atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
    )

    var title by remember { mutableStateOf("") }
    var selectedCourse by remember { mutableStateOf<String?>(null) }
    var presetIdx by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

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
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "新增 DDL / 待办", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorText = null },
                label = { Text("事项名称（如：实验三报告提交）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            Text(text = "截止时间快捷预设", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.textSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEachIndexed { idx, (label, _) ->
                    val sel = idx == presetIdx
                    Surface(
                        onClick = { presetIdx = idx },
                        shape = CircleShape,
                        color = if (sel) t.primary.copy(alpha = 0.2f) else t.well,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) t.primary else t.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            if (courseOptions.isNotEmpty()) {
                Text(text = "关联课程（选填）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (c in courseOptions) {
                        val sel = c == selectedCourse
                        Surface(
                            onClick = { selectedCourse = if (sel) null else c },
                            shape = CircleShape,
                            color = if (sel) t.secondary.copy(alpha = 0.2f) else t.well,
                        ) {
                            Text(
                                text = c,
                                fontSize = 11.5.sp,
                                color = if (sel) t.secondary else t.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（如：提交平台 / 命名格式，选填）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            errorText?.let { Text(text = it, fontSize = 12.sp, color = t.danger) }
            PrimaryGradientButton(
                label = "保存 DDL",
                onClick = {
                    val clean = title.trim()
                    if (clean.isEmpty()) {
                        errorText = "请填写事项名称"
                    } else {
                        onSave(clean, selectedCourse, presets[presetIdx].second, note.trim().ifBlank { null })
                    }
                },
            )
        }
    }
}
