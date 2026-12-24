package com.music.fm

import android.app.Application
import com.music.fm.data.MyListRepository
import com.music.fm.data.SettingsRepository
import com.music.fm.data.UserScriptRepository
import com.music.fm.js.UserApiController
import com.music.fm.player.PlayerRepository
import com.whl.quickjs.android.QuickJSLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * 手动 DI 容器（一期不引入 Hilt）：JS 运行时、仓库、播放器。
 */
class MusicGraph(private val app: Application) {

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(app) }

    val userScriptRepository: UserScriptRepository by lazy { UserScriptRepository(app) }

    val myListRepository: MyListRepository by lazy { MyListRepository(app) }

    val jsController: UserApiController by lazy {
        UserApiController(userScriptMetaProvider = { text -> userScriptRepository.parseMetaJson(text) })
    }

    /** 播放服务与播放仓库共用（同一缓存目录只能有一个实例） */
    val songCache: com.music.fm.player.SongCache by lazy { com.music.fm.player.SongCache(app) }

    val playerRepository: PlayerRepository by lazy {
        PlayerRepository(app, jsController, settingsRepository, songCache)
    }

    val downloadRepository: com.music.fm.download.DownloadRepository by lazy {
        com.music.fm.download.DownloadRepository(app, jsController, settingsRepository)
    }

    /** JS 引擎启动较慢（evaluate 650KB IIFE），放后台线程 */
    fun startJsEngine() {
        Thread({
            try {
                jsController.start()
                loadSavedScript()
            } catch (e: Throwable) {
                // 引擎启动失败不杀进程：UI 降级可用（搜索/播放会提示未就绪）
                android.util.Log.e("MusicGraph", "js engine boot failed", e)
            }
        }, "js-boot").start()
    }

    /**
     * 把「启用的脚本列表」同步到 JS 引擎：新启用的读取源码加载，[force] 中的强制重载（更新后），
     * 取消启用的卸载，其余只调整优先级顺序。
     */
    suspend fun syncUserScripts(ids: List<String>, force: Set<String> = emptySet()) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val loaded = jsController.loadedScriptIds().toSet()
            val texts = ids.filter { it !in loaded || it in force }
                .mapNotNull { id -> userScriptRepository.readScript(id)?.let { id to it } }
                .toMap()
            jsController.syncUserScripts(ids, texts)
        }

    /** 冷启动后恢复上次启用的音源脚本 */
    private fun loadSavedScript() {
        // 等 JS 沙箱就绪
        val deadline = System.currentTimeMillis() + 30_000
        while (!jsController.isReady() && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
        }
        if (!jsController.isReady()) return
        val settings = kotlinx.coroutines.runBlocking { settingsRepository.settings.first() }
        if (settings.apiScriptIds.isEmpty()) return
        kotlinx.coroutines.runBlocking { syncUserScripts(settings.apiScriptIds) }
    }

    fun release() {
        jsController.shutdown()
    }
}

class MusicApplication : Application() {
    lateinit var graph: MusicGraph
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        // QuickJS so 必须先加载，否则 QuickJSContext.create() 抛致命异常（js-boot 线程未捕获会杀进程）
        QuickJSLoader.init()
        graph = MusicGraph(this)
        graph.startJsEngine()
    }

    override fun onTerminate() {
        graph.release()
        super.onTerminate()
    }

    companion object {
        @Volatile
        lateinit var instance: MusicApplication
            private set
    }
}
