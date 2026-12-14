package com.longge.youji

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.longge.youji.data.THEME_DARK
import com.longge.youji.data.THEME_LIGHT
import com.longge.youji.ui.AppBackground
import com.longge.youji.ui.YoujiApp
import com.longge.youji.ui.YoujiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel()
            val data by vm.data.collectAsState()
            val systemDark = isSystemInDarkTheme()
            // 外观：跟系统 / 强制浅色 / 强制深色
            val dark = when (data.themeMode) {
                THEME_LIGHT -> false
                THEME_DARK -> true
                else -> systemDark
            }
            YoujiTheme(darkTheme = dark) {
                // 强制浅/深色时，状态栏与导航栏图标也要跟着反过来，否则深色下黑图标看不见
                LaunchedEffect(dark) {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                AppBackground {
                    YoujiApp(vm)
                }
            }
        }
    }
}
