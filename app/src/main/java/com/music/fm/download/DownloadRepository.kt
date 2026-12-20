package com.music.fm.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.music.fm.data.SettingsRepository
import com.music.fm.data.model.MusicInfo
import com.music.fm.data.model.MusicUrl
import com.music.fm.js.UserApiController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private val Context.downloadsDataStore: DataStore<Preferences> by preferencesDataStore(name = "downloads")

/**
 * 下载仓库（对齐 mobile 版 core/download.ts + downloadMv.ts）：
 *  - 单任务队列串行下载，带进度 / 速度上报
 *  - 歌曲：取 URL（经音源脚本）→ 下载 → 可选写 .lrc 歌词
 *  - MV：wy/kg 内置直链 → 下载 mp4
 *  - 存储：直接写公共目录 /sdcard/Music/fmusic（歌曲、歌词）与 /sdcard/Movie/fmusic（MV），
 *          不使用应用私有目录；需要存储权限（见 [StorageAccess]），缺权限时通过
 *          [permissionRequests] 通知界面去申请，任务标记失败可重试
 *  - 任务列表持久化，重启后未完成任务标记为失败可重试
 */
class DownloadRepository(
    private val context: Context,
    private val jsController: UserApiController,
    private val settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    /** 当前文件命名格式（订阅设置缓存，addSongTask 为非挂起调用） */
    @Volatile
    private var fileNameFormat: String = com.music.fm.data.FileNameFormats.NAME_SINGER

    private val jobs = ConcurrentHashMap<String, Job>()
    private val isProcessing = AtomicBoolean(false)

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val songDir: File get() = StorageAccess.musicDir
    private val mvDir: File get() = StorageAccess.movieDir

    /** 缺少存储权限时发出，界面层收到后去申请授权 */
    private val _permissionRequests = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
    val permissionRequests: kotlinx.coroutines.flow.SharedFlow<Unit> = _permissionRequests

    private fun ensureTargetDir(dir: File) {
        if (!StorageAccess.hasAccess(context)) {
            _permissionRequests.tryEmit(Unit)
            throw IllegalStateException("需要文件访问权限，授权后请点击重试")
        }
        if (!dir.isDirectory && !dir.mkdirs()) {
            throw IllegalStateException("无法创建下载目录：${dir.absolutePath}")
        }
    }

    init {
        scope.launch {
            settingsRepository.settings.collect { fileNameFormat = it.fileNameFormat }
        }
        scope.launch {
            val saved = context.downloadsDataStore.data.first()[TASKS_KEY]
            val list = saved?.let { DownloadTask.listFromJson(it) } ?: emptyList()
            // 重启后进行中/等待中的任务已断线，标记失败供重试
            _tasks.value = list.map {
                if (it.status == DownloadStatus.WAITING || it.status == DownloadStatus.DOWNLOADING) {
                    it.copy(status = DownloadStatus.ERROR, errorMsg = "应用已重启，请重试", speed = "")
                } else it
            }
        }
    }

    private suspend fun persist() {
        context.downloadsDataStore.edit {
            it[TASKS_KEY] = DownloadTask.listToJson(_tasks.value)
        }
    }

    private fun update(id: String, transform: (DownloadTask) -> DownloadTask) {
        synchronized(_tasks) {
            _tasks.value = _tasks.value.map { if (it.id == id) transform(it) else it }
        }
        // 持久化放后台，避免阻塞进度刷新
        scope.launch { runCatching { persist() } }
    }

    private fun find(id: String): DownloadTask? = _tasks.value.firstOrNull { it.id == id }

    // ── 添加任务 ─────────────────────────────────────────────────

    /** 添加歌曲下载任务（同 id 去重，与 mobile 一致 id = md5(id-quality)） */
    fun addSongTask(info: MusicInfo, quality: String) {
        val ext = if (quality.startsWith("flac")) "flac" else "mp3"
        val fileName = filterFileName(
            com.music.fm.data.FileNameFormats.format(fileNameFormat, info.name, info.singer),
        ) + ".$ext"
        val id = md5("${info.uniqueKey}-$quality")
        addTask(
            DownloadTask(
                id = id,
                type = DownloadTaskType.SONG,
                source = info.source,
                musicInfoJson = info.toPersistentJson().toString(),
                name = info.name,
                singer = info.singer,
                quality = quality,
                fileName = fileName,
                status = DownloadStatus.WAITING,
            ),
        )
    }

    /** 添加 MV 下载任务（id = 歌曲唯一 key，同 mobile） */
    fun addMvTask(info: MusicInfo) {
        if (info.source != "wy" && info.source != "kg") {
            setToast("该来源暂不支持下载MV")
            return
        }
        val mvId = info.mv?.takeIf { it.isNotEmpty() && !(info.source == "wy" && it == "0") }
            ?: run { setToast("该歌曲没有MV"); return }
        val fileName = filterFileName("${info.name} - ${info.singer}") + ".mp4"
        addTask(
            DownloadTask(
                id = md5("${info.uniqueKey}-mv"),
                type = DownloadTaskType.MV,
                source = info.source,
                musicInfoJson = info.toPersistentJson().toString(),
                name = info.name,
                singer = info.singer,
                quality = "",
                fileName = fileName,
                status = DownloadStatus.WAITING,
            ),
        )
    }

    private fun addTask(task: DownloadTask) {
        if (_tasks.value.any { it.id == task.id }) {
            setToast("任务已存在")
            return
        }
        synchronized(_tasks) { _tasks.value = _tasks.value + task }
        scope.launch { runCatching { persist() } }
        setToast("已加入下载队列：${task.fileName}")
        processQueue()
    }

    // ── 任务操作（暂停 / 继续 / 重试 / 删除） ─────────────────────

    fun pauseTask(id: String) {
        val task = find(id) ?: return
        if (task.status != DownloadStatus.DOWNLOADING && task.status != DownloadStatus.WAITING) return
        update(id) { it.copy(status = DownloadStatus.PAUSED, speed = "") }
        jobs[id]?.cancel()
        setToast("${task.fileName} 已暂停")
    }

    fun resumeTask(id: String) {
        val task = find(id) ?: return
        if (task.status != DownloadStatus.PAUSED) return
        update(id) {
            it.copy(
                status = DownloadStatus.WAITING,
                errorMsg = "",
                percent = 0f, downloaded = 0, total = 0, speed = "",
            )
        }
        processQueue()
    }

    fun retryTask(id: String) {
        val task = find(id) ?: return
        if (task.status != DownloadStatus.ERROR) return
        update(id) {
            it.copy(
                status = DownloadStatus.WAITING,
                errorMsg = "",
                percent = 0f, downloaded = 0, total = 0, speed = "",
            )
        }
        processQueue()
    }

    fun removeTask(id: String) {
        val task = find(id) ?: return
        if (task.status == DownloadStatus.DOWNLOADING) {
            update(id) { it.copy(status = DownloadStatus.PAUSED) }
            jobs[id]?.cancel()
        }
        // 完成的文件保留，未完成的清理（简化：公共媒体库的半截文件由 IS_PENDING 自动失效）
        synchronized(_tasks) { _tasks.value = _tasks.value.filterNot { it.id == id } }
        scope.launch { runCatching { persist() } }
        processQueue()
    }

    fun clearCompleted() {
        synchronized(_tasks) {
            _tasks.value = _tasks.value.filterNot { it.status == DownloadStatus.COMPLETED }
        }
        scope.launch { runCatching { persist() } }
    }

    // ── 队列调度（单任务串行，同 mobile processQueue） ────────────

    private fun processQueue() {
        if (!isProcessing.compareAndSet(false, true)) return
        scope.launch {
            try {
                while (true) {
                    val task = _tasks.value.firstOrNull { it.status == DownloadStatus.WAITING }
                        ?: break
                    runTask(task)
                }
            } finally {
                isProcessing.set(false)
            }
            // 执行期间新加入的任务再拉起一轮
            if (_tasks.value.any { it.status == DownloadStatus.WAITING }) processQueue()
        }
    }

    private suspend fun runTask(task: DownloadTask) {
        update(task.id) { it.copy(status = DownloadStatus.DOWNLOADING, errorMsg = "", speed = "") }
        val job = scope.launch {
            try {
                when (task.type) {
                    DownloadTaskType.SONG -> downloadSong(task)
                    DownloadTaskType.MV -> downloadMv(task)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                // 用户主动暂停导致的取消，不标记失败
                if (find(task.id)?.status != DownloadStatus.PAUSED) {
                    update(task.id) { it.copy(status = DownloadStatus.ERROR, errorMsg = e.message ?: "下载失败", speed = "") }
                    setToast("${task.fileName} 下载失败：${e.message}")
                }
            }
        }
        jobs[task.id] = job
        try {
            job.join()
        } finally {
            jobs.remove(task.id)
        }
    }

    // ── 歌曲下载 ─────────────────────────────────────────────────

    /** 取到的下载地址：实际使用的音源 / 音质（换源或降级后与任务原值不同） */
    private class ResolvedUrl(val url: String, val source: String, val quality: String)

    private fun fetchSongUrl(source: String, musicInfoJson: String, quality: String): String {
        val urlJson = jsController.musicUrl(source, musicInfoJson, quality)
        val url = MusicUrl.parse(urlJson)?.url
        if (url.isNullOrEmpty()) throw IllegalStateException("获取下载地址失败")
        return url
    }

    /**
     * 取下载地址：
     *  1. 原音源 + 原音质，失败重试（最多 3 次，间隔 800ms × 次数）；
     *  2. 仍失败且开启「自动换源」→ 到其它平台找同一首歌，逐个平台尝试，每个平台只试一次，
     *     音质按「目标音质 → 候选平台支持的更低高品质（最接近）→ 128k」降级。
     */
    private suspend fun resolveSongUrl(task: DownloadTask, autoToggle: Boolean): ResolvedUrl {
        val firstError: Throwable = try {
            val url = retryOption("获取下载地址") {
                fetchSongUrl(task.source, task.musicInfoJson, task.quality)
            }
            return ResolvedUrl(url, task.source, task.quality)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            e
        }
        if (!autoToggle) throw firstError

        update(task.id) { it.copy(speed = "正在切换音源…") }
        val failedInfoJson = runCatching {
            MusicInfo.parse(
                kotlinx.serialization.json.Json.parseToJsonElement(task.musicInfoJson).jsonObject,
                task.source,
            )?.toJson()
        }.getOrNull() ?: task.musicInfoJson
        val candidates = try {
            com.music.fm.data.SourceToggle.parseCandidates(jsController.findMusic(failedInfoJson))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            android.util.Log.w("DownloadRepository", "查找其它音源失败", e)
            emptyList()
        }
        val tried = mutableSetOf(task.source)
        for (candidate in candidates) {
            if (!tried.add(candidate.source)) continue
            for (q in com.music.fm.data.SourceToggle.candidateQualities(candidate, task.quality)) {
                try {
                    val url = fetchSongUrl(candidate.source, candidate.toJson(), q)
                    val label = com.music.fm.data.model.Sources.label(candidate.source)
                    setToast(
                        if (q == task.quality) "原音源获取失败，已切换到 $label 下载"
                        else "原音源获取失败，已切换到 $label 下载（音质降级为 ${com.music.fm.data.model.Qualitys.label(q)}）",
                    )
                    return ResolvedUrl(url, candidate.source, q)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    android.util.Log.w("DownloadRepository", "换源 ${candidate.source}/$q 取址失败", e)
                }
            }
        }
        throw IllegalStateException("获取下载地址失败：原音源重试 3 次及切换其它音源均失败")
    }

    private suspend fun downloadSong(originTask: DownloadTask) = withContext(Dispatchers.IO) {
        // 先检查权限与目录，避免下完整首歌才发现没权限
        ensureTargetDir(songDir)
        val settings = settingsRepository.settings.first()
        val resolved = resolveSongUrl(originTask, settings.autoToggleSourceDownload)
        val url = resolved.url
        // 音质降级后扩展名要跟着变（flac → mp3），否则文件内容与扩展名不符
        val task = if (resolved.quality != originTask.quality) {
            val ext = if (resolved.quality.startsWith("flac")) "flac" else "mp3"
            val newName = originTask.fileName.substringBeforeLast('.') + ".$ext"
            originTask.copy(quality = resolved.quality, fileName = newName)
        } else originTask
        update(task.id) { it.copy(speed = "") }

        // 1. 先下载到缓存临时文件（临时文件保留真实扩展名，供标签库识别格式）
        val tmp = File(context.cacheDir, task.fileName)
        try {
            downloadToFile(task, url, resolved.source) { tmp.outputStream() }

            // 2. 写入标签 / 封面 / 内嵌歌词（失败影响提示，不中断下载）
            // 歌词只取一次：内嵌歌词与 .lrc 文件共用（对齐 lx handleMetadata：mergeLyrics 后复用）
            var lyricContent: String? = null
            if (settings.writeEmbeddedLyric || settings.downloadLyric) {
                lyricContent = runCatching { retryOption("歌词写入") { fetchMergedLyric(task, settings.writeRomaLyric) } }
                    .onFailure {
                        android.util.Log.w("DownloadRepository", "获取歌词失败", it)
                        setToast("歌词写入失败：${it.message}")
                    }.getOrNull()
            }
            if (settings.writeTags || settings.writeCover || (settings.writeEmbeddedLyric && lyricContent != null)) {
                runCatching { retryOption("标签写入") { writeAudioMetadata(tmp, task, settings, lyricContent) } }
                    .onSuccess { coverErr ->
                        // 封面失败不重试（标签与歌词已写入）
                        if (coverErr != null) {
                            android.util.Log.w("DownloadRepository", "封面写入失败", coverErr)
                            setToast("封面写入失败：${coverErr.message}")
                        }
                    }
                    .onFailure {
                        android.util.Log.w("DownloadRepository", "写入标签失败", it)
                        setToast("写入歌曲信息失败：${it.message}")
                    }
            }

            // 3. 落盘到 /sdcard/Music/fmusic
            ensureTargetDir(songDir)
            val file = File(songDir, task.fileName)
            tmp.copyTo(file, overwrite = true)
            scanFile(file)

            // 4. 歌词文件
            if (settings.downloadLyric && lyricContent != null) {
                runCatching { downloadLyric(task, lyricContent) }
                    .onFailure {
                        android.util.Log.w("DownloadRepository", "保存歌词文件失败", it)
                        setToast("保存歌词文件失败：${it.message}")
                    }
            }
        } finally {
            runCatching { tmp.delete() }
        }
        // 换源 / 降级后的实际音质与文件名在完成时才写回；中途失败重试仍按用户原本选的音质从头来
        update(task.id) {
            it.copy(
                status = DownloadStatus.COMPLETED, percent = 1f, speed = "",
                quality = task.quality, fileName = task.fileName,
            )
        }
        setToast("${task.fileName} 下载完成!")
    }

    /**
     * 用 jaudiotagger 把标题/歌手/专辑、封面、歌词写入音频文件。
     * mp3（128k/320k）写 ID3v2，flac 写 Vorbis Comment + Picture，按扩展名自动识别。
     */
    private suspend fun writeAudioMetadata(
        file: File,
        task: DownloadTask,
        settings: com.music.fm.data.AppSettings,
        lyricContent: String?,
    ): Throwable? = withContext(Dispatchers.IO) {
        val info = MusicInfo.parse(
            kotlinx.serialization.json.Json.parseToJsonElement(task.musicInfoJson).jsonObject,
            task.source,
        ) ?: return@withContext null
        val audio = org.jaudiotagger.audio.AudioFileIO.read(file)
        val tag = audio.tag ?: audio.createDefaultTag()

        if (settings.writeTags) {
            tag.setField(org.jaudiotagger.tag.FieldKey.TITLE, info.name)
            tag.setField(org.jaudiotagger.tag.FieldKey.ARTIST, info.singer.ifEmpty { "未知歌手" })
            info.albumName?.takeIf { it.isNotEmpty() }?.let {
                tag.setField(org.jaudiotagger.tag.FieldKey.ALBUM, it)
            }
        }

        // 各项相互隔离：封面失败不影响标签 / 歌词的写入，最后统一上报（对齐 lx 分项处理）
        var coverError: Throwable? = null
        if (settings.writeCover) {
            try {
                val coverUrl = runCatching {
                    val json = jsController.pic(info.source, info.toJson())
                    val el = kotlinx.serialization.json.Json.parseToJsonElement(json)
                    when (el) {
                        is kotlinx.serialization.json.JsonPrimitive -> el.contentOrNull
                        is kotlinx.serialization.json.JsonObject ->
                            el["url"]?.jsonPrimitive?.contentOrNull
                        else -> null
                    }
                }.getOrNull()?.takeIf { it.startsWith("http") } ?: info.img
                if (coverUrl.isNullOrEmpty()) throw IllegalStateException("未获取到封面地址")
                val coverBytes = fetchBytes(coverUrl)
                if (coverBytes == null || coverBytes.size <= 4) throw IllegalStateException("封面下载失败")
                val mime = detectImageMime(coverBytes) ?: "image/jpeg"
                val ext = if (mime == "image/png") "png" else "jpg"
                val coverFile = File(context.cacheDir, "cover_tmp.$ext")
                try {
                    coverFile.writeBytes(coverBytes)
                    val artwork = org.jaudiotagger.tag.images.ArtworkFactory.createArtworkFromFile(coverFile)
                    artwork.mimeType = mime
                    tag.deleteArtworkField()
                    tag.setField(artwork)
                } finally {
                    runCatching { coverFile.delete() }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                coverError = e
            }
        }

        if (settings.writeEmbeddedLyric && !lyricContent.isNullOrEmpty()) {
            // 先清掉旧歌词字段，避免重复写入（重试时尤其需要）
            runCatching { tag.deleteField(org.jaudiotagger.tag.FieldKey.LYRICS) }
            tag.setField(org.jaudiotagger.tag.FieldKey.LYRICS, lyricContent)
        }

        audio.tag = tag
        org.jaudiotagger.audio.AudioFileIO.write(audio)
        coverError
    }

    /** 下载封面等小文件，复用 OkHttp */
    private fun fetchBytes(url: String): ByteArray? = runCatching {
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.bytes()
        }
    }.getOrNull()

    /** 按文件魔数判断图片类型 */
    private fun detectImageMime(b: ByteArray): String? = when {
        b.size >= 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() -> "image/jpeg"
        b.size >= 4 && b[0] == 0x89.toByte() && b[1] == 0x50.toByte() &&
            b[2] == 0x4E.toByte() && b[3] == 0x47.toByte() -> "image/png"
        b.size >= 3 && b[0] == 0x47.toByte() && b[1] == 0x49.toByte() && b[2] == 0x46.toByte() -> "image/gif"
        else -> null
    }

    // ── MV 下载 ──────────────────────────────────────────────────

    private suspend fun downloadMv(task: DownloadTask) = withContext(Dispatchers.IO) {
        val mvId = task.mvId ?: throw IllegalStateException("该歌曲没有MV")
        ensureTargetDir(mvDir)
        val urlJson = jsController.mvUrl(task.source, mvId)
        val url = com.music.fm.data.model.MusicUrl.parse(urlJson)?.url
            ?: throw IllegalStateException("获取MV下载地址失败")

        ensureTargetDir(mvDir)
        val file = File(mvDir, task.fileName)
        try {
            downloadToFile(task, url) { file.outputStream() }
        } catch (e: Throwable) {
            runCatching { file.delete() }
            throw e
        }
        scanFile(file)
        update(task.id) { it.copy(status = DownloadStatus.COMPLETED, percent = 1f, speed = "") }
        setToast("${task.fileName} MV下载完成!")
    }

    // ── 通用下载（带进度上报） ────────────────────────────────────

    private suspend fun downloadToFile(
        task: DownloadTask,
        url: String,
        /** 实际取到地址的音源（换源后与 task.source 不同，UA 以实际音源为准） */
        source: String = task.source,
        makeStream: suspend () -> OutputStream,
    ) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).apply {
            // mobile 对 wy 媒体使用空 UA
            header("User-Agent", if (source == "wy") "" else DOWNLOAD_UA)
        }.build()
        http.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("无响应内容")
            val total = body.contentLength()
            var lastTime = System.currentTimeMillis()
            var lastBytes = 0L
            val out = makeStream()
            body.byteStream().use { input ->
                out.use { output ->
                    val buf = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        // 暂停/取消/任务被删除时中断写入
                        ensureActive()
                        if (find(task.id)?.status == DownloadStatus.PAUSED) {
                            throw kotlinx.coroutines.CancellationException("paused")
                        }
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        written += n
                        val now = System.currentTimeMillis()
                        if (now - lastTime >= 500) {
                            val speed = (written - lastBytes) * 1000 / (now - lastTime)
                            val percent = if (total > 0) written.toFloat() / total else 0f
                            update(task.id) {
                                it.copy(
                                    percent = percent,
                                    downloaded = written,
                                    total = if (total > 0) total else 0,
                                    speed = "${sizeFormate(speed)}/s",
                                )
                            }
                            lastBytes = written
                            lastTime = now
                        }
                    }
                    output.flush()
                    // 长度已知却没收满（连接被中途断开），视为失败，避免把半截文件当成功
                    if (total > 0 && written < total) {
                        throw IllegalStateException("下载不完整（${sizeFormate(written)}/${sizeFormate(total)}）")
                    }
                }
            }
        }
    }

    /** 元信息步骤失败重试（对齐 lx retryDownloadOption：最多 3 次，间隔 800ms × 次数） */
    private suspend fun <T> retryOption(label: String, block: suspend () -> T): T {
        var last: Throwable? = null
        for (attempt in 1..3) {
            try {
                return block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                last = e
                android.util.Log.w("DownloadRepository", "$label 失败($attempt/3)", e)
                if (attempt < 3) kotlinx.coroutines.delay(800L * attempt)
            }
        }
        throw IllegalStateException("${label}失败（已尝试 3 次）：${last?.message}")
    }

    /** 取歌词并按 lx 规则合并翻译 / 罗马音；取不到歌词时抛错（对齐 lx「未获取到可写入的歌词」） */
    private suspend fun fetchMergedLyric(task: DownloadTask, withRoma: Boolean): String =
        withContext(Dispatchers.IO) {
            val info = com.music.fm.data.model.LyricInfo.parse(
                jsController.lyric(task.source, task.musicInfoJson)
            ) ?: throw IllegalStateException("未获取到可写入的歌词")
            val merged = LrcTool.mergeLyrics(info.lyric, info.tlyric, if (withRoma) info.rlyric else null)
            if (merged.isEmpty()) throw IllegalStateException("未获取到可写入的歌词")
            merged
        }

    /** 歌词与歌曲同目录同名（.lrc） */
    private suspend fun downloadLyric(task: DownloadTask, lyric: String) = withContext(Dispatchers.IO) {
        val baseName = task.fileName.substringBeforeLast('.')
        ensureTargetDir(songDir)
        val file = File(songDir, "$baseName.lrc")
        file.writeText(lyric)
        scanFile(file)
    }

    private fun scanFile(file: File) {
        runCatching {
            val paths = arrayOf(file.absolutePath)
            val mimes = arrayOf(
                when (file.extension.lowercase()) {
                    "mp4" -> "video/mp4"
                    "flac" -> "audio/flac"
                    "lrc" -> "text/plain"
                    else -> "audio/mpeg"
                },
            )
            android.media.MediaScannerConnection.scanFile(context, paths, mimes, null)
        }
    }

    private fun audioMime(quality: String): String =
        if (quality.startsWith("flac")) "audio/flac" else "audio/mpeg"

    // ── 工具 ─────────────────────────────────────────────────────

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private fun setToast(msg: String) {
        mainHandler.post {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private val TASKS_KEY = stringPreferencesKey("download_tasks_v1")
        private const val DOWNLOAD_UA =
            "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/107.0.0.0 Mobile Safari/537.36"

        fun filterFileName(name: String): String =
            name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()

        fun md5(text: String): String =
            MessageDigest.getInstance("MD5").digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
    }
}
