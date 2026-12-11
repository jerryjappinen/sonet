package com.lateralnord.sonetlauncher.data

import android.annotation.SuppressLint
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
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Telephony
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * The installed apps, in every profile Sonet shows (see [profiles]). [onUninstalled] is told of
 * each package uninstalled from a profile (not of one that's only being updated), on the main
 * thread; its profile is given by serial number, null for the personal one (see [appKey]).
 */
class AppRepository(
    private val context: Context,
    private val onUninstalled: (packageName: String, profileSerial: Long?) -> Unit = { _, _ -> },
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val pm = context.packageManager
    private val ownUser = Process.myUserHandle()

    /**
     * Icons already drawn, by app and by the size and light/dark mode (and, for coloured icons,
     * the system icon shape: see [IconRenderer.shapeKey]) they were drawn for, so a
     * reload only draws the icons of apps that changed. An app's entries are dropped when its
     * package changes (see [changes]).
     */
    private val iconCache = ConcurrentHashMap<IconKey, ImageBitmap>()

    private data class IconKey(val component: ComponentName, val user: UserHandle, val px: Int, val uiMode: Int, val shape: Int? = null)

    private fun forgetIcons(packageName: String, user: UserHandle) {
        iconCache.keys.removeAll { it.component.packageName == packageName && it.user == user }
    }

    /** Emits once immediately, then whenever installed apps, profiles, the locale or the icon shape change. */
    fun changes(): Flow<Unit> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            private fun changed(user: UserHandle, vararg packages: String) {
                packages.forEach { forgetIcons(it, user) }
                trySend(Unit)
            }
            // Called only for a real uninstall: an app being updated gets onPackageChanged.
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                onUninstalled(packageName, if (user == ownUser) null else userManager.getSerialNumberForUser(user))
                changed(user, packageName)
            }
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(user, packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(user, packageName)
            override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = changed(user, *names)
            override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = changed(user, *names)
            // Paused or resumed by an admin (or Digital Wellbeing). The icons stay the same.
            override fun onPackagesSuspended(names: Array<out String>, user: UserHandle) { trySend(Unit) }
            override fun onPackagesUnsuspended(names: Array<out String>, user: UserHandle) { trySend(Unit) }
        }
        val receiver = object : BroadcastReceiver() {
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
            context, receiver,
            IntentFilter(Intent.ACTION_LOCALE_CHANGED).apply { PROFILE_CHANGES.forEach(::addAction) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        trySend(Unit)
        awaitClose {
            launcherApps.unregisterCallback(callback)
            context.unregisterReceiver(receiver)
            context.unregisterComponentCallbacks(shapeWatcher)
        }
    }

    /**
     * All launchable apps in every profile, sorted alphabetically for the current locale.
     * Icons are only drawn for apps that changed since the last load. One app that can't be
     * read is left out (or, if only its icon fails, gets a blank one) rather than failing the
     * whole list. (Drawing icons in parallel was measured to be slower: they share locks.)
     */
    suspend fun loadApps(coloredIcons: Boolean = false): InstalledApps = withContext(Dispatchers.IO) {
        val density = context.resources.displayMetrics
        val iconPx = (ICON_SIZE_DP * density.density).roundToInt()
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val essentials = essentialPackages()
        val shape = if (coloredIcons) IconRenderer.shapeKey() else null
        val profiles = profiles()

        val apps = profiles.flatMap { profile ->
            val mayUninstall = mayUninstall(profile.user)
            // A profile can go away at any moment; then it has no apps.
            runCatching { launcherApps.getActivityList(null, profile.user) }
                .onFailure { Log.w(TAG, "Could not list the apps of $profile", it) }
                .getOrDefault(emptyList())
                .filter { it.componentName.packageName != context.packageName }
                .mapNotNull { info ->
                    runCatching { entryFor(info, profile, mayUninstall, iconPx, density.densityDpi, uiMode, essentials, shape) }
                        .onFailure { Log.w(TAG, "Skipped ${info.componentName}", it) }
                        .getOrNull()
                }
        }.sortedWith(appOrder())

        val installed = apps.filter { it.profile.kind == ProfileKind.Personal }.mapTo(HashSet()) { it.packageName }
        val walletPackage = DefaultApps.WALLET_PACKAGES.firstOrNull { it in installed }
        val cameraPackage = resolvePackage(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            ?.takeIf { it in installed }
        InstalledApps(
            apps = apps,
            buttons = ButtonApps(
                cameraPackage = cameraPackage,
                walletPackage = walletPackage,
            ),
            profiles = profiles,
        )
    }

    private fun entryFor(
        info: LauncherActivityInfo,
        profile: Profile,
        mayUninstall: Boolean,
        iconPx: Int,
        densityDpi: Int,
        uiMode: Int,
        essentials: Set<String>,
        shape: Int?,
    ): AppEntry {
        val flags = info.applicationInfo.flags
        val isSystem = flags and ApplicationInfo.FLAG_SYSTEM != 0
        val isUpdated = flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        val icon = iconCache.getOrPut(IconKey(info.componentName, profile.user, iconPx, uiMode)) {
            // Some apps ship icons that fail to load or draw: they get a blank icon instead.
            runCatching { IconRenderer.render(info.getIcon(densityDpi), iconPx) }
                .onFailure { Log.w(TAG, "Could not draw the icon of ${info.componentName}", it) }
                .getOrElse { createBitmap(iconPx, iconPx) }
                .asImageBitmap()
        }
        // Only drawn while "Coloured icons" is on (a [shape] is given); a failure leaves the
        // glyph in its place.
        val coloredIcon = if (shape == null) null else iconCache.getOrPut(IconKey(info.componentName, profile.user, iconPx, uiMode, shape)) {
            runCatching { IconRenderer.renderColored(info.getIcon(densityDpi), iconPx) }
                .onFailure { Log.w(TAG, "Could not draw the coloured icon of ${info.componentName}", it) }
                .getOrNull()
                ?.asImageBitmap()
                ?: icon
        }
        return AppEntry(
            key = appKey(info.componentName.flattenToShortString(), profile.serial.takeIf { profile.kind != ProfileKind.Personal }),
            component = info.componentName,
            profile = profile,
            label = info.label.toString().trim(),
            icon = icon,
            coloredIcon = coloredIcon,
            // A fixed list, plus a heuristic: preinstalled system apps that were never
            // updated through the store are usually rarely used utilities.
            inMoreByDefault = info.componentName.packageName in DefaultApps.MORE_PACKAGES ||
                (isSystem && !isUpdated && info.componentName.packageName !in essentials),
            // A system app stays on the phone: at most its updates can be uninstalled.
            canUninstall = !isSystem && mayUninstall,
            paused = profile.paused || flags and ApplicationInfo.FLAG_SUSPENDED != 0,
        )
    }

    /**
     * The personal profile and the work and clone profiles that go with it. Other kinds (the
     * private space) are left out.
     */
    private fun profiles(): List<Profile> = launcherApps.profiles.mapNotNull { user ->
        val kind = (if (user == ownUser) ProfileKind.Personal else kindOf(user)) ?: return@mapNotNull null
        Profile(
            user = user,
            serial = userManager.getSerialNumberForUser(user),
            kind = kind,
            paused = kind != ProfileKind.Personal && runCatching { userManager.isQuietModeEnabled(user) }.getOrDefault(false),
        )
    }

    private fun kindOf(user: UserHandle): ProfileKind? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return when (launcherApps.getLauncherUserInfo(user)?.userType) {
                UserManager.USER_TYPE_PROFILE_MANAGED -> ProfileKind.Work
                UserManager.USER_TYPE_PROFILE_CLONE -> ProfileKind.Clone
                else -> null
            }
        }
        // Android 13 and 14 don't say, but only have these two kinds, and name a clone's apps
        // with a text of their own ("Clone ...").
        @SuppressLint("DiscouragedApi")
        val cloneLabel = Resources.getSystem().getIdentifier("clone_profile_label_badge", "string", "android")
        val isClone = cloneLabel != 0 &&
            pm.getUserBadgedLabel("x", user).toString() == Resources.getSystem().getString(cloneLabel, "x")
        return if (isClone) ProfileKind.Clone else ProfileKind.Work
    }

    /** Whether apps can be uninstalled from [user]'s profile at all: an admin may not allow it. */
    private fun mayUninstall(user: UserHandle): Boolean {
        val restrictions = runCatching { userManager.getUserRestrictions(user) }.getOrNull() ?: return true
        return !restrictions.getBoolean(UserManager.DISALLOW_UNINSTALL_APPS) &&
            !restrictions.getBoolean(UserManager.DISALLOW_APPS_CONTROL)
    }

    /** Whether the app with [key] is installed in its profile at all (it may still be disabled). */
    fun isInstalled(key: String): Boolean {
        val serial = profileSerialOf(key)
        val user = if (serial == null) ownUser else userManager.getUserForSerialNumber(serial) ?: return false
        return runCatching { launcherApps.getApplicationInfo(packageOf(key), 0, user) }
            .fold(onSuccess = { true }, onFailure = { it !is PackageManager.NameNotFoundException })
    }

    /** Whether every profile is running and unlocked, so that what belongs to it can be seen. */
    fun allProfilesUnlocked(): Boolean = launcherApps.profiles.all {
        runCatching { userManager.isUserUnlocked(it) }.getOrDefault(false)
    }

    /**
     * Switches all work apps on or off. Switching them on, Android may first ask for the work
     * profile's screen lock. Returns false if Android refused: only the default home app may.
     */
    suspend fun setWorkAppsOn(on: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            profiles().filter { it.kind == ProfileKind.Work && it.paused == on }
                .forEach { userManager.requestQuietModeEnabled(!on, it.user) }
        }.onFailure { Log.w(TAG, "Could not switch work apps", it) }.isSuccess
    }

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
        /** Profiles added, removed, switched on or off, and unlocked. */
        private val PROFILE_CHANGES = listOf(
            Intent.ACTION_MANAGED_PROFILE_ADDED,
            Intent.ACTION_MANAGED_PROFILE_REMOVED,
            Intent.ACTION_MANAGED_PROFILE_AVAILABLE,
            Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE,
            Intent.ACTION_MANAGED_PROFILE_UNLOCKED,
            Intent.ACTION_PROFILE_ACCESSIBLE,
            Intent.ACTION_PROFILE_INACCESSIBLE,
            // Intent.ACTION_PROFILE_ADDED and ACTION_PROFILE_REMOVED, from Android 14 on.
            "android.intent.action.PROFILE_ADDED",
            "android.intent.action.PROFILE_REMOVED",
        )
        private const val PLAY_STORE = "com.android.vending"
    }
}
