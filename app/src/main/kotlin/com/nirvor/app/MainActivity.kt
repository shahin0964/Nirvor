package com.nirvor.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.nirvor.app.downloader.Downloads
import com.nirvor.app.ui.AppNav
import com.nirvor.app.ui.NavRequest
import com.nirvor.app.ui.NirvorRoot
import com.nirvor.app.ui.ProvideRef
import com.nirvor.app.ui.display.RefreshRateManager
import com.nirvor.app.ui.splash.SplashScreen
import com.nirvor.app.ui.theme.NirvorTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN = "nirvor.open"
        const val EXTRA_URL = "nirvor.url"
        const val OPEN_DOWNLOADS = "downloads"
        const val OPEN_BROWSER = "browser"
        const val OPEN_MONEY = "money"
        const val OPEN_ISLAMIC = "islamic"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the status and navigation bars, with dark icons on the light design.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        RefreshRateManager.applyOptimalRefreshRate(this)
        com.nirvor.app.backup.AutoBackupScheduler.checkAndTriggerOnAppOpen(this)
        if (savedInstanceState == null) handle(intent)
        lifecycleScope.launch { Downloads.recover(this@MainActivity) }
        val hasIntentTarget = intent?.hasExtra(EXTRA_OPEN) == true || intent?.component?.className?.endsWith(".BrowserLauncher") == true
        val splashDuration = if (hasIntentTarget) 300L else 1800L
        setContent {
            NirvorTheme {
                ProvideRef {
                    var splashDone by remember { mutableStateOf(false) }
                    Crossfade(
                        targetState = splashDone,
                        animationSpec = tween(400),
                        label = "splash_crossfade",
                    ) { done ->
                        if (!done) {
                            SplashScreen(durationMs = splashDuration, onFinished = { splashDone = true })
                        } else {
                            com.nirvor.app.ui.auth.AuthGate { NirvorRoot() }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        RefreshRateManager.applyOptimalRefreshRate(this)
        com.nirvor.app.backup.AutoBackupScheduler.checkAndTriggerOnAppOpen(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Notifications and the share sheet can ask to open the Download Hub or the browser. */
    private fun handle(intent: Intent?) {
        // The second app-drawer icon ("Nirvor Browser") opens straight into the browser.
        if (intent?.component?.className?.endsWith(".BrowserLauncher") == true) {
            AppNav.request.value = NavRequest.Browser(null)
            return
        }
        when (intent?.getStringExtra(EXTRA_OPEN)) {
            OPEN_DOWNLOADS -> AppNav.request.value = NavRequest.Downloads
            OPEN_BROWSER -> AppNav.request.value = NavRequest.Browser(intent.getStringExtra(EXTRA_URL))
            OPEN_MONEY -> AppNav.request.value = NavRequest.Money
            OPEN_ISLAMIC -> AppNav.request.value = NavRequest.Islamic
        }
    }
}
