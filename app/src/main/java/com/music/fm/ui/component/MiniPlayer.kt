package com.music.fm.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.fm.player.PlayerUiState
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.theme.LumioBrandBrush
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryDark100
import com.music.fm.ui.theme.LumioPrimaryLight600

/** 迷你播放条：品牌色唱片图标 + 曲目信息 + 圆形播放键，底部细进度；点击进入播放页（TV 上整体可聚焦、控件放大） */
@Composable
fun MiniPlayer(
    state: PlayerUiState,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
) {
    val info = state.current ?: return
    val adaptive = LocalAdaptive.current
    val shape = RoundedCornerShape(22.dp)
    // 悬浮胶囊：白底 + 大圆角 + 投影，与页面背景明确区分（平板/TV 同一样式）
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = Color.White,
        shadowElevation = 10.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (adaptive.isTv) adaptive.rowHeight else 62.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusSurface(
                    onClick = onClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = if (adaptive.isTv) adaptive.rowHeight - 8.dp else 54.dp),
                    shape = RoundedCornerShape(18.dp),
                    focusedScale = 1.02f,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverDisc(
                            coverUrl = coverUrl,
                            contentDescription = info.name,
                            size = if (adaptive.isTv) 56.dp else 44.dp,
                            iconSize = if (adaptive.isTv) 32.dp else 26.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                info.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LumioFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                info.singer,
                                fontSize = 12.sp,
                                color = LumioFontLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                if (state.loading) {
                    Box(
                        modifier = Modifier.size(if (adaptive.isTv) 56.dp else 46.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(if (adaptive.isTv) 34.dp else 24.dp),
                            strokeWidth = 3.dp,
                        )
                    }
                } else {
                    FocusSurface(
                        onClick = onToggle,
                        modifier = Modifier.size(if (adaptive.isTv) 56.dp else 46.dp),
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
                            modifier = Modifier.size(if (adaptive.isTv) 34.dp else 28.dp),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
            }
            if (state.durationMs > 0) {
                LinearProgressIndicator(
                    progress = {
                        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (adaptive.isTv) 4.dp else 3.dp),
                    color = LumioPrimary,
                    trackColor = LumioPrimaryLight600.copy(alpha = 0.5f),
                )
            }
        }
    }
}

/**
 * 圆形封面：底层为品牌渐变 + 唱片图标（无封面 / 加载中 / 加载失败时显示），
 * 上层为当前歌曲封面（居中裁剪为圆形）。迷你播放条与 TV 导航轨道的播放入口共用。
 */
@Composable
fun CoverDisc(
    coverUrl: String?,
    contentDescription: String?,
    size: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    overlayIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(LumioBrandBrush),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            overlayIcon ?: Icons.Default.Album,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
