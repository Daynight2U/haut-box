package cn.edu.haut.hautbox.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.store.AppUiState
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.GlassIconButton
import cn.edu.haut.hautbox.ui.components.PageTopPadding
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens
import cn.edu.haut.hautbox.wifi.PortalProbe
import cn.edu.haut.hautbox.wifi.SrunAuth
import cn.edu.haut.hautbox.wifi.WifiGuardState
import kotlinx.coroutines.launch

@Composable
fun WifiScreen(
    state: AppUiState,
    wifiGuard: WifiGuardState,
    batteryOptimized: Boolean,
    portalUrl: String,
    onBack: () -> Unit,
    onSaveConfig: (ssid: String, user: String, pass: String, host: String, port: String, acId: String, autoDiscover: Boolean) -> Unit,
    onToggleAutoAuth: (Boolean) -> Pair<Boolean, String?>,
    onDetectGateway: suspend () -> PortalProbe.Gateway?,
    onAuthNow: suspend () -> SrunAuth.Result,
    onRequestIgnoreBattery: () -> Unit,
) {
    val t = LocalHautTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var ssid by remember(state.wifiSsid) { mutableStateOf(state.wifiSsid) }
    var user by remember(state.wifiUser) { mutableStateOf(state.wifiUser) }
    var pass by remember(state.wifiPass) { mutableStateOf(state.wifiPass) }
    var host by remember(state.wifiHost) { mutableStateOf(state.wifiHost) }
    var port by remember(state.wifiPort) { mutableStateOf(state.wifiPort) }
    var acId by remember(state.wifiAcId) { mutableStateOf(state.wifiAcId) }
    var autoDiscover by remember(state.wifiAutoDiscover) { mutableStateOf(state.wifiAutoDiscover) }

    var busy by remember { mutableStateOf(false) }
    var detecting by remember { mutableStateOf(false) }
    var resultBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    fun saveAll() {
        onSaveConfig(ssid, user, pass, host, port, acId, autoDiscover)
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
                size = 36.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = "深澜 srun · 连上校园 WiFi 自动登录", fontSize = 11.5.sp, color = t.textTertiary)
                Text(
                    text = "校园网自动认证",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = t.textPrimary,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 守护状态卡
            GlassCard(
                radius = 22.dp,
                padding = PaddingValues(16.dp),
                accentTint = if (wifiGuard.running) t.success else null,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (wifiGuard.running) t.success else t.textTertiary),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (wifiGuard.running) "守护进程运行中" else "守护进程未启动",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = t.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = wifiGuard.lastStatus,
                            fontSize = 12.sp,
                            color = t.textTertiary,
                        )
                    }
                    Switch(
                        checked = state.wifiAutoAuth,
                        onCheckedChange = { on ->
                            saveAll()
                            val (_, msg) = onToggleAutoAuth(on)
                            if (msg != null) resultBanner = false to msg
                        },
                    )
                }
            }

            // 账号与网关配置卡
            GlassCard(radius = 24.dp, padding = PaddingValues(16.dp), strong = true) {
                Text(text = "WiFi 名称（可选）", fontSize = 11.5.sp, color = t.textTertiary)
                Spacer(modifier = Modifier.height(5.dp))
                GlassInputField(value = ssid, onValueChange = { ssid = it }, placeholder = "例如 STU_HAUT")
                Spacer(modifier = Modifier.height(10.dp))

                Text(text = "校园网账号", fontSize = 11.5.sp, color = t.textTertiary)
                Spacer(modifier = Modifier.height(5.dp))
                GlassInputField(
                    value = user,
                    onValueChange = { user = it },
                    placeholder = "学号",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text(text = "校园网密码", fontSize = 11.5.sp, color = t.textTertiary)
                Spacer(modifier = Modifier.height(5.dp))
                GlassInputField(
                    value = pass,
                    onValueChange = { pass = it },
                    placeholder = "认证密码（本机加密存储）",
                    obscure = true,
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "自动识别认证网关", fontSize = 14.sp, color = t.textPrimary)
                        Text(text = "不同校区与楼栋网关不同，建议保持开启", fontSize = 11.sp, color = t.textTertiary)
                    }
                    Switch(
                        checked = autoDiscover,
                        onCheckedChange = { v ->
                            autoDiscover = v
                            onSaveConfig(ssid, user, pass, host, port, acId, v)
                        },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (autoDiscover) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.well)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = HautIcons.Radar,
                            contentDescription = null,
                            tint = t.textTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (detecting) "正在探测网关…" else "当前网关 $host:$port (ac_id=$acId)",
                            fontSize = 12.sp,
                            color = t.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = !detecting,
                            onClick = {
                                scope.launch {
                                    detecting = true
                                    val gw = onDetectGateway()
                                    detecting = false
                                    if (gw != null) {
                                        host = gw.host
                                        port = gw.port
                                        gw.acId?.let { acId = it }
                                        resultBanner = true to "已识别网关 ${gw.host}:${gw.port}"
                                    } else {
                                        resultBanner = false to "未检测到重定向网关，请确认已连上校园 WiFi"
                                    }
                                }
                            },
                        ) {
                            Text(text = "识别", fontSize = 12.5.sp)
                        }
                    }
                } else {
                    GlassInputField(value = host, onValueChange = { host = it }, placeholder = "网关 IP (如 172.16.154.130)")
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            GlassInputField(value = port, onValueChange = { port = it }, placeholder = "端口 69")
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            GlassInputField(value = acId, onValueChange = { acId = it }, placeholder = "ac_id 1")
                        }
                    }
                }
            }

            PrimaryGradientButton(
                label = "立即认证一次",
                loading = busy,
                onClick = {
                    if (user.isBlank() || pass.isEmpty()) {
                        resultBanner = false to "请先填写校园网账号和密码"
                        return@PrimaryGradientButton
                    }
                    saveAll()
                    scope.launch {
                        busy = true
                        val r = onAuthNow()
                        busy = false
                        resultBanner = r.ok to r.message
                    }
                },
            )

            resultBanner?.let { (ok, msg) ->
                val col = if (ok) t.success else t.danger
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(col.copy(alpha = if (t.isDark) 0.16f else 0.10f))
                        .border(0.7.dp, col.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(13.dp),
                ) {
                    Text(text = msg, fontSize = 12.5.sp, color = t.textPrimary)
                }
            }

            if (batteryOptimized) {
                GlassCard(radius = 18.dp, padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "系统省电策略可能会冻结后台 WiFi 监听，建议允许应用后台运行。",
                            fontSize = 12.sp,
                            color = t.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRequestIgnoreBattery) {
                            Text(text = "去设置", fontSize = 12.5.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl)))
                    }
                }) {
                    Icon(
                        imageVector = HautIcons.ExternalLink,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "用浏览器打开认证页", fontSize = 12.5.sp)
                }
            }

            Text(
                text = "后台守护采用事件驱动前台服务：仅在系统检测到「已连校园 WiFi 但尚未联网」时发起一次 srun 请求，平时零轮询省电。",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = t.textTertiary,
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
