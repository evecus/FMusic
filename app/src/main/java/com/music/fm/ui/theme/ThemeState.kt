package com.music.fm.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 当前主题模式、主题色与 TV 焦点框颜色。用 SharedPreferences 保存，启动时可在首帧之前同步读出，避免深色模式下先闪一下浅色。
 * [dark] / [accent] / [focusColor] 是 Compose 状态：读取它的颜色（见 Color.kt）在切换后自动刷新。
 */
object ThemeState {
    private const val PREFS = "fm_theme"
    private const val KEY_DARK = "dark"
    private const val KEY_ACCENT = "accent"
    private const val KEY_FOCUS = "focus_color"

    var dark by mutableStateOf(false)
        private set

    var accent by mutableStateOf(AccentColor.BLUE)
        private set

    var focusColor by mutableStateOf(FocusColor.FOLLOW)
        private set

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        dark = prefs.getBoolean(KEY_DARK, false)
        accent = AccentColor.fromKey(prefs.getString(KEY_ACCENT, null))
        focusColor = FocusColor.fromKey(prefs.getString(KEY_FOCUS, null))
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DARK, value).apply()
        dark = value
    }

    fun setAccent(context: Context, value: AccentColor) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ACCENT, value.key).apply()
        accent = value
    }

    fun setFocusColor(context: Context, value: FocusColor) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_FOCUS, value.key).apply()
        focusColor = value
    }
}
