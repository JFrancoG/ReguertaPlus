package com.reguerta.user

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reguerta.user.data.settings.DataStoreAppearancePreferences
import com.reguerta.user.domain.notifications.ShiftNotificationPushReference
import com.reguerta.user.presentation.root.ReguertaRoot
import com.reguerta.user.presentation.root.ReguertaRootActivityStateViewModel
import com.reguerta.user.presentation.root.SessionViewModel
import com.reguerta.user.presentation.root.SessionViewModelFactory
import com.reguerta.user.ui.theme.AppAppearance
import com.reguerta.user.ui.theme.ReguertaTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    internal val sessionViewModel: SessionViewModel by viewModels {
        SessionViewModelFactory(applicationContext)
    }
    internal val rootStateViewModel: ReguertaRootActivityStateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (routeRemoteCoverageRehearsal(intent)) return
        acceptShiftNotificationPush(intent)
        WindowCompat.enableEdgeToEdge(window)
        // Keep the platform scrim for button navigation.
        window.isNavigationBarContrastEnforced = true
        val systemBars = WindowCompat.getInsetsController(window, window.decorView)
        requestNotificationsPermissionIfNeeded()
        setContent {
            val appearancePreferences = remember {
                DataStoreAppearancePreferences(applicationContext)
            }
            val appearance by appearancePreferences.appearance.collectAsStateWithLifecycle(
                initialValue = AppAppearance.SYSTEM,
            )
            val systemDarkTheme = isSystemInDarkTheme()
            val darkTheme = appearance.resolvesToDark(systemDarkTheme)
            val scope = rememberCoroutineScope()
            ReguertaTheme(darkTheme = darkTheme) {
                val background = MaterialTheme.colorScheme.background.toArgb()
                val windowBackground = remember(background) { background.toDrawable() }
                SideEffect {
                    window.setBackgroundDrawable(windowBackground)
                    systemBars.isAppearanceLightStatusBars = !darkTheme
                    systemBars.isAppearanceLightNavigationBars = !systemDarkTheme
                }
                ReguertaRoot(
                    viewModel = sessionViewModel,
                    rootStateViewModel = rootStateViewModel,
                    modifier = Modifier.fillMaxSize(),
                    appAppearance = appearance,
                    onAppAppearanceChanged = { updatedAppearance ->
                        scope.launch {
                            appearancePreferences.setAppearance(updatedAppearance)
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (routeRemoteCoverageRehearsal(intent)) return
        acceptShiftNotificationPush(intent)
    }

    private fun routeRemoteCoverageRehearsal(source: Intent?): Boolean {
        if (!BuildConfig.COVERAGE_REMOTE_PUSH_REHEARSAL) return false
        startActivity(Intent().setClassName(packageName, "com.reguerta.user.CoverageRehearsalActivity")
            .putExtras(source ?: Intent()).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
        return true
    }

    private fun acceptShiftNotificationPush(intent: Intent?) {
        val sourceIntent = intent ?: return
        val reference = ShiftNotificationPushReference.validated(
            eventId = sourceIntent.getStringExtra(PUSH_EVENT_ID_KEY),
            type = sourceIntent.getStringExtra(PUSH_TYPE_KEY),
            target = sourceIntent.getStringExtra(PUSH_TARGET_KEY),
        ) ?: return
        // The normal route resolves canonical access before reading a case or enabling a command.
        rootStateViewModel.acceptShiftNotificationPush(reference)
        sourceIntent.removeExtra(PUSH_EVENT_ID_KEY)
        sourceIntent.removeExtra(PUSH_TYPE_KEY)
        sourceIntent.removeExtra(PUSH_TARGET_KEY)
    }

    private fun requestNotificationsPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return
        }
        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ActivityCompat.requestPermissions(
            this as Activity,
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            NOTIFICATIONS_PERMISSION_REQUEST_CODE,
        )
    }

    private companion object {
        const val NOTIFICATIONS_PERMISSION_REQUEST_CODE = 1001
        const val PUSH_EVENT_ID_KEY = "eventId"
        const val PUSH_TYPE_KEY = "type"
        const val PUSH_TARGET_KEY = "target"
    }
}
