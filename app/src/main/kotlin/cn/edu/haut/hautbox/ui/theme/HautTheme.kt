package cn.edu.haut.hautbox.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cn.edu.haut.hautbox.data.store.ThemeSetting
import cn.edu.haut.hautbox.data.store.VisualStyle

@Immutable
data class HautTokens(
    val isDark: Boolean,
    val style: VisualStyle,
    val blurTier: Int,
    val canvas: Color,
    val panel: Color,
    val panelStrong: Color,
    val well: Color,
    val border: Color,
    val borderStrong: Color,
    val highlight: Color,
    val primary: Color,
    val secondary: Color,
    val violet: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val auroraColors: List<Color>,
) {
    val isGlass: Boolean get() = style == VisualStyle.LIQUID_GLASS

    companion object {
        val CoursePalette: List<Color> = listOf(
            Color(0xFF2563EB), // HAUT Cobalt
            Color(0xFF0D9488), // Aurora Teal
            Color(0xFFEA580C), // Warm Coral
            Color(0xFF7C3AED), // Iris Violet
            Color(0xFFDB2777), // Berry Rose
            Color(0xFF059669), // Jade Emerald
            Color(0xFFD97706), // Amber Gold
            Color(0xFF0284C7), // Sky Cyan
        )

        fun courseColor(name: String): Color {
            val h = name.hashCode()
            val idx = ((h % CoursePalette.size) + CoursePalette.size) % CoursePalette.size
            return CoursePalette[idx]
        }

        fun light(style: VisualStyle, blurTier: Int) = HautTokens(
            isDark = false,
            style = style,
            blurTier = blurTier,
            canvas = if (style == VisualStyle.LIQUID_GLASS) Color(0xFFF1F5FD) else Color(0xFFF5F7FB),
            panel = if (style == VisualStyle.LIQUID_GLASS) Color(0xCCFFFFFF) else Color(0xFFFFFFFF),
            panelStrong = if (style == VisualStyle.LIQUID_GLASS) Color(0xEBFFFFFF) else Color(0xFFFFFFFF),
            well = Color(0xFFEAF0FA),
            border = if (style == VisualStyle.LIQUID_GLASS) Color(0x99FFFFFF) else Color(0x160F172A),
            borderStrong = Color(0x240F172A),
            highlight = Color(0xF2FFFFFF),
            primary = Color(0xFF1D4ED8),
            secondary = Color(0xFF0891B2),
            violet = Color(0xFF6D28D9),
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textPrimary = Color(0xFF0B1324),
            textSecondary = Color(0xFF475569),
            textTertiary = Color(0xFF64748B),
            auroraColors = listOf(
                Color(0xFF60A5FA),
                Color(0xFF2DD4BF),
                Color(0xFFA78BFA),
                Color(0xFFFB7185),
            ),
        )

        fun dark(style: VisualStyle, blurTier: Int) = HautTokens(
            isDark = true,
            style = style,
            blurTier = blurTier,
            canvas = Color(0xFF070B16),
            panel = if (style == VisualStyle.LIQUID_GLASS) Color(0xBD121C34) else Color(0xFF111A2E),
            panelStrong = if (style == VisualStyle.LIQUID_GLASS) Color(0xE0172340) else Color(0xFF16213A),
            well = Color(0xFF0E1629),
            border = if (style == VisualStyle.LIQUID_GLASS) Color(0x21FFFFFF) else Color(0x1CFFFFFF),
            borderStrong = Color(0x33FFFFFF),
            highlight = Color(0x38FFFFFF),
            primary = Color(0xFF60A5FA),
            secondary = Color(0xFF22D3EE),
            violet = Color(0xFFA78BFA),
            success = Color(0xFF34D399),
            warning = Color(0xFFFBBF24),
            danger = Color(0xFFF87171),
            textPrimary = Color(0xFFF4F7FF),
            textSecondary = Color(0xFFB4C0D9),
            textTertiary = Color(0xFF7D8AA8),
            auroraColors = listOf(
                Color(0xFF2563EB),
                Color(0xFF0D9488),
                Color(0xFF7C3AED),
                Color(0xFFDB2777),
            ),
        )
    }
}

val LocalHautTokens = staticCompositionLocalOf { HautTokens.dark(VisualStyle.LIQUID_GLASS, 1) }
val LocalFontFamilyOverride = staticCompositionLocalOf<FontFamily?> { null }

@Composable
fun HautBoxTheme(
    themeSetting: ThemeSetting = ThemeSetting.DARK,
    visualStyle: VisualStyle = VisualStyle.LIQUID_GLASS,
    blurTier: Int = 1,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeSetting) {
        ThemeSetting.SYSTEM -> isSystemInDarkTheme()
        ThemeSetting.LIGHT -> false
        ThemeSetting.DARK -> true
    }
    val baseTokens = if (isDark) HautTokens.dark(visualStyle, blurTier) else HautTokens.light(visualStyle, blurTier)
    val ctx = LocalContext.current
    val tokens = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        baseTokens.copy(
            primary = dyn.primary,
            secondary = dyn.secondary,
            violet = dyn.tertiary,
            auroraColors = listOf(dyn.primary, dyn.secondary, dyn.tertiary, baseTokens.auroraColors.last()),
        )
    } else {
        baseTokens
    }
    val fontFamily = LocalFontFamilyOverride.current ?: FontFamily.Default

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = tokens.primary,
            onPrimary = Color(0xFF06132E),
            secondary = tokens.secondary,
            tertiary = tokens.violet,
            background = tokens.canvas,
            onBackground = tokens.textPrimary,
            surface = tokens.panelStrong,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.well,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.borderStrong,
            error = tokens.danger,
        )
    } else {
        lightColorScheme(
            primary = tokens.primary,
            onPrimary = Color.White,
            secondary = tokens.secondary,
            tertiary = tokens.violet,
            background = tokens.canvas,
            onBackground = tokens.textPrimary,
            surface = tokens.panelStrong,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.well,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.borderStrong,
            error = tokens.danger,
        )
    }

    val typography = Typography(
        displaySmall = TextStyle(
            fontFamily = fontFamily,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = fontFamily,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.3).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Normal,
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
        ),
    )

    CompositionLocalProvider(LocalHautTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
