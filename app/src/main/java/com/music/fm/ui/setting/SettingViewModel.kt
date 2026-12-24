package com.music.fm.ui.setting

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.fm.MusicApplication
import com.music.fm.data.AppSettings
import com.music.fm.data.DisplayMode
import com.music.fm.data.LxmcCodec
import com.music.fm.data.LxmcParseResult
import com.music.fm.data.SettingsRepository
import com.music.fm.data.UserScript
import com.music.fm.data.UserScriptRepository
import com.music.fm.data.RemoteScriptFetcher
import com.music.fm.data.model.Qualitys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 单个脚本的可用性测试状态 */
data class ScriptTestState(
    val running: Boolean = false,
    val items: List<com.music.fm.js.ScriptTestItem> = emptyList(),
    val total: Int = 0,
)

data class SettingUiState(
    val settings: AppSettings = AppSettings(),
    /** 已读到本地保存的设置（在此之前 [settings] 只是默认值） */
    val settingsLoaded: Boolean = false,
    /** 脚本 id → 测试状态（仅展示，不影响启用 / 优先级） */
    val scriptTests: Map<String, ScriptTestState> = emptyMap(),
    val scripts: List<UserScript> = emptyList(),
    val message: String? = null,
    val importing: Boolean = false,
    /** 已解析、等待用户确认的列表导入 */
    val pendingListImport: LxmcParseResult? = null,
    /** 歌曲缓存占用字节数；null = 还没统计 */
    val cacheBytes: Long? = null,
)

class SettingViewModel(app: Application) : AndroidViewModel(app) {

    private val graph = (app as MusicApplication).graph
    private val settingsRepository: SettingsRepository = graph.settingsRepository
    private val userScriptRepository: UserScriptRepository = graph.userScriptRepository

    /** 串行化脚本启用 / 排序 / 删除，避免连续操作时读到旧列表 */
    private val scriptMutex = kotlinx.coroutines.sync.Mutex()

    private val _uiState = MutableStateFlow(SettingUiState())
    val uiState: StateFlow<SettingUiState> = _uiState.asStateFlow()

    /** 供外部直接消费 */
    val settingsFlow = settingsRepository.settings

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { s ->
                _uiState.value = _uiState.value.copy(settings = s, settingsLoaded = true)
            }
        }
        viewModelScope.launch {
            userScriptRepository.scripts.collect { list ->
                _uiState.value = _uiState.value.copy(scripts = list)
            }
        }
        refreshScripts()
    }

    private fun refreshScripts() {
        viewModelScope.launch {
            val list = userScriptRepository.load()
            _uiState.value = _uiState.value.copy(scripts = list)
        }
    }

    /** 从 uri（SAF 选择的 .js 文件）导入脚本 */
    fun importScript(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importing = true, message = null)
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalArgumentException("无法读取文件")
                }
                applyScript(text, sourceUrl = "")
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(message = "导入失败：${e.message}")
            }
            _uiState.value = _uiState.value.copy(importing = false)
        }
    }

    /** 从本地文件路径导入（TV 端自建文件选择页，无 SAF） */
    fun importScriptFromFile(path: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importing = true, message = null)
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    val f = java.io.File(path)
                    if (!f.isFile || !f.canRead()) throw IllegalArgumentException("无法读取文件")
                    f.readText()
                }
                applyScript(text, sourceUrl = "")
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(message = "导入失败：${e.message}")
            }
            _uiState.value = _uiState.value.copy(importing = false)
        }
    }

    /**
     * 从远程链接导入脚本。
     * 支持 js 直链，也支持 GitHub / Gitee 的 blob 网页链接（自动转 raw 直链）。
     * 若之前已用同一链接导入过，则覆盖更新原脚本。
     */
    fun importScriptFromUrl(rawUrl: String) {
        val url = RemoteScriptFetcher.normalize(rawUrl)
        if (url.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "请输入脚本链接")
            return
        }
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            _uiState.value = _uiState.value.copy(message = "链接格式不正确，需以 http(s):// 开头")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importing = true, message = null)
            runCatching {
                val text = withContext(Dispatchers.IO) { RemoteScriptFetcher.fetch(url) }
                val existingId = userScriptRepository.findBySourceUrl(url)
                applyScript(text, sourceUrl = url, existingId = existingId?.id)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(message = "导入失败：${e.message}")
            }
            _uiState.value = _uiState.value.copy(importing = false)
        }
    }

    /** 更新：对远程导入的脚本重新拉取一次来源链接 */
    fun refreshScript(id: String) {
        val script = _uiState.value.scripts.firstOrNull { it.id == id } ?: return
        if (script.sourceUrl.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "该脚本为本地导入，无法更新")
            return
        }
        importScriptFromUrl(script.sourceUrl)
    }

    /** 校验 + 落盘 + 设为当前源并加载 */
    private suspend fun applyScript(
        text: String,
        sourceUrl: String,
        existingId: String? = null,
    ): UserScript {
        // 两代模板：新模板直接用 globalThis.lx（无 lx_setup 调用），旧模板调 lx_setup
        val isLxSource = text.contains("globalThis.lx") ||
            text.contains("lx_setup") ||
            text.contains("EVENT_NAMES")
        if (!isLxSource) {
            throw IllegalArgumentException("不是有效的 FMusic 音源脚本")
        }
        val script = userScriptRepository.save(text, existingId, sourceUrl)
        // 导入后自动启用：新脚本排在最后（最低优先级），已启用的更新后保持原位并强制重载
        scriptMutex.withLock {
            val ids = settingsRepository.settings.first().apiScriptIds
            val next = if (script.id in ids) ids else ids + script.id
            settingsRepository.setApiScriptIds(next)
            graph.syncUserScripts(next, force = setOf(script.id))
        }
        _uiState.value = _uiState.value.copy(message = "已导入：${script.name}")
        return script
    }

    /** 启用 / 停用脚本；新启用的排在最后（最低优先级） */
    fun toggleScript(id: String) {
        viewModelScope.launch {
            scriptMutex.withLock {
                val ids = settingsRepository.settings.first().apiScriptIds
                val next = if (id in ids) ids - id else ids + id
                settingsRepository.setApiScriptIds(next)
                graph.syncUserScripts(next)
            }
        }
    }

    /** 提高优先级：与前一个已启用脚本交换位置 */
    fun moveScriptUp(id: String) {
        viewModelScope.launch {
            scriptMutex.withLock {
                val ids = settingsRepository.settings.first().apiScriptIds.toMutableList()
                val i = ids.indexOf(id)
                if (i <= 0) return@withLock
                ids[i] = ids[i - 1].also { ids[i - 1] = ids[i] }
                settingsRepository.setApiScriptIds(ids)
                graph.syncUserScripts(ids)
            }
        }
    }

    fun deleteScript(id: String) {
        viewModelScope.launch {
            userScriptRepository.delete(id)
            scriptMutex.withLock {
                val ids = settingsRepository.settings.first().apiScriptIds
                if (id in ids) {
                    val next = ids - id
                    settingsRepository.setApiScriptIds(next)
                    graph.syncUserScripts(next)
                }
            }
            _uiState.value = _uiState.value.copy(message = "已删除")
        }
    }

    // ── 音源可用性测试（只展示结果） ─────────────────────────────

    private val testSources: List<String> get() = _uiState.value.settings.sourceOrder

    private fun updateTest(id: String, transform: (ScriptTestState) -> ScriptTestState) {
        _uiState.update { st ->
            st.copy(scriptTests = st.scriptTests + (id to transform(st.scriptTests[id] ?: ScriptTestState())))
        }
    }

    /** 测试单个脚本（已启用 / 未启用都可测） */
    fun testScript(id: String) {
        if (_uiState.value.scriptTests[id]?.running == true) return
        updateTest(id) { ScriptTestState(running = true, total = testSources.size) }
        viewModelScope.launch { runScriptTest(id) }
    }

    /** 依次测试全部脚本（脚本之间串行，避免同时打满网络 / 触发脚本服务端限流；脚本内各平台并发） */
    fun testAllScripts() {
        val ids = _uiState.value.scripts.map { it.id }.filter { _uiState.value.scriptTests[it]?.running != true }
        if (ids.isEmpty()) return
        ids.forEach { id -> updateTest(id) { ScriptTestState(running = true, total = testSources.size) } }
        viewModelScope.launch { ids.forEach { runScriptTest(it) } }
    }

    private suspend fun runScriptTest(id: String) {
        try {
            val quality = settingsRepository.settings.first().defaultQuality
            val text = userScriptRepository.readScript(id)
            graph.jsController.testUserScript(id, text, testSources, quality) { item ->
                updateTest(id) { st ->
                    st.copy(items = st.items + item)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            updateTest(id) {
                it.copy(items = it.items + com.music.fm.js.ScriptTestItem("", false, detail = "测试出错：${e.message}"))
            }
        } finally {
            updateTest(id) { it.copy(running = false) }
        }
    }

    fun setQuality(quality: String) {
        viewModelScope.launch { settingsRepository.setDefaultQuality(quality) }
    }

    // ── 备份与恢复（列表导入 / 导出，lx .lxmc 互通） ──────────────

    private suspend fun buildLxmcBytes(): ByteArray {
        val all = graph.myListRepository.snapshotAll()
        // gzip 压缩的 playList_v2，与 lx 导出文件格式一致
        return LxmcCodec.encodeBytes(all)
    }

    /** 导出到 SAF 选定的 uri（手机 / 平板） */
    fun exportListsToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val bytes = buildLxmcBytes()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?.use { it.write(bytes) }
                        ?: throw IllegalArgumentException("无法写入文件")
                }
            }.onSuccess {
                _uiState.value = _uiState.value.copy(message = "列表导出成功")
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(message = "导出失败：${e.message}")
            }
        }
    }

    /** 导出到系统「下载/FMusic」目录（TV 无 SAF 保存界面） */
    fun exportListsToDownloads() {
        viewModelScope.launch {
            runCatching {
                val bytes = buildLxmcBytes()
                withContext(Dispatchers.IO) { saveToDownloads(bytes) }
            }.onSuccess { name ->
                _uiState.value = _uiState.value.copy(message = "已导出到 下载/FMusic/$name")
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(message = "导出失败：${e.message}")
            }
        }
    }

    private fun saveToDownloads(bytes: ByteArray): String {
        val ctx = getApplication<Application>()
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
            .format(java.util.Date())
        val name = "fm_list_$stamp.lxmc"
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(
                    android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_DOWNLOADS + "/FMusic",
                )
            }
            val uri = ctx.contentResolver.insert(
                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values,
            ) ?: throw IllegalStateException("无法创建文件")
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("无法写入文件")
        } else {
            val dir = java.io.File(
                android.os.Environment.getExternalStoragePublicDirectory(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                ),
                "FMusic",
            )
            if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("无法创建目录")
            java.io.File(dir, name).writeBytes(bytes)
        }
        return name
    }

    /** 读取并解析备份文件（SAF uri），解析成功后等待用户确认 */
    fun prepareListImport(uri: Uri) = prepareListImportInternal {
        getApplication<Application>().contentResolver.openInputStream(uri)
            ?.use { it.readBytes() }
            ?: throw IllegalArgumentException("无法读取文件")
    }

    /** 读取并解析备份文件（本地路径，TV 文件选择页） */
    fun prepareListImportFromFile(path: String) = prepareListImportInternal {
        val f = java.io.File(path)
        if (!f.isFile || !f.canRead()) throw IllegalArgumentException("无法读取文件")
        f.readBytes()
    }

    private fun prepareListImportInternal(reader: () -> ByteArray) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importing = true, message = null)
            runCatching {
                val bytes = withContext(Dispatchers.IO) { reader() }
                LxmcCodec.decodeBytes(bytes)
            }.onSuccess { parsed ->
                _uiState.value = if (parsed.lists.isEmpty()) {
                    _uiState.value.copy(message = "文件中没有可导入的列表")
                } else {
                    _uiState.value.copy(pendingListImport = parsed)
                }
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(message = "导入失败：${e.message}")
            }
            _uiState.value = _uiState.value.copy(importing = false)
        }
    }

    fun confirmListImport() {
        val pending = _uiState.value.pendingListImport ?: return
        _uiState.value = _uiState.value.copy(pendingListImport = null)
        viewModelScope.launch {
            runCatching { graph.myListRepository.importLists(pending.lists) }
                .onSuccess { r ->
                    val extra = buildString {
                        if (r.truncated) append("，部分歌单超出 2000 首已截断")
                        if (r.listsSkipped > 0) append("，${r.listsSkipped} 个歌单因数量上限被跳过")
                        if (pending.skippedSongs > 0) append("，${pending.skippedSongs} 首不支持的歌曲(如本地歌曲)已忽略")
                    }
                    _uiState.value = _uiState.value.copy(
                        message = "已导入 ${r.lists} 个列表，共 ${r.songs} 首歌曲$extra",
                    )
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(message = "导入失败：${e.message}")
                }
        }
    }

    fun cancelListImport() {
        _uiState.value = _uiState.value.copy(pendingListImport = null)
    }

    /** 屏幕层直接投递提示消息（如 TV 无文件选择器的兜底提示） */
    fun notifyMessage(msg: String) {
        _uiState.value = _uiState.value.copy(message = msg)
    }

    fun setNavOrder(order: List<String>) {
        viewModelScope.launch { settingsRepository.setNavOrder(order) }
    }

    fun setSourceOrder(order: List<String>) {
        viewModelScope.launch { settingsRepository.setSourceOrder(order) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch { updateCacheSize() }
    }

    private suspend fun updateCacheSize() {
        val bytes = withContext(Dispatchers.IO) { runCatching { graph.songCache.size() }.getOrNull() }
        _uiState.value = _uiState.value.copy(cacheBytes = bytes)
    }

    fun setCacheEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCacheEnabled(enabled) }
    }

    fun setPrefetchNext(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPrefetchNext(enabled) }
    }

    fun setCacheMaxMb(mb: Int) {
        viewModelScope.launch {
            settingsRepository.setCacheMaxMb(mb)
            // 立即按新上限清理，页面上的占用量马上更新
            withContext(Dispatchers.IO) {
                runCatching {
                    graph.songCache.maxBytes = mb * 1024L * 1024
                    graph.songCache.trim(null)
                }
            }
            updateCacheSize()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { graph.songCache.clear() }.isSuccess }
            updateCacheSize()
            notifyMessage(if (ok) "缓存已清理" else "清理缓存失败")
        }
    }

    fun setDisplayMode(mode: DisplayMode) {
        viewModelScope.launch { settingsRepository.setDisplayMode(mode) }
    }

    fun setDownloadQuality(quality: String) {
        viewModelScope.launch { settingsRepository.setDownloadQuality(quality) }
    }

    fun setDownloadLyric(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDownloadLyric(enabled) }
    }

    fun setWriteTags(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWriteTags(enabled) }
    }

    fun setWriteCover(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWriteCover(enabled) }
    }

    fun setFileNameFormat(format: String) {
        viewModelScope.launch { settingsRepository.setFileNameFormat(format) }
    }

    fun setWriteRomaLyric(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWriteRomaLyric(enabled) }
    }

    fun setAutoToggleSourceDownload(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoToggleSourceDownload(enabled) }
    }

    fun setWriteEmbeddedLyric(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWriteEmbeddedLyric(enabled) }
    }

    fun consumeMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MusicApplication
                SettingViewModel(app)
            }
        }
    }
}
