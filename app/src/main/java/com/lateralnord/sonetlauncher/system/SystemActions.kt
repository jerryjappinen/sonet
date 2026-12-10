package com.lateralnord.sonetlauncher.system

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.AppEntry

private const val TAG = "SonetSystemActions"

/**
 * Runs [start], which opens another app or a system screen. That can fail in many ways (the app
 * was just uninstalled or disabled, a phone maker removed or locked a screen), and none of them
 * may crash the home screen: the user sees [failure] instead.
 */
private inline fun startOrExplain(context: Context, failure: String, start: () -> Unit) {
    try {
        start()
    } catch (e: RuntimeException) { // ActivityNotFoundException, SecurityException, ...
        Log.w(TAG, failure, e)
        Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
    }
}

private fun couldNotOpen(context: Context, app: AppEntry) =
    context.getString(R.string.could_not_open_app, app.label)

fun launchApp(context: Context, app: AppEntry, sourceBounds: Rect? = null) {
    startOrExplain(context, couldNotOpen(context, app)) {
        context.getSystemService(LauncherApps::class.java)
            .startMainActivity(app.component, app.user, sourceBounds, null)
    }
}

fun openAppInfo(context: Context, app: AppEntry) {
    startOrExplain(context, couldNotOpen(context, app)) {
        context.getSystemService(LauncherApps::class.java)
            .startAppDetailsActivity(app.component, app.user, null, null)
    }
}

fun uninstallApp(context: Context, app: AppEntry) {
    val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startOrExplain(context, couldNotOpen(context, app)) { context.startActivity(intent) }
}

fun openCamera(context: Context) {
    val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startOrExplain(context, context.getString(R.string.no_camera)) { context.startActivity(intent) }
}

/** Opens the wallet app the launcher detected (see DefaultApps.WALLET_PACKAGES). */
fun openWallet(context: Context, packageName: String) {
    startOrExplain(context, context.getString(R.string.no_wallet)) {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: throw ActivityNotFoundException(packageName)
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * Pulls down the notification shade (notifications + quick settings row).
 * There's no public API for this; launchers use StatusBarManager's hidden
 * `expandNotificationsPanel`, guarded by the EXPAND_STATUS_BAR permission.
 */
@SuppressLint("WrongConstant")
fun expandNotificationShade(context: Context) {
    runCatching {
        val statusBar = context.getSystemService("statusbar") ?: return
        statusBar.javaClass.getMethod("expandNotificationsPanel").invoke(statusBar)
    }.onFailure { Log.w(TAG, "Could not expand notification shade", it) }
}

/**
 * The system's wallpaper picker ("Wallpaper & style" on Pixels). Other apps, such as Photos,
 * also handle this intent, so to skip the chooser we pick the handler ourselves: the user's
 * default if they set one, else a known system picker, else any preinstalled one.
 */
fun openWallpaperSettings(context: Context) {
    val intent = Intent(Intent.ACTION_SET_WALLPAPER)
    val pm = context.packageManager
    val default = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.takeIf { it.packageName != "android" } // "android" is the chooser
    val handlers = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo }
    val target = default
        ?: SYSTEM_WALLPAPER_PICKERS.firstNotNullOfOrNull { pkg -> handlers.firstOrNull { it.packageName == pkg } }
        ?: handlers.firstOrNull {
            it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 && !it.packageName.endsWith(".livepicker")
        }
    if (target != null) intent.setClassName(target.packageName, target.name)
    startFirstAvailable(context, intent)
}

private val SYSTEM_WALLPAPER_PICKERS = listOf(
    "com.google.android.apps.wallpaper", // Pixel
    "com.android.wallpaper", // AOSP
)

/** Settings > Display > "Display size and text", or the Display page where that's missing. */
fun openFontSizeSettings(context: Context) {
    startFirstAvailable(
        context,
        Intent(ACTION_TEXT_READING_SETTINGS),
        Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS),
    )
}

// Not in the public SDK, but exported by Settings since Android 13.
private const val ACTION_TEXT_READING_SETTINGS = "android.settings.TEXT_READING_SETTINGS"

/** Opens the first of [intents] that works; if none does, says so. */
private fun startFirstAvailable(context: Context, vararg intents: Intent) {
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: RuntimeException) { // missing, or not open to other apps on this phone
            Log.w(TAG, "Could not open ${intent.action}", e)
        }
    }
    Toast.makeText(context, R.string.could_not_open_settings, Toast.LENGTH_SHORT).show()
}
