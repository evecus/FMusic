package com.music.fm.ui

import com.music.fm.ui.theme.LumioAccentText
import com.music.fm.ui.theme.LumioContentBackground
import com.music.fm.data.NavPages
import com.music.fm.ui.component.tvKeepFocus
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.navigation.NavController
import com.music.fm.ui.component.FocusReturn
import com.music.fm.ui.component.ProvideFocusMemory
import com.music.fm.ui.component.requestFocusWhenReady
import androidx.activity.compose.BackHandler
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import com.music.fm.ui.component.FocusSurface
import com.music.fm.ui.component.LumioPageHeader
import com.music.fm.ui.theme.LumioBackgroundBrush
import com.music.fm.ui.theme.LumioBrandBrush
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.LumioFontLabel
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryDark100
import com.music.fm.ui.theme.LumioPrimaryLight900
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.music.fm.data.model.MusicInfo
import com.music.fm.player.PlayerUiState
import com.music.fm.ui.adaptive.LocalAdaptive
import com.music.fm.ui.adaptive.ProvideAdaptive
import com.music.fm.ui.component.AddToListDialog
import com.music.fm.ui.component.CoverDisc
import com.music.fm.ui.component.MiniPlayer
import com.music.fm.ui.component.MvLoadingDialog
import com.music.fm.ui.component.MvPlayerDialog
import com.music.fm.ui.component.SongRowActions
import com.music.fm.ui.component.LxIconButton
import com.music.fm.ui.component.lxFocusable
import com.music.fm.ui.download.DownloadScreen
import com.music.fm.ui.download.DownloadViewModel
import com.music.fm.ui.download.DownloadQualityDialog
import com.music.fm.ui.download.MvViewModel
import com.music.fm.ui.leaderboard.LeaderboardScreen
import com.music.fm.ui.leaderboard.LeaderboardViewModel
import com.music.fm.ui.mylist.MyListScreen
import com.music.fm.ui.mylist.MyListViewModel
import com.music.fm.ui.play.PlayScreen
import com.music.fm.ui.play.PlayViewModel
import com.music.fm.ui.search.SearchScreen
import com.music.fm.ui.search.SearchViewModel
import com.music.fm.ui.setting.SettingScreen
import com.music.fm.ui.setting.SettingViewModel
import com.music.fm.ui.songlist.SongListScreen
import com.music.fm.ui.songlist.SongListViewModel
import com.music.fm.ui.theme.FMusicTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

/** 导航项（播放不在其中：手机/平板经迷你播放条进入，TV 经左侧导航栏顶部按钮进入） */
private val tabs = listOf(
    NavTab("mylist", NavPages.label("mylist"), Icons.Default.Favorite),
    NavTab("search", NavPages.label("search"), Icons.Default.Search),
    NavTab("leaderboard", NavPages.label("leaderboard"), Icons.Default.FormatListNumbered),
    NavTab("songlist", NavPages.label("songlist"), Icons.AutoMirrored.Filled.QueueMusic),
    NavTab("download", NavPages.label("download"), Icons.Default.Download),
    NavTab("setting", NavPages.label("setting"), Icons.Default.Settings),
)

/** 按用户设置的顺序排列导航项 */
private fun orderedTabs(order: List<String>): List<NavTab> = tabs.sortedBy { order.indexOf(it.route) }

/** 播放页为独立全屏页面，不显示导航与迷你播放条 */
private val chromelessRoutes = setOf("play")

/** 无自带顶栏的页面（手机端为其补一个「汉堡 + 标题」栏） */
private val chromeTopTitles = mapOf(
    "download" to "下载",
    "setting" to "设置",
)

/** 悬浮迷你播放条占位（避免列表最后一项被遮住） */
private val miniOverlaySpace = 76.dp

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()

    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory)
    val leaderboardViewModel: LeaderboardViewModel = viewModel(factory = LeaderboardViewModel.Factory)
    val songListViewModel: SongListViewModel = viewModel(factory = SongListViewModel.Factory)
    val myListViewModel: MyListViewModel = viewModel(factory = MyListViewModel.Factory)
    val playViewModel: PlayViewModel = viewModel(factory = PlayViewModel.Factory)
    val settingViewModel: SettingViewModel = viewModel(factory = SettingViewModel.Factory)
    val downloadViewModel: DownloadViewModel = viewModel(factory = DownloadViewModel.Factory)
    val mvViewModel: MvViewModel = viewModel(factory = MvViewModel.Factory)

    val playerState by playViewModel.playerRepository.uiState.collectAsStateWithLifecycle()
    val settingState by settingViewModel.uiState.collectAsState()

    // 起始页取决于保存的导航顺序：读到设置前先不搭建界面
    if (!settingState.settingsLoaded) return
    // 只在启动时取一次：运行中调整顺序不能改变 NavHost 的起始页
    val startRoute = rememberSaveable { settingState.settings.navOrder.first() }
    val currentRoute = backStackEntry?.destination?.route ?: startRoute

    // 注入设备形态（含用户显示模式覆盖），TV 端同时放大字号
    ProvideAdaptive(displayMode = settingState.settings.displayMode) {
        // 系统栏：手机/平板正常显示状态栏；TV 全屏沉浸，不预留状态栏区域
        val view = LocalView.current
        val adaptive = LocalAdaptive.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = findActivityWindow(view) ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                // 状态栏 / 导航栏图标样式统一在 MainActivity 里按浅色主题设置
                if (adaptive.isTv) {
                    // TV：沉浸全屏，隐藏状态栏；从设置切回其他模式时恢复
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }

        FMusicTheme {
            // 迷你条悬浮在页面之上：内容铺满到底，仅通过该余量让列表末尾可滚出迷你条
            val bottomOverlay = if (!adaptive.isTv && currentRoute !in chromelessRoutes &&
                playerState.current != null
            ) miniOverlaySpace else 0.dp
            androidx.compose.runtime.CompositionLocalProvider(
                com.music.fm.ui.component.LocalBottomOverlay provides bottomOverlay,
            ) {
            Box(Modifier.fillMaxSize().background(LumioBackgroundBrush).tvKeepFocus()) {
            MainScaffold(
                navController = navController,
                currentRoute = currentRoute,
                startRoute = startRoute,
                searchViewModel = searchViewModel,
                leaderboardViewModel = leaderboardViewModel,
                songListViewModel = songListViewModel,
                myListViewModel = myListViewModel,
                playViewModel = playViewModel,
                settingViewModel = settingViewModel,
                downloadViewModel = downloadViewModel,
                mvViewModel = mvViewModel,
                playerState = playerState,
                modifier = modifier,
            )
            }
            }
        }
    }
}

private fun findActivityWindow(view: android.view.View): android.view.Window? {
    var ctx = view.context
    while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
    return (ctx as? Activity)?.window
}

@Composable
private fun MainScaffold(
    navController: NavHostController,
    currentRoute: String,
    startRoute: String,
    searchViewModel: SearchViewModel,
    leaderboardViewModel: LeaderboardViewModel,
    songListViewModel: SongListViewModel,
    myListViewModel: MyListViewModel,
    playViewModel: PlayViewModel,
    settingViewModel: SettingViewModel,
    downloadViewModel: DownloadViewModel,
    mvViewModel: MvViewModel,
    playerState: PlayerUiState,
    modifier: Modifier = Modifier,
) {
    // 当前歌曲封面：优先取 PlayViewModel 解析出的封面，未就绪时回退到曲目自带 img
    val playExtra by playViewModel.extra.collectAsState()
    val coverUrl = playExtra.coverUrl ?: playerState.current?.img

    // “收藏到歌单”弹窗目标（搜索/排行/歌单行的收藏按钮触发）
    var addToListTarget by remember { mutableStateOf<MusicInfo?>(null) }
    val myListsState by myListViewModel.uiState.collectAsState()

    // TV：三个页面的「独立歌曲列表页」激活状态 —— 激活时隐藏左侧导航栏，全屏显示
    val songListUiState by songListViewModel.uiState.collectAsState()
    var myListShowGrid by rememberSaveable { mutableStateOf(true) }
    var leaderboardShowGrid by rememberSaveable { mutableStateOf(true) }

    // TV 连按两次返回键退出：停止播放服务（不再后台放歌）后结束应用
    val view = LocalView.current
    val onExitApp: () -> Unit = {
        var ctx: android.content.Context = view.context
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        (ctx as? Activity)?.let { activity ->
            val app = activity.application as com.music.fm.MusicApplication
            app.graph.playerRepository.stopPlayback()
            activity.finishAffinity()
        }
    }

    // 下载 / MV
    val downloadTasks by downloadViewModel.tasks.collectAsStateWithLifecycle()
    val mvState by mvViewModel.uiState.collectAsState()
    val settingUiState by settingViewModel.uiState.collectAsState()
    var downloadTarget by remember { mutableStateOf<MusicInfo?>(null) }
    val songActions = remember {
        SongRowActions(
            onDownload = { downloadTarget = it },
            onPlayMv = { mvViewModel.load(it) },
            onDownloadMv = { downloadViewModel.addMvTask(it) },
            onAddToList = { addToListTarget = it },
        )
    }

    val adaptive = LocalAdaptive.current

    // TV：连按两次返回键退出应用（第一次提示，2 秒内再按则停止播放并退出）。
    // 注册在 MainScaffold 最外层：各页面 / NavHost 的 BackHandler 更内层，优先消费返回键，
    // 只有回到导航根页面、没有其它返回目标时才会走到这里。
    var exitHintVisible by remember { mutableStateOf(false) }
    var lastExitBackAt by remember { mutableStateOf(0L) }
    LaunchedEffect(exitHintVisible) {
        if (exitHintVisible) {
            delay(2000L)
            exitHintVisible = false
        }
    }
    BackHandler(enabled = adaptive.isTv) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (exitHintVisible && now - lastExitBackAt <= 2000L) {
            onExitApp()
        } else {
            lastExitBackAt = now
            exitHintVisible = true
        }
    }

    // 播放页为独立全屏页面：不显示导航与迷你播放条
    val showChrome = currentRoute !in chromelessRoutes
    val isSideNav = !adaptive.isPhone
    // 歌曲列表独立页（排行榜榜内 / 歌单详情 / 收藏详情）激活：TV 与平板隐藏左侧导航栏
    // （手机无导航栏）；迷你播放条保持显示
    val songPageActive = showChrome && (
        (currentRoute == "leaderboard" && !leaderboardShowGrid) ||
            (currentRoute == "songlist" && songListUiState.detail != null) ||
            (currentRoute == "mylist" && !myListShowGrid)
        )
    val hideSideNav = songPageActive && !adaptive.isPhone

    // ── 抽屉导航（对齐 lx-music 侧栏）：手机所有页面 + 平板歌曲独立页的汉堡按钮打开 ──
    val drawerState = androidx.compose.material3.rememberDrawerState(
        androidx.compose.material3.DrawerValue.Closed,
    )
    val scope = rememberCoroutineScope()
    val openDrawer = {
        scope.launch { drawerState.open() }
        Unit
    }
    // 汉堡按钮仅手机显示（平板用左侧导航栏，TV 用左侧导航栏 + 焦点导航）
    val onOpenDrawer: (() -> Unit)? = if (adaptive.isPhone) openDrawer else null

    // TV 遥控器落焦点起点：进入带导航栏的页面时把焦点放到当前导航项
    val navFocus = remember { FocusRequester() }
    val playEntryFocus = remember { FocusRequester() }
    var lastRoute by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(currentRoute, adaptive.deviceType) {
        val from = lastRoute
        lastRoute = currentRoute
        if (!adaptive.isTv || !showChrome || songPageActive) return@LaunchedEffect
        when {
            // 从文件选择页返回：焦点由原页面自己恢复（见 restorableFocus）
            from?.startsWith("filepicker") == true -> Unit
            // 从播放页返回：回到进入前的位置，即导航栏顶部的播放页入口
            from == "play" -> playEntryFocus.requestFocusWhenReady()
            else -> runCatching { navFocus.requestFocus() }
        }
    }

    // 离开文件选择页（返回键 / 选中文件）即视为“返回”。回调早于原页面重新组合
    DisposableEffect(navController) {
        var previous: String? = null
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            if (previous?.startsWith("filepicker") == true) FocusReturn.arm()
            previous = destination.route
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    // 平板 / TV 的播放页会让整个导航区域离开组合树，这里负责保存并恢复其中各页面的状态
    val browseState = rememberSaveableStateHolder()

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !adaptive.isTv,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(
                    (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * 0.55f)
                        .coerceAtMost(200f).dp,
                ),
                drawerContainerColor = LumioContentBackground,
            ) {
                // 抽屉只给手机用。关闭状态下内容仍在屏幕左外侧参与焦点查找，
                // TV / 平板不放内容，避免按左键把焦点移到看不见的地方
                if (adaptive.isPhone) {
                    NavDrawerContent(
                        navTabs = orderedTabs(settingUiState.settings.navOrder),
                        currentRoute = currentRoute,
                        onSelect = { route ->
                            scope.launch { drawerState.close() }
                            navigateTab(navController, route)
                        },
                    )
                }
            }
        },
    ) {
    if (adaptive.isPhone) {
        // ── 手机：无底部导航栏；各页面左上角汉堡按钮打开抽屉导航 + 悬浮迷你播放条 ──
        // 内容区避让手势条；迷你条悬浮在手势区上方，底部不再留一层底色
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                // 搜索/下载/设置无自带顶栏：补一个「汉堡 + 标题」栏
                // （收藏/排行/歌单的汉堡集成在各自顶栏内）
                if (showChrome) {
                    chromeTopTitles[currentRoute]?.let { title ->
                        ChromeTopBar(title = title, onMenu = openDrawer)
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        modifier = Modifier
                            .fillMaxSize(),
                    ) {
                    composable("search") {
                        val state by searchViewModel.uiState.collectAsState()
                        SearchScreen(
                            state = state,
                            onKeywordChange = searchViewModel::onKeywordChange,
                            onSearch = searchViewModel::search,
                            onSearchWord = searchViewModel::searchWord,
                            onClearSearch = searchViewModel::clearSearch,
                            onSourceChange = searchViewModel::setSource,
                            onPlay = searchViewModel::playAll,
                            onLoadMore = searchViewModel::loadMore,
                            onRemoveHistory = searchViewModel::removeHistory,
                            onClearHistory = searchViewModel::clearHistory,
                            onAppendChar = searchViewModel::appendChar,
                            onBackspace = searchViewModel::backspace,
                            onClearInput = searchViewModel::clearInput,
                            onAddToList = { addToListTarget = it },
                            actions = songActions,
                            playingKey = playerState.current?.uniqueKey,
                            onOpenDrawer = onOpenDrawer,
                        )
                    }
                    composable("leaderboard") {
                        val state by leaderboardViewModel.uiState.collectAsState()
                        LeaderboardScreen(
                            state = state,
                            onSourceChange = leaderboardViewModel::setSource,
                            onBoardSelect = leaderboardViewModel::selectBoard,
                            onPlay = leaderboardViewModel::playAt,
                            onLoadMore = leaderboardViewModel::loadMore,
                            onAddToList = { addToListTarget = it },
                            actions = songActions,
                            playingKey = playerState.current?.uniqueKey,
                            tvShowBoardGrid = leaderboardShowGrid,
                            onTvShowBoardGridChange = { leaderboardShowGrid = it },
                            onOpenDrawer = onOpenDrawer,
                        )
                    }
                    composable("songlist") {
                        val state by songListViewModel.uiState.collectAsState()
                        SongListScreen(
                            state = state,
                            onSourceChange = songListViewModel::setSource,
                            onSortChange = songListViewModel::setSort,
                            onTagChange = songListViewModel::setTag,
                            onOpenDetail = songListViewModel::openDetail,
                            onOpenDetailById = songListViewModel::openDetailByText,
                            onCloseDetail = songListViewModel::closeDetail,
                            onPlay = songListViewModel::playAt,
                            onCollectPlaylist = songListViewModel::prepareCollectPlaylist,
                            onLoadMoreLists = songListViewModel::loadMoreLists,
                            onLoadMoreDetail = songListViewModel::loadMoreDetail,
                            onAddToList = { addToListTarget = it },
                            actions = songActions,
                            playingKey = playerState.current?.uniqueKey,
                            onOpenDrawer = onOpenDrawer,
                        )
                    }
                    composable("mylist") {
                        val state by myListViewModel.uiState.collectAsState()
                        MyListScreen(
                            state = state,
                            onRefreshMv = myListViewModel::refreshMvInfo,
                            onExportList = myListViewModel::exportListToUri,
                            onExportListToDownloads = myListViewModel::exportListToDownloads,
                            onImportList = myListViewModel::importListFromUri,
                            onSelectList = myListViewModel::selectList,
                            onCreateList = myListViewModel::createList,
                            onRenameList = myListViewModel::renameList,
                            onRemoveList = myListViewModel::removeList,
                            onPlay = myListViewModel::playAt,
                            onPlayAll = myListViewModel::playAll,
                            onRemoveSong = myListViewModel::removeSongAt,
                            onMoveSong = myListViewModel::moveSongAt,
                            onClearList = myListViewModel::clearList,
                            onToastConsumed = myListViewModel::consumeToast,
                            actions = songActions,
                            playingKey = playerState.current?.uniqueKey,
                            tvShowGrid = myListShowGrid,
                            onTvShowGridChange = { myListShowGrid = it },
                            onOpenDrawer = onOpenDrawer,
                        )
                    }
                    composable("play") {
                        PlayContent(
                            navController = navController,
                            playViewModel = playViewModel,
                            onAddToList = { addToListTarget = it },
                            onDownload = { downloadTarget = it },
                        )
                    }
                    composable("download") {
                        DownloadScreen(
                            tasks = downloadTasks,
                            onPause = downloadViewModel::pause,
                            onResume = downloadViewModel::resume,
                            onRetry = downloadViewModel::retry,
                            onRemove = downloadViewModel::remove,
                            onClearCompleted = downloadViewModel::clearCompleted,
                        )
                    }
                    composable("setting") {
                        val state by settingViewModel.uiState.collectAsState()
                        SettingScreen(
                            state = state,
                            onImport = settingViewModel::importScript,
                            onImportUrl = settingViewModel::importScriptFromUrl,
                            onRefreshScript = settingViewModel::refreshScript,
                            onToggleScript = settingViewModel::toggleScript,
                            onMoveScriptUp = settingViewModel::moveScriptUp,
                            onTestScript = settingViewModel::testScript,
                            onTestAllScripts = settingViewModel::testAllScripts,
                            onDeleteScript = settingViewModel::deleteScript,
                            onSetQuality = settingViewModel::setQuality,
                            onSetDisplayMode = settingViewModel::setDisplayMode,
                            onSetSourceOrder = settingViewModel::setSourceOrder,
                            onSetNavOrder = settingViewModel::setNavOrder,
                            onSetDownloadQuality = settingViewModel::setDownloadQuality,
                            onSetDownloadLyric = settingViewModel::setDownloadLyric,
                            onSetWriteTags = settingViewModel::setWriteTags,
                            onSetWriteCover = settingViewModel::setWriteCover,
                            onSetFileNameFormat = settingViewModel::setFileNameFormat,
                            onSetWriteRomaLyric = settingViewModel::setWriteRomaLyric,
                            onSetWriteEmbeddedLyric = settingViewModel::setWriteEmbeddedLyric,
                            onSetAutoToggleSourceDownload = settingViewModel::setAutoToggleSourceDownload,
                            onSetCacheEnabled = settingViewModel::setCacheEnabled,
                            onSetPrefetchNext = settingViewModel::setPrefetchNext,
                            onSetCacheMaxMb = settingViewModel::setCacheMaxMb,
                            onClearCache = settingViewModel::clearCache,
                            onRefreshCacheSize = settingViewModel::refreshCacheSize,
                            onNotifyMessage = settingViewModel::notifyMessage,
                            onExportLists = settingViewModel::exportListsToUri,
                            onExportListsToDownloads = settingViewModel::exportListsToDownloads,
                            onImportLists = settingViewModel::prepareListImport,
                            onConfirmListImport = settingViewModel::confirmListImport,
                            onCancelListImport = settingViewModel::cancelListImport,
                            onConsumeMessage = settingViewModel::consumeMessage,
                        )
                    }
                    }
                }
            }
            // 悬浮迷你播放条：白底胶囊直接浮于页面之上（圆角与阴影在组件内）
            if (showChrome && playerState.current != null) {
                MiniPlayer(
                    state = playerState,
                    onToggle = playViewModel::togglePlay,
                    onClick = { navController.navigate("play") { launchSingleTop = true } },
                    coverUrl = coverUrl,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 10.dp),
                )
            }
        }
    } else {
        // ── 平板 / TV ──
        if (currentRoute == "play") {
            // 播放页为独立全屏页面，不显示左侧导航栏（与手机一致）；
            // 平板显示状态栏需避让，TV 全屏沉浸不预留
            // 这里不会组合 NavHost（其自带的返回处理随之失效），返回键必须显式处理：
            // 否则遥控器返回键会直接退出应用，而不是回到进入播放页之前的页面。
            BackHandler { navController.popBackStack() }
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (!adaptive.isTv) Modifier.statusBarsPadding() else Modifier),
            ) {
                PlayContent(
                    navController = navController,
                    playViewModel = playViewModel,
                    onAddToList = { addToListTarget = it },
                    onDownload = { downloadTarget = it },
                )
            }
        } else {
        // ── 左侧导航栏 + 右侧内容（歌曲列表独立页时不显示导航栏，内容全屏） ──
        browseState.SaveableStateProvider("browse") {
            Row(modifier = modifier.fillMaxSize()) {
                if (!hideSideNav) {
                    SideNavBar(
                        navTabs = orderedTabs(settingUiState.settings.navOrder),
                        currentRoute = currentRoute,
                        navFocus = navFocus,
                        playEntryFocus = playEntryFocus,
                        isTv = adaptive.isTv,
                        playerState = playerState,
                        coverUrl = coverUrl,
                        loading = playerState.loading,
                        onSelect = { navigateTab(navController, it) },
                        onToggle = playViewModel::togglePlay,
                        onPrevious = playViewModel::previous,
                        onNext = playViewModel::next,
                        onOpenPlay = { navController.navigate("play") { launchSingleTop = true } },
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        // 平板：状态栏与手势条避让（TV 全屏不预留）
                        .then(
                            if (!adaptive.isTv) Modifier.statusBarsPadding().navigationBarsPadding()
                            else Modifier
                        ),
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        modifier = Modifier
                            .fillMaxSize(),
                    ) {
                        composable("search") {
                            val state by searchViewModel.uiState.collectAsState()
                            SearchScreen(
                                state = state,
                                onKeywordChange = searchViewModel::onKeywordChange,
                                onSearch = searchViewModel::search,
                                onSearchWord = searchViewModel::searchWord,
                                onClearSearch = searchViewModel::clearSearch,
                                onSourceChange = searchViewModel::setSource,
                                onPlay = searchViewModel::playAll,
                                onLoadMore = searchViewModel::loadMore,
                                onRemoveHistory = searchViewModel::removeHistory,
                                onClearHistory = searchViewModel::clearHistory,
                                onAppendChar = searchViewModel::appendChar,
                                onBackspace = searchViewModel::backspace,
                                onClearInput = searchViewModel::clearInput,
                                onAddToList = { addToListTarget = it },
                                actions = songActions,
                                playingKey = playerState.current?.uniqueKey,
                                onOpenDrawer = onOpenDrawer,
                            )
                        }
                        composable("leaderboard") {
                            val state by leaderboardViewModel.uiState.collectAsState()
                            LeaderboardScreen(
                                state = state,
                                onSourceChange = leaderboardViewModel::setSource,
                                onBoardSelect = leaderboardViewModel::selectBoard,
                                onPlay = leaderboardViewModel::playAt,
                                onLoadMore = leaderboardViewModel::loadMore,
                                onAddToList = { addToListTarget = it },
                                actions = songActions,
                                playingKey = playerState.current?.uniqueKey,
                                tvShowBoardGrid = leaderboardShowGrid,
                                onTvShowBoardGridChange = { leaderboardShowGrid = it },
                                onOpenDrawer = onOpenDrawer,
                            )
                        }
                        composable("songlist") {
                            val state by songListViewModel.uiState.collectAsState()
                            SongListScreen(
                                state = state,
                                onSourceChange = songListViewModel::setSource,
                                onSortChange = songListViewModel::setSort,
                                onTagChange = songListViewModel::setTag,
                                onOpenDetail = songListViewModel::openDetail,
                                onOpenDetailById = songListViewModel::openDetailByText,
                                onCloseDetail = songListViewModel::closeDetail,
                                onPlay = songListViewModel::playAt,
                                onCollectPlaylist = songListViewModel::prepareCollectPlaylist,
                                onLoadMoreLists = songListViewModel::loadMoreLists,
                                onLoadMoreDetail = songListViewModel::loadMoreDetail,
                                onAddToList = { addToListTarget = it },
                                actions = songActions,
                                playingKey = playerState.current?.uniqueKey,
                                onOpenDrawer = onOpenDrawer,
                            )
                        }
                        composable("mylist") {
                            val state by myListViewModel.uiState.collectAsState()
                            MyListScreen(
                                state = state,
                                onRefreshMv = myListViewModel::refreshMvInfo,
                                onExportList = myListViewModel::exportListToUri,
                                onExportListToDownloads = myListViewModel::exportListToDownloads,
                                onImportList = myListViewModel::importListFromUri,
                                onOpenImportFilePicker = if (adaptive.isTv) {
                                    {
                                        navController.navigate("filepicker_mylist") { launchSingleTop = true }
                                    }
                                } else null,
                                onSelectList = myListViewModel::selectList,
                                onCreateList = myListViewModel::createList,
                                onRenameList = myListViewModel::renameList,
                                onRemoveList = myListViewModel::removeList,
                                onPlay = myListViewModel::playAt,
                                onPlayAll = myListViewModel::playAll,
                                onRemoveSong = myListViewModel::removeSongAt,
                                onMoveSong = myListViewModel::moveSongAt,
                                onClearList = myListViewModel::clearList,
                                onToastConsumed = myListViewModel::consumeToast,
                                actions = songActions,
                                playingKey = playerState.current?.uniqueKey,
                                tvShowGrid = myListShowGrid,
                                onTvShowGridChange = { myListShowGrid = it },
                                onOpenDrawer = onOpenDrawer,
                            )
                        }
                        composable("play") {
                            // 实际渲染走外层的独立全屏分支，这里仅注册目的地
                            PlayContent(
                                navController = navController,
                                playViewModel = playViewModel,
                                onAddToList = { addToListTarget = it },
                                onDownload = { downloadTarget = it },
                            )
                        }
                        composable("download") {
                            DownloadScreen(
                                tasks = downloadTasks,
                                onPause = downloadViewModel::pause,
                                onResume = downloadViewModel::resume,
                                onRetry = downloadViewModel::retry,
                                onRemove = downloadViewModel::remove,
                                onClearCompleted = downloadViewModel::clearCompleted,
                            )
                        }
                        composable("filepicker") {
                            com.music.fm.ui.filepicker.FilePickerScreen(
                                onFileSelected = { path ->
                                    settingViewModel.importScriptFromFile(path)
                                    navController.popBackStack()
                                },
                                onDismiss = { navController.popBackStack() },
                            )
                        }
                        composable("filepicker_mylist") {
                            com.music.fm.ui.filepicker.FilePickerScreen(
                                onFileSelected = { path ->
                                    myListViewModel.importListFromFile(path)
                                    navController.popBackStack()
                                },
                                onDismiss = { navController.popBackStack() },
                                extensions = setOf("lxmc", "json"),
                                title = "选择歌单备份文件（.lxmc）",
                            )
                        }
                        composable("filepicker_list") {
                            com.music.fm.ui.filepicker.FilePickerScreen(
                                onFileSelected = { path ->
                                    settingViewModel.prepareListImportFromFile(path)
                                    navController.popBackStack()
                                },
                                onDismiss = { navController.popBackStack() },
                                extensions = setOf("lxmc", "json"),
                                title = "选择列表备份文件（.lxmc）",
                            )
                        }
                        composable("setting") {
                            ProvideFocusMemory {
                                val state by settingViewModel.uiState.collectAsState()
                                SettingScreen(
                                    state = state,
                                    onImport = settingViewModel::importScript,
                                    onImportUrl = settingViewModel::importScriptFromUrl,
                                    onRefreshScript = settingViewModel::refreshScript,
                                    onToggleScript = settingViewModel::toggleScript,
                                    onMoveScriptUp = settingViewModel::moveScriptUp,
                                    onTestScript = settingViewModel::testScript,
                                    onTestAllScripts = settingViewModel::testAllScripts,
                                    onDeleteScript = settingViewModel::deleteScript,
                                    onSetQuality = settingViewModel::setQuality,
                                    onSetDisplayMode = settingViewModel::setDisplayMode,
                                    onSetSourceOrder = settingViewModel::setSourceOrder,
                                    onSetNavOrder = settingViewModel::setNavOrder,
                                    onSetDownloadQuality = settingViewModel::setDownloadQuality,
                                    onSetDownloadLyric = settingViewModel::setDownloadLyric,
                                    onSetWriteTags = settingViewModel::setWriteTags,
                                    onSetWriteCover = settingViewModel::setWriteCover,
                                    onSetFileNameFormat = settingViewModel::setFileNameFormat,
                                    onSetWriteRomaLyric = settingViewModel::setWriteRomaLyric,
                                    onSetWriteEmbeddedLyric = settingViewModel::setWriteEmbeddedLyric,
                                    onSetAutoToggleSourceDownload = settingViewModel::setAutoToggleSourceDownload,
                                    onSetCacheEnabled = settingViewModel::setCacheEnabled,
                                    onSetPrefetchNext = settingViewModel::setPrefetchNext,
                                    onSetCacheMaxMb = settingViewModel::setCacheMaxMb,
                                    onClearCache = settingViewModel::clearCache,
                                    onRefreshCacheSize = settingViewModel::refreshCacheSize,
                                    onNotifyMessage = settingViewModel::notifyMessage,
                                    onExportLists = settingViewModel::exportListsToUri,
                                    onExportListsToDownloads = settingViewModel::exportListsToDownloads,
                                    onImportLists = settingViewModel::prepareListImport,
                                    onConfirmListImport = settingViewModel::confirmListImport,
                                    onCancelListImport = settingViewModel::cancelListImport,
                                    onOpenListFilePicker = if (adaptive.isTv) {
                                        {
                                            navController.navigate("filepicker_list") { launchSingleTop = true }
                                        }
                                    } else null,
                                    onOpenFilePicker = if (adaptive.isTv) {
                                        {
                                            navController.navigate("filepicker") { launchSingleTop = true }
                                        }
                                    } else null,
                                    onConsumeMessage = settingViewModel::consumeMessage,
                                )
                            }
                        }
                    }
                    // 平板：迷你播放条白底胶囊悬浮在底部（与手机一致）；TV 不显示迷你条
                    if (showChrome && !adaptive.isTv && playerState.current != null) {
                        MiniPlayer(
                            state = playerState,
                            onToggle = playViewModel::togglePlay,
                            onClick = { navController.navigate("play") { launchSingleTop = true } },
                            coverUrl = coverUrl,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 10.dp)
                                .widthIn(max = 460.dp),
                        )
                    }
                }
            }
        }
        }
    }
    } // ModalNavigationDrawer

    // 下载音质选择弹窗
    downloadTarget?.let { info ->
        DownloadQualityDialog(
            info = info,
            defaultQuality = settingUiState.settings.downloadQuality,
            onDismiss = { downloadTarget = null },
            onConfirm = { quality ->
                downloadViewModel.addSongTask(info, quality)
                downloadTarget = null
            },
        )
    }

    // MV：取链接中 / 全屏播放
    if (mvState.loading) {
        MvLoadingDialog("正在获取MV链接…")
    }
    mvState.url?.let { url ->
        MvPlayerDialog(
            url = url,
            title = mvState.title,
            startPositionMs = mvViewModel.resumePositionMs,
            startPlaying = mvViewModel.resumePlaying,
            onSaveProgress = mvViewModel::saveProgress,
            onDismiss = { mvViewModel.dismiss() },
        )
    }

    // “收藏到歌单”弹窗（选择目标歌单即收藏）
    addToListTarget?.let { song ->
        AddToListDialog(
            lists = myListsState.lists,
            songName = "${song.name} - ${song.singer}",
            onDismiss = { addToListTarget = null },
            onSelect = { list ->
                myListViewModel.addTo(list.id, song)
                addToListTarget = null
            },
        )
    }

    // TV 连按两次返回：底部浮层提示（不抢焦点、不拦截按键，2 秒后自动消失）
    if (adaptive.isTv && exitHintVisible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 72.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = RoundedCornerShape(28.dp),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
            ) {
                Text(
                    "再按一次退出APP",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                )
            }
        }
    }
}

private fun navigateTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** 播放页内容（手机 / 平板 / TV 三端共用） */
@Composable
private fun PlayContent(
    navController: NavHostController,
    playViewModel: PlayViewModel,
    onAddToList: (MusicInfo) -> Unit,
    onDownload: (MusicInfo) -> Unit,
) {
    val state by playViewModel.playerRepository.uiState.collectAsStateWithLifecycle()
    val extra by playViewModel.extra.collectAsState()
    PlayScreen(
        state = state,
        extra = extra,
        onToggle = playViewModel::togglePlay,
        onNext = playViewModel::next,
        onPrevious = playViewModel::previous,
        onSeek = playViewModel::seekTo,
        onCycleMode = playViewModel::cyclePlayMode,
        onBack = { navController.popBackStack() },
        onAddToList = onAddToList,
        onDownload = onDownload,
        onPlayQueueAt = playViewModel::playQueueAt,
    )
}

/** 手机端无自带顶栏页面的「汉堡 + 标题」栏 */
@Composable
private fun ChromeTopBar(title: String, onMenu: () -> Unit) {
    LumioPageHeader(title = title, onMenu = onMenu)
}

/** 导航项：图标 + 文字；选中为浅主色底 + 主色图文，TV / 键盘聚焦时放大并出现焦点框 */
@Composable
private fun NavItemRow(
    tab: NavTab,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    vertical: androidx.compose.ui.unit.Dp = 14.dp,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
) {
    val tint = if (selected) LumioPrimary else LumioFontLabel
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) LumioPrimaryLight900 else Color.Transparent,
        focusedScale = 1.04f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = vertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
            if (showLabel) {
                Spacer(Modifier.width(14.dp))
                Text(
                    tab.label,
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) LumioAccentText else LumioFont,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 手机抽屉导航内容：导航项（点击进入对应页面并关闭抽屉） */
@Composable
private fun NavDrawerContent(
    navTabs: List<NavTab>,
    currentRoute: String,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxHeight()) {
        Spacer(Modifier.statusBarsPadding().height(16.dp))
        navTabs.forEach { tab ->
            NavItemRow(
                tab = tab,
                selected = currentRoute == tab.route,
                showLabel = true,
                onClick = { onSelect(tab.route) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                vertical = 13.dp,
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * 平板 / TV 左侧导航栏。
 *  - 平板：纯导航项，悬浮迷你条在内容区底部，状态栏/手势条正常避让；
 *  - TV  ：Compose for TV 风格的「收起 / 展开」导航轨道 —— 平时只露出图标（96dp），
 *          遥控器焦点进入时向右展开显示文字（覆盖在内容之上，不挤压内容布局）；
 *          顶部为「正在播放」入口（进入播放页），全屏沉浸。
 */
@Composable
private fun SideNavBar(
    navTabs: List<NavTab>,
    currentRoute: String,
    navFocus: FocusRequester,
    playEntryFocus: FocusRequester,
    isTv: Boolean,
    playerState: PlayerUiState,
    coverUrl: String?,
    loading: Boolean,
    onSelect: (String) -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isTv) {
        TvSideRail(
            navTabs = navTabs,
            currentRoute = currentRoute,
            navFocus = navFocus,
            playEntryFocus = playEntryFocus,
            playerState = playerState,
            coverUrl = coverUrl,
            onSelect = onSelect,
            onOpenPlay = onOpenPlay,
            modifier = modifier,
        )
        return
    }
    Surface(
        modifier = modifier.fillMaxHeight(),
        shadowElevation = 3.dp,
        color = LumioContentBackground,
    ) {
        Column(
            modifier = Modifier
                .width(168.dp)
                .fillMaxHeight(),
        ) {
            Spacer(Modifier.statusBarsPadding().height(16.dp))
            navTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                NavItemRow(
                    tab = tab,
                    selected = selected,
                    showLabel = true,
                    onClick = { onSelect(tab.route) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .then(if (selected) Modifier.focusRequester(navFocus) else Modifier),
                    vertical = 12.dp,
                )
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/**
 * TV 导航轨道：固定 96dp 小尺寸，焦点移动时不再展开 / 放大宽度，不遮挡也不挤压右侧内容。
 * 顶部为圆形「播放页」入口（仅图标 / 封面），其下每个导航项为「图标 + 下方文字」。
 */
@Composable
private fun TvSideRail(
    navTabs: List<NavTab>,
    currentRoute: String,
    navFocus: FocusRequester,
    playEntryFocus: FocusRequester,
    playerState: PlayerUiState,
    coverUrl: String?,
    onSelect: (String) -> Unit,
    onOpenPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(96.dp)
            .fillMaxHeight()
            .zIndex(1f),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LumioContentBackground,
            shape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp),
            shadowElevation = 3.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TvPlayEntry(
                    playerState = playerState,
                    coverUrl = coverUrl,
                    onOpenPlay = onOpenPlay,
                    modifier = Modifier.focusRequester(playEntryFocus),
                )
                Spacer(Modifier.height(18.dp))
                navTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavItemColumn(
                        tab = tab,
                        selected = selected,
                        onClick = { onSelect(tab.route) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .then(if (selected) Modifier.focusRequester(navFocus) else Modifier),
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** TV 导航项：图标在上、文字在下（竖排），选中为浅主色底 + 主色图文 */
@Composable
private fun NavItemColumn(
    tab: NavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) LumioPrimary else LumioFontLabel
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) LumioPrimaryLight900 else Color.Transparent,
        contentAlignment = Alignment.Center,
        focusedScale = 1.04f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                tab.label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) LumioAccentText else LumioFont,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** TV 导航轨道顶部的「播放页」入口：只显示一个圆形图标（有封面时显示封面） */
@Composable
private fun TvPlayEntry(
    playerState: PlayerUiState,
    coverUrl: String?,
    onOpenPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = playerState.current
    FocusSurface(
        onClick = onOpenPlay,
        modifier = modifier.size(64.dp),
        shape = CircleShape,
        contentAlignment = Alignment.Center,
        focusedScale = 1.08f,
    ) {
        CoverDisc(
            coverUrl = coverUrl,
            contentDescription = "播放页",
            size = 52.dp,
            iconSize = 30.dp,
            overlayIcon = if (info != null && playerState.isPlaying) Icons.Default.GraphicEq else Icons.Default.Album,
        )
    }
}
