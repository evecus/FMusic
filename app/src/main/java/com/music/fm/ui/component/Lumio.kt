package com.music.fm.ui.component

import com.music.fm.ui.theme.LumioAccentText
import com.music.fm.ui.theme.LumioContentBackground
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.music.fm.ui.theme.cardGradient
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.fm.data.model.MusicInfo
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.theme.FocusFill
import com.music.fm.ui.theme.LumioBorder
import com.music.fm.ui.theme.LumioDivider
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioKeyBackground
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryDark100
import com.music.fm.ui.theme.LumioPrimaryLight900

/**
 * Lumio 风格通用组件（三端共用，TV 端聚焦效果由 [FocusSurface]（Compose for TV）提供）：
 *  - [LumioBadge]       音源 / 品质小徽标
 *  - [LumioTab]         顶部音源 Tab（选中项文字主色加粗 + 圆角指示条）
 *  - [LumioTagPill]     胶囊标签按钮（热门词 / 排序 / 标签共用）
 *  - [LumioMoreIcon]    行尾「⋯」圆形图标
 *  - [LumioSongRow]     统一歌曲行：序号 + 歌名 + 灰色副信息 + 行尾更多按钮
 *  - [LumioPageHeader]  页面顶栏（汉堡 / 返回 + 标题 + 操作）
 *  - [LumioSectionCard] 白色圆角分组卡片（设置页等）
 */

// ── 徽标 ─────────────────────────────────────────────────────────────────────

/** 小徽标：浅色底 + 主色字，用于音源标签 */
@Composable
fun LumioBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(LumioPrimaryLight900)
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            color = LumioAccentText,
            maxLines = 1,
        )
    }
}

// ── Tab ──────────────────────────────────────────────────────────────────────

/** 顶部 Tab：选中时文字主色加粗 + 底部圆角指示条；TV 聚焦放大并出现焦点框。 */
@Composable
fun LumioTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    /** 手机端 5 个音源 Tab 平分一行时使用更小的水平内边距，避免文字被裁切 */
    compact: Boolean = false,
    /** 平板排行榜 / 歌单的音源 Tab 用略大的字号 */
    large: Boolean = false,
) {
    val adaptive = LocalAdaptive.current
    FocusSurface(
        onClick = onClick,
        modifier = modifier.then(
            if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
        ),
        shape = RoundedCornerShape(14.dp),
        contentAlignment = Alignment.Center,
        focusedScale = 1.06f,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (adaptive.isTv) 18.dp else if (compact) 2.dp else if (large) 10.dp else 14.dp,
                vertical = 8.dp,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                fontSize = if (large) { if (selected) 19.sp else 18.sp } else { if (selected) 16.sp else 15.sp },
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) LumioPrimary else LumioFont,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(3.dp))
            Box(
                Modifier
                    .width(20.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (selected) LumioPrimary else Color.Transparent),
            )
        }
    }
}

// ── 胶囊标签 ─────────────────────────────────────────────────────────────────

/** 胶囊标签按钮：[selected] 时浅主色底 + 主色描边 + 主色加粗文字；否则白底细边框。 */
@Composable
fun LumioTagPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    maxWidth: Dp = Dp.Unspecified,
    onLongClick: (() -> Unit)? = null,
) {
    val adaptive = LocalAdaptive.current
    val shape = RoundedCornerShape(50)
    FocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.then(if (maxWidth != Dp.Unspecified) Modifier.width(maxWidth) else Modifier),
        shape = shape,
        color = if (selected) LumioPrimaryLight900 else LumioContentBackground,
        focusedColor = if (selected) LumioPrimaryLight900 else FocusFill,
        contentAlignment = Alignment.Center,
        focusedScale = 1.07f,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .border(1.dp, if (selected) LumioPrimary else LumioBorder, shape),
        )
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) LumioAccentText else LumioFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = if (adaptive.isTv) 18.dp else 14.dp,
                vertical = if (adaptive.isTv) 9.dp else 7.dp,
            ),
        )
    }
}

// ── 更多按钮图标 ─────────────────────────────────────────────────────────────

/** 圆形浅灰底 + 三个点（行尾「⋯」） */
@Composable
fun LumioMoreIcon(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(LumioKeyBackground),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.MoreHoriz,
            contentDescription = null,
            tint = LumioFontLabel,
            modifier = Modifier.size(18.dp),
        )
    }
}

// ── 统一歌曲行 ───────────────────────────────────────────────────────────────

/**
 * Lumio 统一歌曲行（搜索 / 排行榜 / 歌单详情 / 收藏 共用）：
 *
 * ```
 * [  1  ] 歌名                         [⋯]
 *         [来源] 歌手 · 专辑 · 时长
 * ```
 *
 *  - 整行是一个可聚焦面（TV 聚焦放大 + 光晕），行尾独立「⋯」按钮（TV：右键进「⋯」，左键回行）；
 *  - [index] 为 null 时不显示序号列；
 *  - [isActive] 浅主色底 + 均衡器图标替代序号，歌名主色；
 *  - [rankColor] 用于排行榜前三名序号着色。
 */
@Composable
fun LumioSongRow(
    info: MusicInfo,
    actions: SongRowActions,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int? = null,
    rowHeight: Dp = Dp.Unspecified,
    isActive: Boolean = false,
    rankColor: Color? = null,
    showSourceBadge: Boolean = true,
    extraItems: List<SongExtraMenuItem> = emptyList(),
    /** 外部焦点请求器：进入页面时可直接把焦点落到本行；null 时使用内部默认 */
    focusRequester: FocusRequester? = null,
    /** 「⋯」按钮的外部焦点请求器；null 时使用内部默认 */
    moreFocusRequester: FocusRequester? = null,
    /** TV：焦点在歌曲区按左键的去向；null = 系统默认 */
    onExitLeft: (() -> Unit)? = null,
    /** TV：焦点在「⋯」按右键的去向；null = 系统默认 */
    onExitRight: (() -> Unit)? = null,
) {
    val adaptive = LocalAdaptive.current
    val height = if (rowHeight != Dp.Unspecified) rowHeight else adaptive.rowHeight
    // TV：行矩形与行尾按钮几何重叠，方向查找不可达，用显式导航（右→菜单按钮，左→回行）
    val internalRowFocus = remember { FocusRequester() }
    val rowFocus = focusRequester ?: internalRowFocus
    val internalMoreFocus = remember { FocusRequester() }
    val moreFocus = moreFocusRequester ?: internalMoreFocus
    val mainShape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .padding(vertical = 2.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 主按钮：序号 / 均衡器图标 + 标题区
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .focusRequester(rowFocus)
                .lxRowFocusNav(moreFocus)
                .then(
                    if (onExitLeft != null && adaptive.isTv) {
                        Modifier.onKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                event.key == Key.DirectionLeft
                            ) {
                                onExitLeft()
                                true
                            } else false
                        }
                    } else Modifier
                ),
            shape = mainShape,
            color = if (isActive) LumioPrimaryLight900.copy(alpha = 0.75f) else Color.Transparent,
            focusedScale = 1.03f,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.width(46.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isActive) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = "正在播放",
                            tint = LumioPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Text(
                            text = (index ?: 0).let { if (it > 0) it.toString() else "" },
                            fontSize = 15.sp,
                            fontWeight = if (rankColor != null) FontWeight.Bold else FontWeight.Medium,
                            color = rankColor ?: LumioFontLabel,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                ) {
                    Text(
                        text = info.name,
                        fontSize = 15.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isActive) LumioPrimary else LumioFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(top = 3.dp),
                    ) {
                        if (showSourceBadge) LumioBadge(com.music.fm.data.model.Sources.label(info.source))
                        Text(
                            text = buildString {
                                append(info.singer)
                                if (!info.albumName.isNullOrEmpty()) append(" · ").append(info.albumName)
                                if (!info.interval.isNullOrEmpty()) append(" · ").append(info.interval)
                            },
                            fontSize = 12.sp,
                            color = LumioFontLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 行尾「⋯」更多按钮
        SongMoreButton(
            info = info,
            actions = actions,
            modifier = Modifier
                .fillMaxHeight(0.8f)
                .padding(horizontal = 6.dp),
            focusRequester = moreFocus,
            onBackFocus = { runCatching { rowFocus.requestFocus() } },
            extraItems = extraItems,
            icon = { LumioMoreIcon() },
            onExitRight = onExitRight,
        )
    }
}

// ── 页面顶栏 / 分组卡片 ──────────────────────────────────────────────────────

/**
 * 页面顶栏：左侧汉堡（[onMenu]）或返回（[onBack]），中间标题（可带副标题），右侧操作。
 * TV 端更高，字号更大；底部细分割线。
 */
@Composable
fun LumioPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onMenu: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val adaptive = LocalAdaptive.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LumioContentBackground)
                .padding(horizontal = if (adaptive.isTv) 20.dp else 6.dp)
                // TV 图标按钮 64dp，聚焦放大 1.12 倍后需要上下余量，否则顶部被屏幕边缘 / 底部分割线吃掉
                .height(if (adaptive.isTv) 80.dp else 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                LxIconButton(
                    onClick = onBack,
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                )
            } else if (onMenu != null) {
                LxIconButton(
                    onClick = onMenu,
                    imageVector = Icons.Default.Menu,
                    contentDescription = "打开导航",
                )
            }
            // 标题 + 副标题占满剩余宽度，操作按钮始终靠右
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = LumioFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(start = if (onBack == null && onMenu == null) 12.dp else 4.dp),
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        fontSize = 13.sp,
                        color = LumioFontLabel,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
            actions()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LumioDivider),
        )
    }
}

/** 白色大圆角分组卡片：[title] 可选的小标题（主色竖条 + 加粗），[hint] 为灰色说明 */
@Composable
fun LumioSectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(1.5.dp, shape, ambientColor = LumioPrimary.copy(alpha = 0.25f), spotColor = LumioPrimary.copy(alpha = 0.25f))
            .clip(shape)
            .background(LumioContentBackground)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(4.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(LumioPrimary),
                )
                Spacer(Modifier.width(8.dp))
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = LumioFont)
            }
        }
        if (hint != null) {
            Text(
                text = hint,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = LumioFontLabel,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (title != null || hint != null) Spacer(Modifier.height(10.dp))
        content()
    }
}

// ── 渐变方块卡片（榜单 / 收藏歌单共用）──────────────────────────────────────

/**
 * 渐变色方块卡片：每张卡片按 [colorKey] 取一组渐变色，白色粗体居中名称，两个半透明圆形做装饰。
 * 宽高比 1.2；TV 聚焦时放大 + 光晕 + 描边。长按走 [onLongClick]（TV 的长按由外部按键处理）。
 */
@Composable
fun LumioGradientCard(
    title: String,
    colorKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onLongClick: (() -> Unit)? = null,
) {
    FocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(4.dp)
            .aspectRatio(1.2f),
        shape = RoundedCornerShape(18.dp),
        contentAlignment = Alignment.Center,
        focusedScale = 1.07f,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(cardGradient(colorKey)),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 24.dp, y = 24.dp)
                .size(96.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
        )
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(x = (-18).dp, y = (-18).dp)
                .size(64.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f)),
        )
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .size(20.dp),
            )
        }
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/** 顶栏右侧的文字按钮（如「新增」）：浅主色底圆角胶囊 + 主色加粗文字，靠右留出边距 */
@Composable
fun LumioHeaderTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalAdaptive.current.isTv
    FocusSurface(
        onClick = onClick,
        modifier = modifier.padding(end = if (isTv) 12.dp else 10.dp),
        shape = RoundedCornerShape(if (isTv) 22.dp else 18.dp),
        color = LumioPrimaryLight900,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = if (isTv) 18.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            color = LumioPrimary,
            maxLines = 1,
            modifier = Modifier.padding(
                horizontal = if (isTv) 22.dp else 16.dp,
                vertical = if (isTv) 10.dp else 8.dp,
            ),
        )
    }
}
