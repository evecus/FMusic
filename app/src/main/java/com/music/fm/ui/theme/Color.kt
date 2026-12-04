package com.music.fm.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Lumio（蓝田生玉）主题色板（美化版）：
 * 主色蓝 + 青绿点缀，页面浅蓝灰渐变底，卡片纯白带柔和阴影。
 */
val LumioPrimary = Color(0xFF3498DB)
val LumioPrimaryDark100 = Color(0xFF2379B5)
val LumioPrimaryLight900 = Color(0xFFE4F1FA)
val LumioPrimaryLight600 = Color(0xFFCAE4F6)
val LumioGreen = Color(0xFF5CBF9B)
val LumioTeal = Color(0xFF43C6AC)

/** 文本：主文本 #2B3440，次级 #8A94A0，占位 #B0B8C2 */
val LumioFont = Color(0xFF2B3440)
val LumioFontLabel = Color(0xFF8A94A0)
val LumioFontPlaceholder = Color(0xFFB0B8C2)

/** 背景：内容白，页面浅蓝灰，分割线 / 边框 */
val LumioContentBackground = Color(0xFFFFFFFF)
val LumioAppBackground = Color(0xFFF4F8FC)
val LumioBorder = Color(0xFFE3E9F0)
val LumioDivider = Color(0xFFEDF1F6)
val LumioKeyBackground = Color(0xFFF1F4F8)

/** 榜单 / 歌单方块兜底底色 */
val LumioBoardCard = Color(0xFFF5F3FF)

/** 排行榜前三名序号色 */
val RankGold = Color(0xFFF5A623)
val RankRed = Color(0xFFE5484D)
val RankBronze = Color(0xFFFB8C00)

/**
 * TV 遥控器焦点：主色描边 + 浅主色底 + 光晕（由 Compose for TV 的 Surface 绘制缩放 / 光晕 / 描边）。
 */
val FocusFill = Color(0xFFDDEEFB)
val FocusRing = LumioPrimary
val FocusGlow = Color(0x663498DB)
val FocusWhite = Color(0xFFFFFFFF)

/** 页面背景渐变（顶部略带蓝调） */
val LumioBackgroundBrush: Brush = Brush.verticalGradient(
    listOf(Color(0xFFE9F3FC), Color(0xFFF5F9FD), Color(0xFFF4F8FC)),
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
