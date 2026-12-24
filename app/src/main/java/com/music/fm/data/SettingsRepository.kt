package com.music.fm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.music.fm.data.model.Qualitys
import com.music.fm.data.model.Sources
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** 显示模式：自动按设备检测，或强制按指定形态的布局渲染 */
enum class DisplayMode(val key: String) {
    AUTO("auto"),
    PHONE("phone"),
    TABLET("tablet"),
    TV("tv");

    val label: String
        get() = when (this) {
            AUTO -> "自动"
            PHONE -> "手机端"
            TABLET -> "平板端"
            TV -> "电视端"
        }

    companion object {
        fun fromKey(key: String?): DisplayMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

/** 左侧导航的页面（路由名），列表顺序即默认显示顺序 */
object NavPages {
    val all = listOf("mylist", "search", "leaderboard", "songlist", "download", "setting")

    fun label(route: String): String = when (route) {
        "mylist" -> "收藏"
        "search" -> "搜索"
        "leaderboard" -> "排行"
        "songlist" -> "歌单"
        "download" -> "下载"
        "setting" -> "设置"
        else -> route
    }

    /** 丢弃未知和重复项，缺失的页面按默认顺序补在末尾 */
    fun normalizeOrder(saved: List<String>): List<String> =
        (saved.filter { it in all } + all).distinct()
}

data class AppSettings(
    /** 启用的音源脚本 id，按优先级从高到低（取地址时依次兜底） */
    val apiScriptIds: List<String> = emptyList(),
    val defaultQuality: String = Qualitys.Q128,
    val searchSources: Set<String> = setOf(Sources.KW, Sources.KG, Sources.TX, Sources.WY, Sources.MG),
    val displayMode: DisplayMode = DisplayMode.AUTO,
    /** 左侧导航页面的显示顺序 */
    val navOrder: List<String> = NavPages.all,
    /** 音乐平台显示顺序（搜索、排行榜、歌单等共用） */
    val sourceOrder: List<String> = Sources.online,
    val writeTags: Boolean = true,
    val writeCover: Boolean = true,
    val writeEmbeddedLyric: Boolean = true,
    /** 下载默认音质（下载弹窗预选） */
    val downloadQuality: String = Qualitys.Q128,
    /** 下载歌曲时同时保存 .lrc 歌词文件（对齐 lx download.writeLyric，默认关） */
    val downloadLyric: Boolean = false,
    /** 歌词中附带罗马音（对齐 lx download.writeRomaLyric，默认关） */
    val writeRomaLyric: Boolean = false,
    /** 下载取地址失败（重试后仍失败）时自动切换到其它音源，默认开 */
    val autoToggleSourceDownload: Boolean = true,
    /** 下载文件命名格式（对齐 lx download.fileName：「歌名 - 歌手」/「歌手 - 歌名」/「歌名」） */
    val fileNameFormat: String = FileNameFormats.NAME_SINGER,
    /** 播放顺序（PlayMode 枚举名），空串表示未设置过 */
    val playMode: String = "",
    /** 歌曲缓存开关 */
    val cacheEnabled: Boolean = true,
    /** 缓存上限（MB），超过后清理最久没播放的 */
    val cacheMaxMb: Int = 1024,
    /** 播放时提前缓存下一首（需开启歌曲缓存） */
    val prefetchNext: Boolean = true,
)

object FileNameFormats {
    const val NAME_SINGER = "歌名 - 歌手"
    const val SINGER_NAME = "歌手 - 歌名"
    const val NAME = "歌名"
    val all = listOf(NAME_SINGER, SINGER_NAME, NAME)

    /** 按格式生成文件名（不含扩展名与非法字符过滤）；一次性替换，避免歌名中含「歌手」二字被二次替换 */
    fun format(format: String, name: String, singer: String): String = when (format) {
        SINGER_NAME -> "$singer - $name"
        NAME -> name
        else -> "$name - $singer"
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val API_SCRIPT_IDS = stringPreferencesKey("api_script_ids")
        val API_SCRIPT_ID = stringPreferencesKey("api_script_id")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val SEARCH_SOURCES = stringSetPreferencesKey("search_sources")
        val DISPLAY_MODE = stringPreferencesKey("display_mode")
        val SOURCE_ORDER = stringPreferencesKey("source_order")
        val NAV_ORDER = stringPreferencesKey("nav_order")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val DOWNLOAD_LYRIC = booleanPreferencesKey("download_lyric")
        val WRITE_TAGS = booleanPreferencesKey("write_tags")
        val WRITE_COVER = booleanPreferencesKey("write_cover")
        val WRITE_EMBEDDED_LYRIC = booleanPreferencesKey("write_embedded_lyric")
        val WRITE_ROMA_LYRIC = booleanPreferencesKey("write_roma_lyric")
        val AUTO_TOGGLE_SOURCE_DOWNLOAD = booleanPreferencesKey("auto_toggle_source_download")
        val FILE_NAME_FORMAT = stringPreferencesKey("download_file_name_format")
        val PLAY_MODE = stringPreferencesKey("play_mode")
        val CACHE_ENABLED = booleanPreferencesKey("cache_enabled")
        val CACHE_MAX_MB = intPreferencesKey("cache_max_mb")
        val PREFETCH_NEXT = booleanPreferencesKey("prefetch_next")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            // 兼容旧版单选：没有新列表时，沿用原来选中的那一个
            apiScriptIds = prefs[Keys.API_SCRIPT_IDS]?.split(',')?.filter { it.isNotEmpty() }
                ?: listOfNotNull(prefs[Keys.API_SCRIPT_ID]?.takeIf { it.isNotEmpty() }),
            defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: Qualitys.Q128,
            searchSources = prefs[Keys.SEARCH_SOURCES] ?: AppSettings().searchSources,
            displayMode = DisplayMode.fromKey(prefs[Keys.DISPLAY_MODE]),
            sourceOrder = Sources.normalizeOrder(prefs[Keys.SOURCE_ORDER]?.split(',').orEmpty()),
            navOrder = NavPages.normalizeOrder(prefs[Keys.NAV_ORDER]?.split(',').orEmpty()),
            downloadQuality = prefs[Keys.DOWNLOAD_QUALITY] ?: Qualitys.Q128,
            downloadLyric = prefs[Keys.DOWNLOAD_LYRIC] ?: false,
            writeTags = prefs[Keys.WRITE_TAGS] ?: true,
            writeCover = prefs[Keys.WRITE_COVER] ?: true,
            writeEmbeddedLyric = prefs[Keys.WRITE_EMBEDDED_LYRIC] ?: true,
            writeRomaLyric = prefs[Keys.WRITE_ROMA_LYRIC] ?: false,
            autoToggleSourceDownload = prefs[Keys.AUTO_TOGGLE_SOURCE_DOWNLOAD] ?: true,
            fileNameFormat = prefs[Keys.FILE_NAME_FORMAT]?.takeIf { it in FileNameFormats.all }
                ?: FileNameFormats.NAME_SINGER,
            playMode = prefs[Keys.PLAY_MODE].orEmpty(),
            cacheEnabled = prefs[Keys.CACHE_ENABLED] ?: true,
            cacheMaxMb = prefs[Keys.CACHE_MAX_MB] ?: 1024,
            prefetchNext = prefs[Keys.PREFETCH_NEXT] ?: true,
        )
    }

    suspend fun setApiScriptIds(ids: List<String>) {
        context.dataStore.edit { it[Keys.API_SCRIPT_IDS] = ids.distinct().joinToString(",") }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.dataStore.edit { it[Keys.DEFAULT_QUALITY] = quality }
    }

    suspend fun setPlayMode(mode: String) {
        context.dataStore.edit { it[Keys.PLAY_MODE] = mode }
    }

    suspend fun setCacheEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CACHE_ENABLED] = enabled }
    }

    suspend fun setPrefetchNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PREFETCH_NEXT] = enabled }
    }

    suspend fun setCacheMaxMb(mb: Int) {
        context.dataStore.edit { it[Keys.CACHE_MAX_MB] = mb }
    }

    suspend fun setSearchSources(sources: Set<String>) {
        context.dataStore.edit { it[Keys.SEARCH_SOURCES] = sources }
    }

    suspend fun setDisplayMode(mode: DisplayMode) {
        context.dataStore.edit { it[Keys.DISPLAY_MODE] = mode.key }
    }

    suspend fun setSourceOrder(order: List<String>) {
        context.dataStore.edit { it[Keys.SOURCE_ORDER] = Sources.normalizeOrder(order).joinToString(",") }
    }

    suspend fun setNavOrder(order: List<String>) {
        context.dataStore.edit { it[Keys.NAV_ORDER] = NavPages.normalizeOrder(order).joinToString(",") }
    }

    suspend fun setDownloadQuality(quality: String) {
        context.dataStore.edit { it[Keys.DOWNLOAD_QUALITY] = quality }
    }

    suspend fun setDownloadLyric(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DOWNLOAD_LYRIC] = enabled }
    }

    suspend fun setWriteTags(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WRITE_TAGS] = enabled }
    }

    suspend fun setWriteCover(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WRITE_COVER] = enabled }
    }

    suspend fun setFileNameFormat(format: String) {
        context.dataStore.edit { it[Keys.FILE_NAME_FORMAT] = format }
    }

    suspend fun setWriteRomaLyric(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WRITE_ROMA_LYRIC] = enabled }
    }

    suspend fun setAutoToggleSourceDownload(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_TOGGLE_SOURCE_DOWNLOAD] = enabled }
    }

    suspend fun setWriteEmbeddedLyric(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WRITE_EMBEDDED_LYRIC] = enabled }
    }
}
