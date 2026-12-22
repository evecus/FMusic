package com.music.fm.ui.theme

/**
 * TV 焦点框颜色。[ring] 为描边色（ARGB），焦点底色按它自动调淡；
 * [FOLLOW] 表示跟随主题色（[ring] 为 null）。
 */
enum class FocusColor(val key: String, val label: String, val ring: Long?) {
    FOLLOW("follow", "跟随主题色", null),
    GOLD("gold", "金黄", 0xFFF0A800),
    LIME("lime", "青柠", 0xFF76B900),
    AQUA("aqua", "湖青", 0xFF00B3C7),
    MAGENTA("magenta", "洋红", 0xFFD633C9),
    INDIGO("indigo", "靛蓝", 0xFF5457E8);

    companion object {
        fun fromKey(key: String?): FocusColor = entries.firstOrNull { it.key == key } ?: FOLLOW
    }
}
