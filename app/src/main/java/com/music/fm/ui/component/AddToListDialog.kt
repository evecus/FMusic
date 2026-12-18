package com.music.fm.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.fm.data.MyListMeta
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimary

/**
 * “收藏到歌单”选择弹窗：列出全部歌单（内置 + 自建），点击即收藏。
 * 圆角卡片对话框；TV 上加宽，列表项为可聚焦面，弹出后焦点自动落到第一项。
 */
@Composable
fun AddToListDialog(
    lists: List<MyListMeta>,
    songName: String?,
    onDismiss: () -> Unit,
    onSelect: (MyListMeta) -> Unit,
) {
    val adaptive = LocalAdaptive.current
    LumioDialog(
        onDismiss = onDismiss,
        title = "收藏到歌单",
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
        },
    ) {
        if (songName != null) {
            Text(
                songName,
                fontSize = 13.sp,
                color = LumioFontLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        if (lists.isEmpty()) {
            Text("暂无歌单", color = LumioFontLabel)
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = if (adaptive.isTv) 360.dp else 300.dp),
                // 首尾行放大后需要上下留白，否则被列表视口裁掉
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(lists, key = { it.id }) { list ->
                    FocusSurface(
                        onClick = { onSelect(list) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (adaptive.isTv) 60.dp else 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        focusedScale = 1.03f,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                tint = LumioPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                            Box(Modifier.size(12.dp))
                            Text(
                                list.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = LumioFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
