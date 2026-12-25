package com.music.fm.ui.setting

import androidx.compose.ui.draw.shadow
import com.music.fm.ui.theme.FocusColor
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.AccentColor
import com.music.fm.ui.theme.LumioAccentText
import com.music.fm.ui.theme.FocusFill
import com.music.fm.ui.theme.LumioBorder
import com.music.fm.ui.theme.LumioContentBackground
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.Check
import com.music.fm.ui.component.restorableFocus
import com.music.fm.ui.component.LocalBottomOverlay
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.music.fm.ui.component.FocusSurface
import com.music.fm.ui.component.LumioButton
import com.music.fm.ui.component.LumioButtonStyle
import com.music.fm.ui.component.LumioDialog
import com.music.fm.ui.component.LumioSectionCard
import com.music.fm.ui.component.LumioTagPill
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.ThemeState
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimaryLight900
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.music.fm.data.DisplayMode
import com.music.fm.data.NavPages
import com.music.fm.data.model.Qualitys
import com.music.fm.data.model.Sources
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.component.LxIconButton
import com.music.fm.ui.component.lxFocusable
import kotlinx.coroutines.delay

/** 设置页：自定义音源脚本、默认音质、显示模式、下载（三端自适应，TV 端全部可聚焦） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingScreen(
    state: SettingUiState,
    onImport: (android.net.Uri) -> Unit,
    onImportUrl: (String) -> Unit,
    onRefreshScript: (String) -> Unit,
    onToggleScript: (String) -> Unit,
    onMoveScriptUp: (String) -> Unit,
    onTestScript: (String) -> Unit,
    onTestAllScripts: () -> Unit,
    onDeleteScript: (String) -> Unit,
    onSetQuality: (String) -> Unit,
    onSetDisplayMode: (DisplayMode) -> Unit,
    onSetSourceOrder: (List<String>) -> Unit,
    onSetNavOrder: (List<String>) -> Unit,
    onSetDownloadQuality: (String) -> Unit,
    onSetDownloadLyric: (Boolean) -> Unit,
    onSetWriteTags: (Boolean) -> Unit,
    onSetWriteCover: (Boolean) -> Unit,
    onSetFileNameFormat: (String) -> Unit,
    onSetWriteRomaLyric: (Boolean) -> Unit,
    onSetWriteEmbeddedLyric: (Boolean) -> Unit,
    onSetAutoToggleSourceDownload: (Boolean) -> Unit,
    onSetCacheEnabled: (Boolean) -> Unit,
    onSetPrefetchNext: (Boolean) -> Unit,
    onSetCacheMaxMb: (Int) -> Unit,
    onClearCache: () -> Unit,
    onRefreshCacheSize: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    onExportLists: (android.net.Uri) -> Unit,
    onExportListsToDownloads: () -> Unit,
    onImportLists: (android.net.Uri) -> Unit,
    onConfirmListImport: () -> Unit,
    onCancelListImport: () -> Unit,
    /** TV 端导入列表走自建文件选择页；null 时走系统 SAF */
    onOpenListFilePicker: (() -> Unit)? = null,
    /** TV 端走自建文件选择页；null 时走系统 SAF（手机 / 平板） */
    onOpenFilePicker: (() -> Unit)? = null,
    onConsumeMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val adaptive = LocalAdaptive.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showCacheSizeDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onRefreshCacheSize() }
    var showSourceOrderDialog by remember { mutableStateOf(false) }
    var showNavOrderDialog by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onImport) }
    val importListLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onImportLists) }
    val exportListLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri -> uri?.let(onExportLists) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onConsumeMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 平板 / TV 上限制内容宽度并居中，避免文字横向拉得太长
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (adaptive.contentMaxWidth != androidx.compose.ui.unit.Dp.Unspecified) {
                        Modifier.widthIn(max = adaptive.contentMaxWidth)
                    } else Modifier
                )
                .align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = adaptive.pagePadding, vertical = 12.dp)
                    .padding(bottom = LocalBottomOverlay.current),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 手机顶部已有「汉堡 + 标题」栏；平板 / TV 在页内放大标题
                if (!adaptive.isPhone) {
                    Text(
                        "设置",
                        style = MaterialTheme.typography.headlineSmall,
                        color = LumioFont,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                // ── 自定义音源 ──
                LumioSectionCard(
                    title = "自定义音源",
                    hint = "导入 FMusic 自定义音源脚本（.js），可从本地文件导入，也可直接粘贴远程链接导入；" +
                        "脚本在独立 QuickJS 沙箱中运行。可同时启用多个脚本：点击脚本行启用 / 停用，" +
                        "取播放 / 下载地址时按优先级从上到下依次尝试，前一个失败自动改用下一个，用 ↑ 提高优先级。",
                ) {
                    // 三个按钮在手机宽度下一行放不下（"全部测试"会被挤出屏幕），用 FlowRow 自动换行
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LumioButton(
                            text = "本地文件导入",
                            modifier = Modifier.restorableFocus("importScript"),
                            icon = Icons.Default.Add,
                            onClick = {
                                if (onOpenFilePicker != null) {
                                    // TV：自建文件选择页（TV 系统普遍没有 SAF 选择器）
                                    onOpenFilePicker()
                                } else {
                                    // 手机 / 平板：系统文件选择器；部分设备没有会抛异常，兜底提示
                                    runCatching {
                                        launcher.launch(
                                            arrayOf("text/javascript", "application/javascript", "*/*")
                                        )
                                    }.onFailure {
                                        onNotifyMessage("当前设备没有可用的文件选择器，请改用「链接导入」")
                                    }
                                }
                            },
                            enabled = !state.importing,
                        )
                        LumioButton(
                            text = "链接导入",
                            icon = Icons.Default.Link,
                            onClick = { showUrlDialog = true },
                            enabled = !state.importing,
                            style = LumioButtonStyle.TONAL,
                        )
                        if (state.scripts.isNotEmpty()) {
                            LumioButton(
                                text = "全部测试",
                                icon = Icons.Default.PlayArrow,
                                onClick = onTestAllScripts,
                                enabled = state.scriptTests.values.none { it.running },
                                style = LumioButtonStyle.TONAL,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (state.scripts.isEmpty()) {
                        Text(
                            "尚未导入任何音源脚本。未导入时无法获取播放地址（内置取 URL 接口已移除）。",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        if (state.settings.apiScriptIds.isEmpty()) {
                            Text(
                                "尚未启用任何音源脚本，点击下方脚本行启用。",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        // 已启用的按优先级排在前面，其余在后
                        val enabledIds = state.settings.apiScriptIds
                        val ordered = enabledIds.mapNotNull { id -> state.scripts.firstOrNull { it.id == id } } +
                            state.scripts.filter { it.id !in enabledIds }
                        ordered.forEach { script ->
                            val rank = enabledIds.indexOf(script.id).let { if (it >= 0) it + 1 else null }
                            ScriptRow(
                                name = script.name,
                                meta = buildString {
                                    val hasMeta = script.version.isNotEmpty() || script.author.isNotEmpty()
                                    if (script.version.isNotEmpty()) append(script.version)
                                    if (script.author.isNotEmpty()) {
                                        if (script.version.isNotEmpty()) append(" · ")
                                        append(script.author)
                                    }
                                    if (script.sourceUrl.isNotBlank()) {
                                        if (hasMeta) append(" · ")
                                        append(shortUrl(script.sourceUrl))
                                    }
                                    if (isEmpty()) append(script.id.take(8))
                                },
                                selected = rank != null,
                                rank = rank,
                                canRefresh = script.sourceUrl.isNotBlank(),
                                onSelect = { onToggleScript(script.id) },
                                onMoveUp = { onMoveScriptUp(script.id) },
                                testing = state.scriptTests[script.id]?.running == true,
                                onTest = { onTestScript(script.id) },
                                onRefresh = { onRefreshScript(script.id) },
                                onDelete = { onDeleteScript(script.id) },
                            )
                            state.scriptTests[script.id]?.let { test ->
                                val order = state.settings.sourceOrder
                                ScriptTestResult(test.copy(items = test.items.sortedBy { order.indexOf(it.source) }))
                            }
                        }
                    }
                }

                // ── 默认音质 ──
                LumioSectionCard(title = "默认音质") {
                    ChoiceChips(
                        options = Qualitys.all,
                        selected = state.settings.defaultQuality,
                        label = { Qualitys.label(it) },
                        onSelect = onSetQuality,
                    )
                }

                // ── 主题模式 ──
                LumioSectionCard(title = "主题模式") {
                    ChoiceChips(
                        options = listOf(false, true),
                        selected = ThemeState.dark,
                        label = { if (it) "深色" else "浅色" },
                        onSelect = { ThemeState.set(context, it) },
                    )
                }

                // ── 主题色 ──
                LumioSectionCard(title = "主题色") {
                    SwatchChips(
                        options = AccentColor.entries,
                        selected = ThemeState.accent,
                        label = { it.label },
                        swatch = { Color(it.primary) },
                        onSelect = { ThemeState.setAccent(context, it) },
                    )
                }

                // ── 焦点框颜色（只有 TV 界面显示焦点框） ──
                if (adaptive.isTv) {
                    LumioSectionCard(title = "焦点颜色", hint = "遥控器当前选中项的边框与底色。") {
                        SwatchChips(
                            options = FocusColor.entries,
                            selected = ThemeState.focusColor,
                            label = { it.label },
                            swatch = { option -> option.ring?.let { Color(it) } ?: LumioPrimary },
                            onSelect = { ThemeState.setFocusColor(context, it) },
                        )
                    }
                }

                // ── 显示模式 ──
                LumioSectionCard(
                    title = "显示模式",
                    hint = "选择界面按哪种设备形态渲染；自动时按当前设备自动检测。" +
                        "切换后立即生效（导航结构：手机抽屉 / 平板左侧栏 / 电视收起式导航轨道）。",
                ) {
                    ChoiceChips(
                        options = DisplayMode.entries.toList(),
                        selected = state.settings.displayMode,
                        label = { it.label },
                        onSelect = onSetDisplayMode,
                    )
                }

                // ── 音乐平台排序 ──
                SortOrderRow(
                    title = "音乐平台排序",
                    summary = state.settings.sourceOrder.joinToString(" · ") { Sources.label(it) },
                    focusKey = "sourceOrder",
                    onClick = { showSourceOrderDialog = true },
                )

                // ── 页面导航排序 ──
                SortOrderRow(
                    title = "页面导航排序",
                    summary = state.settings.navOrder.joinToString(" · ") { NavPages.label(it) },
                    focusKey = "navOrder",
                    onClick = { showNavOrderDialog = true },
                )

                // ── 歌曲缓存 ──
                LumioSectionCard(
                    title = "歌曲缓存",
                    hint = "完整播放过的歌曲会保存在本机，再次播放时直接使用缓存、不再请求网络；" +
                        "超过上限后自动清理最久没播放的歌曲。",
                ) {
                    SwitchOption(
                        title = "缓存歌曲",
                        subtitle = "关闭后不再读写缓存，已缓存的内容保留到手动清理",
                        checked = state.settings.cacheEnabled,
                        onChange = onSetCacheEnabled,
                    )
                    SwitchOption(
                        title = "预缓存下一首",
                        subtitle = if (state.settings.cacheEnabled) {
                            "播放时提前下载下一首，切换时几乎不用缓冲；会多用一些流量"
                        } else {
                            "需先开启「缓存歌曲」"
                        },
                        checked = state.settings.cacheEnabled && state.settings.prefetchNext,
                        onChange = { if (state.settings.cacheEnabled) onSetPrefetchNext(it) },
                    )
                    FocusSurface(
                        onClick = { showCacheSizeDialog = true },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        shape = RoundedCornerShape(14.dp),
                        focusedScale = 1.02f,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("缓存上限", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = LumioFont)
                                Text(
                                    "已使用 " + (state.cacheBytes?.let { formatMb(it) } ?: "…"),
                                    fontSize = 12.sp,
                                    color = LumioFontLabel,
                                )
                            }
                            Text("${state.settings.cacheMaxMb} MB", fontSize = 15.sp, color = LumioFont)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LumioFontLabel)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LumioButton(
                        text = "清理缓存",
                        style = LumioButtonStyle.TONAL,
                        onClick = onClearCache,
                    )
                }

                // ── 下载 ──
                LumioSectionCard(
                    title = "下载",
                    hint = "下载歌曲与 MV 的默认设置；歌曲保存到 /sdcard/Music/fmusic，MV 保存到 /sdcard/Movie/fmusic（需授予文件访问权限）。",
                ) {
                    SubTitle("默认下载音质")
                    ChoiceChips(
                        options = Qualitys.all,
                        selected = state.settings.downloadQuality,
                        label = { Qualitys.label(it) },
                        onSelect = onSetDownloadQuality,
                    )
                    Spacer(Modifier.height(14.dp))
                    SubTitle("附加选项")
                    SwitchOption(
                        title = "下载失败自动换源",
                        subtitle = "获取下载地址多次失败后，自动到其它音源找同一首歌下载；目标音质不可用时降级到最接近的音质",
                        checked = state.settings.autoToggleSourceDownload,
                        onChange = onSetAutoToggleSourceDownload,
                    )
                    SwitchOption(
                        title = "写入标签",
                        subtitle = "写入歌名、歌手、专辑信息",
                        checked = state.settings.writeTags,
                        onChange = onSetWriteTags,
                    )
                    SwitchOption(
                        title = "下载歌词文件",
                        subtitle = "下载完成后保存同名 .lrc 歌词文件",
                        checked = state.settings.downloadLyric,
                        onChange = onSetDownloadLyric,
                    )
                    SwitchOption(
                        title = "写入罗马音歌词",
                        subtitle = "歌词中附带罗马音（需开启下载歌词文件或写入内嵌歌词）",
                        checked = state.settings.writeRomaLyric,
                        onChange = onSetWriteRomaLyric,
                    )
                    SwitchOption(
                        title = "写入内嵌歌词",
                        subtitle = "歌词写入音频文件，播放器可直接显示",
                        checked = state.settings.writeEmbeddedLyric,
                        onChange = onSetWriteEmbeddedLyric,
                    )
                    SwitchOption(
                        title = "写入封面",
                        subtitle = "封面图写入音频文件",
                        checked = state.settings.writeCover,
                        onChange = onSetWriteCover,
                    )
                    Spacer(Modifier.height(14.dp))
                    SubTitle("文件命名格式")
                    ChoiceChips(
                        options = com.music.fm.data.FileNameFormats.all,
                        selected = state.settings.fileNameFormat,
                        label = { it },
                        onSelect = onSetFileNameFormat,
                    )
                }

                // ── 备份与恢复 ──
                LumioSectionCard(
                    title = "备份与恢复",
                    hint = "导入 / 导出「收藏」中的列表，备份文件格式（.lxmc）与 lx-music 互通。",
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LumioButton(
                            text = "导入列表",
                            modifier = Modifier.restorableFocus("importList"),
                            style = LumioButtonStyle.TONAL,
                            onClick = {
                                if (onOpenListFilePicker != null) {
                                    onOpenListFilePicker()
                                } else {
                                    runCatching { importListLauncher.launch(arrayOf("*/*")) }
                                        .onFailure { onNotifyMessage("当前设备没有可用的文件选择器") }
                                }
                            },
                            enabled = !state.importing,
                        )
                        LumioButton(
                            text = "导出列表",
                            style = LumioButtonStyle.TONAL,
                            onClick = {
                                if (adaptive.isTv) {
                                    onExportListsToDownloads()
                                } else {
                                    runCatching { exportListLauncher.launch("fm_list.lxmc") }
                                        .onFailure { onNotifyMessage("当前设备没有可用的文件选择器") }
                                }
                            },
                            enabled = !state.importing,
                        )
                    }
                    if (adaptive.isTv) {
                        Text(
                            "TV 端导出的文件保存在 下载/FMusic 目录。",
                            fontSize = 12.sp,
                            color = LumioFontLabel,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                // ── 关于 ──
                LumioSectionCard(title = "关于") {
                    Text(
                        "FMusic · Jetpack Compose 重写版\n" +
                            "内置 kw / kg / tx / wy / mg / xm 六平台搜索与歌词；" +
                            "播放取 URL 依赖自定义音源脚本（与原版发货版一致）。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = LumioFontLabel,
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        SnackbarHost(
            snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    state.pendingListImport?.let { pending ->
        val songCount = pending.lists.sumOf { it.songs.size }
        LumioDialog(
            onDismiss = onCancelListImport,
            title = "导入列表",
            actions = {
                LumioButton(text = "取消", onClick = onCancelListImport, style = LumioButtonStyle.TEXT)
                LumioButton(text = "导入", onClick = onConfirmListImport)
            },
        ) {
            Text("将导入 ${pending.lists.size} 个列表，共 $songCount 首歌曲：", color = LumioFont, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            pending.lists.take(8).forEach {
                Text(
                    "· ${it.name}（${it.songs.size}）",
                    fontSize = 13.sp,
                    color = LumioFont,
                )
            }
            if (pending.lists.size > 8) {
                Text("… 等 ${pending.lists.size} 个", fontSize = 13.sp, color = LumioFont)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "与现有列表 ID 相同的将被覆盖（保留本地列表名）。",
                fontSize = 12.sp,
                color = LumioFontLabel,
            )
        }
    }

    if (showCacheSizeDialog) {
        CacheSizeDialog(
            currentMb = state.settings.cacheMaxMb,
            onDismiss = { showCacheSizeDialog = false },
            onConfirm = { mb ->
                onSetCacheMaxMb(mb)
                showCacheSizeDialog = false
            },
        )
    }

    if (showSourceOrderDialog) {
        SortOrderDialog(
            title = "音乐平台排序",
            initialOrder = state.settings.sourceOrder,
            defaultOrder = Sources.online,
            label = Sources::label,
            onDismiss = { showSourceOrderDialog = false },
            onConfirm = { order ->
                onSetSourceOrder(order)
                showSourceOrderDialog = false
            },
        )
    }

    if (showNavOrderDialog) {
        SortOrderDialog(
            title = "页面导航排序",
            initialOrder = state.settings.navOrder,
            defaultOrder = NavPages.all,
            label = NavPages::label,
            onDismiss = { showNavOrderDialog = false },
            onConfirm = { order ->
                onSetNavOrder(order)
                showNavOrderDialog = false
            },
        )
    }

    if (showUrlDialog) {
        ImportUrlDialog(
            importing = state.importing,
            onDismiss = { showUrlDialog = false },
            onConfirm = { url ->
                onImportUrl(url)
                showUrlDialog = false
            },
        )
    }
}

/**
 * 「链接导入」弹窗：输入 .js 直链即可远程导入音源。
 * 支持 GitHub / Gitee 的 blob 网页链接，会自动转为 raw 直链。
 * TV 上弹窗内控件均可被遥控器聚焦，输入框自动获焦。
 */
@Composable
private fun ImportUrlDialog(
    importing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val inputFocus = remember { FocusRequester() }
    var text by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        runCatching { inputFocus.requestFocus() }
    }

    LumioDialog(
        onDismiss = { if (!importing) onDismiss() },
        title = "从链接导入音源",
        autoFocus = false,
        actions = {
            LumioButton(
                text = "取消",
                onClick = onDismiss,
                enabled = !importing,
                style = LumioButtonStyle.TEXT,
            )
            LumioButton(
                text = "导入",
                onClick = { onConfirm(text.trim()) },
                enabled = !importing && text.isNotBlank(),
            )
        },
    ) {
        Text(
            "粘贴 .js 直链即可导入；GitHub / Gitee 的 blob 网页链接会自动转为 raw 直链。" +
                "同一链接重复导入将覆盖更新已有脚本。",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = LumioFontLabel,
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("脚本链接") },
                placeholder = { Text("https://.../music-sdk.js") },
                singleLine = true,
                enabled = !importing,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(
                    onGo = { if (text.isNotBlank()) onConfirm(text.trim()) }
                ),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(inputFocus),
            )
            Spacer(Modifier.width(8.dp))
            LumioButton(
                text = "粘贴",
                style = LumioButtonStyle.TONAL,
                onClick = { clipboard.getText()?.text?.trim()?.let { text = it } },
                enabled = !importing,
            )
        }
        if (importing) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("正在下载…", fontSize = 12.sp, color = LumioFontLabel)
            }
        }
    }
}

private const val CACHE_MIN_MB = 100
private const val CACHE_MAX_MB = 102_400

private fun formatMb(bytes: Long): String = "%.1f MB".format(bytes / 1024.0 / 1024.0)

/** 缓存上限输入框（单位 MB，只接受数字） */
@Composable
private fun CacheSizeDialog(currentMb: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val inputFocus = remember { FocusRequester() }
    var text by remember { mutableStateOf(currentMb.toString()) }
    val value = text.toIntOrNull()?.takeIf { it in CACHE_MIN_MB..CACHE_MAX_MB }
    val submit = { value?.let(onConfirm) }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { inputFocus.requestFocus() }
    }

    LumioDialog(
        onDismiss = onDismiss,
        title = "缓存上限",
        autoFocus = false,
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
            LumioButton(text = "确定", onClick = { submit() }, enabled = value != null)
        },
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { input -> text = input.filter { it in '0'..'9' }.take(6) },
            label = { Text("大小（MB）") },
            supportingText = { Text("可填 $CACHE_MIN_MB - $CACHE_MAX_MB，1024 MB = 1 GB") },
            isError = value == null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(inputFocus),
        )
    }
}

/** URL 简短展示：去掉协议头并截断 */
private fun shortUrl(url: String): String {
    var s = url.trim()
    if (s.startsWith("https://", true)) s = s.removePrefix("https://")
    else if (s.startsWith("http://", true)) s = s.removePrefix("http://")
    return if (s.length > 42) s.take(40) + "…" else s
}

@Composable
private fun SubTitle(text: String) {
    Text(
        text,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = LumioFont,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** 单选胶囊组：自动换行（TV 上聚焦放大不会被横向滚动裁切） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceChips(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        options.forEach { option ->
            LumioTagPill(
                text = label(option),
                selected = option == selected,
                onClick = { onSelect(option) },
            )
        }
    }
}

/** 颜色单选：色点 + 名称的胶囊，选中项色点打勾（TV 上可逐个聚焦） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SwatchChips(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    /** 色点颜色；需要读取当前主题色，所以是 Composable */
    swatch: @Composable (T) -> Color,
    onSelect: (T) -> Unit,
) {
    val shape = RoundedCornerShape(50)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val dotColor = swatch(option)
            FocusSurface(
                onClick = { onSelect(option) },
                shape = shape,
                color = if (isSelected) LumioPrimaryLight900 else LumioContentBackground,
                focusedColor = if (isSelected) LumioPrimaryLight900 else FocusFill,
                focusedScale = 1.07f,
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .border(1.dp, if (isSelected) dotColor else LumioBorder, shape),
                )
                Row(
                    modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(20.dp).background(dotColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "已选中",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label(option),
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) LumioAccentText else LumioFont,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 音源脚本行：整行点击启用 / 停用（可多选），已启用的显示优先级，行尾为上移 / 更新 / 删除按钮 */
@Composable
private fun ScriptRow(
    name: String,
    meta: String,
    selected: Boolean,
    /** 已启用时的优先级（1 最高），未启用为 null */
    rank: Int?,
    canRefresh: Boolean,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    testing: Boolean,
    onTest: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FocusSurface(
            onClick = onSelect,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = if (selected) LumioPrimaryLight900.copy(alpha = 0.7f) else Color.Transparent,
            focusedScale = 1.02f,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = selected, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        if (rank != null) "$rank. $name" else name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = LumioFont,
                        maxLines = 1,
                    )
                    Text(
                        meta,
                        fontSize = 12.sp,
                        color = LumioFontLabel,
                        maxLines = 1,
                    )
                }
            }
        }
        if (rank != null && rank > 1) {
            LxIconButton(
                onClick = onMoveUp,
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = "提高优先级",
            )
        }
        LxIconButton(
            onClick = onTest,
            imageVector = Icons.Default.PlayArrow,
            contentDescription = "测试可用性",
            enabled = !testing,
        )
        if (canRefresh) {
            LxIconButton(
                onClick = onRefresh,
                imageVector = Icons.Default.Refresh,
                contentDescription = "更新脚本",
            )
        }
        LxIconButton(
            onClick = onDelete,
            imageVector = Icons.Default.Delete,
            contentDescription = "删除",
        )
    }
}

/** 脚本可用性测试结果：测试中显示进度，完成后给出汇总 + 各平台状态（只展示，不改动启用 / 优先级） */
@Composable
private fun ScriptTestResult(test: ScriptTestState) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 42.dp, end = 10.dp, bottom = 6.dp)) {
        val platformItems = test.items.filter { it.source.isNotEmpty() }
        val okCount = platformItems.count { it.ok }
        Text(
            when {
                test.running -> "测试中…（${platformItems.size}/${test.total}）"
                platformItems.isEmpty() -> "测试未完成"
                else -> "${test.total} 个平台中 $okCount 个可用"
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (!test.running && okCount == 0) MaterialTheme.colorScheme.error else LumioFont,
        )
        test.items.forEach { item ->
            val label = if (item.source.isEmpty()) "" else Sources.label(item.source) + "　"
            val text = if (item.ok) {
                "✓ $label${com.music.fm.data.model.Qualitys.label(item.quality)} · ${"%.1f".format(item.costMs / 1000f)}s"
            } else {
                "✗ $label${item.detail}"
            }
            Text(
                text,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = if (item.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** 开关行：整行点击切换，右侧为只读 Switch 展示状态（避免出现第二个焦点停靠点） */
@Composable
private fun SwitchOption(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    FocusSurface(
        onClick = { onChange(!checked) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = LumioFont)
                Text(subtitle, fontSize = 12.sp, lineHeight = 17.sp, color = LumioFontLabel)
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

/**
 * 设置页里的排序入口行，标题下方附当前顺序。
 * 整张卡片就是焦点项：若在 [LumioSectionCard] 内再套可聚焦行，TV 聚焦放大后会被卡片圆角裁掉两侧焦点框。
 */
@Composable
private fun SortOrderRow(title: String, summary: String, focusKey: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .restorableFocus(focusKey)
            // clip 必须为 false：shadow 默认会按 shape 裁剪，聚焦放大后的内容和焦点框会被切掉
            .shadow(
                1.5.dp, shape, clip = false,
                ambientColor = LumioPrimary.copy(alpha = 0.25f),
                spotColor = LumioPrimary.copy(alpha = 0.25f),
            ),
        shape = shape,
        color = LumioContentBackground,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = LumioFont)
                Text(
                    summary,
                    fontSize = 12.sp,
                    color = LumioFontLabel,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LumioFontLabel)
        }
    }
}

/**
 * 通用排序弹窗（音乐平台、页面导航共用）：用 ↑ / ↓ 调整顺序（触屏与遥控器通用），点「确定」后保存。
 * TV 上移动后焦点跟随被移动的项，方便连续按。
 */
@Composable
private fun SortOrderDialog(
    title: String,
    initialOrder: List<String>,
    defaultOrder: List<String>,
    label: (String) -> String,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    val isTv = LocalAdaptive.current.isTv
    var order by remember { mutableStateOf(initialOrder) }
    /** 最近一次移动：项 to 方向（-1 上移，1 下移） */
    var lastMove by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val upFocus = remember { defaultOrder.associateWith { FocusRequester() } }
    val downFocus = remember { defaultOrder.associateWith { FocusRequester() } }

    fun move(source: String, step: Int) {
        val from = order.indexOf(source)
        val to = from + step
        if (from < 0 || to !in order.indices) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        lastMove = source to step
    }

    LaunchedEffect(order) {
        val (source, step) = lastMove ?: return@LaunchedEffect
        if (!isTv) return@LaunchedEffect
        // 移到顶 / 底后同方向按钮已不可用，焦点换到反方向按钮
        val index = order.indexOf(source)
        val useUp = if (step < 0) index > 0 else index == order.lastIndex
        val target = if (useUp) upFocus else downFocus
        withFrameNanos { } // 等列表按新顺序完成布局
        runCatching { target.getValue(source).requestFocus() }
    }

    LumioDialog(
        onDismiss = onDismiss,
        title = title,
        autoFocus = false, // 第一个按钮（首项上移）不可用，焦点改给首项下移
        actions = {
            LumioButton(text = "取消", onClick = onDismiss, style = LumioButtonStyle.TEXT)
            LumioButton(text = "确定", onClick = { onConfirm(order) })
        },
    ) {
        LaunchedEffect(Unit) {
            if (!isTv) return@LaunchedEffect
            delay(80) // 等对话框首次布局完成
            runCatching { downFocus.getValue(order.first()).requestFocus() }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            order.forEachIndexed { index, source ->
                key(source) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${index + 1}. ${label(source)}",
                            fontSize = 16.sp,
                            color = LumioFont,
                            modifier = Modifier.weight(1f),
                        )
                        LxIconButton(
                            onClick = { move(source, -1) },
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "上移${label(source)}",
                            enabled = index > 0,
                            modifier = Modifier.focusRequester(upFocus.getValue(source)),
                        )
                        LxIconButton(
                            onClick = { move(source, 1) },
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "下移${label(source)}",
                            enabled = index < order.lastIndex,
                            modifier = Modifier.focusRequester(downFocus.getValue(source)),
                        )
                    }
                }
            }
            LumioButton(
                text = "恢复默认顺序",
                onClick = {
                    lastMove = null
                    order = defaultOrder
                },
                style = LumioButtonStyle.TEXT,
            )
        }
    }
}
