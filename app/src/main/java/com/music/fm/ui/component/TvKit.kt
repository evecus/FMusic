package com.music.fm.ui.component

import com.music.fm.ui.theme.LumioAccentText
import com.music.fm.ui.theme.LumioContentBackground
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.theme.FocusFill
import com.music.fm.ui.theme.FocusRing
import com.music.fm.ui.theme.LumioBorder
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryDark100
import com.music.fm.ui.theme.LumioPrimaryLight600
import com.music.fm.ui.theme.LumioPrimaryLight900
import kotlinx.coroutines.delay

/**
 * Compose for TV 设计系统。
 *
 * 三端共用的「可点击面」：
 *  - TV    ：使用 androidx.tv.material3.Surface，遥控器聚焦时 平滑放大 + 主色描边 + 浅主色底，
 *            确认键 / 点击触发 [onClick]；
 *  - 手机 / 平板：普通圆角 + 触摸涟漪，外观与 TV 的「未聚焦」状态一致。
 *
 * 用法：把原来的 `.clip(shape).background(..).lxFocusable(shape).clickable(..)` 整条链换成它。
 * 想从外部设置初始焦点 / 方向键拦截，把 `focusRequester(..)` / `onKeyEvent` 放在传入的 [modifier] 上即可。
 */
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    enabled: Boolean = true,
    color: Color = Color.Transparent,
    focusedColor: Color = FocusFill,
    contentColor: Color = LumioFont,
    focusedScale: Float = 1.05f,
    showRing: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.CenterStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val isTv = LocalAdaptive.current.isTv
    if (isTv) {
        // tv Surface 不会把自身的最小尺寸传给内容，内容会缩在左上角；
        // 这里记录 Surface 收到的最小约束，让内部 Box 至少撑满它，contentAlignment 才生效。
        val mins = remember { IntArray(2) }
        // 聚焦项放大后会压到相邻项上：聚焦时抬高绘制层级，描边 / 光晕不会被邻居盖住一截
        var focused by remember { mutableStateOf(false) }
        TvSurface(
            onClick = onClick,
            modifier = modifier.layout { measurable, constraints ->
                mins[0] = constraints.minWidth
                mins[1] = constraints.minHeight
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
                .zIndex(if (focused) 1f else 0f)
                .onFocusChanged { focused = it.hasFocus },
            enabled = enabled,
            shape = ClickableSurfaceDefaults.shape(shape = shape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = color,
                contentColor = contentColor,
                focusedContainerColor = focusedColor,
                focusedContentColor = contentColor,
                pressedContainerColor = focusedColor,
                pressedContentColor = contentColor,
                disabledContainerColor = color,
                disabledContentColor = contentColor.copy(alpha = 0.45f),
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = focusedScale),
            border = run {
                val ring = if (showRing) {
                    Border(border = BorderStroke(3.dp, FocusRing), shape = shape)
                } else {
                    Border.None
                }
                // 不可用的控件仍可获得焦点，同样要画焦点框，否则看起来像焦点消失
                ClickableSurfaceDefaults.border(focusedBorder = ring, focusedDisabledBorder = ring)
            },
        ) {
            Box(
                modifier = Modifier.layout { measurable, constraints ->
                    val minW = mins[0].coerceIn(0, constraints.maxWidth)
                    val minH = mins[1].coerceIn(0, constraints.maxHeight)
                    val placeable = measurable.measure(
                        constraints.copy(
                            minWidth = maxOf(constraints.minWidth, minW),
                            minHeight = maxOf(constraints.minHeight, minH),
                        )
                    )
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                },
                contentAlignment = contentAlignment,
                content = content,
            )
        }
    } else {
        val clickModifier = if (onLongClick != null) {
            Modifier.combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)
        } else {
            Modifier.clickable(enabled = enabled, onClick = onClick)
        }
        Box(
            modifier = modifier
                .clip(shape)
                .background(color, shape)
                .then(clickModifier),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

// ── 按钮 ─────────────────────────────────────────────────────────────────────

enum class LumioButtonStyle { PRIMARY, TONAL, OUTLINED, TEXT }

/**
 * 三端通用胶囊按钮（替代 Material Button / OutlinedButton / TextButton）：
 * TV 上聚焦放大 + 光晕，手机 / 平板为普通触摸按钮。
 */
@Composable
fun LumioButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: LumioButtonStyle = LumioButtonStyle.PRIMARY,
    enabled: Boolean = true,
) {
    val adaptive = LocalAdaptive.current
    val shape = RoundedCornerShape(50)
    val (bg, focusBg, fg) = when (style) {
        LumioButtonStyle.PRIMARY -> Triple(LumioPrimary, LumioPrimaryDark100, Color.White)
        LumioButtonStyle.TONAL -> Triple(LumioPrimaryLight900, LumioPrimaryLight600, LumioAccentText)
        LumioButtonStyle.OUTLINED -> Triple(LumioContentBackground, LumioPrimaryLight900, LumioAccentText)
        LumioButtonStyle.TEXT -> Triple(Color.Transparent, LumioPrimaryLight900, LumioAccentText)
    }
    val effectiveFg = if (enabled) fg else LumioFontLabel.copy(alpha = 0.6f)
    FocusSurface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = if (adaptive.isTv) 52.dp else 42.dp),
        shape = shape,
        color = if (enabled) bg else if (style == LumioButtonStyle.PRIMARY) LumioBorder else bg,
        focusedColor = focusBg,
        contentColor = fg,
        contentAlignment = Alignment.Center,
    ) {
        if (style == LumioButtonStyle.OUTLINED) {
            Box(Modifier.matchParentSize().border(1.dp, LumioBorder, shape))
        }
        Row(
            modifier = Modifier.padding(horizontal = if (adaptive.isTv) 28.dp else 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = effectiveFg, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = effectiveFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ── 对话框 ───────────────────────────────────────────────────────────────────

/**
 * 三端通用的圆角卡片对话框（替代 AlertDialog）：
 *  - 白色大圆角卡片 + 柔和投影，TV 上加宽；
 *  - [autoFocus] 为 true 时，弹出后自动把遥控器焦点放到卡片内第一个可聚焦控件
 *    （含输入框的对话框请传 false，并自己给输入框请求焦点）；
 *  - [actions] 为底部按钮行（右对齐）。
 */
@Composable
fun LumioDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    autoFocus: Boolean = true,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val adaptive = LocalAdaptive.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val focusManager = LocalFocusManager.current
        if (autoFocus) {
            LaunchedEffect(Unit) {
                delay(80) // 等对话框首次布局完成
                runCatching {
                    focusManager.moveFocus(FocusDirection.Next)
                }
            }
        }
        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = modifier
                .then(
                    when {
                        adaptive.isTv -> Modifier.width(600.dp)
                        adaptive.isTablet -> Modifier.width(460.dp)
                        else -> Modifier.fillMaxWidth(0.92f)
                    }
                )
                .tvKeepFocus()
                .shadow(20.dp, cardShape)
                .clip(cardShape)
                .background(LumioContentBackground)
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            if (title != null) {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = LumioFont,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }
            content()
            if (actions != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

// ── 小部件 ───────────────────────────────────────────────────────────────────

/** 圆形图标面（TV 可聚焦）：用于封面角标、关闭按钮等 */
@Composable
fun LumioCircleIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 36.dp,
    tint: Color = LumioFontLabel,
    focusRequester: FocusRequester? = null,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        shape = CircleShape,
        contentAlignment = Alignment.Center,
        focusedScale = 1.12f,
    ) {
        Icon(imageVector, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}
