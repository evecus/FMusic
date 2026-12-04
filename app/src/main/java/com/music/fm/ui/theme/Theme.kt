package com.music.fm.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.lightColorScheme as tvLightColorScheme

/** 应用只提供浅色主题（Lumio 蓝田生玉配色）。 */
private val LightColorScheme = lightColorScheme(
    primary = LumioPrimary,
    onPrimary = Color.White,
    primaryContainer = LumioPrimaryLight900,
    onPrimaryContainer = LumioPrimaryDark100,

    secondary = LumioGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEFFB),
    onSecondaryContainer = LumioPrimaryDark100,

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
    surfaceContainerHighest = Color(0xFFE9EDF2),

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
        colorScheme = LightColorScheme,
        typography = FMusicTypography,
        shapes = FMusicShapes,
    ) {
        // Compose for TV 主题：TV 端 Surface / 卡片等 tv-material 组件读取它；其它端同样提供，保证组件可预览
        TvMaterialTheme(
            colorScheme = tvLightColorScheme(
                primary = LumioPrimary,
                onPrimary = Color.White,
                primaryContainer = LumioPrimaryLight900,
                onPrimaryContainer = LumioPrimaryDark100,
                secondary = LumioGreen,
                onSecondary = Color.White,
                background = LumioAppBackground,
                onBackground = LumioFont,
                surface = LumioContentBackground,
                onSurface = LumioFont,
                surfaceVariant = LumioKeyBackground,
                onSurfaceVariant = LumioFontLabel,
            ),
            content = content,
        )
    }
}
