package com.music.fm.ui.mylist

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.fm.MusicApplication
import android.net.Uri
import com.music.fm.data.LxmcCodec
import com.music.fm.data.MyListMeta
import com.music.fm.data.MyListRepository
import com.music.fm.data.model.MusicInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class MyListUiState(
    val lists: List<MyListMeta> = emptyList(),
    val activeListId: String = MyListRepository.LOVE_ID,
    val songs: List<MusicInfo> = emptyList(),
    val toast: String? = null,
)

/**
 * “收藏”页：
 * 左侧抽屉为歌单列表（内置固定「喜欢」 / 自建歌单 / 收藏的在线歌单），右侧为当前歌单的歌曲。
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MyListViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as Application
                MyListViewModel(app)
            }
        }
    }

    private val graph = (app as MusicApplication).graph
    private val repo: MyListRepository = graph.myListRepository
    val playerRepository = graph.playerRepository
    private val jsController = graph.jsController
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 「重新导入MV」进行中标记（防重入） */
    private var refreshingMv = false

    private val _uiState = MutableStateFlow(MyListUiState())
    val uiState: StateFlow<MyListUiState> = _uiState.asStateFlow()

    /** 当前激活歌单 id（UI 可写），驱动歌曲流 */
    private val activeListId = MutableStateFlow(MyListRepository.LOVE_ID)

    init {
        // 歌单元数据：兜底修正失效的激活 id
        viewModelScope.launch {
            repo.lists.collect { lists ->
                val current = activeListId.value
                if (lists.none { it.id == current }) {
                    activeListId.value = MyListRepository.LOVE_ID
                }
                _uiState.value = _uiState.value.copy(
                    lists = lists,
                    activeListId = activeListId.value,
                )
            }
        }
        // 歌曲列表跟随激活歌单
        viewModelScope.launch {
            activeListId.flatMapLatest { repo.songsOf(it) }.collect { songs ->
                _uiState.value = _uiState.value.copy(songs = songs)
            }
        }
    }

    fun selectList(listId: String) {
        activeListId.value = listId
        _uiState.value = _uiState.value.copy(activeListId = listId)
    }

    fun createList(name: String) {
        viewModelScope.launch {
            repo.createList(name)
            _uiState.value = _uiState.value.copy(toast = "已创建歌单")
        }
    }

    fun renameList(listId: String, name: String) {
        viewModelScope.launch {
            repo.renameList(listId, name)
            _uiState.value = _uiState.value.copy(toast = "已重命名")
        }
    }

    fun removeList(listId: String) {
        viewModelScope.launch {
            repo.removeList(listId)
            if (_uiState.value.activeListId == listId) {
                _uiState.value = _uiState.value.copy(activeListId = MyListRepository.LOVE_ID)
            }
            _uiState.value = _uiState.value.copy(toast = "已删除歌单")
        }
    }

    /** 点击播放：整个歌单作为播放队列 */
    fun playAt(index: Int) {
        val songs = _uiState.value.songs
        if (songs.isEmpty()) return
        playerRepository.playList(songs, index)
    }

    /** 播放指定歌单的全部歌曲（长按歌单菜单；歌单不必是当前激活歌单） */
    fun playAll(listId: String) {
        viewModelScope.launch {
            val songs = repo.songsOf(listId).first()
            if (songs.isEmpty()) {
                _uiState.value = _uiState.value.copy(toast = "歌单为空")
            } else {
                playerRepository.playList(songs, 0)
            }
        }
    }

    /** 当前歌单内的移除 */
    fun removeSongAt(index: Int) {
        val song = _uiState.value.songs.getOrNull(index) ?: return
        viewModelScope.launch { repo.removeSong(_uiState.value.activeListId, song) }
    }

    fun moveSongAt(index: Int, delta: Int) {
        viewModelScope.launch { repo.moveSong(_uiState.value.activeListId, index, delta) }
    }

    /** 清空指定歌单 */
    fun clearList(listId: String) {
        viewModelScope.launch {
            repo.clearList(listId)
            _uiState.value = _uiState.value.copy(toast = "已清空")
        }
    }

    /** 收藏歌曲到指定歌单（供外部页面调用） */
    fun addTo(listId: String, song: MusicInfo) {
        viewModelScope.launch {
            repo.addSongs(listId, listOf(song))
            val name = _uiState.value.lists.firstOrNull { it.id == listId }?.name ?: "歌单"
            _uiState.value = _uiState.value.copy(toast = "已收藏到「$name」")
        }
    }

    /** 网易无 MV 时存的数值 0，与缺失等价（mobile 同款判断） */
    private fun isMvMissing(song: MusicInfo): Boolean {
        if (song.source != "wy" && song.source != "kg") return false
        val mv = song.mv
        return mv.isNullOrEmpty() || (song.source == "wy" && mv == "0")
    }

    /**
     * 「重新导入」（mobile listMvRefresh 同款）：逐首从平台拉取最新歌曲信息，
     * 补全当前歌单内网易/酷狗歌曲缺失的 mv 字段，使播放MV/下载MV菜单可用。
     * 拉取成功但源本身没有 MV 的歌曲不写入（保持无 MV 状态）。
     */
    fun refreshMvInfo(listId: String) {
        if (refreshingMv) return
        refreshingMv = true
        viewModelScope.launch {
            val targets = repo.songsOf(listId).first().filter { isMvMissing(it) }
            if (targets.isEmpty()) {
                refreshingMv = false
                toast("列表内没有需要重新导入的网易/酷狗歌曲")
                return@launch
            }
            toast("开始重新拉取 ${targets.size} 首歌曲的信息...")
            var updated = 0
            var failed = 0
            try {
                for (song in targets) {
                    try {
                        val json = withContext(Dispatchers.IO) {
                            jsController.mvInfo(song.source, song.toJson())
                        }
                        val mv = JSONObject(json).optString("mv").takeIf { it.isNotEmpty() }
                        if (mv != null) {
                            repo.updateSong(listId, song.copy(mv = mv))
                            updated++
                        }
                    } catch (e: Throwable) {
                        failed++
                    }
                    delay(300)
                }
            } finally {
                refreshingMv = false
            }
            toast("重新导入完成：$updated 首补全了MV信息${if (failed > 0) "，$failed 首获取失败" else ""}")
        }
    }

    // ── 导出单个歌单为 .lxmc（与设置页「导出列表」同格式，lx-music 互通） ──

    private suspend fun buildLxmcBytes(listId: String): ByteArray {
        val target = repo.snapshotAll().firstOrNull { it.id == listId }
            ?: throw IllegalArgumentException("歌单不存在")
        return LxmcCodec.encodeBytes(listOf(target))
    }

    /** 导出到 SAF 选定的 uri（手机 / 平板） */
    fun exportListToUri(listId: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val bytes = buildLxmcBytes(listId)
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?.use { it.write(bytes) }
                        ?: throw IllegalArgumentException("无法写入文件")
                }
            }.onSuccess {
                toast("歌单导出成功")
            }.onFailure { e ->
                toast("导出失败：${e.message}")
            }
        }
    }

    /** 导出到系统「下载/FMusic」目录（TV 无 SAF 保存界面） */
    fun exportListToDownloads(listId: String, listName: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = buildLxmcBytes(listId)
                withContext(Dispatchers.IO) { saveToDownloads(bytes, exportFileName(listName)) }
            }.onSuccess { name ->
                toast("已导出到 下载/FMusic/$name")
            }.onFailure { e ->
                toast("导出失败：${e.message}")
            }
        }
    }

    private fun saveToDownloads(bytes: ByteArray, name: String): String {
        val ctx = getApplication<Application>()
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

    // ── 导入 .lxmc 作为单独的新歌单 ──

    /** 读取 SAF uri（手机 / 平板） */
    fun importListFromUri(uri: Uri) = importListInternal {
        getApplication<Application>().contentResolver.openInputStream(uri)
            ?.use { it.readBytes() }
            ?: throw IllegalArgumentException("无法读取文件")
    }

    /** 读取本地路径（TV 文件选择页） */
    fun importListFromFile(path: String) = importListInternal {
        val f = java.io.File(path)
        if (!f.isFile || !f.canRead()) throw IllegalArgumentException("无法读取文件")
        f.readBytes()
    }

    private fun importListInternal(reader: () -> ByteArray) {
        viewModelScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.IO) { reader() }
                val parsed = LxmcCodec.decodeBytes(bytes)
                if (parsed.lists.isEmpty()) throw IllegalArgumentException("文件中没有可导入的歌单")
                parsed to repo.importAsNewLists(parsed.lists)
            }.onSuccess { (parsed, r) ->
                val extra = buildString {
                    if (r.truncated) append("，超出 2000 首已截断")
                    if (r.listsSkipped > 0) append("，${r.listsSkipped} 个歌单因数量上限被跳过")
                    if (parsed.skippedSongs > 0) append("，${parsed.skippedSongs} 首不支持的歌曲已忽略")
                }
                toast("已导入 ${r.lists} 个歌单，共 ${r.songs} 首歌曲$extra")
            }.onFailure { e ->
                toast("导入失败：${e.message}")
            }
        }
    }

    private fun toast(msg: String) {
        mainHandler.post { Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show() }
    }

    fun consumeToast() {
        _uiState.value = _uiState.value.copy(toast = null)
    }
}

/** 导出文件名：歌单名（去掉文件名非法字符）+ 时间戳 + .lxmc */
fun exportFileName(listName: String): String {
    val safe = listName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().ifEmpty { "list" }
    val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
        .format(java.util.Date())
    return "${safe}_$stamp.lxmc"
}
