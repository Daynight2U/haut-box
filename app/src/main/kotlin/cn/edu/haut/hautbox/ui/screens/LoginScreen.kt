package cn.edu.haut.hautbox.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.ui.components.AuroraBackdrop
import cn.edu.haut.hautbox.ui.components.GlassCard
import cn.edu.haut.hautbox.ui.components.PrimaryGradientButton
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.icons.HautLogoMark
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens

@Composable
fun LoginScreen(
    loading: Boolean,
    error: String?,
    onLogin: (username: String, password: String) -> Unit,
    onDemoMode: () -> Unit,
) {
    val t = LocalHautTokens.current
    val focus = LocalFocusManager.current
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var obscure by remember { mutableStateOf(true) }
    var localHint by remember { mutableStateOf<String?>(null) }

    fun submit() {
        focus.clearFocus()
        val u = username.trim()
        if (u.isEmpty() || password.isEmpty()) {
            localHint = "请填写学号和教务系统密码"
            return
        }
        localHint = null
        onLogin(u, password)
    }

    val shownError = localHint ?: error

    AuroraBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            HautLogoMark(size = 86.dp)
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "HAUT BOX",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = t.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "河南工业大学 · 课表 · 考试 · 成绩 · 校园网",
                fontSize = 12.5.sp,
                letterSpacing = 0.5.sp,
                color = t.textTertiary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(28.dp))

            GlassCard(
                radius = 28.dp,
                padding = PaddingValues(20.dp),
                strong = true,
            ) {
                GlassInputField(
                    value = username,
                    onValueChange = { username = it; localHint = null },
                    placeholder = "学号",
                    leadingIcon = HautIcons.User,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassInputField(
                    value = password,
                    onValueChange = { password = it; localHint = null },
                    placeholder = "教务系统密码",
                    leadingIcon = HautIcons.Lock,
                    obscure = obscure,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    trailing = {
                        Icon(
                            imageVector = if (obscure) HautIcons.EyeOff else HautIcons.Eye,
                            contentDescription = "切换密码可见",
                            tint = t.textTertiary,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { obscure = !obscure },
                        )
                    },
                )

                if (shownError != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.danger.copy(alpha = if (t.isDark) 0.16f else 0.10f))
                            .border(0.7.dp, t.danger.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = shownError,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = t.danger,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                PrimaryGradientButton(
                    label = "登录教务系统",
                    loading = loading,
                    onClick = ::submit,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                onClick = onDemoMode,
                shape = CircleShape,
                color = t.panelStrong,
                border = BorderStroke(0.8.dp, t.border),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = HautIcons.Sparkles,
                        contentDescription = null,
                        tint = t.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "载入演示数据体验界面",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = t.textSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "首次登录初始密码一般为 HGD + 身份证后 6 位。\n账号密码仅在本机直连学校教务，不经任何第三方服务器。",
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
                color = t.textTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector? = null,
    obscure: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    val t = LocalHautTokens.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(if (t.isDark) t.well else t.well.copy(alpha = 0.72f))
            .border(0.8.dp, t.borderStrong.copy(alpha = 0.55f), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = t.textTertiary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 14.5.sp,
                    color = t.textTertiary,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    color = t.textPrimary,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(t.primary),
                visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}
