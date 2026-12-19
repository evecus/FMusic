package com.music.fm.js

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.UUID

/**
 * 用户音源脚本总控：串起两个沙箱与 HTTP 桥。
 *
 *  - 内置 SDK 沙箱负责 search / 取 URL / 歌词 / 封面（kw/kg/tx/wy/mg/xm）
 *  - 用户脚本沙箱负责实际播放取 URL / 歌词 / 封面（发货版已移除内置取 URL 接口）
 *  - 可同时启用多个用户脚本，每个脚本一个独立 QuickJS 沙箱；按优先级顺序兜底：
 *    取 URL / 歌词 / 封面时先问第 1 个脚本，失败（报错 / 超时 / 返回空）再问第 2 个，依此类推
 *  - 没有任何可用脚本时 SDK 抛 "Api is not found"（无可用播放源）
 *  - 有脚本时 SDK 经 __lx_user_api_call__ 转发到本控制器
 */
class UserApiController(
    /** 脚本注释头 meta 解析（新模板无 lx_setup 时的回退），由上层注入 */
    private val userScriptMetaProvider: (String) -> JSONObject? = { null },
) {

    val engine = JsEngineThread()
    private val http = ScriptHttp(engine)

    /** 一个已加载的用户脚本沙箱 */
    private class Slot(val id: String, val runtime: UserApiRuntime) {
        @Volatile var name: String = ""
        /** 脚本加载 / 初始化报错（非空则兜底链路跳过它） */
        @Volatile var initError: String? = null
    }

    /** 已加载脚本，按优先级从高到低；整体替换，读取无需加锁 */
    @Volatile
    private var slots: List<Slot> = emptyList()

    private val _initState = MutableStateFlow<UserApiInitState>(UserApiInitState.Idle)
    val initState: StateFlow<UserApiInitState> = _initState.asStateFlow()

    private val builtinRuntime = BuiltinSdkRuntime(
        engine = engine,
        http = http,
        activeApiProvider = { slots.firstOrNull()?.let { "user_api_${it.id}" } ?: "" },
        userApiCallHandler = ::handleUserApiCall,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start() {
        builtinRuntime.start()
    }

    fun shutdown() {
        scope.cancel()
        slots.forEach { it.runtime.shutdown() }
        slots = emptyList()
        builtinRuntime.shutdown()
        engine.quitEngine()
    }

    /** 引擎是否就绪（启动为异步，UI 调用前先检查）；用户脚本沙箱按需创建，不影响就绪判断 */
    fun isReady(): Boolean = builtinRuntime.ready

    /** 当前已加载的脚本 id（按优先级） */
    fun loadedScriptIds(): List<String> = slots.map { it.id }

    /**
     * 同步已启用的用户脚本（阻塞调用，请放后台线程）。
     *
     * @param orderedIds 启用的脚本 id，按优先级从高到低
     * @param texts 需要（重新）加载的脚本源码：不在已加载列表中的新脚本，或需要强制重载的脚本（更新后）。
     *              已加载且不在 texts 里的脚本保持原沙箱，只调整顺序；不在 orderedIds 里的会被卸载。
     *
     * 脚本的 lx_setup 是一次性的，重载必须销毁旧 context 再重建（reloadScript 内部已处理）。
     */
    @Synchronized
    fun syncUserScripts(orderedIds: List<String>, texts: Map<String, String>) {
        val old = slots.associateBy { it.id }
        val next = ArrayList<Slot>()
        for (id in orderedIds.distinct()) {
            val text = texts[id]
            val existing = old[id]
            if (text == null) {
                // 无新源码：沿用已加载的沙箱（只调顺序）；既没加载过又没源码的（文件缺失）直接跳过
                if (existing != null) next += existing
                continue
            }
            val slot = existing ?: createSlot(id)
            slot.initError = null
            slot.runtime.clearScriptCallbacks()
            slot.runtime.reloadScript(text)
            slot.name = runCatching {
                slot.runtime.evalMeta()?.let { JSONObject(it).optString("name") }
            }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?: userScriptMetaProvider(text)?.optString("name")?.takeIf { it.isNotEmpty() }
                ?: "未命名脚本"
            next += slot
        }
        val keep = next.map { it.id }.toSet()
        old.values.filter { it.id !in keep }.forEach {
            it.runtime.clearScriptCallbacks()
            it.runtime.shutdown()
        }
        slots = next
        _initState.value = if (next.isEmpty()) {
            UserApiInitState.Idle
        } else {
            UserApiInitState.Ready(sourceInfo = null, scriptName = next.joinToString("、") { it.name })
        }
    }

    private fun createSlot(id: String): Slot {
        lateinit var slot: Slot
        val listener = object : UserApiRuntime.Listener {
            override fun onInit(infoJson: String?, error: String?) {
                if (error != null) {
                    slot.initError = error
                    android.util.Log.w("UserApiController", "音源脚本 $id 初始化失败：$error")
                }
            }

            override fun onScriptResponse(requestKey: String, ok: Boolean, resultJson: String?, error: String?) {
                // 由 handleUserApiCall 内部的 deferred 消费
            }

            override fun onUpdateAlert(log: String, updateUrl: String?) {}
        }
        slot = Slot(id, UserApiRuntime(engine, http, listener))
        return slot
    }

    // ── SDK 直连能力（搜索） ──────────────────────────────────────

    fun search(source: String, keyword: String, page: Int, limit: Int): String =
        builtinRuntime.call(
            "search",
            JSONObject().apply {
                put("source", source)
                put("keyword", keyword)
                put("page", page)
                put("limit", limit)
            }.toString()
        )

    /** 换源重试：传入 musicInfo（含 source 字段） */
    fun findMusic(musicInfoJson: String): String =
        builtinRuntime.call(
            "findMusic",
            JSONObject().apply {
                put("musicInfo", JSONObject(musicInfoJson))
            }.toString()
        )

    /** 搜索建议（tipSearch），返回 string[] */
    fun tipSearch(source: String, keyword: String): String =
        builtinRuntime.call(
            "tipSearch",
            JSONObject().apply {
                put("source", source)
                put("keyword", keyword)
            }.toString()
        )

    /** 热门搜索，返回 string[]（部分源返回 {source, list}） */
    fun hotSearch(source: String): String =
        builtinRuntime.call(
            "hotSearch",
            JSONObject().apply {
                put("source", source)
            }.toString()
        )

    /** 平台榜单列表（kw/kg/tx/wy/mg），返回 { list: [{id, name, bangid}], source } */
    fun getBoards(source: String): String =
        builtinRuntime.call(
            "getBoards",
            JSONObject().apply {
                put("source", source)
            }.toString()
        )

    /** 榜内歌曲分页，id 为榜单 bangid，返回 { total, list, limit, page, source } */
    fun boardList(source: String, bangid: String, page: Int): String =
        builtinRuntime.call(
            "boardList",
            JSONObject().apply {
                put("source", source)
                put("id", bangid)
                put("page", page)
            }.toString()
        )

    /** 歌单排序方式（静态数据），返回 [{name, id, tid}] */
    fun songListSorts(source: String): String =
        builtinRuntime.call(
            "songListSorts",
            JSONObject().apply { put("source", source) }.toString()
        )

    /** 歌单标签，返回 { tags: [{name, list: [{id, name, ...}]}], hotTag: [...], source } */
    fun songListTags(source: String): String =
        builtinRuntime.call(
            "songListTags",
            JSONObject().apply { put("source", source) }.toString()
        )

    /** 歌单列表分页，返回 { list: [{id, name, img, author, play_count, ...}], total, page, limit } */
    fun songList(source: String, sortId: String, tagId: String, page: Int): String =
        builtinRuntime.call(
            "songList",
            JSONObject().apply {
                put("source", source)
                put("sortId", sortId)
                put("tagId", tagId)
                put("page", page)
            }.toString()
        )

    /** 歌单内歌曲分页，返回 { list, total, page, limit, info: {name, img, ...} } */
    fun songListDetail(source: String, id: String, page: Int): String =
        builtinRuntime.call(
            "songListDetail",
            JSONObject().apply {
                put("source", source)
                put("id", id)
                put("page", page)
            }.toString()
        )

    // ── 用户脚本沙箱能力（取 URL / 歌词 / 封面） ──────────────────

    fun musicUrl(source: String, musicInfoJson: String, type: String): String =
        builtinRuntime.call(
            "musicUrl",
            JSONObject().apply {
                put("source", source)
                put("musicInfo", JSONObject(musicInfoJson))
                put("type", type)
            }.toString()
        )

    fun lyric(source: String, musicInfoJson: String): String =
        builtinRuntime.call(
            "lyric",
            JSONObject().apply {
                put("source", source)
                put("musicInfo", JSONObject(musicInfoJson))
            }.toString()
        )

    fun pic(source: String, musicInfoJson: String): String =
        builtinRuntime.call(
            "pic",
            JSONObject().apply {
                put("source", source)
                put("musicInfo", JSONObject(musicInfoJson))
            }.toString()
        )

    /** MV 播放直链（wy/kg 内置直连，不依赖用户脚本），返回 { url } */
    fun mvUrl(source: String, mvId: String): String =
        builtinRuntime.call(
            "mvUrl",
            JSONObject().apply {
                put("source", source)
                put("mvId", mvId)
            }.toString()
        )

    /** 单曲 MV 信息补全（wy/kg，mobile listMvRefresh 同款），返回 { mv }（无 MV 时 mv 为空串） */
    fun mvInfo(source: String, musicInfoJson: String): String =
        builtinRuntime.call(
            "mvInfo",
            JSONObject().apply {
                put("source", source)
                put("musicInfo", JSONObject(musicInfoJson))
            }.toString()
        )

    // ── builtin → user 沙箱转发（多脚本按优先级兜底） ───────────────

    private companion object {
        /** 单个脚本等待上限；整条兜底链总预算（须小于 SDK 调用超时 90s） */
        const val PER_SCRIPT_TIMEOUT_MS = 30_000L
        const val TOTAL_BUDGET_MS = 80_000L
        const val TEST_KEYWORD = "周杰伦 晴天"
        const val TEST_REQUEST_TIMEOUT_MS = 20_000L
        const val PLATFORM_TEST_TIMEOUT_MS = 60_000L
        const val TEST_UA =
            "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/107.0.0.0 Mobile Safari/537.36"
    }

    private fun handleUserApiCall(
        callId: Int,
        action: String,
        dataJson: String?,
        onComplete: (dataText: String) -> Unit,
        onFail: (Throwable) -> Unit,
    ) {
        val chain = slots.filter { it.initError == null }
        if (chain.isEmpty()) {
            onFail(IllegalStateException("没有可用的音源脚本"))
            return
        }
        val data = dataJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()

        val info = buildRequestInfo(action, data)

        scope.launch {
            val deadline = System.currentTimeMillis() + TOTAL_BUDGET_MS
            var lastError: Throwable? = null
            for (slot in chain) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0) break
                try {
                    onComplete(askSlot(slot, info, minOf(remaining, PER_SCRIPT_TIMEOUT_MS)))
                    return@launch
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    lastError = e
                    android.util.Log.w("UserApiController", "音源「${slot.name}」$action 失败，尝试下一个", e)
                }
            }
            onFail(lastError ?: IllegalStateException("获取失败"))
        }
    }

    /**
     * builtin data { source, type, musicInfo } → user request info
     * musicUrl → info = { type, musicInfo }；lyric/pic → info = musicInfo
     */
    private fun buildRequestInfo(action: String, data: JSONObject): String = JSONObject().apply {
        put("source", data.optString("source"))
        put("action", action)
        when (action) {
            "musicUrl" -> put(
                "info",
                JSONObject().apply {
                    put("type", data.optString("type"))
                    put("musicInfo", data.opt("musicInfo") ?: JSONObject.NULL)
                }
            )
            else -> put("info", data.opt("musicInfo") ?: JSONObject.NULL)
        }
    }.toString()

    /**
     * 向指定脚本沙箱发一次请求，返回 data 的原始 JSON 文本。
     * 报错 / 超时 / 返回空都抛异常（交给调用方决定兜底或上报）。
     */
    private suspend fun askSlot(slot: Slot, info: String, timeoutMs: Long): String {
        val requestKey = UUID.randomUUID().toString()
        val scriptResult = CompletableDeferred<String>()
        slot.runtime.registerScriptCallback(requestKey, scriptResult)
        slot.runtime.dispatchRequest(requestKey, info)
        val resultJson = withTimeoutOrNull(timeoutMs) { scriptResult.await() }
        if (resultJson == null) {
            slot.runtime.removeScriptCallback(requestKey)
            throw java.util.concurrent.TimeoutException("音源「${slot.name}」响应超时")
        }
        // 脚本结果经 preload 校验为 { source, action, data }，取 data 上抛。
        // data 可能是对象 / 裸字符串 / null，保留原始 JSON 文本嵌入
        val v = runCatching { JSONObject(resultJson) }.getOrNull()?.opt("data")
        val dataText = when (v) {
            null, JSONObject.NULL -> "null"
            is String -> JSONObject.quote(v)
            else -> v.toString()
        }
        // 空结果视为该脚本失败
        if (dataText == "null" || dataText == "\"\"") {
            throw IllegalStateException("音源「${slot.name}」未返回有效结果")
        }
        return dataText
    }

    // ── 音源可用性测试（只测指定脚本，不走兜底链） ─────────────────

    private val testHttp = okhttp3.OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * 测试单个脚本在各平台的可用性。每个平台：搜一首固定关键词的歌 → 用该脚本取播放地址
     * （目标音质失败降到 128k，前几首歌里有会员歌曲 / 下架时换下一首）→ 对地址发 Range 请求验证真的能取到音频。
     *
     * @param scriptText 脚本未启用（未加载）时用于临时加载一个沙箱，测完卸载；已加载则直接复用
     * @param onItem 每个平台测完即回调（并发执行，顺序不定）
     */
    suspend fun testUserScript(
        id: String,
        scriptText: String?,
        sources: List<String>,
        quality: String,
        onItem: (ScriptTestItem) -> Unit,
    ): List<ScriptTestItem> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val loaded = slots.firstOrNull { it.id == id }
        val slot: Slot
        var temp = false
        if (loaded != null) {
            slot = loaded
        } else {
            val text = scriptText ?: return@withContext listOf(
                ScriptTestItem("", false, detail = "脚本文件缺失").also(onItem),
            )
            slot = createSlot(id)
            temp = true
            slot.runtime.reloadScript(text)
            slot.name = userScriptMetaProvider(text)?.optString("name")?.takeIf { it.isNotEmpty() } ?: "脚本"
        }
        try {
            slot.initError?.let {
                return@withContext listOf(ScriptTestItem("", false, detail = "脚本加载失败：$it").also(onItem))
            }
            kotlinx.coroutines.coroutineScope {
                sources.map { source ->
                    async {
                        val item = withTimeoutOrNull(PLATFORM_TEST_TIMEOUT_MS) { testOneSource(slot, source, quality) }
                            ?: ScriptTestItem(source, false, detail = "测试超时")
                        onItem(item)
                        item
                    }
                }.awaitAll()
            }
        } finally {
            if (temp) {
                slot.runtime.clearScriptCallbacks()
                slot.runtime.shutdown()
            }
        }
    }

    private suspend fun testOneSource(slot: Slot, source: String, quality: String): ScriptTestItem {
        val started = System.currentTimeMillis()
        fun fail(msg: String) = ScriptTestItem(source, false, costMs = System.currentTimeMillis() - started, detail = msg)
        // 1. 内置 SDK 搜索一首固定的歌（歌曲不写死 id，避免下架后误判）
        val candidates = try {
            com.music.fm.data.model.SearchResult.parse(search(source, TEST_KEYWORD, 1, 5), source).list.take(3)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            return fail("测试歌曲搜索失败（非脚本问题）：${e.message}")
        }
        if (candidates.isEmpty()) return fail("测试歌曲搜索无结果（非脚本问题）")

        // 2. 用该脚本取地址 + 验证；会员歌 / 下架就换下一首
        var lastErr = "未知错误"
        for (song in candidates) {
            for (q in listOf(quality, com.music.fm.data.model.Qualitys.Q128).distinct()) {
                try {
                    val data = JSONObject().apply {
                        put("source", source)
                        put("type", q)
                        put("musicInfo", JSONObject(song.toJson()))
                    }
                    val dataText = askSlot(slot, buildRequestInfo("musicUrl", data), TEST_REQUEST_TIMEOUT_MS)
                    val url = when (val v = org.json.JSONArray("[$dataText]").opt(0)) {
                        is String -> v
                        is JSONObject -> v.optString("url")
                        else -> ""
                    }
                    if (!url.startsWith("http")) throw IllegalStateException("返回的不是有效地址")
                    verifyAudioUrl(url, source)
                    return ScriptTestItem(source, true, quality = q, costMs = System.currentTimeMillis() - started)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    lastErr = e.message ?: e.javaClass.simpleName
                }
            }
        }
        return fail(lastErr)
    }

    /** 对地址发 Range 请求，检查状态码与内容类型，确认确实是可取的音频 */
    private suspend fun verifyAudioUrl(url: String, source: String) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val req = okhttp3.Request.Builder().url(url)
            .header("Range", "bytes=0-1023")
            .header("User-Agent", if (source == "wy") "" else TEST_UA)
            .build()
        testHttp.newCall(req).execute().use { resp ->
            if (resp.code != 200 && resp.code != 206) throw IllegalStateException("地址不可用：HTTP ${resp.code}")
            val type = resp.header("Content-Type").orEmpty().lowercase()
            if (type.startsWith("text/") || type.contains("json")) {
                throw IllegalStateException("地址返回的不是音频（$type）")
            }
            val n = resp.body?.byteStream()?.read(ByteArray(1024)) ?: -1
            if (n <= 0) throw IllegalStateException("地址无内容")
        }
    }
}

sealed interface UserApiInitState {
    object Idle : UserApiInitState
    object Loading : UserApiInitState
    data class Ready(val sourceInfo: JSONObject?, val scriptName: String) : UserApiInitState
    data class Failed(val error: String) : UserApiInitState
}
