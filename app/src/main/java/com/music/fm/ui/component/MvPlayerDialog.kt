package com.music.fm.ui.component

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.theme.LumioPrimary
import kotlinx.coroutines.delay

/**
 * 全屏 MV 播放弹窗（对齐 mobile VideoPlayerModal）：
 * 顶部标题栏 + 底部控制条（进度、快退、播放/暂停、快进），播放中无操作 4 秒后自动隐藏。
 *
 * 遥控器：控制条隐藏时，确定键播放/暂停，左右键快退/快进 10 秒，上下键唤出控制条；
 * 控制条显示时方向键在按钮间移动，返回键先收起控制条，再按一次退出。媒体键始终可用。
 */
@Composable
fun MvPlayerDialog(
    url: String,
    title: String,
    startPositionMs: Long,
    startPlaying: Boolean,
    onSaveProgress: (positionMs: Long, playing: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val adaptive = LocalAdaptive.current
    var showControls by remember { mutableStateOf(true) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url), startPositionMs)
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
            playWhenReady = startPlaying
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            onSaveProgress(player.currentPosition, player.playWhenReady)
            player.release()
        }
    }

    // 手机 / 平板：打开时横屏（两个横向都可），关闭后恢复跟随系统
    DisposableEffect(Unit) {
        var ctx: Context = context
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        val activity = ctx as? Activity
        val isTelevision = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        if (!isTelevision) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        onDispose {
            // 本应用其它地方不锁定方向，原方向即 UNSPECIFIED；重建过程中保持横屏
            if (!isTelevision && activity?.isChangingConfigurations == false) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    var isPlaying by remember { mutableStateOf(startPlaying) }
    var buffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    /** 拖动进度条时的目标位置；null = 未在拖动 */
    var seeking by remember { mutableStateOf<Float?>(null) }
    /** 每次操作 +1，用于重新计时自动隐藏 */
    var interaction by remember { mutableStateOf(0) }
    /** 已在按下时处理掉的按键：连同它的抬起事件一起吞掉，避免再触发按钮点击 */
    var consumedKey by remember { mutableStateOf<Key?>(null) }
    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                isPlaying = p.playWhenReady && p.playbackState != Player.STATE_ENDED
                buffering = p.playbackState == Player.STATE_BUFFERING
                if (p.playbackState == Player.STATE_ENDED) showControls = true
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0)
            durationMs = player.duration.coerceAtLeast(0) // 未知时长是负数
            delay(500)
        }
    }

    // 控制条自动隐藏：仅播放中且没在拖动进度时
    LaunchedEffect(showControls, isPlaying, interaction, seeking == null) {
        if (showControls && isPlaying && seeking == null) {
            delay(4000)
            showControls = false
        }
    }

    fun togglePlay() {
        interaction++
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0)
            player.play()
        } else if (player.playWhenReady) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        interaction++
        var target = (player.currentPosition + deltaMs).coerceAtLeast(0)
        if (player.duration > 0) target = target.coerceAtMost(player.duration)
        player.seekTo(target)
        positionMs = target
    }

    fun handleKey(event: KeyEvent): Boolean {
        val key = event.key
        if (event.type == KeyEventType.KeyUp) {
            if (key != consumedKey) return false
            consumedKey = null
            return true
        }
        if (event.type != KeyEventType.KeyDown) return false
        interaction++
        // 长按产生的重复事件：左右键继续快退 / 快进
        if (key == consumedKey) {
            if (key == Key.DirectionLeft || key == Key.MediaRewind) seekBy(-10_000)
            if (key == Key.DirectionRight || key == Key.MediaFastForward) seekBy(10_000)
            return true
        }
        val hidden = !showControls
        when {
            key == Key.MediaPlayPause -> togglePlay()
            key == Key.MediaPlay -> player.play()
            key == Key.MediaPause -> player.pause()
            key == Key.MediaRewind -> seekBy(-10_000)
            key == Key.MediaFastForward -> seekBy(10_000)
            hidden && (key == Key.DirectionCenter || key == Key.Enter ||
                key == Key.NumPadEnter || key == Key.Spacebar) -> togglePlay()
            hidden && key == Key.DirectionLeft -> seekBy(-10_000)
            hidden && key == Key.DirectionRight -> seekBy(10_000)
            hidden && (key == Key.DirectionUp || key == Key.DirectionDown) -> Unit
            else -> return false
        }
        consumedKey = key
        showControls = true
        return true
    }

    Dialog(
        // TV 返回键：控制条显示中先收起，再按一次退出
        onDismissRequest = { if (adaptive.isTv && showControls) showControls = false else onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // 弹窗是独立窗口，要对它单独隐藏状态栏和导航栏（从边缘滑动可临时唤出）
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            // 画面延伸进刘海 / 挖孔区域
            if (Build.VERSION.SDK_INT >= 28) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        // 显示时焦点给播放键（TV）；隐藏时收回到画面上，继续接收按键
        LaunchedEffect(showControls) {
            delay(80)
            runCatching {
                if (!showControls) rootFocus.requestFocus()
                else if (adaptive.isTv) playFocus.requestFocus()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .focusRequester(rootFocus)
                .onPreviewKeyEvent(::handleKey)
                .focusable()
                .tvKeepFocus(),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                        keepScreenOn = true
                        isFocusable = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // 点击画面切换控制条显示
            Box(
                Modifier
                    .fillMaxSize()
                    // 只响应触摸，不参与遥控器焦点
                    .pointerInput(Unit) { detectTapGestures { showControls = !showControls } },
            )

            if (buffering) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
            }

            // 顶部栏：返回 + 标题
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent),
                            )
                        )
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(
                            horizontal = if (adaptive.isTv) 40.dp else 8.dp,
                            vertical = if (adaptive.isTv) 20.dp else 8.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // TV 无界面返回按钮，遥控器返回键关闭弹窗
                    if (!adaptive.isTv) {
                        LxIconButton(
                            onClick = onDismiss,
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        title,
                        color = Color.White,
                        style = if (adaptive.isTv) MaterialTheme.typography.titleLarge
                        else MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 底部控制条：进度 + 快退 / 播放暂停 / 快进
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                            )
                        )
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(
                            horizontal = if (adaptive.isTv) 40.dp else 16.dp,
                            vertical = if (adaptive.isTv) 24.dp else 12.dp,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val shownMs = seeking?.toLong() ?: positionMs
                        Text(formatMvTime(shownMs), color = Color.White, fontSize = 13.sp)
                        if (adaptive.isTv) {
                            ThinProgressLine(
                                progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                                modifier = Modifier.weight(1f),
                                dotRadius = 6.dp,
                            )
                        } else {
                            ThinSeekSlider(
                                value = seeking ?: positionMs.toFloat(),
                                onValueChange = { seeking = it },
                                onValueChangeFinished = {
                                    seeking?.let {
                                        player.seekTo(it.toLong())
                                        positionMs = it.toLong()
                                    }
                                    seeking = null
                                },
                                valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Text(formatMvTime(durationMs), color = Color.White, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                    ) {
                        MvControlButton(Icons.Default.FastRewind, "快退 10 秒", 48.dp) { seekBy(-10_000) }
                        MvControlButton(
                            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            description = if (isPlaying) "暂停" else "播放",
                            size = 64.dp,
                            modifier = Modifier.focusRequester(playFocus),
                            onClick = ::togglePlay,
                        )
                        MvControlButton(Icons.Default.FastForward, "快进 10 秒", 48.dp) { seekBy(10_000) }
                    }
                }
            }
        }
    }
}

/** MV 控制按钮：黑底上用半透明白圆底，聚焦时变主色，图标保持白色 */
@Composable
private fun MvControlButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.18f),
        focusedColor = LumioPrimary,
        contentColor = Color.White,
        contentAlignment = Alignment.Center,
        focusedScale = 1.12f,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

private fun formatMvTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

/** MV 加载中的全屏提示弹窗 */
@Composable
fun MvLoadingDialog(text: String) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.8f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 40.dp, vertical = 28.dp),
            ) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(16.dp))
                Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
