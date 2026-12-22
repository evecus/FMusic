package com.music.fm.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Lumio（蓝田生玉）主题色板（美化版）：
 * 主色蓝 + 青绿点缀，页面浅蓝灰渐变底，卡片纯白带柔和阴影。
 */
val LumioPrimary = Color(0xFF3498DB)
val LumioPrimaryDark100 = Color(0xFF2379B5)
val LumioPrimaryLight900: Color get() = themed(0xFFE4F1FA, 0xFF233A4F)
val LumioPrimaryLight600: Color get() = themed(0xFFCAE4F6, 0xFF2E4C68)
val LumioGreen = Color(0xFF5CBF9B)
val LumioTeal = Color(0xFF43C6AC)

private fun themed(light: Long, dark: Long): Color = Color(if (ThemeState.dark) dark else light)

/** 主色调的文字 / 图标：深色模式下提亮，保证在深底上可读 */
val LumioAccentText: Color get() = themed(0xFF2379B5, 0xFF8CCBF5)

/** 以下颜色按浅色 / 深色主题取值。文本：主文本 #2B3440，次级 #8A94A0，占位 #B0B8C2 */
val LumioFont: Color get() = themed(0xFF2B3440, 0xFFE6E9EE)
val LumioFontLabel: Color get() = themed(0xFF8A94A0, 0xFF9AA3AE)
val LumioFontPlaceholder: Color get() = themed(0xFFB0B8C2, 0xFF6B7480)

/** 背景：内容白，页面浅蓝灰，分割线 / 边框 */
val LumioContentBackground: Color get() = themed(0xFFFFFFFF, 0xFF1E2126)
val LumioAppBackground: Color get() = themed(0xFFF4F8FC, 0xFF121417)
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
 * TV 遥控器焦点：主色描边 + 浅主色底 + 光晕（由 Compose for TV 的 Surface 绘制缩放 / 光晕 / 描边）。
 */
val FocusFill: Color get() = themed(0xFFDDEEFB, 0xFF2B4560)
val FocusRing = LumioPrimary
val FocusGlow = Color(0x663498DB)
val FocusWhite = Color(0xFFFFFFFF)

/** 页面背景渐变（顶部略带蓝调） */
val LumioBackgroundBrush: Brush
    get() = Brush.verticalGradient(
        if (ThemeState.dark) listOf(Color(0xFF181B20), Color(0xFF131519), Color(0xFF121417))
        else listOf(Color(0xFFE9F3FC), Color(0xFFF5F9FD), Color(0xFFF4F8FC)),
    )

/** 品牌渐变（抽屉头部 / 主按钮 / 播放按钮） */
val LumioBrandBrush: Brush = Brush.linearGradient(
    listOf(Color(0xFF56B4F5), Color(0xFF3498DB), Color(0xFF2D7FD0)),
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
