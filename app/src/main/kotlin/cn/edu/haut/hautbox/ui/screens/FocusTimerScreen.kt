package cn.edu.haut.hautbox.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.campus.AmbientNoisePreset
import cn.edu.haut.hautbox.data.campus.FocusAnalyzer
import cn.edu.haut.hautbox.data.campus.FocusSession
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.GlassPickerSheet
import cn.edu.haut.hautbox.ui.components.GlassPillButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PickerOption
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.state.FocusTimerController
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val FOCUS_TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm")

@Composable
fun FocusTimerScreen(
    state: AppUiState,
    timer: FocusTimerController,
    onBack: () -> Unit,
    onFinishNow: () -> Unit,
    nowDate: LocalDate = LocalDate.now(),
    noisePreset: AmbientNoisePreset = AmbientNoisePreset.OFF,
    noiseVolume: Float = 0.6f,
    onNoisePresetChange: (AmbientNoisePreset) -> Unit = {},
    onNoiseVolumeChange: (Float) -> Unit = {},
) {
    val t = LocalHautTokens.current
    val haptic = LocalHapticFeedback.current
    val stats = remember(state.focusSessions, nowDate) {
        FocusAnalyzer.summarize(state.focusSessions, today = nowDate)
    }

    val presets = listOf(15, 25, 45, 60)
    val running = timer.isRunning
    val durationMinutes = timer.durationMinutes

    val courseOptions = remember(state.schedule) {
        listOf(FocusTimerController.FREE_STUDY) + state.schedule?.courses.orEmpty().map { it.name }.distinct()
    }
    val selectedCourse = timer.courseName
    var showCoursePicker by remember { mutableStateOf(false) }

    // 仅在运行中按整秒对齐刷新本页；暂停时零开销
    val nowMs by produceState(initialValue = timer.now(), running) {
        value = timer.now()
        while (timer.isRunning) {
            val rem = timer.remainingMs(value)
            delay((rem % 1000L).coerceIn(16L, 1000L))
            value = timer.now()
        }
    }

    val progressTarget = timer.progress(nowMs)
    val animatedProgress by animateFloatAsState(targetValue = progressTarget, label = "focusRing")
    val clockText = FocusTimerController.formatClock(timer.remainingMs(nowMs))
    val elapsedMinutes = (timer.elapsedMs(nowMs) / FocusTimerController.MINUTE).toInt()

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
                    text = "今日累计 ${stats.todayMinutes} 分钟 · 累计 ${stats.totalSessions} 次",
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
                Text(
                    text = "自习专注",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = t.textPrimary,
                )
            }
            GlassPillButton(
                label = selectedCourse,
                accent = true,
                onClick = { showCoursePicker = true },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 番茄钟环形计时器 Hero
            item {
                GlassCard(
                    radius = 26.dp,
                    padding = PaddingValues(20.dp),
                    accentTint = t.primary,
                    strong = true,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // 时长预设
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (mins in presets) {
                                val sel = durationMinutes == mins
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (sel) t.primary.copy(alpha = if (t.isDark) 0.24f else 0.14f)
                                            else t.well,
                                        )
                                        .border(
                                            0.7.dp,
                                            if (sel) t.primary.copy(alpha = 0.45f) else t.border,
                                            CircleShape,
                                        )
                                        .clickable(enabled = !running) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            timer.setDuration(mins)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = "${mins} 分钟",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (sel) t.primary else t.textSecondary,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        // 环形进度圈
                        Box(
                            modifier = Modifier.size(196.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 14.dp.toPx()
                                val inset = strokePx / 2f
                                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                drawArc(
                                    color = t.borderStrong,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(t.primary, t.secondary, t.primary),
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = (animatedProgress * 360f).coerceAtLeast(if (running) 4f else 0f),
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = when {
                                        running -> "专注进行中 · 已 $elapsedMinutes 分钟"
                                        timer.isActive -> "已暂停 · 已 $elapsedMinutes 分钟"
                                        else -> "准备开始"
                                    },
                                    fontSize = 11.5.sp,
                                    color = t.textTertiary,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = clockText,
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-1).sp,
                                    color = t.textPrimary,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = selectedCourse,
                                    fontSize = 12.sp,
                                    color = t.primary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassIconButton(
                                icon = HautIcons.Refresh,
                                contentDescription = "重置计时",
                                onClick = { timer.reset() },
                                size = 48.dp,
                            )
                            PrimaryGradientButton(
                                label = when {
                                    running -> "暂停专注"
                                    timer.isActive -> "继续专注"
                                    else -> "开始专注"
                                },
                                height = 48.dp,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    timer.toggle()
                                },
                            )
                            GlassPillButton(
                                label = "完成并记录",
                                accent = false,
                                showArrow = false,
                                onClick = onFinishNow,
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 环境声场（零资源实时合成：雨滴/翻书/鸟鸣/钢琴和弦，不再只是单调白噪音）
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(text = "环境声场", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = t.textSecondary)
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = if (noisePreset == AmbientNoisePreset.OFF) "专注时伴你的声音" else noisePreset.hint,
                                    fontSize = 10.5.sp,
                                    color = t.textTertiary,
                                )
                            }
                            for (rowPresets in AmbientNoisePreset.entries.chunked(3)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    for (preset in rowPresets) {
                                        val sel = noisePreset == preset
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(CircleShape)
                                                .background(
                                                    if (sel) t.secondary.copy(alpha = if (t.isDark) 0.24f else 0.14f)
                                                    else t.well,
                                                )
                                                .border(
                                                    0.7.dp,
                                                    if (sel) t.secondary.copy(alpha = 0.45f) else t.border,
                                                    CircleShape,
                                                )
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onNoisePresetChange(preset)
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = preset.label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (sel) t.secondary else t.textSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    repeat(3 - rowPresets.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                            if (noisePreset != AmbientNoisePreset.OFF) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = "音量", fontSize = 11.sp, color = t.textTertiary)
                                    Slider(
                                        value = noiseVolume,
                                        onValueChange = onNoiseVolumeChange,
                                        valueRange = 0.05f..1f,
                                        modifier = Modifier.weight(1f).height(28.dp),
                                        colors = SliderDefaults.colors(
                                            thumbColor = t.secondary,
                                            activeTrackColor = t.secondary,
                                        ),
                                    )
                                    Text(
                                        text = if (running) "播放中" else "开始专注后自动播放",
                                        fontSize = 10.sp,
                                        color = t.textTertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. 近 7 日自习柱状图
            item {
                SectionEyebrow("近 7 日专注时长")
                val maxBar = (stats.last7Days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(30)
                GlassCard(radius = 22.dp, padding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        for ((label, mins) in stats.last7Days) {
                            val isToday = label == "今天"
                            val ratio = (mins.toFloat() / maxBar.toFloat()).coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                if (mins > 0) {
                                    Text(
                                        text = "${mins}m",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isToday) t.primary else t.textTertiary,
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.56f)
                                        .height((8 + ratio * 68).dp)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                        .background(
                                            if (isToday) t.primary
                                            else if (mins > 0) t.primary.copy(alpha = 0.45f)
                                            else t.well,
                                        ),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    color = if (isToday) t.primary else t.textTertiary,
                                )
                            }
                        }
                    }
                }
            }

            // 3. 最近打卡流水
            val recentSessions = state.focusSessions.sortedByDescending { it.completedAtMillis }.take(8)
            if (recentSessions.isNotEmpty()) {
                item { SectionEyebrow("近期专注记录") }
                items(recentSessions, key = { it.id }) { s ->
                    FocusSessionRow(session = s)
                }
            }

            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }

    if (showCoursePicker) {
        GlassPickerSheet(
            title = "绑定专注课程",
            options = courseOptions.map { c ->
                PickerOption(
                    label = c,
                    value = c,
                    selected = c == selectedCourse,
                )
            },
            onSelect = {
                timer.courseName = it
                showCoursePicker = false
            },
            onDismiss = { showCoursePicker = false },
        )
    }
}

@Composable
private fun FocusSessionRow(session: FocusSession) {
    val t = LocalHautTokens.current
    val timeText = remember(session.completedAtMillis) {
        Instant.ofEpochMilli(session.completedAtMillis).atZone(ZoneId.systemDefault()).format(FOCUS_TIME_FMT)
    }
    GlassCard(radius = 16.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.courseName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = t.textPrimary,
                )
                Text(text = timeText, fontSize = 11.5.sp, color = t.textTertiary)
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(t.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "+${session.durationMinutes} 分钟",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = t.primary,
                )
            }
        }
    }
}
