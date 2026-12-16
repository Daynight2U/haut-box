package cn.edu.haut.hautbox.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens

@Composable
fun PeriodEditorScreen(
    periods: List<Pair<String, String>>,
    onBack: () -> Unit,
    onUpdatePeriod: (index: Int, start: String, end: String) -> Unit,
    onReset: () -> Unit,
) {
    val t = LocalHautTokens.current
    val ctx = LocalContext.current

    fun pickTime(initial: String, onPicked: (String) -> Unit) {
        val parts = initial.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 30
        TimePickerDialog(
            ctx,
            { _, hh, mm ->
                onPicked("%02d:%02d".format(hh, mm))
            },
            h,
            m,
            true,
        ).show()
    }

    PageTopPadding {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                icon = HautIcons.Back,
                contentDescription = "返回",
                onClick = onBack,
                size = 36.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "小组件倒计时与课前提醒均按此计算", fontSize = 11.5.sp, color = t.textTertiary)
                Text(text = "作息时间表", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            }
            TextButton(onClick = onReset) {
                Text(text = "恢复默认", fontSize = 13.sp, color = t.primary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            itemsIndexed(periods) { idx, (start, end) ->
                GlassCard(radius = 18.dp, padding = PaddingValues(horizontal = 15.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(t.primary.copy(alpha = if (t.isDark) 0.20f else 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = t.primary,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "第 ${idx + 1} 节",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = t.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        TimeChip(text = start) {
                            pickTime(start) { picked -> onUpdatePeriod(idx, picked, end) }
                        }
                        Text(
                            text = " - ",
                            fontSize = 13.sp,
                            color = t.textTertiary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        TimeChip(text = end) {
                            pickTime(end) { picked -> onUpdatePeriod(idx, start, picked) }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun TimeChip(text: String, onClick: () -> Unit) {
    val t = LocalHautTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(t.well)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = t.textPrimary,
        )
    }
}
