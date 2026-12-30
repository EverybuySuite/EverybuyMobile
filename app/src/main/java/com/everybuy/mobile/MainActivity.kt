package com.everybuy.mobile

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.app.UiModeManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.everybuy.mobile.data.AuthState
import com.everybuy.mobile.ui.auth.AppFont
import com.everybuy.mobile.ui.auth.AppTheme
import com.everybuy.mobile.ui.auth.AuthDeepLink
import com.everybuy.mobile.ui.auth.AuthScreen
import com.everybuy.mobile.ui.auth.AuthViewModel
import com.everybuy.mobile.ui.auth.parseAuthDeepLink
import com.everybuy.mobile.ui.auth.readThemePreferenceValues
import com.everybuy.mobile.ui.theme.EverybuyTheme
import com.everybuy.mobile.ui.theme.isDark
import com.everybuy.mobile.ui.theme.resolveThemeAppearance
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var deepLink by mutableStateOf<AuthDeepLink?>(null)
    @Volatile private var firstComposeFrameReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val initialThemePreferences = readThemePreferenceValues(applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(UiModeManager::class.java).setApplicationNightMode(nightMode(initialThemePreferences.theme))
        }
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !firstComposeFrameReady }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
            } else {
                SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM)
            },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Keep the gesture/navigation area truly transparent so content draws edge-to-edge.
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        deepLink = parseAuthDeepLink(intent?.dataString)
        setContent {
            val viewModel: AuthViewModel = hiltViewModel()
            val state by viewModel.state.collectAsState()
            val theme by viewModel.theme.collectAsState(initial = initialThemePreferences.theme)
            val materialColors by viewModel.materialColors.collectAsState(initial = initialThemePreferences.materialColors)
            val font by viewModel.font.collectAsState(initial = AppFont.POPPINS)
            EverybuyTheme(theme = theme, materialColors = materialColors, font = font) {
                SideEffect {
                    // Keep the platform splash up until the local session snapshot has
                    // selected the first real destination. The remote restore is separate.
                    if (state != AuthState.Loading) {
                        firstComposeFrameReady = true
                    }
                }
                LaunchedEffect(theme) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        getSystemService(UiModeManager::class.java).setApplicationNightMode(nightMode(theme))
                    }
                }
                SystemBars(dark = resolveThemeAppearance(theme, materialColors, isSystemInDarkTheme()).isDark)
                AuthScreen(
                    state = state,
                    theme = theme,
                    materialColors = materialColors,
                    font = font,
                    signIn = viewModel::signIn,
                    verifyTotp = viewModel::verifyTotp,
                    selectBusiness = viewModel::selectBusiness,
                    chooseBusiness = viewModel::chooseBusiness,
                    retrySession = { viewModel.restore() },
                    signOut = { viewModel.signOut() },
                    setTheme = { viewModel.setTheme(it) },
                    setMaterialColors = { viewModel.setMaterialColors(it) },
                    setFont = { viewModel.setFont(it) },
                    deepLink = deepLink,
                    onDeepLinkHandled = {
                        deepLink = null
                        intent?.data = null
                    },
                )
            }
        }
    }

    private fun nightMode(theme: AppTheme): Int = when (theme) {
        AppTheme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
        AppTheme.LIGHT -> UiModeManager.MODE_NIGHT_NO
        AppTheme.DARK -> UiModeManager.MODE_NIGHT_YES
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink = parseAuthDeepLink(intent.dataString)
    }

    @Composable
    private fun SystemBars(dark: Boolean) {
        SideEffect {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    private companion object {
        const val LIGHT_SCRIM = 0xE6FFFFFF.toInt()
        const val DARK_SCRIM = 0x801B1B1B.toInt()
    }
}
