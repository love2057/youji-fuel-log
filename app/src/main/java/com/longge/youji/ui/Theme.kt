package com.longge.youji.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 清新薄荷绿 + 毛玻璃。
 *
 * 三层结构：
 * 1. 背景：极浅薄荷底 + 三团柔光（radial gradient 天然柔和，不需要真模糊）
 * 2. 卡片：半透明白 + 一道更亮的细边，压住背景光斑形成玻璃质感
 * 3. 图表：六色系，绿为骨、青黄橙为辅，图表不再靠明度硬撑
 */
@Immutable
data class YoujiExtra(
    /** 焦点卡（最新能耗大盘）渐变两端 */
    val heroTop: Color,
    val heroBottom: Color,
    val onHero: Color,
    val heroMuted: Color,
    /** 图表主线条色 */
    val chartLine: Color,
    /** 图表网格线 */
    val chartGrid: Color,
    /** 彩色系列，图表与图例共用 */
    val series: List<Color>,
    /** 正向（省了钱） */
    val positive: Color,
    /** 负向（超支） */
    val negative: Color,
    /** 玻璃卡片填充 */
    val glassFill: Color,
    /** 玻璃卡片描边（比填充亮一档，模拟反光） */
    val glassBorder: Color,
    /** 更薄的一层玻璃，用于卡内小色块 */
    val glassThin: Color,
    /** 背景柔光，三团，按序绘制 */
    val glow: List<Color>,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF14553C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC4DFD2),
    onPrimaryContainer = Color(0xFF062E1E),
    secondary = Color(0xFF1C6E7E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC5E0E6),
    onSecondaryContainer = Color(0xFF0A333B),
    tertiary = Color(0xFF648173),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDEEBE3),
    onTertiaryContainer = Color(0xFF22362B),
    background = Color(0xFFEAF4EE),
    onBackground = Color(0xFF10201A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10201A),
    surfaceVariant = Color(0xFFDFEBE4),
    onSurfaceVariant = Color(0xFF54685F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F9F4),
    surfaceContainer = Color(0xFFE9F3ED),
    surfaceContainerHigh = Color(0xFFDFEBE4),
    surfaceContainerHighest = Color(0xFFD5E3DB),
    outline = Color(0xFF81998C),
    outlineVariant = Color(0xFFC8DBD0),
    error = Color(0xFFC0392B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFADBD8),
    onErrorContainer = Color(0xFF4A0E08),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5FD79E),
    onPrimary = Color(0xFF05231A),
    primaryContainer = Color(0xFF1B4D38),
    onPrimaryContainer = Color(0xFFC7F2DD),
    secondary = Color(0xFF63D0E5),
    onSecondary = Color(0xFF03242B),
    secondaryContainer = Color(0xFF16444E),
    onSecondaryContainer = Color(0xFFC3EDF5),
    tertiary = Color(0xFF9DBDAC),
    onTertiary = Color(0xFF10241C),
    tertiaryContainer = Color(0xFF25382E),
    onTertiaryContainer = Color(0xFFD6EADF),
    background = Color(0xFF0A1310),
    onBackground = Color(0xFFE4F1EA),
    surface = Color(0xFF101C17),
    onSurface = Color(0xFFE4F1EA),
    surfaceVariant = Color(0xFF1D2C25),
    onSurfaceVariant = Color(0xFF93AFA1),
    surfaceContainerLowest = Color(0xFF07100C),
    surfaceContainerLow = Color(0xFF0D1813),
    surfaceContainer = Color(0xFF14211B),
    surfaceContainerHigh = Color(0xFF1D2C25),
    surfaceContainerHighest = Color(0xFF27392F),
    outline = Color(0xFF6F8A7C),
    outlineVariant = Color(0xFF27392F),
    error = Color(0xFFFF9B90),
    onError = Color(0xFF4A0E08),
    errorContainer = Color(0xFF8C2B1F),
    onErrorContainer = Color(0xFFFFDAD5),
)

private val LightExtra = YoujiExtra(
    heroTop = Color(0xFF1C6B49),
    heroBottom = Color(0xFF083322),
    onHero = Color(0xFFFFFFFF),
    heroMuted = Color(0xE6DFFAEE),
    chartLine = Color(0xFF14553C),
    chartGrid = Color(0xFFD2E3D9),
    series = listOf(
        Color(0xFF2E9A6A),
        Color(0xFF3597AC),
        Color(0xFFCE9A26),
        Color(0xFFCC6C3B),
        Color(0xFF7769BC),
        Color(0xFF5483C8),
    ),
    positive = Color(0xFF14553C),
    negative = Color(0xFFCE6438),
    glassFill = Color(0x9EFFFFFF),
    glassBorder = Color(0xF2FFFFFF),
    glassThin = Color(0x5CFFFFFF),
    glow = listOf(
        Color(0xFF3FBF86),
        Color(0xFF46AEC7),
        Color(0xFFF2BC5A),
    ),
)

private val DarkExtra = YoujiExtra(
    heroTop = Color(0xFF2FA878),
    heroBottom = Color(0xFF166345),
    onHero = Color(0xFFFFFFFF),
    heroMuted = Color(0xD9D6F5E6),
    chartLine = Color(0xFF5FD79E),
    chartGrid = Color(0xFF23342C),
    series = listOf(
        Color(0xFF5FD79E),
        Color(0xFF63D0E5),
        Color(0xFFFFCF5C),
        Color(0xFFFF9E6B),
        Color(0xFFB4A6F2),
        Color(0xFF88BAFF),
    ),
    positive = Color(0xFF5FD79E),
    negative = Color(0xFFFFA27A),
    glassFill = Color(0x14FFFFFF),
    glassBorder = Color(0x24FFFFFF),
    glassThin = Color(0x0DFFFFFF),
    glow = listOf(
        Color(0xFF1B6B4E),
        Color(0xFF154F5C),
        Color(0xFF4A3C16),
    ),
)

val LocalYouji = staticCompositionLocalOf { LightExtra }

/**
 * 整体字号比 Material 默认大一号：这个 App 的用户常在车里、加油站单手操作，
 * 字小了点不准。所有版式都按这套字阶排，改这里就能整体调。
 */
private val YoujiTypography = Typography(
    headlineSmall = TextStyle(fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 16.5.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 15.5.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
)

@Composable
fun YoujiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalYouji provides if (darkTheme) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = YoujiTypography,
            content = content,
        )
    }
}

/** 取当前主题的扩展色板 */
val youji: YoujiExtra
    @Composable get() = LocalYouji.current
