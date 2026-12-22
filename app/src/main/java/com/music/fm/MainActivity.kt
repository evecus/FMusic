package com.music.fm

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import com.music.fm.ui.theme.LumioAppBackground
import com.music.fm.ui.theme.LumioFont
import com.music.fm.ui.theme.ThemeState
import android.Manifest
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.music.fm.download.StorageAccess
import com.music.fm.ui.MainScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val storagePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    // Android 13+ 通知权限：用于通知栏播放条 / 锁屏 / 灵动岛（流体云）显示
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeState.load(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // 下载缺少存储权限时，由下载仓库通知这里去申请
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                (application as MusicApplication).graph.downloadRepository
                    .permissionRequests.collect {
                        if (StorageAccess.hasAccess(this@MainActivity)) return@collect
                        if (Build.VERSION.SDK_INT >= 30) {
                            StorageAccess.openAllFilesSettings(this@MainActivity)
                        } else {
                            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        }
                    }
            }
        }
        // targetSdk 35 强制 edge-to-edge：必须显式开启并交给 Compose 处理 insets
        // 系统栏图标深浅跟随应用内的主题设置（见下方 SideEffect），不随系统深色模式变化
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            // 主题切换时同步窗口底色与系统栏图标深浅
            val dark = ThemeState.dark
            val background = LumioAppBackground
            SideEffect {
                window.decorView.setBackgroundColor(background.toArgb())
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = background,
                contentColor = LumioFont,
            ) {
                MainScreen()
            }
        }
    }
}
