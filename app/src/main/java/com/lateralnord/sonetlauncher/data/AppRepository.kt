package com.lateralnord.sonetlauncher.data

import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import android.provider.Telephony
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * The installed apps. [onUninstalled] is told of each package the user uninstalls (not of
 * one that's only being updated), on the main thread.
 */
class AppRepository(
    private val context: Context,
    private val onUninstalled: (packageName: String) -> Unit = {},
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val pm = context.packageManager

    /**
     * Icons already drawn, by app and by the size and light/dark mode (and, for coloured icons,
     * the system icon shape: see [IconRenderer.shapeKey]) they were drawn for, so a
     * reload only draws the icons of apps that changed. An app's entries are dropped when its
     * package changes (see [changes]).
     */
    private val iconCache = ConcurrentHashMap<IconKey, ImageBitmap>()

    private data class IconKey(val component: ComponentName, val px: Int, val uiMode: Int, val shape: Int? = null)

    private fun forgetIcons(packageName: String) {
        iconCache.keys.removeAll { it.component.packageName == packageName }
    }

    /** Emits once immediately, then whenever installed apps, the locale or the icon shape change. */
    fun changes(): Flow<Unit> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            // Only this user's apps are shown; other profiles' changes don't matter.
            private fun changed(user: UserHandle, vararg packages: String) {
                if (user != Process.myUserHandle()) return
                packages.forEach(::forgetIcons)
                trySend(Unit)
            }
            // Called only for a real uninstall: an app being updated gets onPackageChanged.
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                if (user == Process.myUserHandle()) onUninstalled(packageName)
                changed(user, packageName)
            }
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(user, packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(user, packageName)
            override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = changed(user, *names)
            override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = changed(user, *names)
        }
        val localeReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { trySend(Unit) }
        }
        // A new icon shape (from the device's settings) arrives as a configuration change.
        var shape = IconRenderer.shapeKey()
        val shapeWatcher = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                val now = IconRenderer.shapeKey()
                if (now != shape) { shape = now; trySend(Unit) }
            }
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        }
        context.registerComponentCallbacks(shapeWatcher)
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        ContextCompat.registerReceiver(
            context, localeReceiver, IntentFilter(Intent.ACTION_LOCALE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        trySend(Unit)
        awaitClose {
            launcherApps.unregisterCallback(callback)
            context.unregisterReceiver(localeReceiver)
            context.unregisterComponentCallbacks(shapeWatcher)
        }
    }

    /**
     * All launchable apps for the current user, sorted alphabetically for the current locale.
     * Icons are only drawn for apps that changed since the last load. One app that can't be
     * read is left out (or, if only its icon fails, gets a blank one) rather than failing the
     * whole list. (Drawing icons in parallel was measured to be slower: they share locks.)
     */
    suspend fun loadApps(coloredIcons: Boolean = false): InstalledApps = withContext(Dispatchers.IO) {
        val user = Process.myUserHandle()
        val density = context.resources.displayMetrics
        val iconPx = (ICON_SIZE_DP * density.density).roundToInt()
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val essentials = essentialPackages()
        val shape = if (coloredIcons) IconRenderer.shapeKey() else null
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }

        val apps = launcherApps.getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .mapNotNull { info ->
                runCatching { entryFor(info, user, iconPx, density.densityDpi, uiMode, essentials, shape) }
                    .onFailure { Log.w(TAG, "Skipped ${info.componentName}", it) }
                    .getOrNull()
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }

        val installed = apps.mapTo(HashSet()) { it.packageName }
        val walletPackage = DefaultApps.WALLET_PACKAGES.firstOrNull { it in installed }
        val cameraPackage = resolvePackage(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            ?.takeIf { it in installed }
        InstalledApps(
            apps = apps,
            buttons = ButtonApps(
                cameraPackage = cameraPackage,
                walletPackage = walletPackage,
            ),
        )
    }

    private fun entryFor(
        info: LauncherActivityInfo,
        user: UserHandle,
        iconPx: Int,
        densityDpi: Int,
        uiMode: Int,
        essentials: Set<String>,
        shape: Int?,
    ): AppEntry {
        val flags = info.applicationInfo.flags
        val isSystem = flags and ApplicationInfo.FLAG_SYSTEM != 0
        val isUpdated = flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        val icon = iconCache.getOrPut(IconKey(info.componentName, iconPx, uiMode)) {
            // Some apps ship icons that fail to load or draw: they get a blank icon instead.
            runCatching { IconRenderer.render(info.getIcon(densityDpi), iconPx) }
                .onFailure { Log.w(TAG, "Could not draw the icon of ${info.componentName}", it) }
                .getOrElse { createBitmap(iconPx, iconPx) }
                .asImageBitmap()
        }
        // Only drawn while "Coloured icons" is on (a [shape] is given); a failure leaves the
        // glyph in its place.
        val coloredIcon = if (shape == null) null else iconCache.getOrPut(IconKey(info.componentName, iconPx, uiMode, shape)) {
            runCatching { IconRenderer.renderColored(info.getIcon(densityDpi), iconPx) }
                .onFailure { Log.w(TAG, "Could not draw the coloured icon of ${info.componentName}", it) }
                .getOrNull()
                ?.asImageBitmap()
                ?: icon
        }
        return AppEntry(
            key = info.componentName.flattenToShortString(),
            component = info.componentName,
            user = user,
            label = info.label.toString().trim(),
            icon = icon,
            coloredIcon = coloredIcon,
            // A fixed list, plus a heuristic: preinstalled system apps that were never
            // updated through the store are usually rarely used utilities.
            inMoreByDefault = info.componentName.packageName in DefaultApps.MORE_PACKAGES ||
                (isSystem && !isUpdated && info.componentName.packageName !in essentials),
            canUninstall = !isSystem || isUpdated,
        )
    }

    /** Whether [packageName] is installed for this user at all (it may still be disabled). */
    fun isInstalled(packageName: String): Boolean =
        runCatching { pm.getApplicationInfo(packageName, 0) }.isSuccess

    /**
     * The phone, messaging and contacts apps (Phone, Messages and Contacts on a Pixel), found
     * by what they do rather than by name, so other phone makers' own apps count too.
     */
    fun communicationPackages(): Set<String> = buildSet {
        resolvePackage(Intent(Intent.ACTION_DIAL))?.let(::add)
        Telephony.Sms.getDefaultSmsPackage(context)?.let(::add)
        resolvePackage(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS))?.let(::add)
    }

    private fun resolvePackage(intent: Intent): String? =
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            ?.takeIf { it != "android" } // the chooser, when no default is set

    /** Default handlers for core tasks stay in the main list even if they're stock system apps. */
    private fun essentialPackages(): Set<String> {
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_EMAIL),
        )
        return buildSet {
            intents.mapNotNullTo(this, ::resolvePackage)
            Telephony.Sms.getDefaultSmsPackage(context)?.let(::add)
            add(PLAY_STORE)
        }
    }

    companion object {
        const val ICON_SIZE_DP = 36
        private const val TAG = "SonetApps"
        private const val PLAY_STORE = "com.android.vending"
    }
}
