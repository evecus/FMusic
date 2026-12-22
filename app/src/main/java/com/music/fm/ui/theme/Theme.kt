package com.music.fm.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.lightColorScheme as tvLightColorScheme

/** Lumio 蓝田生玉配色；颜色值随 [ThemeState] 切换浅色 / 深灰 */
private fun appColorScheme() = (if (ThemeState.dark) darkColorScheme() else lightColorScheme()).copy(
    primary = LumioPrimary,
    onPrimary = Color.White,
    primaryContainer = LumioPrimaryLight900,
    onPrimaryContainer = LumioAccentText,

    secondary = LumioGreen,
    onSecondary = Color.White,
    secondaryContainer = LumioPrimaryLight900,
    onSecondaryContainer = LumioAccentText,

    tertiary = LumioTeal,

    background = LumioAppBackground,
    onBackground = LumioFont,
    surface = LumioAppBackground,
    onSurface = LumioFont,
    surfaceVariant = LumioKeyBackground,
    onSurfaceVariant = LumioFontLabel,

    surfaceContainerLowest = LumioContentBackground,
    surfaceContainerLow = LumioContentBackground,
    surfaceContainer = LumioContentBackground,
    surfaceContainerHigh = LumioKeyBackground,
    surfaceContainerHighest = LumioBorder,

    outline = LumioBorder,
    outlineVariant = LumioDivider,
)

/** 字体层级：略加粗标题、放宽行距，列表 / 卡片文字更易读 */
private val FMusicTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

/** 圆角更大更柔和 */
private val FMusicShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FMusicTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = appColorScheme(),
        typography = FMusicTypography,
        shapes = FMusicShapes,
    ) {
        // Compose for TV 主题：TV 端 Surface / 卡片等 tv-material 组件读取它；其它端同样提供，保证组件可预览
        TvMaterialTheme(
            colorScheme = (if (ThemeState.dark) tvDarkColorScheme() else tvLightColorScheme()).copy(
                primary = LumioPrimary,
                onPrimary = Color.White,
                primaryContainer = LumioPrimaryLight900,
                onPrimaryContainer = LumioAccentText,
                secondary = LumioGreen,
                onSecondary = Color.White,
                background = LumioAppBackground,
                onBackground = LumioFont,
                surface = LumioContentBackground,
                onSurface = LumioFont,
                surfaceVariant = LumioKeyBackground,
                onSurfaceVariant = LumioFontLabel,
            ),
        ) {
            // 未指定颜色的文字 / 图标跟随主题（默认值是黑色）
            CompositionLocalProvider(LocalContentColor provides LumioFont, content = content)
        }
    }
}
