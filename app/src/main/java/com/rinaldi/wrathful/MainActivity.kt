package com.rinaldi.wrathful

import android.content.Intent
import android.os.Build
import com.rinaldi.wrathful.automation.AutomationNotifications
import com.rinaldi.wrathful.ui.InboxKey
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rinaldi.wrathful.core.designsystem.component.LocalAmountsHidden
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.feature.lock.LockScreen
import com.rinaldi.wrathful.feature.onboarding.OnboardingScreen
import com.rinaldi.wrathful.ui.LocalDemoMode
import com.rinaldi.wrathful.ui.MainUiState
import com.rinaldi.wrathful.ui.MainViewModel
import com.rinaldi.wrathful.ui.TopLevelDestination
import com.rinaldi.wrathful.ui.WrathfulAppShell
import dagger.hilt.android.AndroidEntryPoint

/** FragmentActivity (bukan ComponentActivity) karena BiometricPrompt membutuhkannya. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Tahan splash sampai preferensi & status kunci terbaca, supaya tidak berkedip
        // terang→gelap dan isi app tidak sempat terlihat sebelum layar kunci.
        splash.setKeepOnScreenCondition {
            viewModel.uiState.value is MainUiState.Loading || viewModel.locked.value == null
        }
        if (savedInstanceState == null) handleOpenIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val locked by viewModel.locked.collectAsStateWithLifecycle()
            val pending by viewModel.pendingDestination.collectAsStateWithLifecycle()
            val busy by viewModel.busy.collectAsStateWithLifecycle()
            val prefs = (state as? MainUiState.Ready)?.preferences

            if (prefs != null) WrathfulTheme(themeMode = prefs.themeMode, accent = prefs.accent) {
                val dark = WrathfulTheme.colors.isDark
                LaunchedEffect(dark) {
                    val style = if (dark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                // Kunci app aktif → thumbnail di Recents tidak memperlihatkan isi app (Android 13+).
                LaunchedEffect(prefs.appLock) {
                    if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!prefs.appLock)
                }
                CompositionLocalProvider(
                    LocalAmountsHidden provides prefs.hideAmounts,
                    LocalMainCurrency provides prefs.mainCurrency,
                    LocalDemoMode provides prefs.demoMode,
                ) {
                    when {
                        locked == true -> LockScreen(onUnlocked = viewModel::unlock)
                        !prefs.onboardingDone -> OnboardingScreen(
                            initialCurrency = prefs.mainCurrency,
                            accent = prefs.accent,
                            busy = busy,
                            onPreviewAccent = viewModel::previewAccent,
                            onFinish = viewModel::finishOnboarding,
                            onTryDemo = viewModel::startDemo,
                        )
                        else -> WrathfulAppShell(
                            startTab = TopLevelDestination.fromId(prefs.startTab),
                            pendingDestination = pending,
                            onPendingConsumed = viewModel::consumePendingDestination,
                            onToggleHideAmounts = viewModel::toggleHideAmounts,
                            onExitDemo = viewModel::exitDemo,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOpenIntent(intent)
    }

    private fun handleOpenIntent(intent: Intent?) {
        if (intent?.getStringExtra(AutomationNotifications.EXTRA_OPEN) == AutomationNotifications.OPEN_INBOX) {
            intent.removeExtra(AutomationNotifications.EXTRA_OPEN)
            viewModel.openDestination(InboxKey)
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppStarted()
    }

    override fun onStop() {
        super.onStop()
        // Ganti konfigurasi (rotasi) bukan "meninggalkan app"; jangan memicu kunci.
        if (!isChangingConfigurations) viewModel.onAppStopped()
    }
}
