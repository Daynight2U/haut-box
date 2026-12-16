package cn.edu.haut.hautbox.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.model.ExamItem
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.EmptyStateCard
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
fun ExamScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    nowMillis: Long = System.currentTimeMillis(),
    embeddedHeader: Boolean = false,
) {
    val t = LocalHautTokens.current
    val all = state.exams
    val upcoming = remember(all, nowMillis) {
        all.filter { it.startAtMillis == null || it.startAtMillis >= nowMillis }
    }
    val past = remember(all, nowMillis) {
        all.filter { it.startAtMillis != null && it.startAtMillis < nowMillis }
    }
    val spotlight = upcoming.firstOrNull()
    val restUpcoming = if (upcoming.size > 1) upcoming.drop(1) else emptyList()

    val bodyContent: @Composable () -> Unit = {
        // 顶部标题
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
                Text(
                    text = "${state.activeTerm?.displayLabel ?: "当前学期"} · 仅展示本学期",
                    fontSize = 12.sp,
                    color = t.textTertiary,
                )
                if (!embeddedHeader) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "考试",
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = t.textPrimary,
                    )
                }
            }
            if (upcoming.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(t.primary.copy(alpha = if (t.isDark) 0.20f else 0.12f))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "待考 ${upcoming.size} 场",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.primary,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            GlassIconButton(
                icon = HautIcons.Refresh,
                contentDescription = "刷新考试",
                onClick = onRefresh,
                size = 36.dp,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (all.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = HautIcons.Exam,
                        title = "当前学期暂无考试安排",
                        subtitle = "教务处发布本学期排考信息后将自动同步到这里，不会混入历史学期考试。",
                        actionLabel = "刷新查一下",
                        onAction = onRefresh,
                    )
                }
            } else {
                if (spotlight != null) {
                    item {
                        SectionEyebrow("最近一场")
                        ExamCard(item = spotlight, isSpotlight = true, nowMillis = nowMillis)
                    }
                }
                if (restUpcoming.isNotEmpty()) {
                    item { SectionEyebrow("后续安排") }
                    items(restUpcoming) { item ->
                        ExamCard(item = item, isSpotlight = false, nowMillis = nowMillis)
                    }
                }
                if (past.isNotEmpty()) {
                    item { SectionEyebrow("已结束") }
                    items(past) { item ->
                        ExamCard(item = item, isSpotlight = false, isPast = true, nowMillis = nowMillis)
                    }
                }
            }
            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }

    if (embeddedHeader) {
        Column(modifier = Modifier.fillMaxSize()) { bodyContent() }
    } else {
        PageTopPadding { bodyContent() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamCard(
    item: ExamItem,
    isSpotlight: Boolean,
    nowMillis: Long,
    isPast: Boolean = false,
) {
    val t = LocalHautTokens.current
    val startAt = item.startAtMillis?.let {
        LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault())
    }
    val nowDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())

    val countdown = if (!isPast && startAt != null) {
        val hours = ChronoUnit.HOURS.between(nowDt, startAt)
        val days = ChronoUnit.DAYS.between(nowDt.toLocalDate(), startAt.toLocalDate())
        when {
            days >= 1 -> "${days} 天后"
            hours >= 1 -> "${hours} 小时后"
            else -> "即将开考"
        }
    } else null

    val dateLine = if (startAt != null) {
        val wd = PeriodTimes.weekFull[startAt.dayOfWeek.value - 1]
        "${startAt.monthValue} 月 ${startAt.dayOfMonth} 日 · $wd"
    } else {
        item.time ?: "时间待定"
    }

    GlassCard(
        radius = 22.dp,
        padding = PaddingValues(16.dp),
        accentTint = if (isSpotlight) t.primary else null,
        strong = isSpotlight,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = if (isSpotlight) 18.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPast) t.textSecondary else t.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dateLine,
                    fontSize = 13.sp,
                    color = t.textSecondary,
                )
            }
            if (countdown != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isSpotlight) t.primary else t.primary.copy(alpha = if (t.isDark) 0.20f else 0.12f),
                        )
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = countdown,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSpotlight) (if (t.isDark) Color(0xFF06132E) else Color.White) else t.primary,
                    )
                }
            } else if (isPast) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(t.well)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(text = "已考完", fontSize = 11.sp, color = t.textTertiary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (startAt != null) {
                ExamTag(HautIcons.Clock, item.timeRangeText)
            }
            if (!item.room.isNullOrBlank()) {
                ExamTag(HautIcons.Location, item.room)
            }
            if (!item.seat.isNullOrBlank()) {
                ExamTag(HautIcons.Seat, "座位 ${item.seat}", highlight = !isPast)
            }
            if (!item.mode.isNullOrBlank()) {
                ExamTag(HautIcons.Exam, item.mode)
            }
        }
    }
}

@Composable
private fun ExamTag(
    icon: ImageVector,
    text: String,
    highlight: Boolean = false,
) {
    val t = LocalHautTokens.current
    val bg = if (highlight) t.secondary.copy(alpha = if (t.isDark) 0.18f else 0.12f) else t.well
    val border = if (highlight) t.secondary.copy(alpha = 0.35f) else t.border
    val fg = if (highlight) t.secondary else t.textSecondary

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.6.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
        )
    }
}
