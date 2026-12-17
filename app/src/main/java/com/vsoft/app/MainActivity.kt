package com.vsoft.app

import android.content.Intent
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.vsoft.app.security.AppLock
import com.vsoft.app.security.PinStore
import com.vsoft.app.sms.SmsNotifier
import com.vsoft.app.ui.navigation.Routes
import com.vsoft.app.util.NavRequests
import com.vsoft.app.util.AppLocale
import com.vsoft.app.ui.VsoftRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): swaps Theme.Vsoft.Splash for Theme.Vsoft.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        try {
            AppLock.initOnColdStart(this)
            applySecureScreenFlag()
        } catch (_: Exception) {
            // Do not prevent the app from starting if window security setup fails.
        }
        if (savedInstanceState == null) handleOpenRoute(intent)
        enableEdgeToEdge()
        setContent { VsoftRoot() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenRoute(intent)
    }

    /** Opens a screen requested by a notification tap; only known routes are accepted. */
    private fun handleOpenRoute(intent: Intent?) {
        val route = intent?.getStringExtra(SmsNotifier.EXTRA_OPEN_ROUTE) ?: return
        if (route == Routes.SMS_INBOX) NavRequests.request(route)
        intent?.removeExtra(SmsNotifier.EXTRA_OPEN_ROUTE)
    }

    override fun onStart() {
        super.onStart()
        try {
            AppLock.onAppStarted(this)
            applySecureScreenFlag()
        } catch (_: Exception) {
            // Keep lifecycle handling resilient.
        }
    }

    override fun onStop() {
        try {
            AppLock.onAppStopped()
        } catch (_: Exception) {
            // Keep lifecycle handling resilient.
        }
        super.onStop()
    }

    private fun applySecureScreenFlag() {
        try {
            if (PinStore.isSecureScreen(this)) {
                window.setFlags(
                    WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE
                )
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        } catch (_: Exception) {
            // FLAG_SECURE is best-effort on unsupported window states.
        }
    }
}
