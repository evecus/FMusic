package com.music.fm.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/**
 * Lumio（蓝田生玉）主题色板（美化版）：
 * 可选主题色（默认蓝，见 [AccentColor]）+ 青绿点缀，页面浅色渐变底，卡片纯白带柔和阴影。
 */
private val accent: AccentColor get() = ThemeState.accent

val LumioPrimary: Color get() = Color(accent.primary)
val LumioPrimaryDark100: Color get() = Color(accent.primaryDark)
val LumioPrimaryLight900: Color get() = themed(accent.containerLight, accent.containerDark)
val LumioPrimaryLight600: Color get() = themed(accent.containerStrongLight, accent.containerStrongDark)
val LumioGreen = Color(0xFF5CBF9B)
val LumioTeal = Color(0xFF43C6AC)

private fun themed(light: Long, dark: Long): Color = Color(if (ThemeState.dark) dark else light)

/** 主色调的文字 / 图标：深色模式下提亮，保证在深底上可读 */
val LumioAccentText: Color get() = themed(accent.textLight, accent.textDark)

/** 以下颜色按浅色 / 深色主题取值。文本：主文本 #2B3440，次级 #8A94A0，占位 #B0B8C2 */
val LumioFont: Color get() = themed(0xFF2B3440, 0xFFE6E9EE)
val LumioFontLabel: Color get() = themed(0xFF8A94A0, 0xFF9AA3AE)
val LumioFontPlaceholder: Color get() = themed(0xFFB0B8C2, 0xFF6B7480)

/** 背景：内容白，页面带一点主题色的浅灰，分割线 / 边框 */
val LumioContentBackground: Color get() = themed(0xFFFFFFFF, 0xFF1E2126)
val LumioAppBackground: Color get() = themed(accent.pageLight, 0xFF121417)
val LumioBorder: Color get() = themed(0xFFE3E9F0, 0xFF353A43)
val LumioDivider: Color get() = themed(0xFFEDF1F6, 0xFF2A2E35)
val LumioKeyBackground: Color get() = themed(0xFFF1F4F8, 0xFF282C33)

/** 榜单 / 歌单方块兜底底色 */
val LumioBoardCard: Color get() = themed(0xFFF5F3FF, 0xFF24232C)

/** 排行榜前三名序号色 */
val RankGold = Color(0xFFF5A623)
val RankRed = Color(0xFFE5484D)
val RankBronze = Color(0xFFFB8C00)

/**
 * TV 遥控器焦点：描边 + 同色浅底 + 光晕（由 Compose for TV 的 Surface 绘制缩放 / 光晕 / 描边）。
 * 颜色默认跟随主题色，可在设置里单独指定（见 [FocusColor]）。
 */
val FocusFill: Color
    get() = if (ThemeState.focusColor.ring == null) {
        themed(accent.focusLight, accent.focusDark)
    } else {
        // 叠在内容底色上得到不透明的浅色底
        FocusRing.copy(alpha = if (ThemeState.dark) 0.3f else 0.18f).compositeOver(LumioContentBackground)
    }
val FocusRing: Color get() = ThemeState.focusColor.ring?.let { Color(it) } ?: LumioPrimary
val FocusGlow: Color get() = FocusRing.copy(alpha = 0.4f)
val FocusWhite = Color(0xFFFFFFFF)

/** 页面背景渐变（顶部略带主题色调） */
val LumioBackgroundBrush: Brush
    get() = Brush.verticalGradient(
        if (ThemeState.dark) listOf(Color(0xFF181B20), Color(0xFF131519), Color(0xFF121417))
        else listOf(Color(accent.pageTop), Color(accent.pageMid), Color(accent.pageLight)),
    )

/** 品牌渐变（抽屉头部 / 主按钮 / 播放按钮） */
val LumioBrandBrush: Brush
    get() = Brush.linearGradient(
        listOf(Color(accent.brandStart), Color(accent.primary), Color(accent.brandEnd)),
    )

/** 榜单 / 歌单方块渐变色板：按名称哈希取色，让每张卡片都有自己的色彩 */
val CardGradients: List<List<Color>> = listOf(
    listOf(Color(0xFF6DB8F7), Color(0xFF3A7FD5)),
    listOf(Color(0xFF8E9EFB), Color(0xFF5B6BD6)),
    listOf(Color(0xFF52D1C0), Color(0xFF2A9D8F)),
    listOf(Color(0xFF7BD389), Color(0xFF3FA66B)),
    listOf(Color(0xFFFFB47A), Color(0xFFF07C3C)),
    listOf(Color(0xFFFF8FA3), Color(0xFFE5557A)),
    listOf(Color(0xFFB794F4), Color(0xFF8157D6)),
    listOf(Color(0xFF8FA5BA), Color(0xFF55697F)),
)

fun cardGradient(key: String): Brush {
    val colors = CardGradients[(key.hashCode() and 0x7fffffff) % CardGradients.size]
    return Brush.linearGradient(colors)
}
