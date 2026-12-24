package com.music.fm.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.DefaultMediaNotificationProvider
import com.music.fm.MainActivity
import com.music.fm.MusicApplication
import com.music.fm.R

/**
 * 播放服务：Media3 MediaSessionService + ExoPlayer。
 * 实际播放控制经 [PlayerRepository] 的 MediaController 完成。
 */
@UnstableApi
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val songCache = (application as MusicApplication).graph.songCache
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(songCache.dataSourceFactory(DefaultDataSource.Factory(this))),
            )
            .setHandleAudioBecomingNoisy(true)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            // 后台播放 CPU 优化（media3 1.4.1 源码实证）：
            // 默认播放中 ExoPlayer 主循环固定每 10ms 唤醒一次（每秒 100 次空转），
            // CPU 无法进入深度空闲。开启动态调度后，主循环按音频缓冲实际需要
            // 睡眠（上限 1s），缓冲将尽/seek/切歌时由 Renderer 回调立即唤醒。
            .experimentalSetDynamicSchedulingEnabled(true)
            .build()
        player = exo
        val activityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // 通知小图标：白色音符剪影（状态栏 / 灵动岛小图标需要单色透明图）
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_stat_music) },
        )
        // ExoPlayer 内只有当前一首歌，播放队列由 PlayerRepository 维护。
        // 用 ForwardingPlayer 声明「上一首 / 下一首」可用，并把它们转给 PlayerRepository，
        // 通知栏 / 流体云 / 锁屏 / 耳机按键的切歌才会按播放列表切换（否则上一首只会从头重播）。
        val queuePlayer = QueueForwardingPlayer(exo) {
            (application as MusicApplication).graph.playerRepository
        }
        mediaSession = MediaSession.Builder(this, queuePlayer)
            .setSessionActivity(activityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val session = mediaSession
        if (session == null || !session.player.playWhenReady || session.player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            release()
        }
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }
}

@UnstableApi
private class QueueForwardingPlayer(
    player: Player,
    private val repo: () -> PlayerRepository,
) : ForwardingPlayer(player) {

    private val skipCommands = Player.Commands.Builder()
        .addAll(
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
        )
        .build()

    override fun getAvailableCommands(): Player.Commands =
        Player.Commands.Builder().addAll(super.getAvailableCommands()).addAll(skipCommands).build()

    override fun isCommandAvailable(command: Int): Boolean =
        availableCommands.contains(command)

    override fun hasNextMediaItem(): Boolean = true
    override fun hasPreviousMediaItem(): Boolean = true

    override fun seekToNext() = repo().next()
    override fun seekToNextMediaItem() = repo().next()
    override fun seekToPrevious() = repo().previous()
    override fun seekToPreviousMediaItem() = repo().previous()
}
