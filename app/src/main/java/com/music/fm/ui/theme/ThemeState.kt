package com.music.fm.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 当前主题模式。用 SharedPreferences 保存，启动时可在首帧之前同步读出，避免深色模式下先闪一下浅色。
 * [dark] 是 Compose 状态：读取它的颜色（见 Color.kt）在切换后自动刷新。
 */
object ThemeState {
    private const val PREFS = "fm_theme"
    private const val KEY_DARK = "dark"

    var dark by mutableStateOf(false)
        private set

    fun load(context: Context) {
        dark = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DARK, false)
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DARK, value).apply()
        dark = value
    }
}
