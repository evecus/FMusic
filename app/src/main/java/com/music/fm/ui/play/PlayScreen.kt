package com.music.fm.ui.play

import com.music.fm.ui.theme.LumioContentBackground
import com.music.fm.ui.component.tvKeepFocus
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.music.fm.ui.component.FocusSurface
import com.music.fm.ui.theme.LumioBrandBrush
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryDark100
import com.music.fm.ui.theme.LumioPrimaryLight600
import com.music.fm.ui.theme.LumioPrimaryLight900
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.foundation.layout.widthIn
import com.music.fm.ui.component.ThinProgressLine
import com.music.fm.ui.component.ThinSeekSlider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.music.fm.data.model.MusicInfo
import com.music.fm.player.PlayMode
import com.music.fm.player.PlayerUiState
import com.music.fm.ui.component.requestFocusWhenReady
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.component.LxIconButton
import com.music.fm.ui.component.lxFocusRing
import com.music.fm.ui.component.lxFocusable
import kotlinx.coroutines.launch

/**
 * 播放页（三端自适应）：
 *  - 手机  ：中部双页横滑（第 1 页封面，第 2 页歌词逐行高亮自动滚动），支持方向键左右切页
 *  - 平板  ：左右分栏同时显示封面与歌词，无需滑动
 *  - TV    ：顶部大字歌名/歌手 + 左封面右滚动歌词；进度与全部控制按钮小尺寸单行；
 *            无界面返回按钮，遥控器返回键回到进入播放页前的页面
 * 底部为进度条 + 一行控制按钮（三端一致，播放键居中）。
 * 遥控器场景：所有控件可聚焦，进入页面自动把焦点落到播放/暂停键。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayScreen(
    state: PlayerUiState,
    extra: PlayExtraState,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onCycleMode: () -> Unit,
    onBack: () -> Unit,
    onAddToList: (MusicInfo) -> Unit,
    onDownload: (MusicInfo) -> Unit,
    onPlayQueueAt: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = state.current
    if (info == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无播放", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val adaptive = LocalAdaptive.current
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    var showQueueSheet by remember { mutableStateOf(false) }

    var seeking by remember(info.uniqueKey) { mutableFloatStateOf(0f) }
    val positionSec = (state.positionMs / 1000).toInt()
    val durationSec = (state.durationMs / 1000).toInt()

    // TV：进入播放页自动落焦点到播放/暂停键，避免遥控器没有起点
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (adaptive.isTv) runCatching { playFocus.requestFocus() }
    }

    val isTv = adaptive.isTv
    val (modeIcon, modeLabel) = when (state.playMode) {
        PlayMode.LIST_LOOP -> Icons.Default.Repeat to "列表顺序播放"
        PlayMode.SHUFFLE -> Icons.Default.Shuffle to "列表随机播放"
        PlayMode.SINGLE_LOOP -> Icons.Default.RepeatOne to "单曲循环"
    }

    Column(modifier = modifier.fillMaxSize()) {
        // ── 顶栏：TV 不显示返回按钮（遥控器返回键承担返回），歌名/歌手放大显示在封面上方 ──
        if (isTv) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 40.dp, end = 40.dp, top = 20.dp, bottom = 4.dp),
            ) {
                Text(
                    info.name,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = LumioFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    info.singer,
                    fontSize = 16.sp,
                    color = LumioFontLabel,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LxIconButton(
                    onClick = onBack,
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = LumioFontLabel,
                )
                Spacer(Modifier.size(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        info.name,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = LumioFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        info.singer,
                        fontSize = 13.sp,
                        color = LumioFontLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 封面 / 歌词切换：仅手机（平板为分栏）
                if (!adaptive.twoPane) {
                    LxIconButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(if (pagerState.currentPage == 1) 0 else 1)
                            }
                        },
                        imageVector = Icons.Default.Subtitles,
                        contentDescription = "歌词",
                        tint = if (pagerState.currentPage == 1) LumioPrimary else LumioFontLabel,
                    )
                }
            }
        }

        // ── 中部：TV 大空间显示封面 + 滚动歌词；手机双页横滑；平板左右分栏 ──
        if (isTv) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CoverSurface(info = info, coverUrl = extra.coverUrl, fraction = 0.76f)
                }
                Box(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxSize(),
                ) {
                    LyricsPage(state = state, extra = extra)
                }
            }
        } else if (adaptive.twoPane) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CoverSurface(info = info, coverUrl = extra.coverUrl, fraction = 0.76f)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                ) {
                    LyricsPage(state = state, extra = extra)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    // 方向键左右切页（外接键盘 / 遥控器）
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionLeft -> {
                                if (pagerState.currentPage > 0) {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                }
                                true
                            }
                            Key.DirectionRight -> {
                                if (pagerState.currentPage < 1) {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                }
                                true
                            }
                            else -> false
                        }
                    },
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    if (page == 0) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CoverSurface(info = info, coverUrl = extra.coverUrl, fraction = 0.84f)
                        }
                    } else {
                        LyricsPage(state = state, extra = extra)
                    }
                }
                // 页码小圆点
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(2) { i ->
                        Box(
                            Modifier
                                .size(if (pagerState.currentPage == i) 18.dp else 6.dp, 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (pagerState.currentPage == i) LumioPrimary
                                    else LumioPrimary.copy(alpha = 0.25f)
                                ),
                        )
                    }
                }
            }
        }

        if (state.loading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(20.dp)
                    .padding(top = 4.dp),
                strokeWidth = 2.dp,
            )
        }
        state.error?.let { err ->
            Text(
                err,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        state.statusText?.let { tip ->
            Text(
                tip,
                color = LumioFontLabel,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        // ── 进度条（TV：一行式 快退 / 当前时间 / 进度 / 总时长 / 快进；TV 用按钮快进快退，避免依赖拖拽） ──
        if (isTv) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LxIconButton(
                    onClick = { onSeek((state.positionMs - 10_000).coerceAtLeast(0)) },
                    imageVector = Icons.Default.FastRewind,
                    contentDescription = "快退 10 秒",
                    tint = LumioFontLabel,
                    compact = true,
                )
                Text(formatTime(positionSec), fontSize = 13.sp, color = LumioFontLabel)
                ThinProgressLine(
                    progress = if (state.durationMs > 0) {
                        state.positionMs.toFloat() / state.durationMs.toFloat()
                    } else 0f,
                    modifier = Modifier.weight(1f),
                    dotRadius = 6.dp,
                )
                Text(formatTime(durationSec), fontSize = 13.sp, color = LumioFontLabel)
                LxIconButton(
                    onClick = {
                        if (state.durationMs > 0) {
                            onSeek((state.positionMs + 10_000).coerceAtMost(state.durationMs))
                        }
                    },
                    imageVector = Icons.Default.FastForward,
                    contentDescription = "快进 10 秒",
                    tint = LumioFontLabel,
                    compact = true,
                )
            }
            }
        } else {
            // 手机：左右各 36dp 稍短；平板（横屏）：限宽 680dp 居中
            val barModifier = if (adaptive.twoPane) {
                Modifier.widthIn(max = 680.dp).fillMaxWidth()
            } else {
                Modifier.fillMaxWidth()
            }
            val barSide = if (adaptive.twoPane) 16.dp else 36.dp
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(modifier = barModifier) {
                    ThinSeekSlider(
                        value = if (seeking > 0f) seeking else state.positionMs.toFloat(),
                        onValueChange = { seeking = it },
                        onValueChangeFinished = {
                            onSeek(seeking.toLong())
                            seeking = 0f
                        },
                        valueRange = 0f..(state.durationMs.coerceAtLeast(1)).toFloat(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .lxFocusRing(shape = RoundedCornerShape(12.dp))
                            .padding(horizontal = barSide),
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = barSide + 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatTime(positionSec), fontSize = 12.sp, color = LumioFontLabel)
                        Text(formatTime(durationSec), fontSize = 12.sp, color = LumioFontLabel)
                    }
                }
            }
        }

        // ── 控制行（白色圆角条，一行）：收藏 / 下载 / 上一首 / 播放暂停（正中）/ 下一首 / 播放模式 / 队列 ──
        // 左右按钮数量和尺寸对称，保证播放键始终居中
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val playSize = when {
                isTv -> 68.dp
                adaptive.isTablet -> 64.dp
                else -> 60.dp
            }
            Row(
                modifier = Modifier
                    .then(
                        when {
                            isTv -> Modifier.widthIn(max = 900.dp)
                            adaptive.isTablet -> Modifier.widthIn(max = 680.dp)
                            else -> Modifier
                        }
                    )
                    .fillMaxWidth()
                    .padding(horizontal = if (adaptive.twoPane) 24.dp else 8.dp)
                    .padding(top = 2.dp, bottom = if (isTv) 14.dp else 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(LumioContentBackground)
                    // 圆角条会裁剪子项：给聚焦放大的按钮留上下余量
                    .padding(vertical = if (isTv) 6.dp else 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LxIconButton(
                    onClick = { onAddToList(info) },
                    imageVector = Icons.Default.FavoriteBorder,
                    contentDescription = "收藏到歌单",
                    tint = LumioFontLabel,
                    compact = !adaptive.isTablet,
                )
                LxIconButton(
                    onClick = { onDownload(info) },
                    imageVector = Icons.Default.Download,
                    contentDescription = "下载",
                    tint = LumioFontLabel,
                    compact = !adaptive.isTablet,
                )
                LxIconButton(
                    onClick = onPrevious,
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "上一首",
                    compact = adaptive.twoPane,
                )
                FocusSurface(
                    onClick = onToggle,
                    modifier = Modifier
                        .size(playSize)
                        .focusRequester(playFocus),
                    shape = CircleShape,
                    color = LumioPrimary,
                    focusedColor = LumioPrimaryDark100,
                    contentColor = Color.White,
                    contentAlignment = Alignment.Center,
                    focusedScale = 1.1f,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "暂停" else "播放",
                        tint = Color.White,
                        modifier = Modifier.size(playSize * 0.55f),
                    )
                }
                LxIconButton(
                    onClick = onNext,
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "下一首",
                    compact = adaptive.twoPane,
                )
                LxIconButton(
                    onClick = onCycleMode,
                    imageVector = modeIcon,
                    contentDescription = modeLabel,
                    tint = LumioFontLabel,
                    compact = !adaptive.isTablet,
                )
                LxIconButton(
                    onClick = { showQueueSheet = true },
                    imageVector = Icons.Default.QueueMusic,
                    contentDescription = "播放队列",
                    tint = LumioFontLabel,
                    compact = !adaptive.isTablet,
                )
            }
        }
    }

    // ── 播放队列：TV 用右侧全高面板，手机 / 平板用底部弹层 ──
    if (showQueueSheet) {
        val playAt: (Int) -> Unit = { index ->
            showQueueSheet = false
            onPlayQueueAt(index)
        }
        if (isTv) {
            TvQueuePanel(state = state, onDismiss = { showQueueSheet = false }, onPlayAt = playAt)
        } else {
            ModalBottomSheet(
                onDismissRequest = { showQueueSheet = false },
                containerColor = LumioContentBackground,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                QueueTitle(state.queue.size)
                QueueList(state = state, onPlayAt = playAt)
            }
        }
    }
}

/**
 * TV 播放队列：屏幕右侧全高面板。打开时定位并聚焦到正在播放的歌曲，
 * 遥控器返回键关闭。
 */
@Composable
private fun TvQueuePanel(state: PlayerUiState, onDismiss: () -> Unit, onPlayAt: (Int) -> Unit) {
    // Dialog 是独立窗口，会丢掉根布局里 TV 的字号放大，这里带进去
    val density = LocalDensity.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalDensity provides density) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // 点面板外关闭（不用 clickable，避免遮罩成为遥控器焦点）
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.42f)
                        .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
                        .background(LumioContentBackground)
                        // 拦截面板内的点击，避免穿透到遮罩
                        .pointerInput(Unit) { detectTapGestures { } }
                        .tvKeepFocus()
                        .padding(top = 20.dp),
                ) {
                    QueueTitle(state.queue.size)
                    QueueList(state = state, onPlayAt = onPlayAt, focusCurrent = true)
                }
            }
        }
    }
}

@Composable
private fun QueueTitle(count: Int) {
    Text(
        "播放队列（$count）",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = LumioFont,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

/** 队列列表。[focusCurrent] 为 true 时打开即滚动到当前歌曲并让它获得焦点（TV） */
@Composable
private fun QueueList(state: PlayerUiState, onPlayAt: (Int) -> Unit, focusCurrent: Boolean = false) {
    // 只取打开瞬间的位置：之后切歌不抢用户正在浏览的焦点
    val initialIndex = remember { state.currentIndex.coerceAtLeast(0) }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (focusCurrent) (initialIndex - 2).coerceAtLeast(0) else 0,
    )
    val currentFocus = remember { FocusRequester() }
    if (focusCurrent && state.queue.isNotEmpty()) {
        LaunchedEffect(Unit) { currentFocus.requestFocusWhenReady() }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
    ) {
        itemsIndexed(state.queue, key = { _, it -> it.uniqueKey }) { index, song ->
            val active = index == state.currentIndex
            FocusSurface(
                onClick = { onPlayAt(index) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .then(
                        if (focusCurrent && index == initialIndex) Modifier.focusRequester(currentFocus)
                        else Modifier
                    ),
                shape = RoundedCornerShape(14.dp),
                color = if (active) LumioPrimaryLight900.copy(alpha = 0.75f) else Color.Transparent,
                focusedScale = 1.02f,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(34.dp), contentAlignment = Alignment.CenterStart) {
                        if (active) {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = LumioPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text("${index + 1}", fontSize = 13.sp, color = LumioFontLabel)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.name,
                            fontSize = 15.sp,
                            color = if (active) LumioPrimary else LumioFont,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            song.singer,
                            fontSize = 12.sp,
                            color = LumioFontLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** 封面卡片：大圆角 + 主色投影；无图时渐变底 + 唱片图标 */
@Composable
private fun CoverSurface(info: MusicInfo, coverUrl: String?, fraction: Float) {
    val shape = RoundedCornerShape(28.dp)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // 边长取「宽度占比」与「高度 90%」中较小者，矮屏上不会超出
        val side = minOf(maxWidth * fraction, maxHeight * 0.9f)
        Box(
            modifier = Modifier
                .size(side)
                .shadow(
                    20.dp, shape,
                    ambientColor = LumioPrimary.copy(alpha = 0.35f),
                    spotColor = LumioPrimary.copy(alpha = 0.35f),
                )
                .clip(shape)
                .background(LumioBrandBrush),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Album,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxSize(0.4f),
            )
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = info.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** 歌词：逐行显示，当前行高亮并自动滚动到偏上位置 */
@Composable
private fun LyricsPage(state: PlayerUiState, extra: PlayExtraState) {
    val lines = remember(extra.lyric) {
        extra.lyric?.let { parseLyric(it.lyric) } ?: emptyList()
    }
    val listState = rememberLazyListState()

    // 当前行（时间轴定位）；播放进度每 500ms 轮询驱动重组
    val currentIndex = if (lines.isEmpty()) -1
    else lines.indexOfLast { it.timeMs <= state.positionMs }

    // 歌词变化时回到顶部
    LaunchedEffect(lines) {
        if (lines.isNotEmpty()) listState.scrollToItem(0)
    }
    // 当前行变化自动滚动，让当前行停在偏上位置
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) {
            listState.animateScrollToItem((currentIndex - 3).coerceAtLeast(0))
        }
    }

    when {
        extra.lyricLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        lines.isNotEmpty() -> LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item { Spacer(Modifier.height(40.dp)) }
            itemsIndexed(lines, key = { i, _ -> i }) { index, line ->
                val current = index == currentIndex
                // 离当前行越远越淡，营造焦点聚拢的歌词视觉
                val dist = if (currentIndex < 0) 1 else kotlin.math.abs(index - currentIndex)
                val lineAlpha = if (current) 1f else (0.85f - 0.14f * dist).coerceAtLeast(0.35f)
                Text(
                    line.text.ifEmpty { " " },
                    fontSize = if (current) 22.sp else 16.sp,
                    lineHeight = if (current) 30.sp else 24.sp,
                    fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                    color = (if (current) LumioPrimary else LumioFontLabel).copy(alpha = lineAlpha),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 9.dp),
                )
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
        extra.lyric != null -> PlainLyricText(extra.lyric.lyric)
        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无歌词", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlainLyricText(raw: String) {
    val scrollState = androidx.compose.foundation.rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Text(
            raw,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 32.dp, vertical = 24.dp),
        )
    }
}

/** LRC 歌词行 */
private data class LyricLine(val timeMs: Long, val text: String)

private val lrcTagRegex = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]")

/** 解析 LRC 文本为时间轴行；无时间标签的行忽略 */
private fun parseLyric(raw: String): List<LyricLine> {
    val out = mutableListOf<LyricLine>()
    for (line in raw.lines()) {
        val tags = lrcTagRegex.findAll(line).toList()
        if (tags.isEmpty()) continue
        val text = line.replace(lrcTagRegex, "").trim()
        for (m in tags) {
            val min = m.groupValues[1].toLong()
            val sec = m.groupValues[2].toLong()
            val frac = when (val f = m.groupValues[3]) {
                "" -> 0L
                else -> {
                    val padded = (f + "000").take(3)
                    padded.toLong()
                }
            }
            out += LyricLine(min * 60_000 + sec * 1000 + frac, text)
        }
    }
    return out.sortedBy { it.timeMs }
}

private fun formatTime(seconds: Int): String {
    val s = if (seconds < 0) 0 else seconds
    return "%d:%02d".format(s / 60, s % 60)
}
