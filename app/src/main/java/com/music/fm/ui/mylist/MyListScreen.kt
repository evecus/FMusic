package com.music.fm.ui.mylist

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.music.fm.ui.component.FocusReturn
import com.music.fm.ui.component.LocalFocusMemory
import com.music.fm.ui.component.ProvideFocusMemory
import com.music.fm.ui.component.restorableFocus
import com.music.fm.ui.component.overlayPadding
import com.music.fm.ui.component.requestFocusWhenReady
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import com.music.fm.ui.component.LumioButton
import com.music.fm.ui.component.LumioButtonStyle
import com.music.fm.ui.component.LumioDialog
import com.music.fm.ui.component.LumioGradientCard
import com.music.fm.ui.component.LumioHeaderTextButton
import com.music.fm.ui.component.LumioPageHeader
import com.music.fm.ui.theme.LumioFont
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.fm.data.MyListMeta
import com.music.fm.ui.adaptive.AdaptiveInfo
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.component.LumioPagedSongPage
import com.music.fm.ui.component.LumioSongRow
import com.music.fm.ui.component.LxIconButton
import com.music.fm.ui.component.lxFocusable
import com.music.fm.ui.theme.LumioBoardCard
import com.music.fm.ui.theme.LumioDivider
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimary

/**
 * “收藏”页 — 对齐 Lumio 收藏面板（TVMyListGridPanel），全平台统一：
 *
 *  - 歌单选择：方块 Grid（手机 2 列 / 平板 3~4 列 / TV 5 列，
 *    宽高比 1.2、圆角 8、浅底 + 主色粗体居中），
 *    长按卡片打开居中操作弹窗（播放全部 / 新建 / 重命名 / 删除 / 重新导入MV / 导出 / 清空 + 取消；
 *    TV 为遥控器焦点落在卡片上长按确认键）；
 *  - 点击卡片进入独立歌曲列表页：双列、每页 10 首、底部分页条，
 *    顶栏不再放操作按钮（播放全部 / 清空 / 重新导入MV 收进长按歌单弹窗），遥控器返回键回歌单 Grid（无界面返回按钮）。
 */
@Composable
fun MyListScreen(
    state: MyListUiState,
    onSelectList: (String) -> Unit,
    onCreateList: (String) -> Unit,
    onRenameList: (String, String) -> Unit,
    onRemoveList: (String) -> Unit,
    onPlay: (Int) -> Unit,
    onPlayAll: (String) -> Unit,
    onRemoveSong: (Int) -> Unit,
    onMoveSong: (Int, Int) -> Unit,
    onClearList: (String) -> Unit,
    onRefreshMv: (String) -> Unit,
    onExportList: (String, android.net.Uri) -> Unit,
    onExportListToDownloads: (String, String) -> Unit,
    onImportList: (android.net.Uri) -> Unit,
    /** TV 无系统文件选择器时打开应用内文件选择页；非 TV 传 null */
    onOpenImportFilePicker: (() -> Unit)? = null,
    onToastConsumed: () -> Unit,
    actions: com.music.fm.ui.component.SongRowActions,
    playingKey: String? = null,
    /** 是否显示歌单方块 Grid（false = 独立歌曲页全屏，TV 下同时隐藏左侧导航） */
    tvShowGrid: Boolean = true,
    onTvShowGridChange: (Boolean) -> Unit = {},
    /** 左上角汉堡按钮回调（手机/平板歌曲独立页传入；null = 不显示汉堡） */
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val adaptive = LocalAdaptive.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MyListMeta?>(null) }
    var removeTarget by remember { mutableStateOf<MyListMeta?>(null) }

    LaunchedEffect(state.toast) {
        state.toast?.let {
            snackbarHostState.showSnackbar(it)
            onToastConsumed()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MyListContent(
            state = state,
            adaptive = adaptive,
            onSelectList = onSelectList,
            onPlay = onPlay,
            onPlayAll = onPlayAll,
            onRemoveSong = onRemoveSong,
            onMoveSong = onMoveSong,
            onClearList = onClearList,
            onRefreshMv = onRefreshMv,
            onExportList = onExportList,
            onExportListToDownloads = onExportListToDownloads,
            onImportList = onImportList,
            onOpenImportFilePicker = onOpenImportFilePicker,
            actions = actions,
            playingKey = playingKey,
            showGrid = tvShowGrid,
            onShowGridChange = onTvShowGridChange,
            onOpenDrawer = onOpenDrawer,
            onCreate = { showCreateDialog = true },
            onRename = { renameTarget = it },
            onRemove = { removeTarget = it },
            modifier = Modifier.fillMaxSize(),
        )
        SnackbarHost(
            snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    // ── 弹窗 ──
    if (showCreateDialog) {
        NameInputDialog(
            title = "新建歌单",
            initial = "",
            onDismiss = { showCreateDialog = false },
            onConfirm = {
                onCreateList(it)
                showCreateDialog = false
            },
        )
    }
    renameTarget?.let { target ->
        NameInputDialog(
            title = "重命名歌单",
            initial = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = {
                onRenameList(target.id, it)
                renameTarget = null
            },
        )
    }
    removeTarget?.let { target ->
        RemoveListDialog(
            name = target.name,
            onDismiss = { removeTarget = null },
            onConfirm = {
                onRemoveList(target.id)
                removeTarget = null
            },
        )
    }
}

// ── 歌单方块 Grid ↔ 独立分页歌曲页 ───────────────────────────────────────────

@Composable
private fun MyListContent(
    state: MyListUiState,
    adaptive: AdaptiveInfo,
    onSelectList: (String) -> Unit,
    onPlay: (Int) -> Unit,
    onPlayAll: (String) -> Unit,
    onRemoveSong: (Int) -> Unit,
    onMoveSong: (Int, Int) -> Unit,
    onClearList: (String) -> Unit,
    onRefreshMv: (String) -> Unit,
    onExportList: (String, android.net.Uri) -> Unit,
    onExportListToDownloads: (String, String) -> Unit,
    onImportList: (android.net.Uri) -> Unit,
    onOpenImportFilePicker: (() -> Unit)?,
    actions: com.music.fm.ui.component.SongRowActions,
    playingKey: String?,
    showGrid: Boolean,
    onShowGridChange: (Boolean) -> Unit,
    onOpenDrawer: (() -> Unit)?,
    onCreate: () -> Unit,
    onRename: (MyListMeta) -> Unit,
    onRemove: (MyListMeta) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuTarget by remember { mutableStateOf<MyListMeta?>(null) }
    var clearTarget by remember { mutableStateOf<MyListMeta?>(null) }
    // 导出：先记下要导出的歌单 id，SAF 选好保存位置后再写文件
    val context = androidx.compose.ui.platform.LocalContext.current
    var exportListId by remember { mutableStateOf<String?>(null) }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts
            .CreateDocument("application/octet-stream"),
    ) { uri ->
        val id = exportListId
        exportListId = null
        if (uri != null && id != null) onExportList(id, uri)
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onImportList) }
    val activeList = state.lists.firstOrNull { it.id == state.activeListId }
    // 歌单 Grid 与歌曲页各自保存状态：被盖住的一方离开组合树，返回时恢复
    val pages = rememberSaveableStateHolder()
    val backToGrid = {
        FocusReturn.arm()
        pages.removeState("songs") // 歌曲页已退出，下次进入从头开始
        onShowGridChange(true)
    }

    pages.SaveableStateProvider(if (showGrid) "grid" else "songs") {
        ProvideFocusMemory {
            if (showGrid) {
                Column(modifier = modifier.fillMaxSize()) {
                    // 顶部标题 + 新建入口
                    LumioPageHeader(
                        title = "收藏",
                        onMenu = onOpenDrawer,
                        actions = {
                            // 三端统一：文字按钮「新增」，靠右
                            LumioHeaderTextButton(
                                text = "新增",
                                onClick = onCreate,
                                modifier = Modifier.restorableFocus("create"),
                            )
                        },
                    )
                    MyListGrid(
                        lists = state.lists,
                        columns = adaptive.gridColumns,
                        onSelect = { list ->
                            onShowGridChange(false)
                            onSelectList(list.id)
                        },
                        onMenu = { menuTarget = it },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            } else if (adaptive.isTv) {
                // TV 独立歌曲列表页：双列、每页 10 首、底部分页、遥控器返回键回 Grid（全屏无侧栏）
                val pageSize = 10
                var page by rememberSaveable(state.activeListId) { mutableStateOf(0) }
                val start = page * pageSize
                LumioPagedSongPage(
                    title = activeList?.name ?: "收藏",
                    subTitle = "${state.songs.size} 首",
                    songs = state.songs,
                    page = page,
                    hasNextPage = start + pageSize < state.songs.size,
                    onPageChange = { page = it },
                    onPlay = onPlay,
                    actions = actions,
                    playingKey = playingKey,
                    onBack = backToGrid,
                    rowExtraItems = { idx ->
                        listOf(
                            com.music.fm.ui.component.SongExtraMenuItem(
                                Icons.Default.ArrowUpward, "上移", { onMoveSong(idx, -1) },
                            ),
                            com.music.fm.ui.component.SongExtraMenuItem(
                                Icons.Default.ArrowDownward, "下移", { onMoveSong(idx, +1) },
                            ),
                            com.music.fm.ui.component.SongExtraMenuItem(
                                Icons.Default.Close, "移除出歌单", { onRemoveSong(idx) },
                            ),
                        )
                    },
                    modifier = modifier,
                )
            } else {
                // 手机 / 平板歌曲列表页：普通滚动列表不分页（手机单列 / 平板双列），
                // 行内不显示音源标签；底部导航栏 / 左侧导航栏与悬浮迷你播放条保持显示
                androidx.activity.compose.BackHandler { backToGrid() }
                val extraItems: (Int) -> List<com.music.fm.ui.component.SongExtraMenuItem> = { idx ->
                    listOf(
                        com.music.fm.ui.component.SongExtraMenuItem(
                            Icons.Default.ArrowUpward, "上移", { onMoveSong(idx, -1) },
                        ),
                        com.music.fm.ui.component.SongExtraMenuItem(
                            Icons.Default.ArrowDownward, "下移", { onMoveSong(idx, +1) },
                        ),
                        com.music.fm.ui.component.SongExtraMenuItem(
                            Icons.Default.Close, "移除出歌单", { onRemoveSong(idx) },
                        ),
                    )
                }
                Column(modifier = modifier.fillMaxSize()) {
                    // 顶栏：返回 + 歌单名 + 数量 + 操作
                    LumioPageHeader(
                        title = activeList?.name ?: "收藏",
                        subtitle = if (state.songs.isNotEmpty()) "${state.songs.size} 首" else null,
                        onBack = backToGrid,
                    )
                    if (adaptive.twoPane) {
                        // 平板：双列
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = overlayPadding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            itemsIndexed(state.songs, key = { _, it -> it.uniqueKey }) { index, info ->
                                LumioSongRow(
                                    info = info,
                                    actions = actions,
                                    index = index + 1,
                                    isActive = playingKey == info.uniqueKey,
                                    showSourceBadge = false,
                                    onClick = { onPlay(index) },
                                    extraItems = extraItems(index),
                                )
                            }
                        }
                    } else {
                        // 手机：单列
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            // 手机：行拉满宽度，不留左右空白
                        contentPadding = overlayPadding(horizontal = 0.dp, vertical = 4.dp),
                        ) {
                            itemsIndexed(state.songs, key = { _, it -> it.uniqueKey }) { index, info ->
                                LumioSongRow(
                                    info = info,
                                    actions = actions,
                                    index = index + 1,
                                    isActive = playingKey == info.uniqueKey,
                                    showSourceBadge = false,
                                    onClick = { onPlay(index) },
                                    extraItems = extraItems(index),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 卡片「⋯」操作弹窗（对齐 Lumio ActionDialog：居中卡片 + 全宽按钮 + 右下取消）
    menuTarget?.let { target ->
        ListActionDialog(
            list = target,
            onDismiss = { menuTarget = null },
            onCreate = {
                menuTarget = null
                onCreate()
            },
            onRename = {
                menuTarget = null
                onRename(target)
            },
            onRemove = {
                menuTarget = null
                onRemove(target)
            },
            onPlayAll = {
                menuTarget = null
                onPlayAll(target.id)
            },
            onRefreshMv = {
                menuTarget = null
                onRefreshMv(target.id)
            },
            onImport = {
                menuTarget = null
                if (adaptive.isTv && onOpenImportFilePicker != null) {
                    onOpenImportFilePicker()
                } else {
                    runCatching { importLauncher.launch(arrayOf("*/*")) }.onFailure {
                        android.widget.Toast.makeText(
                            context, "当前设备没有可用的文件选择器", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onExport = {
                menuTarget = null
                if (adaptive.isTv) {
                    onExportListToDownloads(target.id, target.name)
                } else {
                    exportListId = target.id
                    runCatching {
                        exportLauncher.launch(com.music.fm.ui.mylist.exportFileName(target.name))
                    }.onFailure {
                        exportListId = null
                        android.widget.Toast.makeText(
                            context, "当前设备没有可用的文件选择器", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onClear = {
                menuTarget = null
                clearTarget = target
            },
        )
    }
    clearTarget?.let { target ->
        ClearListDialog(
            name = target.name,
            onDismiss = { clearTarget = null },
            onConfirm = {
                onClearList(target.id)
                clearTarget = null
            },
        )
    }
}

/** 歌单方块 Grid（对齐 Lumio TVMyListGridPanel：宽高比 1.2、圆角 8） */
@Composable
private fun MyListGrid(
    lists: List<MyListMeta>,
    columns: Int,
    onSelect: (MyListMeta) -> Unit,
    onMenu: (MyListMeta) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 从歌曲页返回时把焦点落到第一张卡片（遥控器方向键立即可用）
    val firstCardFocus = remember { FocusRequester() }
    // 返回时默认由 restorableFocus 回到原来的卡片；没有记录时才落到第一张
    val memory = LocalFocusMemory.current
    val focusFirst = remember { FocusReturn.pending && memory?.key == null }
    if (focusFirst) {
        LaunchedEffect(lists.isNotEmpty()) {
            if (lists.isNotEmpty()) firstCardFocus.requestFocusWhenReady()
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding = overlayPadding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(lists, key = { _, it -> it.id }) { index, list ->
            MyListCard(
                list = list,
                incomingFocus = if (index == 0) firstCardFocus else null,
                onClick = { onSelect(list) },
                onMenu = { onMenu(list) },
                modifier = Modifier.restorableFocus("list:${list.id}"),
            )
        }
    }
}

/**
 * 歌单方块卡片：渐变色底 + 白色粗体名称。
 * 操作弹窗由长按唤起：手机 / 平板长按卡片，TV 遥控器焦点落在卡片上长按确认键。
 */
@Composable
private fun MyListCard(
    list: MyListMeta,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    incomingFocus: FocusRequester? = null,
) {
    val cardFocus = incomingFocus ?: remember { FocusRequester() }
    // TV 确认键：短按 = 进入歌单，长按（≥500ms）= 弹操作菜单。
    // 用 onPreviewKeyEvent 接管全部确认键事件，不再交给 Surface 的键盘处理
    // （其按键重复会与自定义计时互相干扰）：
    //  - 首次 KeyDown 记录时刻；按住期间的重复 KeyDown 到时即触发菜单（只触发一次）；
    //  - KeyUp：未触发过长按则视为短按进入；若遥控器不发重复事件，按住 ≥500ms 的 KeyUp 也按长按处理；
    //  - 没有对应 KeyDown 的 KeyUp（如关闭弹窗时确认键抬起）直接吞掉，避免误进入歌单。
    var centerDownAt by remember { mutableStateOf(0L) }
    var longFired by remember { mutableStateOf(false) }


    LumioGradientCard(
        title = list.name,
        colorKey = list.id,
        icon = if (list.builtin) Icons.Default.Favorite else Icons.AutoMirrored.Filled.QueueMusic,
        onClick = onClick,
        onLongClick = onMenu,
        modifier = modifier
            .onPreviewKeyEvent { event ->
                val isCenter = event.key == Key.DirectionCenter || event.key == Key.Enter
                if (!isCenter) return@onPreviewKeyEvent false
                val now = System.currentTimeMillis()
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (event.nativeKeyEvent.repeatCount == 0 || centerDownAt == 0L) {
                            centerDownAt = now
                            longFired = false
                        } else if (!longFired && now - centerDownAt >= 500) {
                            longFired = true
                            onMenu()
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        val downAt = centerDownAt
                        val fired = longFired
                        centerDownAt = 0L
                        longFired = false
                        when {
                            downAt == 0L || fired -> Unit
                            now - downAt >= 500 -> onMenu()
                            else -> onClick()
                        }
                        true
                    }
                    else -> false
                }
            }
            .focusRequester(cardFocus),
    )
}

/** 居中操作弹窗：圆角卡片 + 全宽操作按钮 + 右下「取消」 */
@Composable
private fun ListActionDialog(
    list: MyListMeta,
    onDismiss: () -> Unit,
    onCreate: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    onPlayAll: () -> Unit,
    onRefreshMv: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
) {
    LumioDialog(
        onDismiss = onDismiss,
        title = list.name,
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
        },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                // 滚动视口会裁掉首尾按钮放大后超出的部分，上下留白
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LumioButton(
                text = "播放全部",
                icon = Icons.Default.PlayCircle,
                onClick = onPlayAll,
                modifier = Modifier.fillMaxWidth(),
            )
            LumioButton(
                text = "新建歌单",
                icon = Icons.Default.Add,
                onClick = onCreate,
                style = LumioButtonStyle.TONAL,
                modifier = Modifier.fillMaxWidth(),
            )
            LumioButton(
                text = "重命名",
                icon = Icons.Default.Edit,
                onClick = onRename,
                enabled = !list.builtin,
                style = LumioButtonStyle.TONAL,
                modifier = Modifier.fillMaxWidth(),
            )
            LumioButton(
                text = "删除歌单",
                icon = Icons.Default.Delete,
                onClick = onRemove,
                enabled = !list.builtin,
                style = LumioButtonStyle.OUTLINED,
                modifier = Modifier.fillMaxWidth(),
            )
            LumioButton(
                text = "重新导入MV信息",
                icon = Icons.Default.Sync,
                onClick = onRefreshMv,
                style = LumioButtonStyle.OUTLINED,
                modifier = Modifier.fillMaxWidth(),
            )
            LumioButton(
                text = "导入",
                icon = Icons.Default.FileDownload,
                onClick = onImport,
                style = LumioButtonStyle.OUTLINED,
                modifier = Modifier.fillMaxWidth(),
            )
            LumioButton(
                text = "导出",
                icon = Icons.Default.FileUpload,
                onClick = onExport,
                style = LumioButtonStyle.OUTLINED,
                modifier = Modifier.fillMaxWidth(),
            )
            LumioButton(
                text = "清空歌单",
                icon = Icons.Default.DeleteSweep,
                onClick = onClear,
                style = LumioButtonStyle.OUTLINED,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ── 输入 / 确认弹窗 ──────────────────────────────────────────────────────────

@Composable
private fun NameInputDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    LumioDialog(
        onDismiss = onDismiss,
        title = title,
        autoFocus = false,
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
            LumioButton(
                text = "确定",
                onClick = { if (name.isNotBlank()) onConfirm(name) },
                enabled = name.isNotBlank(),
            )
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("歌单名称") },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
    }
}

@Composable
private fun ClearListDialog(
    name: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    LumioDialog(
        onDismiss = onDismiss,
        title = "清空歌单",
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
            LumioButton(text = "清空", onClick = onConfirm)
        },
    ) {
        Text("确定清空「$name」内的所有歌曲吗？", color = LumioFont, fontSize = 15.sp)
    }
}

@Composable
private fun RemoveListDialog(
    name: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    LumioDialog(
        onDismiss = onDismiss,
        title = "删除歌单",
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
            LumioButton(text = "删除", onClick = onConfirm)
        },
    ) {
        Text("确定删除「$name」吗？歌单内歌曲将一并清除。", color = LumioFont, fontSize = 15.sp)
    }
}
