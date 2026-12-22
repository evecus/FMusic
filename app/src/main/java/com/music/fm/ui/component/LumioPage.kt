package com.music.fm.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.fm.data.model.MusicInfo
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.theme.LumioDivider
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryLight900
import com.music.fm.ui.theme.LumioKeyBackground

/**
 * Lumio TV 独立歌曲列表页（歌单详情 / 排行榜 / 收藏 共用）：
 *
 *  - 顶栏：居中标题「【名称】｜副标题」+ 右侧操作图标；
 *    TV 不显示界面返回按钮（遥控器自带返回键），进入页面时焦点落到第一首歌；
 *  - 歌曲双列显示，每页 10 首（5 行 × 2 列），行样式为统一 [LumioSongRow]；
 *  - 底部分页条：「‹ 页码 ›」，翻页后焦点留在原按钮上；
 *  - 每行四个焦点位（歌曲、⋯、歌曲、⋯）：在最左位按左键翻到上一页同一行的最右位，
 *    在最右位按右键翻到下一页同一行的最左位；首页 / 末页无效果；
 *  - 遥控器返回键回到原歌单 / 排行榜 / 收藏页面。
 */
@Composable
fun LumioPagedSongPage(
    title: String,
    songs: List<MusicInfo>,
    page: Int,
    hasNextPage: Boolean,
    onPageChange: (Int) -> Unit,
    onPlay: (Int) -> Unit,
    actions: SongRowActions,
    playingKey: String?,
    modifier: Modifier = Modifier,
    subTitle: String? = null,
    pageSize: Int = 10,
    onBack: (() -> Unit)? = null,
    topBarActions: @Composable RowScope.() -> Unit = {},
    rankColor: ((Int) -> Color?)? = null,
    rowExtraItems: ((Int) -> List<SongExtraMenuItem>)? = null,
    /** 提前加载下一页数据（在线列表传入），让翻页时目标页已就绪 */
    onPrefetch: (() -> Unit)? = null,
) {
    // 遥控器返回键：回到原页面（TV 无界面返回按钮）
    if (onBack != null) {
        androidx.activity.compose.BackHandler { onBack() }
    }
    val adaptive = LocalAdaptive.current
    // TV 遥控器自带物理返回键，顶栏不再显示返回按钮；其它端保留界面返回键
    val showBackButton = !adaptive.isTv

    val start = page * pageSize
    val pageSongs = songs.drop(start).take(pageSize)

    // 本页 10 个位置的焦点请求器：歌曲区与「⋯」各一组
    val songFocus = remember(pageSize) { List(pageSize) { FocusRequester() } }
    val moreFocus = remember(pageSize) { List(pageSize) { FocusRequester() } }

    // 进入页面给遥控器一个焦点起点：有界面返回键时落在返回键；
    // TV 隐藏返回键后落在第一首歌（歌曲异步加载，等首行出现再逐帧请求焦点）。
    // 只在进入时做一次，翻页不再把焦点拉回左上角。
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(showBackButton, pageSongs.isNotEmpty()) {
        if (!entered && !showBackButton && pageSongs.isNotEmpty()) {
            songFocus[0].requestFocusWhenReady()
            entered = true
        }
    }

    // 左右键翻页后要落到的位置；目标页歌曲就绪后再请求焦点
    var jump by remember { mutableStateOf<PageJump?>(null) }
    LaunchedEffect(jump, page, pageSongs.isNotEmpty()) {
        val target = jump ?: return@LaunchedEffect
        if (target.page != page || pageSongs.isEmpty()) return@LaunchedEffect
        // 末页行数可能较少：落到最后一行
        val row = target.row.coerceAtMost(pageSongs.lastIndex / 2)
        if (target.toRightEdge) {
            moreFocus[(row * 2 + 1).coerceAtMost(pageSongs.lastIndex)].requestFocusWhenReady()
        } else {
            songFocus[row * 2].requestFocusWhenReady()
        }
        jump = null
    }
    LaunchedEffect(page, songs.size) {
        if ((page + 2) * pageSize > songs.size) onPrefetch?.invoke()
    }

    fun focus(requester: FocusRequester) {
        runCatching { requester.requestFocus() }
    }
    fun previousPage(row: Int) {
        if (page > 0) {
            jump = PageJump(page - 1, row, toRightEdge = true)
            onPageChange(page - 1)
        }
    }
    fun nextPage(row: Int) {
        if (hasNextPage) {
            jump = PageJump(page + 1, row, toRightEdge = false)
            onPageChange(page + 1)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        // ══ 顶栏 ══
        LumioPageHeader(
            title = title,
            subtitle = subTitle,
            onBack = if (onBack != null && showBackButton) onBack else null,
            actions = topBarActions,
        )
        // ══ 歌曲：双列，每页 10 首 ══
        if (pageSongs.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无歌曲", color = LumioFontLabel)
            }
        } else {
            // 行高按可用高度均分（每页 pageSize/2 行），避免歌曲只占上半屏、底部大片空白；
            // 上限 112dp，防止行过高显得稀疏。
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val rows = ((pageSize + 1) / 2).coerceAtLeast(1)
                val fitRowHeight = ((maxHeight - 16.dp) / rows).coerceIn(76.dp, 112.dp)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(pageSongs, key = { _, it -> it.uniqueKey }) { i, info ->
                        val globalIndex = start + i
                        LumioSongRow(
                            info = info,
                            actions = actions,
                            index = globalIndex + 1,
                            isActive = playingKey == info.uniqueKey,
                            rankColor = rankColor?.invoke(globalIndex),
                            onClick = { onPlay(globalIndex) },
                            rowHeight = fitRowHeight,
                            extraItems = rowExtraItems?.invoke(globalIndex) ?: emptyList(),
                            focusRequester = songFocus[i],
                            moreFocusRequester = moreFocus[i],
                            // 左列按左 = 上一页；右列按左 = 左列的「⋯」
                            onExitLeft = {
                                if (i % 2 == 0) previousPage(i / 2) else focus(moreFocus[i - 1])
                            },
                            // 左列「⋯」按右 = 右列歌曲；行内最右按右 = 下一页
                            onExitRight = {
                                if (i % 2 == 0 && i < pageSongs.lastIndex) focus(songFocus[i + 1])
                                else nextPage(i / 2)
                            },
                        )
                    }
                }
            }
        }

        // ══ 底部分页条：‹ 页码 › ══
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageButton(
                enabled = page > 0,
                onClick = { jump = null; onPageChange(page - 1) },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "上一页",
                    tint = if (page > 0) LumioPrimary else LumioFontLabel,
                )
            }
            Spacer(Modifier.size(20.dp))
            Text(
                text = "第 ${page + 1} 页",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = LumioFont,
            )
            Spacer(Modifier.size(20.dp))
            PageButton(
                enabled = hasNextPage,
                onClick = { jump = null; onPageChange(page + 1) },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "下一页",
                    tint = if (hasNextPage) LumioPrimary else LumioFontLabel,
                )
            }
        }
    }
}

/** 左右键翻页的焦点落点：目标页、行号、最右位还是最左位 */
private data class PageJump(val page: Int, val row: Int, val toRightEdge: Boolean)

/**
 * 分页翻页按钮：圆形，TV 聚焦放大 + 光晕；不可用时置灰。
 * 不可用时仍保持可聚焦（只是点击无效），翻到首页 / 末页后焦点留在原按钮且焦点框可见。
 */
@Composable
private fun PageButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val adaptive = LocalAdaptive.current
    FocusSurface(
        onClick = { if (enabled) onClick() },
        modifier = Modifier.size(if (adaptive.isTv) 48.dp else 40.dp),
        shape = CircleShape,
        color = if (enabled) LumioPrimaryLight900 else LumioKeyBackground,
        contentAlignment = Alignment.Center,
        focusedScale = 1.12f,
    ) {
        content()
    }
}
