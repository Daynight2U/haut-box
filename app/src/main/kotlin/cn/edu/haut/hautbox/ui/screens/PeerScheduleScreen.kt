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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.campus.PeerScheduleMatcher
import cn.edu.haut.hautbox.data.campus.SlotMatchState
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.EmptyStateCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.GlassPillButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens

@Composable
fun PeerScheduleScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onShareMyCompactJson: () -> Unit,
    onImportPeerJson: (String) -> Result<String>,
    onLoadDemoPeer: () -> Unit,
    onClearPeer: () -> Unit,
) {
    val t = LocalHautTokens.current
    val totalWeeks = (state.schedule?.student?.totalWeeks ?: 20).coerceAtLeast(1)
    val defaultWeek = (state.schedule?.student?.currentWeek ?: 1).coerceIn(1, totalWeeks)
    var week by rememberSaveable(defaultWeek) { mutableIntStateOf(defaultWeek) }
    var showImportSheet by remember { mutableStateOf(false) }

    val peer = state.peerSchedule
    val myCourses = state.schedule?.courses.orEmpty()
    val dayCount = remember(myCourses, peer) {
        if (myCourses.any { it.day >= 6 } || peer?.slots.orEmpty().any { it.day >= 6 }) 7 else 5
    }
    val cells = remember(myCourses, peer, week, dayCount) {
        if (peer == null) emptyList()
        else PeerScheduleMatcher.compareWeek(myCourses, peer.slots, week, dayCount)
    }
    val freeCount = remember(cells) { cells.count { it.state == SlotMatchState.BOTH_FREE } }
    val summaryLines = remember(cells) { PeerScheduleMatcher.summarizeBestFreeSlots(cells) }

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
                    text = peer?.let { "正在对比：${it.label} · 第 $week 周" } ?: "纯离线对比 · 零服务器中转",
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
                Text(
                    text = "共同空课对比",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = t.textPrimary,
                )
            }
            GlassPillButton(
                label = "发给对方",
                accent = true,
                showArrow = false,
                onClick = onShareMyCompactJson,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (peer == null) {
                item {
                    EmptyStateCard(
                        icon = HautIcons.Calendar,
                        title = "还没有导入对方课表",
                        subtitle = "点击右上角「发给对方」分享你的脱敏课表代码，或粘贴室友/对象发来的课表代码，纯离线一眼找到两人本周共同空课。",
                        actionLabel = "粘贴导入对方课表",
                        onAction = { showImportSheet = true },
                    )
                }
                item {
                    GlassCard(radius = 18.dp, padding = PaddingValues(14.dp), onClick = onLoadDemoPeer) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "载入演示室友课表", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                                Text(text = "一键预览本周共同空课矩阵与约饭时段", fontSize = 12.sp, color = t.textSecondary)
                            }
                            Text(text = "试一试 ›", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = t.primary)
                        }
                    }
                }
            } else {
                // 周次与概览条
                item {
                    GlassCard(radius = 22.dp, padding = PaddingValues(16.dp), accentTint = t.success, strong = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(text = "第 $week 周共同空课", fontSize = 12.sp, color = t.textTertiary)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$freeCount 个大节共同空闲",
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = t.success,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlassIconButton(
                                    icon = HautIcons.Back,
                                    contentDescription = "上一周",
                                    onClick = { if (week > 1) week-- },
                                    size = 34.dp,
                                )
                                GlassIconButton(
                                    icon = HautIcons.ChevronRight,
                                    contentDescription = "下一周",
                                    onClick = { if (week < totalWeeks) week++ },
                                    size = 34.dp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LegendDot(color = t.success, label = "共同空课")
                            LegendDot(color = t.primary, label = "我有课")
                            LegendDot(color = t.secondary, label = "对方有课")
                            LegendDot(color = t.textTertiary, label = "都有课")
                        }
                    }
                }

                // 5 大节 × 周一至周五(日) 共同空课矩阵
                item {
                    GlassCard(radius = 22.dp, padding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Spacer(modifier = Modifier.width(34.dp))
                            for (d in 1..dayCount) {
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "周${PeriodTimes.weekLabels[d - 1]}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = t.textSecondary,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PeerScheduleMatcher.BIG_SLOTS.forEachIndexed { slotIdx, (slotLabel, _) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = slotLabel,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = t.textTertiary,
                                        modifier = Modifier.width(34.dp),
                                    )
                                    for (d in 1..dayCount) {
                                        val cell = cells.firstOrNull { it.day == d && it.slotIndex == slotIdx }
                                        val st = cell?.state ?: SlotMatchState.BOTH_FREE
                                        val (bg, fg, txt) = when (st) {
                                            SlotMatchState.BOTH_FREE -> Triple(
                                                t.success.copy(alpha = if (t.isDark) 0.24f else 0.16f),
                                                t.success,
                                                "同空",
                                            )
                                            SlotMatchState.ME_BUSY -> Triple(
                                                t.primary.copy(alpha = if (t.isDark) 0.18f else 0.11f),
                                                t.primary,
                                                "我",
                                            )
                                            SlotMatchState.PEER_BUSY -> Triple(
                                                t.secondary.copy(alpha = if (t.isDark) 0.18f else 0.11f),
                                                t.secondary,
                                                "对方",
                                            )
                                            SlotMatchState.BOTH_BUSY -> Triple(
                                                t.well,
                                                t.textTertiary,
                                                "满",
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(bg)
                                                .border(0.6.dp, fg.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = txt,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = fg,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 最佳约自习/约饭汇总
                if (summaryLines.isNotEmpty()) {
                    item {
                        SectionEyebrow("本周推荐约自习 / 约饭时段")
                        GlassCard(radius = 20.dp, padding = PaddingValues(15.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                for (line in summaryLines) {
                                    Text(
                                        text = "• $line",
                                        fontSize = 13.sp,
                                        color = t.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassPillButton(
                            label = "更换对方课表",
                            accent = true,
                            showArrow = false,
                            onClick = { showImportSheet = true },
                        )
                        TextButton(onClick = onClearPeer) {
                            Text(text = "清除对比", fontSize = 12.5.sp, color = t.danger)
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }

    if (showImportSheet) {
        ImportPeerScheduleSheet(
            onImport = { raw ->
                val res = onImportPeerJson(raw)
                if (res.isSuccess) showImportSheet = false
                res
            },
            onDismiss = { showImportSheet = false },
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val t = LocalHautTokens.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(text = label, fontSize = 10.5.sp, color = t.textSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportPeerScheduleSheet(
    onImport: (String) -> Result<String>,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    var text by remember { mutableStateOf("") }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "导入对方课表代码", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            Text(
                text = "让室友或对象在 HAUT BOX「共同空课对比」点击「发给对方」，复制其发来的脱敏 JSON 粘贴到下方即可。",
                fontSize = 12.sp,
                color = t.textTertiary,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; err = null },
                label = { Text("粘贴对方课表 JSON") },
                minLines = 4,
                maxLines = 7,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            err?.let { Text(text = it, fontSize = 12.sp, color = t.danger) }
            PrimaryGradientButton(
                label = "立即开始对比",
                onClick = {
                    val res = onImport(text)
                    res.onFailure { err = it.message ?: "格式无法识别" }
                },
            )
        }
    }
}
