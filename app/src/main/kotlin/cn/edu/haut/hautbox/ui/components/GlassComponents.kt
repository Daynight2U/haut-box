package cn.edu.haut.hautbox.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.ui.icons.HautIcons
import cn.edu.haut.hautbox.ui.theme.LocalHautTokens

/**
 * 极光玻璃 / 清风极简双模背景画布。
 * 静态径向光团零帧率开销，保障中端机流畅滚动。
 */
@Composable
fun AuroraBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val t = LocalHautTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(t.canvas),
    ) {
        if (t.isGlass) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val alpha1 = if (t.isDark) 0.24f else 0.20f
                val alpha2 = if (t.isDark) 0.16f else 0.14f
                val alpha3 = if (t.isDark) 0.18f else 0.12f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(t.auroraColors[0].copy(alpha = alpha1), Color.Transparent),
                        center = Offset(w * 0.12f, h * 0.08f),
                        radius = w * 0.85f,
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.12f, h * 0.08f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(t.auroraColors[1].copy(alpha = alpha2), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.22f),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.92f, h * 0.22f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(t.auroraColors[2].copy(alpha = alpha3), Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.88f),
                        radius = w * 0.80f,
                    ),
                    radius = w * 0.80f,
                    center = Offset(w * 0.25f, h * 0.88f),
                )
            }
        }
        content()
    }
}

/**
 * 统一玻璃卡片容器：顶部光学高光细线 + 渐变半透明底色 + 细腻描边。
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Dp = 22.dp,
    padding: PaddingValues = PaddingValues(16.dp),
    strong: Boolean = false,
    accentTint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = LocalHautTokens.current
    val shape = RoundedCornerShape(radius)
    val baseFill = if (strong) t.panelStrong else t.panel
    val fillBrush = if (accentTint != null) {
        Brush.linearGradient(
            colors = listOf(
                accentTint.copy(alpha = if (t.isDark) 0.20f else 0.12f),
                baseFill,
            ),
        )
    } else if (t.isGlass) {
        Brush.linearGradient(
            colors = listOf(
                baseFill.copy(alpha = (baseFill.alpha * 1.06f).coerceAtMost(0.98f)),
                baseFill.copy(alpha = (baseFill.alpha * 0.90f).coerceAtLeast(0.45f)),
            ),
        )
    } else {
        Brush.linearGradient(listOf(baseFill, baseFill))
    }

    val borderColor = accentTint?.copy(alpha = if (t.isDark) 0.35f else 0.28f) ?: t.border

    Box(
        modifier = modifier
            .shadow(
                elevation = if (t.isDark) 0.dp else 10.dp,
                shape = shape,
                ambientColor = Color(0x180F172A),
                spotColor = Color(0x140F172A),
                clip = false,
            )
            .clip(shape)
            .background(fillBrush)
            .border(width = 0.85.dp, color = borderColor, shape = shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            ),
    ) {
        // 顶部镜面高光细线（Liquid Glass 质感核心）
        if (t.isGlass) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = radius * 0.7f)
                    .height(0.85.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                t.highlight,
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier.padding(padding),
            content = content,
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    tint: Color? = null,
) {
    val t = LocalHautTokens.current
    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = t.panelStrong,
        border = BorderStroke(0.8.dp, t.border),
        shadowElevation = if (t.isDark) 0.dp else 4.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint ?: t.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun GlassPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArrow: Boolean = true,
    accent: Boolean = false,
) {
    val t = LocalHautTokens.current
    val bg = if (accent) t.primary.copy(alpha = if (t.isDark) 0.22f else 0.12f) else t.panelStrong
    val border = if (accent) t.primary.copy(alpha = 0.42f) else t.border
    val fg = if (accent) t.primary else t.textPrimary

    Surface(
        onClick = onClick,
        modifier = modifier.height(34.dp),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(0.85.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showArrow) {
                Icon(
                    imageVector = HautIcons.ChevronDown,
                    contentDescription = null,
                    tint = if (accent) t.primary else t.textTertiary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
fun PrimaryGradientButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 50.dp,
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .shadow(
                elevation = if (enabled) 12.dp else 0.dp,
                shape = shape,
                ambientColor = Color(0x402563EB),
                spotColor = Color(0x552563EB),
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (enabled) {
                        listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8))
                    } else {
                        listOf(Color(0xFF64748B), Color(0xFF475569))
                    },
                ),
            )
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            androidx.compose.material3.CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = label,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
        }
    }
}

@Composable
fun SectionEyebrow(
    text: String,
    modifier: Modifier = Modifier,
) {
    val t = LocalHautTokens.current
    Text(
        text = text,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        color = t.textTertiary,
        modifier = modifier.padding(start = 6.dp, top = 6.dp, bottom = 8.dp),
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val t = LocalHautTokens.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        radius = 24.dp,
        padding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(t.primary.copy(alpha = if (t.isDark) 0.18f else 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = t.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = t.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = t.textSecondary,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                GlassPillButton(
                    label = actionLabel,
                    onClick = onAction,
                    showArrow = false,
                    accent = true,
                )
            }
        }
    }
}

data class NavTabItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * 悬浮玻璃胶囊导航条（四项精简架构：课表 · 考试 · 成绩 · 更多）。
 */
@Composable
fun FloatingGlassNavBar(
    selectedIndex: Int,
    items: List<NavTabItem>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalHautTokens.current
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        t.canvas.copy(alpha = 0.72f),
                        t.canvas.copy(alpha = 0.96f),
                    ),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (t.isDark) 18.dp else 16.dp,
                    shape = shape,
                    ambientColor = Color(0x280F172A),
                    spotColor = Color(0x320F172A),
                )
                .clip(shape)
                .background(t.panelStrong.copy(alpha = if (t.isDark) 0.95f else 0.97f))
                .border(0.9.dp, t.borderStrong, shape)
                .padding(5.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                val itemWidth = maxWidth / items.size
                val indicatorOffset by animateDpAsState(
                    targetValue = itemWidth * selectedIndex,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                    label = "navPill",
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(itemWidth)
                        .height(54.dp)
                        .padding(2.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            t.primary.copy(alpha = if (t.isDark) 0.22f else 0.12f),
                        )
                        .border(
                            0.7.dp,
                            t.primary.copy(alpha = if (t.isDark) 0.38f else 0.26f),
                            RoundedCornerShape(24.dp),
                        ),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEachIndexed { idx, item ->
                        val selected = idx == selectedIndex
                        val color by animateColorAsState(
                            targetValue = if (selected) t.primary else t.textTertiary,
                            label = "navColor",
                        )
                        val interaction = remember { MutableInteractionSource() }
                        val haptic = LocalHapticFeedback.current
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(idx)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = color,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = color,
                            )
                        }
                    }
                }
            }
        }
    }
}

data class PickerOption<T>(
    val label: String,
    val value: T,
    val hint: String? = null,
    val selected: Boolean = false,
    val dividerAfter: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> GlassPickerSheet(
    title: String,
    options: List<PickerOption<T>>,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalHautTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (t.isDark) Color(0xFF10192E) else Color(0xFFFDFEFF),
        contentColor = t.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = t.textPrimary,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(options) { opt ->
                    val rowBg = if (opt.selected) {
                        t.primary.copy(alpha = if (t.isDark) 0.18f else 0.10f)
                    } else Color.Transparent

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(rowBg)
                            .clickable { onSelect(opt.value) }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = opt.label,
                            fontSize = 14.5.sp,
                            fontWeight = if (opt.selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (opt.selected) t.primary else t.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (opt.hint != null) {
                            Text(
                                text = opt.hint,
                                fontSize = 12.sp,
                                color = if (opt.selected) t.primary else t.textTertiary,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                        if (opt.selected) {
                            Icon(
                                imageVector = HautIcons.Check,
                                contentDescription = null,
                                tint = t.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    if (opt.dividerAfter) {
                        HorizontalDivider(
                            color = t.border,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PageTopPadding(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        content = content,
    )
}

@Composable
fun SegmentedTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalHautTokens.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.well)
            .border(0.75.dp, t.border, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) t.panelStrong else Color.Transparent)
                    .then(
                        if (selected) Modifier.border(0.6.dp, t.borderStrong, RoundedCornerShape(12.dp))
                        else Modifier,
                    )
                    .clickable {
                        if (!selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(idx)
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) t.primary else t.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun BentoTileCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val t = LocalHautTokens.current
    val haptic = LocalHapticFeedback.current
    GlassCard(
        modifier = modifier,
        radius = 20.dp,
        padding = PaddingValues(14.dp),
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = if (t.isDark) 0.20f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 12.sp,
            color = t.textTertiary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            color = t.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = t.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
