package com.music.fm.player

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.fm.data.SettingsRepository
import com.music.fm.data.model.LyricInfo
import com.music.fm.data.model.MusicInfo
import com.music.fm.data.model.MusicUrl
import com.music.fm.data.model.Qualitys
import com.music.fm.js.UserApiController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

enum class PlayMode { LIST_LOOP, SHUFFLE, SINGLE_LOOP }

data class PlayerUiState(
    val current: MusicInfo? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playMode: PlayMode = PlayMode.LIST_LOOP,
    val queue: List<MusicInfo> = emptyList(),
    val currentIndex: Int = -1,
    val loading: Boolean = false,
    val error: String? = null,
    /** 状态提示（如「尝试切换到其他来源...」，对齐 lx setStatusText） */
    val statusText: String? = null,
    val quality: String = Qualitys.Q128,
)

/**
 * 播放仓库：MediaController 连接 PlaybackService，管理播放队列、
 * 取 URL 播放（经 [UserApiController]）、播放模式与进度轮询。
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerRepository(
    private val context: Context,
    private val jsController: UserApiController,
    private val settingsRepository: SettingsRepository,
    private val songCache: SongCache,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var controller: MediaController? = null

    private val queue = mutableListOf<MusicInfo>()
    private var currentIndex = -1

    /** 换源进行中标记：防止取 URL 失败与 Media3 播放错误回调重复触发 */
    @Volatile
    private var togglingSource = false

    /** 播放请求序号：切歌后旧请求的异步结果一律丢弃（对齐 lx diffCurrentMusicInfo） */
    @Volatile
    private var playToken = 0L

    /** 已自动换源过的歌曲 key：同一首歌最多自动换源一次，避免错误循环 */
    @Volatile
    private var lastToggledKey: String? = null

    /** 当前播放项使用的缓存 key（未走缓存时为 null），以及是否整首来自缓存 */
    @Volatile
    private var playingCacheKey: String? = null

    @Volatile
    private var playingFromCache = false

    /** 随机模式下提前抽好的下一首，保证预缓存的就是实际要播的 */
    @Volatile
    private var plannedNext: Int? = null

    private val prefetchEnabled = MutableStateFlow(false)

    /** 正在（或最近一次）预缓存的歌曲 */
    private class Prefetch(val key: String, val url: String, val writer: CacheWriter, val job: Job)

    @Volatile
    private var prefetch: Prefetch? = null

    init {
        connectController()
        scope.launch {
            settingsRepository.settings
                .map { Triple(it.cacheEnabled, it.cacheMaxMb, it.prefetchNext) }
                .distinctUntilChanged()
                .collect { (enabled, maxMb, prefetchNext) ->
                    songCache.enabled = enabled
                    songCache.maxBytes = maxMb * 1024L * 1024
                    prefetchEnabled.value = enabled && prefetchNext
                    withContext(Dispatchers.IO) {
                        runCatching { songCache.trim(playingCacheKey, prefetch?.key) }
                    }
                }
        }
        scope.launch {
            // 切歌、换模式、换音质、开关变化时重新决定预缓存谁；collectLatest 会取消上一次
            combine(uiState, prefetchEnabled) { state, on ->
                listOf(on, playToken, state.playMode, state.quality, state.loading)
            }.distinctUntilChanged().collectLatest { prefetchNextSong() }
        }
        scope.launch {
            val settings = settingsRepository.settings.first()
            _uiState.value = _uiState.value.copy(
                quality = settings.defaultQuality,
                // 恢复上次保存的播放顺序
                playMode = PlayMode.entries.firstOrNull { it.name == settings.playMode }
                    ?: _uiState.value.playMode,
            )
        }
        scope.launch { pollProgress() }
    }

    private fun connectController() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        // 回调必须在应用主线程：MediaController 方法非主线程调用会抛 IllegalStateException
        future.addListener({
            try {
                controller = future.get().also { it.addListener(playerListener) }
            } catch (e: Exception) {
                android.util.Log.w("PlayerRepository", "media controller connect failed", e)
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(context))
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) onTrackEnded()
            syncState()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // 新歌还没装进播放器时，通知栏 / 耳机按键的「播放」会放出上一首，直接按住
            if (isPlaying && isStaleItem()) controller?.pause()
            syncState()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            // 暂停时不再轮询，seek 后需要主动刷新一次进度
            syncState()
        }

        override fun onPlayerError(error: PlaybackException) {
            // 切歌后上一首的错误直接忽略，避免误触发新歌换源
            if (isStaleItem()) return
            // 出错的缓存数据不能留着；如果本来放的就是缓存，删掉后联网重取
            val badKey = playingCacheKey
            val wasCached = playingFromCache
            playingCacheKey = null
            playingFromCache = false
            if (badKey != null) {
                val token = playToken
                scope.launch(Dispatchers.Main.immediate) {
                    withContext(Dispatchers.IO) { runCatching { songCache.remove(badKey) } }
                    if (wasCached && token == playToken) playCurrent()
                }
                if (wasCached) return
            }
            _uiState.value = _uiState.value.copy(error = error.message ?: "播放失败")
            // 播放中 URL 失效（403/下线/网络断）也触发自动换源；同一首只换一次
            val cur = _uiState.value.current
            if (cur != null && !togglingSource && lastToggledKey != cur.uniqueKey) {
                lastToggledKey = cur.uniqueKey
                playWithToggleSource(cur, _uiState.value.quality)
            }
            syncState()
        }
    }

    // ── 播放控制 ──────────────────────────────────────────────────

    /** 播放列表（点击某首时传入索引） */
    fun playList(list: List<MusicInfo>, index: Int) {
        if (list.isEmpty()) return
        queue.clear()
        queue.addAll(list)
        currentIndex = index.coerceIn(list.indices)
        playCurrent()
    }

    fun togglePlay() {
        scope.launch(Dispatchers.Main.immediate) {
            val c = controller ?: return@launch
            when {
                c.isPlaying -> c.pause()
                // 正在取新歌地址：忽略，加载完成后会自动播放
                _uiState.value.loading -> Unit
                // 播放器里没有歌，或还停在上一首（新歌加载失败）：重新加载当前歌曲
                c.mediaItemCount == 0 || isStaleItem() -> playCurrent()
                else -> c.play()
            }
        }
    }

    /** 暂停当前歌曲（播放 MV 前调用，避免歌曲与 MV 同时出声） */
    fun pause() {
        scope.launch(Dispatchers.Main.immediate) {
            controller?.pause()
        }
    }

    /**
     * 停止播放并释放播放服务（TV 连按两次返回键退出应用时用）：
     * 停止 MediaController、清空队列并停掉 PlaybackService，确保不再后台播放。
     */
    fun stopPlayback() {
        scope.launch(Dispatchers.Main.immediate) {
            controller?.let { c ->
                runCatching {
                    c.stop()
                    c.clearMediaItems()
                    c.release()
                }
            }
            controller = null
            queue.clear()
            currentIndex = -1
            _uiState.value = _uiState.value.copy(
                current = null,
                queue = emptyList(),
                isPlaying = false,
                loading = false,
                positionMs = 0,
                durationMs = 0,
            )
            runCatching {
                context.stopService(android.content.Intent(context, PlaybackService::class.java))
            }
        }
    }

    fun next() {
        if (queue.isEmpty()) return
        when (_uiState.value.playMode) {
            PlayMode.SINGLE_LOOP -> playCurrent()
            PlayMode.SHUFFLE -> {
                currentIndex = plannedNext?.takeIf { it in queue.indices && it != currentIndex }
                    ?: randomIndex(queue.size, currentIndex)
                playCurrent()
            }
            PlayMode.LIST_LOOP -> {
                currentIndex = (currentIndex + 1) % queue.size
                playCurrent()
            }
        }
    }

    private fun randomIndex(size: Int, exclude: Int): Int =
        if (size == 1) 0 else ((0 until size) - exclude).random()

    fun previous() {
        if (queue.isEmpty()) return
        scope.launch(Dispatchers.Main.immediate) {
            val c = controller
            if (c != null && c.currentPosition > 3000) {
                c.seekTo(0)
            } else {
                currentIndex = if (currentIndex - 1 < 0) queue.size - 1 else currentIndex - 1
                playCurrent()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        scope.launch(Dispatchers.Main.immediate) {
            controller?.seekTo(positionMs.coerceAtLeast(0))
        }
    }

    fun setPlayMode(mode: PlayMode) {
        _uiState.value = _uiState.value.copy(playMode = mode)
        // Main.immediate：按点击顺序写入，连续快速切换时最后保存的就是最后选的
        scope.launch(Dispatchers.Main.immediate) { settingsRepository.setPlayMode(mode.name) }
    }

    fun cyclePlayMode() {
        val next = when (_uiState.value.playMode) {
            PlayMode.LIST_LOOP -> PlayMode.SHUFFLE
            PlayMode.SHUFFLE -> PlayMode.SINGLE_LOOP
            PlayMode.SINGLE_LOOP -> PlayMode.LIST_LOOP
        }
        setPlayMode(next)
    }

    fun setQuality(quality: String) {
        scope.launch { settingsRepository.setDefaultQuality(quality) }
        _uiState.value = _uiState.value.copy(quality = quality)
        // 重新取当前曲目 URL 生效
        if (currentIndex in queue.indices) playCurrent()
    }

    fun consumeError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    // ── 内部 ──────────────────────────────────────────────────────

    private fun onTrackEnded() {
        next()
    }

    private fun playCurrent() {
        val info = queue.getOrNull(currentIndex) ?: return
        lastToggledKey = null
        togglingSource = false
        playingCacheKey = null
        playingFromCache = false
        plannedNext = null
        val token = ++playToken
        _uiState.value = _uiState.value.copy(
            current = info,
            loading = true,
            error = null,
            statusText = null,
            queue = queue.toList(),
            currentIndex = currentIndex,
            isPlaying = false,
            positionMs = 0,
            durationMs = 0,
        )
        // 切歌立即停掉上一首，新歌取到地址并缓冲好后再播。
        // 用 pause 而不是 stop / clearMediaItems：后两者会让通知栏的播放控制消失
        scope.launch(Dispatchers.Main.immediate) { controller?.pause() }
        scope.launch {
            val quality = _uiState.value.quality
            try {
                val key = cacheKey(info, quality)
                // 已完整缓存：直接播放，不请求播放地址
                val cachedUrl = withContext(Dispatchers.IO) {
                    runCatching { songCache.cachedUrl(key) }.getOrNull()
                }
                // 预缓存到一半就切过来了：停掉预缓存，沿用同一地址接着下
                val partial = prefetch?.takeIf { it.key == key && cachedUrl == null && songCache.enabled }
                prefetch?.takeIf { it.key == key }?.let { p ->
                    p.writer.cancel()
                    withTimeoutOrNull(1000) { p.job.join() }
                    prefetch = null
                }
                val readyUrl = cachedUrl ?: partial?.url
                val musicUrl = readyUrl?.let { MusicUrl(quality, it) } ?: fetchMusicUrl(info, quality)
                if (token != playToken) return@launch
                if (readyUrl != null) {
                    if (partial != null) {
                        withContext(Dispatchers.IO) { runCatching { songCache.record(key, readyUrl) } }
                    }
                    playingCacheKey = key
                    // 地址不是刚取的：出错时删掉缓存重新取
                    playingFromCache = true
                } else {
                    playingCacheKey = beginCache(key, musicUrl)
                }
                startPlayback(info, musicUrl, playingCacheKey)
                _uiState.value = _uiState.value.copy(loading = false)
            } catch (e: Throwable) {
                if (token != playToken) return@launch
                // 自动换源（对齐 lx-music）：取播放地址失败后到其它音乐平台找同首歌重试
                playWithToggleSource(info, quality, token)
            }
        }
    }

    private suspend fun fetchMusicUrl(info: MusicInfo, quality: String): MusicUrl {
        val urlJson = withContext(Dispatchers.IO) {
            jsController.musicUrl(info.source, info.toJson(), quality)
        }
        val musicUrl = MusicUrl.parse(urlJson)
        if (musicUrl == null || musicUrl.url.isEmpty()) {
            throw RuntimeException("获取播放地址失败")
        }
        return musicUrl
    }

    // ── 预缓存下一首 ─────────────────────────────────────────────

    private suspend fun prefetchNextSong() {
        if (!prefetchEnabled.value || _uiState.value.loading) return
        // 当前歌曲放起来几秒后再开始：不和起播抢带宽，连续切歌时也不浪费流量
        _uiState.first { it.isPlaying }
        delay(PREFETCH_DELAY_MS)

        val state = _uiState.value
        val list = state.queue
        val index = state.currentIndex
        if (index !in list.indices || list.size < 2) return
        val nextIndex = when (state.playMode) {
            PlayMode.SINGLE_LOOP -> return
            PlayMode.LIST_LOOP -> (index + 1) % list.size
            PlayMode.SHUFFLE -> plannedNext?.takeIf { it in list.indices && it != index }
                ?: randomIndex(list.size, index).also { plannedNext = it }
        }
        val info = list[nextIndex]
        val key = cacheKey(info, state.quality)
        if (key == playingCacheKey) return

        // 歌词和封面一起备好
        loadLyric(info)
        (loadPic(info) ?: info.img)?.takeIf { it.isNotBlank() }?.let { pic ->
            context.imageLoader.enqueue(ImageRequest.Builder(context).data(pic).build())
        }

        // 上一次的下载停稳后再开始，避免两个写入器抢同一份缓存
        prefetch?.let { old ->
            old.writer.cancel()
            withTimeoutOrNull(1000) { old.job.join() }
        }

        val task = withContext(Dispatchers.IO) {
            runCatching {
                if (songCache.cachedUrl(key) != null) return@runCatching null
                // 同一首预缓存过一部分就接着下
                val oldUrl = prefetch?.takeIf { it.key == key }?.url
                val url = oldUrl ?: fetchMusicUrl(info, state.quality).url
                if (oldUrl == null) songCache.begin(key, url) else songCache.record(key, url)
                songCache.trim(playingCacheKey, key)
                url to songCache.writer(key, url)
            }.getOrNull()
        } ?: return
        currentCoroutineContext().ensureActive()

        val (url, writer) = task
        // 下载放在独立协程：切到这首歌时 playCurrent 能等它停稳
        val job = scope.launch(Dispatchers.IO) {
            runCatching {
                writer.cache()
                songCache.trim(playingCacheKey, key)
            }
        }
        prefetch = Prefetch(key, url, writer, job)
        try {
            job.join()
        } finally {
            if (job.isActive) writer.cancel()
        }
    }

    private fun cacheKey(info: MusicInfo, quality: String) = "${info.uniqueKey}|$quality"

    /** 为即将联网播放的歌曲准备缓存；缓存关闭或出错时返回 null（直连播放） */
    private suspend fun beginCache(key: String, url: MusicUrl): String? = withContext(Dispatchers.IO) {
        if (!songCache.enabled) return@withContext null
        runCatching {
            songCache.begin(key, url.url)
            songCache.trim(key)
            key
        }.getOrNull()
    }

    private fun startPlayback(info: MusicInfo, url: MusicUrl, cacheKey: String?) {
        val item = buildMediaItem(info, url, cacheKey)
        val c = controller
        scope.launch(Dispatchers.Main) {
            c?.setMediaItem(item)
            c?.prepare()
            c?.play()
        }
        attachArtwork(info, url, cacheKey)
    }

    /**
     * 异步补封面：通知栏 / 锁屏 / 厂商灵动岛（如 OriginOS 流体云）都读 MediaSession 元数据里的封面。
     * 先起播不等封面；封面下载并压缩成 JPEG 字节后，用 replaceMediaItem 原位更新当前条目
     * （只改元数据，ExoPlayer 不会重新缓冲，播放不中断）。
     */
    private fun attachArtwork(info: MusicInfo, url: MusicUrl, cacheKey: String?) {
        scope.launch {
            val picUrl = loadPic(info)?.takeIf { it.isNotBlank() } ?: info.img?.takeIf { it.isNotBlank() }
                ?: return@launch
            val bytes = loadArtworkBytes(picUrl) ?: return@launch
            withContext(Dispatchers.Main) {
                val c = controller ?: return@withContext
                // 期间已切歌则丢弃
                if (c.currentMediaItem?.mediaId != info.uniqueKey) return@withContext
                c.replaceMediaItem(
                    c.currentMediaItemIndex,
                    buildMediaItem(info, url, cacheKey, artworkBytes = bytes, artworkUrl = picUrl),
                )
            }
        }
    }

    /** 下载封面并缩放到 ≤512px、压缩为 JPEG（经 Binder 传给播放服务，需控制体积） */
    private suspend fun loadArtworkBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val result = ImageLoader(context).execute(
                ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .size(512)
                    .build(),
            ) as? SuccessResult ?: return@runCatching null
            val bmp = result.drawable.toBitmap()
            java.io.ByteArrayOutputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.toByteArray()
            }
        }.getOrNull()
    }

    // ── 播放失败自动换源（移植 lx-music handleGetOnlineMusicUrl + getOnlineOtherSourceMusicUrl）──

    /**
     * 换源重试流程：
     *  1. findMusic 用「歌名 + 歌手」到其它平台搜索同首歌（SDK 内置 lx 同款匹配排序）
     *  2. 按匹配度逐个尝试，每个平台只试一次（对齐 retryedSource 去重）
     *  3. 成功 → 当前播放信息换成新平台的歌（队列条目不变，对齐 lx onToggleSource）
     *  4. 全部失败 → 提示手动切歌
     */
    private fun playWithToggleSource(failed: MusicInfo, quality: String, token: Long = playToken) {
        if (togglingSource) return
        togglingSource = true
        _uiState.value = _uiState.value.copy(
            loading = true,
            error = null,
            statusText = "尝试切换到其他来源...",
        )
        scope.launch {
            try {
                val candidatesJson = withContext(Dispatchers.IO) {
                    jsController.findMusic(failed.toJson())
                }
                if (token != playToken) return@launch
                val candidates = parseMusicInfoArray(candidatesJson)
                val triedSources = mutableSetOf(failed.source)
                for (candidate in candidates) {
                    if (token != playToken) return@launch
                    if (candidate.source in triedSources) continue
                    triedSources.add(candidate.source)
                    // 对齐 lx getPlayQuality：候选平台不支持目标音质时降级
                    for (q in candidateQualities(candidate, quality)) {
                        try {
                            val url = fetchMusicUrl(candidate, q)
                            if (token != playToken) return@launch
                            // 换源成功：标记已换过，避免新地址再失败时与 onPlayerError 循环
                            lastToggledKey = candidate.uniqueKey
                            _uiState.value = _uiState.value.copy(
                                current = candidate,
                                loading = false,
                                error = null,
                                statusText = null,
                            )
                            // 按原歌曲记缓存，下次点它直接命中，不用再换源
                            playingCacheKey = beginCache(cacheKey(failed, quality), url)
                            if (token != playToken) return@launch
                            startPlayback(candidate, url, playingCacheKey)
                            return@launch
                        } catch (_: Throwable) {
                            // 该音质取址失败，降级重试 / 继续下一个候选平台
                        }
                    }
                }
                if (token == playToken) {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        error = "自动换源失败，请手动切换其他歌曲",
                        statusText = null,
                    )
                }
            } catch (_: Throwable) {
                if (token == playToken) {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        error = "自动换源失败，请手动切换其他歌曲",
                        statusText = null,
                    )
                }
            } finally {
                if (token == playToken) togglingSource = false
            }
        }
    }

    private fun candidateQualities(candidate: MusicInfo, wanted: String): List<String> =
        com.music.fm.data.SourceToggle.candidateQualities(candidate, wanted)

    private fun parseMusicInfoArray(json: String): List<MusicInfo> =
        com.music.fm.data.SourceToggle.parseCandidates(json)

    private fun buildMediaItem(
        info: MusicInfo,
        url: MusicUrl,
        cacheKey: String?,
        artworkBytes: ByteArray? = null,
        artworkUrl: String? = null,
    ): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_MUSIC_JSON, info.toJson())
            putString(EXTRA_MUSIC_URL, url.url)
            putString(EXTRA_QUALITY, url.type.ifEmpty { _uiState.value.quality })
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(info.name)
            .setArtist(info.singer)
            .setAlbumTitle(info.albumName)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
            .apply {
                if (artworkBytes != null) {
                    setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
                if (!artworkUrl.isNullOrBlank()) setArtworkUri(android.net.Uri.parse(artworkUrl))
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(info.uniqueKey)
            .setUri(url.url)
            .setCustomCacheKey(cacheKey)
            .setMediaMetadata(metadata)
            .build()
    }

    /**
     * 进度轮询。MediaController 的方法只能在应用主线程调用
     * （Media3 会 verifyApplicationThread，否则抛 IllegalStateException），
     * 因此读取部分整体切到 Main 线程执行。
     */
    private suspend fun pollProgress() {
        while (true) {
            // 暂停 / 无播放时挂起，不再每 500ms 唤醒主线程空转；
            // 状态变化由 playerListener → syncState 驱动，恢复播放时自动继续轮询。
            if (!_uiState.value.isPlaying) {
                _uiState.first { it.isPlaying }
            }
            withContext(Dispatchers.Main.immediate) {
                val c = controller
                if (c != null && _uiState.value.current != null) {
                    val duration = c.duration
                    if (duration > 0) {
                        _uiState.value = _uiState.value.copy(
                            positionMs = c.currentPosition,
                            durationMs = duration,
                            isPlaying = c.isPlaying,
                            isBuffering = c.playbackState == Player.STATE_BUFFERING,
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isPlaying = c.isPlaying,
                            isBuffering = c.playbackState == Player.STATE_BUFFERING,
                        )
                    }
                }
            }
            delay(500)
        }
    }

    /** Player.Listener 回调本身在 Main 线程，直接读 controller 安全 */
    private fun syncState() {
        val c = controller ?: return
        _uiState.value = _uiState.value.copy(
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            // 播放器里还是上一首时，不要把它的进度写到新歌界面上
            positionMs = if (isStaleItem()) 0L else c.currentPosition,
            durationMs = if (isStaleItem()) 0L else c.duration.coerceAtLeast(0),
        )
    }

    /** 播放器里装的不是界面上的当前歌曲（新歌仍在加载或加载失败）。只能在主线程调用 */
    private fun isStaleItem(): Boolean {
        val current = _uiState.value.current ?: return false
        val loaded = controller?.currentMediaItem?.mediaId ?: return false
        return loaded != current.uniqueKey
    }

    // ── 歌词 / 封面 ───────────────────────────────────────────────

    suspend fun loadLyric(info: MusicInfo): LyricInfo? = withContext(Dispatchers.IO) {
        val name = "${info.uniqueKey}.lyric"
        songCache.readText(name)?.let { LyricInfo.parse(it) }?.let { return@withContext it }
        runCatching {
            val json = jsController.lyric(info.source, info.toJson())
            LyricInfo.parse(json)?.also { if (it.lyric.isNotBlank()) songCache.writeText(name, json) }
        }.getOrNull()
    }

    suspend fun loadPic(info: MusicInfo): String? = withContext(Dispatchers.IO) {
        val name = "${info.uniqueKey}.pic"
        songCache.readText(name)?.let { return@withContext it }
        runCatching {
            val json = jsController.pic(info.source, info.toJson())
            // pic 结果为 url 字符串
            val el = Json.parseToJsonElement(json)
            when (el) {
                is JsonPrimitive -> el.contentOrNull
                is JsonObject -> el["url"]?.jsonPrimitive?.contentOrNull
                else -> null
            }
        }.getOrNull()?.also { if (it.isNotBlank()) songCache.writeText(name, it) }
    }

    companion object {
        const val EXTRA_MUSIC_JSON = "lx_music_json"
        const val EXTRA_MUSIC_URL = "lx_music_url"
        const val EXTRA_QUALITY = "lx_quality"
        private const val PREFETCH_DELAY_MS = 3000L
    }
}
