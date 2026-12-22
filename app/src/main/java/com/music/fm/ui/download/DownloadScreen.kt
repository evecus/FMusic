package com.music.fm.ui.download

import com.music.fm.ui.theme.LumioContentBackground
import androidx.compose.runtime.saveable.rememberSaveable
import com.music.fm.ui.component.overlayPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.RadioButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.music.fm.ui.component.FocusSurface
import com.music.fm.ui.component.LumioButton
import com.music.fm.ui.component.LumioButtonStyle
import com.music.fm.ui.component.LumioDialog
import com.music.fm.ui.component.LumioTagPill
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioGreen
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryLight600
import com.music.fm.ui.theme.LumioPrimaryLight900
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.fm.download.DownloadStatus
import com.music.fm.download.DownloadTask
import com.music.fm.download.DownloadTaskType
import com.music.fm.download.sizeFormate
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.component.LxIconButton
import com.music.fm.ui.component.lxFocusable

private enum class DownloadTab(val label: String) {
    SONG("歌曲"),
    MV("MV"),
}

/**
 * 下载管理页（对齐 mobile DownloadManager）：歌曲 / MV 两个 Tab，
 * 行内显示状态与进度，操作：暂停 / 继续 / 重试 / 删除。
 */
@Composable
fun DownloadScreen(
    tasks: List<DownloadTask>,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val adaptive = LocalAdaptive.current
    var tab by rememberSaveable { mutableStateOf(DownloadTab.SONG) }
    val filtered = tasks.filter {
        if (tab == DownloadTab.SONG) it.type == DownloadTaskType.SONG
        else it.type == DownloadTaskType.MV
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = adaptive.pagePadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DownloadTab.entries.forEach { t ->
                LumioTagPill(
                    text = t.label,
                    selected = tab == t,
                    onClick = { tab = t },
                )
                Spacer(Modifier.width(10.dp))
            }
            Spacer(Modifier.weight(1f))
            if (tasks.any { it.status == DownloadStatus.COMPLETED }) {
                LumioButton(
                    text = "清除已完成",
                    icon = Icons.Default.DeleteSweep,
                    onClick = onClearCompleted,
                    style = LumioButtonStyle.TONAL,
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(LumioPrimaryLight900),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (tab == DownloadTab.SONG) Icons.Default.MusicNote else Icons.Default.Movie,
                            contentDescription = null,
                            tint = LumioPrimary,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (tab == DownloadTab.SONG) "暂无歌曲下载任务" else "暂无 MV 下载任务",
                        fontSize = 15.sp,
                        color = LumioFontLabel,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = overlayPadding(horizontal = adaptive.pagePadding, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { task ->
                    DownloadTaskRow(
                        task = task,
                        onPause = onPause,
                        onResume = onResume,
                        onRetry = onRetry,
                        onRemove = onRemove,
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadTaskRow(
    task: DownloadTask,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val adaptive = LocalAdaptive.current
    val shape = RoundedCornerShape(20.dp)
    val statusText = when (task.status) {
        DownloadStatus.WAITING -> "等待中…"
        DownloadStatus.DOWNLOADING -> buildString {
            append((task.percent * 100).toInt()).append("%")
            if (task.speed.isNotEmpty()) append(" · ").append(task.speed)
            if (task.total > 0) {
                append(" · ").append(sizeFormate(task.downloaded))
                append("/").append(sizeFormate(task.total))
            }
        }
        DownloadStatus.PAUSED -> "已暂停"
        DownloadStatus.COMPLETED ->
            if (task.type == DownloadTaskType.SONG && task.quality.isNotEmpty())
                "已完成 · ${task.quality}"
            else "已完成"
        DownloadStatus.ERROR -> "失败：${task.errorMsg}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = adaptive.rowHeight)
            .clip(shape)
            .background(LumioContentBackground)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    if (task.status == DownloadStatus.ERROR) MaterialTheme.colorScheme.errorContainer else LumioPrimaryLight900
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (task.type == DownloadTaskType.MV) Icons.Default.Movie else Icons.Default.MusicNote,
                contentDescription = null,
                tint = if (task.status == DownloadStatus.ERROR) MaterialTheme.colorScheme.error else LumioPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                task.fileName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = LumioFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                statusText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = when (task.status) {
                    DownloadStatus.ERROR -> MaterialTheme.colorScheme.error
                    DownloadStatus.COMPLETED -> LumioGreen
                    else -> LumioFontLabel
                },
                modifier = Modifier.padding(top = 2.dp),
            )
            if (task.status == DownloadStatus.DOWNLOADING && task.total > 0) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { task.percent },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = LumioPrimary,
                    trackColor = LumioPrimaryLight600.copy(alpha = 0.5f),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            when (task.status) {
                DownloadStatus.DOWNLOADING -> LxIconButton(
                    onClick = { onPause(task.id) },
                    imageVector = Icons.Default.Pause,
                    contentDescription = "暂停",
                )
                DownloadStatus.PAUSED -> LxIconButton(
                    onClick = { onResume(task.id) },
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "继续",
                )
                DownloadStatus.ERROR -> LxIconButton(
                    onClick = { onRetry(task.id) },
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "重试",
                )
                else -> {}
            }
            LxIconButton(
                onClick = { onRemove(task.id) },
                imageVector = Icons.Default.Delete,
                contentDescription = "删除",
            )
        }
    }
}

/** 下载音质选择弹窗（对齐 mobile MusicDownloadModal） */
@Composable
fun DownloadQualityDialog(
    info: com.music.fm.data.model.MusicInfo,
    defaultQuality: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var quality by remember { mutableStateOf(defaultQuality) }
    LumioDialog(
        onDismiss = onDismiss,
        title = "下载歌曲",
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
            LumioButton(text = "下载", icon = Icons.Default.Download, onClick = { onConfirm(quality) })
        },
    ) {
        Text(
            "${info.name} - ${info.singer}",
            fontSize = 13.sp,
            color = LumioFontLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        com.music.fm.data.model.Qualitys.all.forEach { q ->
            FocusSurface(
                onClick = { quality = q },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (quality == q) LumioPrimaryLight900.copy(alpha = 0.7f) else Color.Transparent,
                focusedScale = 1.03f,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = quality == q,
                        onClick = null, // 由整行点击处理，避免出现第二个焦点停靠点
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        com.music.fm.data.model.Qualitys.label(q),
                        fontSize = 15.sp,
                        color = LumioFont,
                    )
                }
            }
        }
    }
}
