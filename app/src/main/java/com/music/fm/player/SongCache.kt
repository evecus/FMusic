package com.music.fm.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * 歌曲缓存：音频边播边存（media3 [SimpleCache]，只下载一次），歌词与封面地址存成小文件。
 *
 * - 只有**完整**缓存的歌曲才会被直接使用（[cachedUrl]），半截缓存在下次联网播放前丢弃，
 *   避免把两个不同地址的数据拼在一起。
 * - 超过上限时按“最久没播放”整首清理（[trim]），正在播放的歌曲不清。
 *
 * 全部方法涉及磁盘读写，请在 IO 线程调用。一个进程内只能有一个实例。
 */
@OptIn(UnstableApi::class)
class SongCache(private val context: Context) {

    @Volatile
    var enabled = true

    @Volatile
    var maxBytes = 1024L * 1024 * 1024

    private val root = File(context.cacheDir, "song_cache")
    private val metaDir = File(root, "meta")

    /** 缓存 key → 音频地址 */
    private val urls = context.getSharedPreferences("song_cache_urls", Context.MODE_PRIVATE)

    /** 缓存 key → 最近播放时间 */
    private val usedAt = context.getSharedPreferences("song_cache_used", Context.MODE_PRIVATE)

    private val cache by lazy {
        SimpleCache(File(root, "audio"), NoOpCacheEvictor(), StandaloneDatabaseProvider(context))
    }

    /** 带缓存 key 的请求走缓存，其余直连 */
    fun dataSourceFactory(upstream: DataSource.Factory): DataSource.Factory {
        val cached by lazy {
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(upstream)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }
        return DataSource.Factory {
            RoutingDataSource(upstream.createDataSource()) { cached.createDataSource() }
        }
    }

    /** 把整首歌下载进缓存的写入器（预缓存用）：已有的部分不会重复下载 */
    fun writer(key: String, url: String): CacheWriter {
        val source = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context))
            .createDataSource()
        val spec = DataSpec.Builder().setUri(url).setKey(key).build()
        return CacheWriter(source, spec, null, null)
    }

    /** 已完整缓存时返回当时的音频地址，否则 null */
    @Synchronized
    fun cachedUrl(key: String): String? {
        if (!enabled) return null
        val url = urls.getString(key, null) ?: return null
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        if (length <= 0 || !cache.isCached(key, 0, length)) return null
        usedAt.edit().putLong(key, System.currentTimeMillis()).apply()
        return url
    }

    /** 开始联网缓存一首歌：丢掉旧的半截数据并记下地址 */
    @Synchronized
    fun begin(key: String, url: String) {
        cache.removeResource(key)
        record(key, url)
    }

    /** 记下地址但保留已下载的数据（续用预缓存时） */
    @Synchronized
    fun record(key: String, url: String) {
        urls.edit().putString(key, url).apply()
        usedAt.edit().putLong(key, System.currentTimeMillis()).apply()
    }

    @Synchronized
    fun remove(key: String) {
        cache.removeResource(key)
        urls.edit().remove(key).apply()
        usedAt.edit().remove(key).apply()
    }

    /** 超过上限时从最久没播放的开始删，先删音频，仍超出再删歌词等小文件 */
    @Synchronized
    fun trim(vararg keep: String?) {
        var total = size()
        if (total <= maxBytes) return
        for (key in cache.keys.toList().sortedBy { usedAt.getLong(it, 0L) }) {
            if (total <= maxBytes) return
            if (key in keep) continue
            total -= cache.getCachedSpans(key).sumOf { it.length }
            remove(key)
        }
        for (file in metaDir.listFiles().orEmpty().sortedBy { it.lastModified() }) {
            if (total <= maxBytes) return
            total -= file.length()
            file.delete()
        }
    }

    /** 当前占用字节数 */
    @Synchronized
    fun size(): Long = cache.cacheSpace + metaDir.listFiles().orEmpty().sumOf { it.length() }

    @Synchronized
    fun clear() {
        cache.keys.toList().forEach { cache.removeResource(it) }
        metaDir.deleteRecursively()
        urls.edit().clear().apply()
        usedAt.edit().clear().apply()
    }

    fun readText(name: String): String? {
        if (!enabled) return null
        return runCatching { metaFile(name).takeIf { it.isFile }?.readText() }.getOrNull()
    }

    fun writeText(name: String, text: String) {
        if (!enabled) return
        runCatching {
            metaDir.mkdirs()
            metaFile(name).writeText(text)
        }
    }

    private fun metaFile(name: String) = File(metaDir, Uri.encode(name))

    private class RoutingDataSource(
        private val direct: DataSource,
        createCached: () -> DataSource,
    ) : DataSource {
        private val listeners = mutableListOf<TransferListener>()
        private val cached by lazy {
            createCached().also { source -> listeners.forEach { source.addTransferListener(it) } }
        }
        private var active: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            listeners += transferListener
            direct.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val source = if (dataSpec.key != null) cached else direct
            active = source
            return source.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            checkNotNull(active).read(buffer, offset, length)

        override fun getUri(): Uri? = active?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            active?.responseHeaders ?: emptyMap()

        override fun close() {
            try {
                active?.close()
            } finally {
                active = null
            }
        }
    }
}
