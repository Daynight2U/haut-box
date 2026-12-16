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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.campus.CampusDirectory
import cn.edu.haut.hautbox.data.campus.HautCampus
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.SectionEyebrow
import cn.edu.haut.hautbox.ui.components.SegmentedTabBar
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CampusGuideScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onCopyText: (String) -> Unit,
    onDialPhone: (String) -> Unit,
    nowDate: LocalDate = LocalDate.now(),
) {
    val t = LocalHautTokens.current
    var campusIndex by remember { mutableIntStateOf(0) }
    val selectedCampus = HautCampus.entries[campusIndex]

    val term = state.activeTerm ?: TermCalendar.currentTerm(nowDate)
    val currentWeek = TermCalendar.weekOf(term, now = nowDate, override = state.termStartOverride) ?: 1
    val todayDow = nowDate.dayOfWeek.value
    val courses = state.schedule?.courses.orEmpty()

    val buildings = remember(selectedCampus) {
        CampusDirectory.studyBuildings.filter { it.campus == selectedCampus }
    }
    val canteens = remember(selectedCampus) {
        CampusDirectory.canteens.filter { it.campus == selectedCampus }
    }

    val bigSlots = listOf(
        "1-2 节" to (1..2),
        "3-4 节" to (3..4),
        "5-6 节" to (5..6),
        "7-8 节" to (7..8),
        "9-10 节" to (9..10),
    )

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
                    text = selectedCampus.address,
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
                Text(
                    text = "校园指南",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = t.textPrimary,
                )
            }
        }

        Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
            SegmentedTabBar(
                tabs = HautCampus.entries.map { it.label },
                selectedIndex = campusIndex,
                onSelect = { campusIndex = it },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 今日空课与自习时段
            item {
                SectionEyebrow("今日个人空课参考（第 $currentWeek 周）")
                GlassCard(radius = 20.dp, padding = PaddingValues(14.dp), strong = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for ((label, range) in bigSlots) {
                            val free = CampusDirectory.isUserFreeAt(
                                courses = courses,
                                week = currentWeek,
                                day = todayDow,
                                periodStart = range.first,
                                periodEnd = range.last,
                            )
                            val fg = if (free) t.success else t.textTertiary
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (free) fg.copy(alpha = if (t.isDark) 0.18f else 0.11f) else t.well)
                                    .border(0.6.dp, if (free) fg.copy(alpha = 0.35f) else t.border, RoundedCornerShape(12.dp))
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (free) "空课" else "有课",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }

            // 2. 自习教学楼
            item { SectionEyebrow("${selectedCampus.label} · 开放自习区") }
            items(buildings) { b ->
                GlassCard(radius = 20.dp, padding = PaddingValues(15.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = b.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.textPrimary,
                        )
                        Text(text = b.floors, fontSize = 11.5.sp, color = t.primary)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = b.roomsHint, fontSize = 12.5.sp, color = t.textSecondary)
                    if (b.features.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (feat in b.features) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(t.well)
                                        .border(0.6.dp, t.border, CircleShape)
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Text(text = feat, fontSize = 11.sp, color = t.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // 3. 在营食堂
            item { SectionEyebrow("${selectedCampus.label} · 餐厅营业时间") }
            items(canteens) { c ->
                GlassCard(radius = 18.dp, padding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = c.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(t.secondary.copy(alpha = 0.14f))
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(text = c.hours, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = t.secondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = c.highlight, fontSize = 12.sp, color = t.textSecondary)
                }
            }

            // 4. 校园实用热线
            item { SectionEyebrow("校园实用热线") }
            items(CampusDirectory.hotlines) { h ->
                GlassCard(radius = 18.dp, padding = PaddingValues(horizontal = 15.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = h.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = h.phone, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = t.primary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = h.note, fontSize = 11.5.sp, color = t.textTertiary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(t.well)
                                    .border(0.7.dp, t.border, CircleShape)
                                    .clickable { onCopyText(h.phone) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = HautIcons.Copy,
                                    contentDescription = "复制号码",
                                    tint = t.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(t.primary.copy(alpha = 0.16f))
                                    .clickable { onDialPhone(h.phone) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = HautIcons.Phone,
                                    contentDescription = "拨打热线",
                                    tint = t.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }
}
