package com.music.fm.ui.theme

/**
 * 内置主题色。每套包含主色及其派生色（ARGB），浅色 / 深色模式分别取值；
 * 界面不直接使用这里的值，而是通过 Color.kt 里的同名颜色读取当前主题色。
 */
enum class AccentColor(
    val key: String,
    val label: String,
    val primary: Long,
    /** 按下 / 聚焦时的加深主色 */
    val primaryDark: Long,
    /** 品牌渐变两端（中间为主色） */
    val brandStart: Long,
    val brandEnd: Long,
    val containerLight: Long,
    val containerDark: Long,
    val containerStrongLight: Long,
    val containerStrongDark: Long,
    val textLight: Long,
    val textDark: Long,
    val focusLight: Long,
    val focusDark: Long,
    /** 浅色模式页面底色与背景渐变的顶部 / 中部 */
    val pageLight: Long,
    val pageTop: Long,
    val pageMid: Long,
) {
    BLUE(
        "blue", "天蓝", 0xFF3498DB, 0xFF2379B5, 0xFF56B4F5, 0xFF2D7FD0,
        0xFFE4F1FA, 0xFF233A4F, 0xFFCAE4F6, 0xFF2E4C68, 0xFF2379B5, 0xFF8CCBF5,
        0xFFDDEEFB, 0xFF2B4560, 0xFFF4F8FC, 0xFFE9F3FC, 0xFFF5F9FD,
    ),
    GREEN(
        "green", "翡翠绿", 0xFF1FA373, 0xFF167D58, 0xFF3CC795, 0xFF158A63,
        0xFFE2F5EC, 0xFF1F4236, 0xFFC4EBDA, 0xFF2A5748, 0xFF137A55, 0xFF7FDDB6,
        0xFFDAF2E7, 0xFF274F41, 0xFFF4FAF7, 0xFFE7F6EF, 0xFFF4FAF7,
    ),
    PURPLE(
        "purple", "葡萄紫", 0xFF8B5CF6, 0xFF6D3FD6, 0xFFA983FA, 0xFF7445E0,
        0xFFF0EAFE, 0xFF342B52, 0xFFE0D4FD, 0xFF45376C, 0xFF6D3FD6, 0xFFC4ADFC,
        0xFFEDE5FE, 0xFF403264, 0xFFF8F6FD, 0xFFF0EBFD, 0xFFF8F6FE,
    ),
    PINK(
        "pink", "樱花粉", 0xFFE5598C, 0xFFC23A6D, 0xFFF580AB, 0xFFD1447A,
        0xFFFCE8F0, 0xFF4A2937, 0xFFF9D0DF, 0xFF633447, 0xFFBC3367, 0xFFF7A6C4,
        0xFFFBE2EC, 0xFF5A3042, 0xFFFDF6F8, 0xFFFCEBF2, 0xFFFDF6F9,
    ),
    ORANGE(
        "orange", "活力橙", 0xFFE27008, 0xFFB95A05, 0xFFFF9D47, 0xFFD96A0F,
        0xFFFDEEDF, 0xFF493322, 0xFFFBDCBD, 0xFF63442A, 0xFFAD5508, 0xFFFFBD80,
        0xFFFDE9D6, 0xFF593D26, 0xFFFDF8F3, 0xFFFDF0E4, 0xFFFDF8F4,
    ),
    RED(
        "red", "珊瑚红", 0xFFE0474C, 0xFFB93237, 0xFFF26D70, 0xFFC9363C,
        0xFFFCE8E8, 0xFF4A292B, 0xFFF8D0D1, 0xFF643436, 0xFFB72F35, 0xFFF7A1A4,
        0xFFFBE2E3, 0xFF5A3033, 0xFFFDF6F6, 0xFFFCECEC, 0xFFFDF7F7,
    );

    companion object {
        fun fromKey(key: String?): AccentColor = entries.firstOrNull { it.key == key } ?: BLUE
    }
}
