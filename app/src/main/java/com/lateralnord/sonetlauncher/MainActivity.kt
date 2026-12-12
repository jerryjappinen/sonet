package com.lateralnord.sonetlauncher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lateralnord.sonetlauncher.data.WidgetSlot
import com.lateralnord.sonetlauncher.system.NotificationDots
import com.lateralnord.sonetlauncher.system.batteryLow
import com.lateralnord.sonetlauncher.ui.LauncherScreen
import com.lateralnord.sonetlauncher.ui.theme.SonetTheme
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    /** Fires when Home is pressed while the launcher is already showing. */
    private val homePressed = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private var isVisible = false

    /** The widget being added: bound, or waiting for permission or for its setup screen. */
    private var pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    /** Where in the list the widget being added will go. */
    private var pendingWidgetSlot = WidgetSlot.TOP

    /** The system's "Allow Sonet to create widgets?" dialog, when Sonet can't bind on its own. */
    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) configureOrPlaceWidget() else cancelPendingWidget()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingWidgetId = savedInstanceState?.getInt(PENDING_WIDGET, pendingWidgetId) ?: pendingWidgetId
        pendingWidgetSlot = savedInstanceState?.getString(PENDING_WIDGET_SLOT) ?: pendingWidgetSlot
        // Transparent bars. Their icon colours follow the home screen's text (the wallpaper),
        // not the system light/dark setting: see rememberWallpaperContrast.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            SonetTheme {
                val sections by viewModel.sections.collectAsStateWithLifecycle()
                val appListStyle by viewModel.appListStyle.collectAsStateWithLifecycle()
                val strongOverlay by viewModel.strongOverlay.collectAsStateWithLifecycle()
                val hideStatusBar by viewModel.hideStatusBar.collectAsStateWithLifecycle()
                val coloredIcons by viewModel.coloredIcons.collectAsStateWithLifecycle()
                val notificationDots by viewModel.notificationDots.collectAsStateWithLifecycle()
                val dottedApps by NotificationDots.apps.collectAsStateWithLifecycle()
                val shadeHasNotifications by NotificationDots.shadeHasNotifications.collectAsStateWithLifecycle()
                val batteryLow by remember { batteryLow(applicationContext) }.collectAsStateWithLifecycle(false)
                val preferencesRequested by PreferencesActivity.requested.collectAsStateWithLifecycle()
                val welcomeStep by viewModel.welcomeStep.collectAsStateWithLifecycle()
                val setUp by viewModel.setUp.collectAsStateWithLifecycle()
                LaunchedEffect(hideStatusBar) { applyStatusBarVisibility() }
                val widgets by viewModel.widgets.collectAsStateWithLifecycle()
                LauncherScreen(
                    sections = sections,
                    appListStyle = appListStyle,
                    strongOverlay = strongOverlay,
                    hideStatusBar = hideStatusBar,
                    coloredIcons = coloredIcons,
                    notificationDots = notificationDots,
                    dottedApps = dottedApps,
                    shadeHasNotifications = shadeHasNotifications,
                    batteryLow = batteryLow,
                    widgets = widgets,
                    widgetHost = viewModel.widgetHost,
                    onAddWidget = ::addWidget,
                    homePressed = homePressed,
                    welcomeStep = welcomeStep,
                    setUp = setUp,
                    preferencesRequested = preferencesRequested,
                    onPreferencesOpened = PreferencesActivity::handled,
                    actions = viewModel,
                )
            }
        }
    }

    /**
     * Adds a widget picked in the home screen's sheet: gets an id for it, binds it (asking the user
     * for permission the first time, if needed), runs its setup screen if it has one, then
     * places it in [slot] (see [WidgetSlot]).
     */
    private fun addWidget(info: AppWidgetProviderInfo, slot: String) {
        cancelPendingWidget()
        val id = viewModel.widgetHost.host.allocateAppWidgetId()
        pendingWidgetId = id
        pendingWidgetSlot = slot
        // The widget's app may have been removed or disabled since the sheet listed it.
        runCatching {
            if (viewModel.widgetHost.manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
                configureOrPlaceWidget()
            } else {
                bindWidget.launch(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                )
            }
        }.onFailure {
            Log.w("SonetWidgets", "Could not add ${info.provider}", it)
            cancelPendingWidget()
        }
    }

    private fun configureOrPlaceWidget() {
        val id = pendingWidgetId
        val info = viewModel.widgetHost.info(id) ?: return cancelPendingWidget()
        if (!viewModel.widgetHost.needsConfiguration(info)) return placePendingWidget()
        // The setup screen may not be exported, so it has to be started through the widget host,
        // which reports back through onActivityResult.
        runCatching {
            viewModel.widgetHost.host.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_CONFIGURE_WIDGET, null)
        }.onFailure { cancelPendingWidget() }
    }

    @Deprecated("Needed for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CONFIGURE_WIDGET) return
        if (resultCode == Activity.RESULT_OK) placePendingWidget() else cancelPendingWidget()
    }

    private fun placePendingWidget() {
        if (pendingWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        viewModel.placeWidget(pendingWidgetId, pendingWidgetSlot)
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    private fun cancelPendingWidget() {
        if (pendingWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        viewModel.discardWidget(pendingWidgetId)
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(PENDING_WIDGET, pendingWidgetId)
        outState.putString(PENDING_WIDGET_SLOT, pendingWidgetSlot)
    }

    /**
     * Hides the status bar on the home screen if the user chose to ("Status bar" off). A
     * swipe from the top edge still shows it for a moment, and the shade still opens as usual.
     */
    private fun applyStatusBarVisibility() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (viewModel.hideStatusBar.value) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onResume() {
        super.onResume()
        // Coming back from an app, the bar may have been shown again.
        applyStatusBarVisibility()
        // Coming back from Android's settings, notification access may have been given or taken.
        viewModel.checkNotificationAccess()
    }

    override fun onStart() {
        super.onStart()
        isVisible = true
        // Widgets only update while the home screen can be seen.
        viewModel.widgetHost.host.startListening()
    }

    override fun onStop() {
        super.onStop()
        isVisible = false
        viewModel.widgetHost.host.stopListening()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Going home to open the preferences isn't a press of Home, which would close them.
        if (PreferencesActivity.requested.value) return
        if (isVisible && intent.hasCategory(Intent.CATEGORY_HOME)) homePressed.tryEmit(Unit)
    }

    private companion object {
        const val REQUEST_CONFIGURE_WIDGET = 1
        const val PENDING_WIDGET = "pending-widget"
        const val PENDING_WIDGET_SLOT = "pending-widget-slot"
    }
}
