package cn.edu.haut.hautbox.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.campus.UtilityMeterRecord
import cn.edu.haut.hautbox.data.campus.WanxiaoUtilityClient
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
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val METER_TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm")

@Composable
fun DormUtilityScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onAddRecord: (room: String, electricKwh: Double, waterTons: Double?) -> Unit,
    onRemoveRecord: (id: String) -> Unit,
    onQueryOnline: suspend (account: String) -> Result<UtilityMeterRecord>,
) {
    val t = LocalHautTokens.current
    val scope = rememberCoroutineScope()
    val records = remember(state.utilityRecords) { state.utilityRecords.sortedByDescending { it.timestampMillis } }
    val summary = remember(records) { WanxiaoUtilityClient.analyze(records) }

    var accountInput by remember(state.utilityAccount) { mutableStateOf(state.utilityAccount) }
    var querying by remember { mutableStateOf(false) }
    var queryStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }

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
                    text = summary.latest?.roomName ?: "支持完美校园联查与离线记录",
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
                Text(
                    text = "宿舍水电",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = t.textPrimary,
                )
            }
            GlassIconButton(
                icon = HautIcons.Plus,
                contentDescription = "手工记一笔",
                onClick = { showAddSheet = true },
                size = 38.dp,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 余量 Hero 卡
            item {
                val accent = if (summary.isLowBalance) t.warning else t.primary
                GlassCard(
                    radius = 24.dp,
                    padding = PaddingValues(20.dp),
                    accentTint = accent,
                    strong = true,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "当前剩余电量",
                                fontSize = 12.sp,
                                color = t.textTertiary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = summary.latest?.let { String.format(Locale.US, "%.1f", it.electricKwh) } ?: "—",
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-1).sp,
                                    color = if (summary.isLowBalance) t.warning else t.textPrimary,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "kWh",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = t.textTertiary,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            summary.latest?.waterTons?.let { wt ->
                                MetricPill(
                                    label = "冷水 ${String.format(Locale.US, "%.1f", wt)} 吨",
                                    tint = t.secondary,
                                )
                            }
                            summary.dailyBurnKwh?.let { burn ->
                                MetricPill(
                                    label = "日均 ${String.format(Locale.US, "%.1f", burn)} 度",
                                    tint = t.primary,
                                )
                            }
                            summary.estimatedDaysLeft?.let { days ->
                                MetricPill(
                                    label = "预计可用 $days 天",
                                    tint = if (days <= 4) t.warning else t.success,
                                )
                            }
                        }
                    }

                    if (summary.isLowBalance) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(t.warning.copy(alpha = if (t.isDark) 0.18f else 0.12f))
                                .border(0.7.dp, t.warning.copy(alpha = 0.40f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "电量低于 20 kWh 预警阈值，建议尽快通过完美校园充值，避免宿舍夜间断电。",
                                fontSize = 12.sp,
                                color = t.warning,
                            )
                        }
                    }
                }
            }

            // 2. 用电走势 Canvas 曲线
            if (records.size >= 2) {
                item {
                    SectionEyebrow("用电趋势")
                    UtilityTrendCard(records = records)
                }
            }

            // 3. 完美校园联网直查
            item {
                SectionEyebrow("在线直查")
                GlassCard(radius = 22.dp, padding = PaddingValues(16.dp)) {
                    Text(
                        text = "完美校园 · 河工大宿舍智能水电 (customerCode=43)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = t.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "使用标准 HTTPS POST 表单查询绑定房间余量，仅在本地加密保存账号。",
                        fontSize = 11.5.sp,
                        color = t.textTertiary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = accountInput,
                            onValueChange = { accountInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("绑定的手机号或学号") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = t.primary,
                                unfocusedBorderColor = t.border,
                                focusedTextColor = t.textPrimary,
                                unfocusedTextColor = t.textPrimary,
                            ),
                        )
                        GlassPillButton(
                            label = if (querying) "查询中..." else "在线查询",
                            accent = true,
                            showArrow = false,
                            onClick = {
                                if (!querying) {
                                    querying = true
                                    queryStatus = null
                                    scope.launch {
                                        val res = onQueryOnline(accountInput)
                                        querying = false
                                        queryStatus = res.fold(
                                            onSuccess = { true to "已更新：${it.roomName} · ${it.electricKwh} kWh" },
                                            onFailure = { false to (it.message ?: "在线查询失败") },
                                        )
                                    }
                                }
                            },
                        )
                    }
                    queryStatus?.let { (ok, msg) ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = if (ok) t.success else t.warning,
                        )
                    }
                }
            }

            // 4. 抄表记录列表
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionEyebrow("抄表记录")
                    GlassPillButton(
                        label = "+ 手工记一笔",
                        showArrow = false,
                        onClick = { showAddSheet = true },
                    )
                }
            }

            if (records.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = HautIcons.Bolt,
                        title = "暂无水电读数",
                        subtitle = "点击右上角 + 记录当前剩余电量，记录 2 次后即可自动计算日均耗电与续航天数。",
                        actionLabel = "记录第一笔",
                        onAction = { showAddSheet = true },
                    )
                }
            } else {
                items(records, key = { it.id }) { rec ->
                    UtilityRecordCard(
                        record = rec,
                        onDelete = { onRemoveRecord(rec.id) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }

    if (showAddSheet) {
        AddMeterSheet(
            defaultRoom = summary.latest?.roomName ?: "莲2栋-408",
            onDismiss = { showAddSheet = false },
            onSave = { room, elec, water ->
                onAddRecord(room, elec, water)
                showAddSheet = false
            },
        )
    }
}

@Composable
private fun MetricPill(label: String, tint: Color) {
    val t = LocalHautTokens.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = if (t.isDark) 0.18f else 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}

@Composable
private fun UtilityTrendCard(records: List<UtilityMeterRecord>) {
    val t = LocalHautTokens.current
    val pts = remember(records) { records.take(10).reversed() }
    val values = pts.map { it.electricKwh.toFloat() }
    val minVal = (values.minOrNull() ?: 0f)
    val maxVal = (values.maxOrNull() ?: 100f).coerceAtLeast(minVal + 5f)
    val span = (maxVal - minVal).coerceAtLeast(1f)

    GlassCard(radius = 22.dp, padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = "近 ${pts.size} 次电量走势", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
            Text(
                text = "${String.format(Locale.US, "%.1f", minVal)} ~ ${String.format(Locale.US, "%.1f", maxVal)} kWh",
                fontSize = 11.5.sp,
                color = t.textTertiary,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
        ) {
            val w = size.width
            val h = size.height
            val padX = 12f
            val padY = 14f
            val usableW = (w - padX * 2).coerceAtLeast(1f)
            val usableH = (h - padY * 2).coerceAtLeast(1f)
            val coords = pts.mapIndexed { idx, rec ->
                val x = if (pts.size == 1) w / 2f else padX + usableW * idx / (pts.size - 1).toFloat()
                val ratio = (rec.electricKwh.toFloat() - minVal) / span
                val y = padY + usableH * (1f - ratio)
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(coords.first().x, h - padY)
                    for (c in coords) lineTo(c.x, c.y)
                    lineTo(coords.last().x, h - padY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(t.primary.copy(alpha = 0.28f), Color.Transparent),
                    ),
                )
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) lineTo(coords[i].x, coords[i].y)
                }
                drawPath(
                    path = linePath,
                    color = t.primary,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round),
                )
            }

            for (c in coords) {
                drawCircle(color = t.panelStrong, radius = 8f, center = c)
                drawCircle(color = t.primary, radius = 5f, center = c)
            }
        }
    }
}

@Composable
private fun UtilityRecordCard(
    record: UtilityMeterRecord,
    onDelete: () -> Unit,
) {
    val t = LocalHautTokens.current
    val ts = remember(record.timestampMillis) {
        Instant.ofEpochMilli(record.timestampMillis).atZone(ZoneId.systemDefault()).format(METER_TIME_FMT)
    }

    GlassCard(radius = 18.dp, padding = PaddingValues(horizontal = 15.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", record.electricKwh)} kWh",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = t.textPrimary,
                    )
                    record.waterTons?.let { wt ->
                        Text(
                            text = "· ${String.format(Locale.US, "%.1f", wt)} 吨",
                            fontSize = 13.sp,
                            color = t.secondary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(t.well)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(text = record.source, fontSize = 10.sp, color = t.textTertiary)
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${record.roomName} · $ts",
                    fontSize = 11.5.sp,
                    color = t.textTertiary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = HautIcons.Trash,
                    contentDescription = "删除",
                    tint = t.textTertiary,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMeterSheet(
    defaultRoom: String,
    onDismiss: () -> Unit,
    onSave: (String, Double, Double?) -> Unit,
) {
    val t = LocalHautTokens.current
    var room by remember { mutableStateOf(defaultRoom) }
    var electricText by remember { mutableStateOf("") }
    var waterText by remember { mutableStateOf("") }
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
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "记录宿舍水电读数", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
            OutlinedTextField(
                value = room,
                onValueChange = { room = it },
                label = { Text("宿舍楼栋与房间") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = electricText,
                onValueChange = { electricText = it },
                label = { Text("当前剩余电量 (kWh)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = waterText,
                onValueChange = { waterText = it },
                label = { Text("剩余冷水 (吨，选填)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            errorText?.let { err ->
                Text(text = err, fontSize = 12.sp, color = t.danger)
            }
            PrimaryGradientButton(
                label = "保存读数",
                onClick = {
                    val e = electricText.trim().toDoubleOrNull()
                    if (room.isBlank() || e == null || e < 0.0) {
                        errorText = "请填写有效宿舍号与电量数值"
                    } else {
                        val w = waterText.trim().toDoubleOrNull()
                        onSave(room.trim(), e, w)
                    }
                },
            )
        }
    }
}
