package com.lateralnord.sonetlauncher.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.UserHandle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.lateralnord.sonetlauncher.data.AppEntry
import com.lateralnord.sonetlauncher.data.LauncherPreferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An app in one profile: notifications don't say which of an app's launcher icons they're for. */
data class DottedApp(val packageName: String, val user: UserHandle)

val AppEntry.dotKey: DottedApp get() = DottedApp(packageName, user)

/**
 * Notification dots: which apps have a notification showing that may put a dot on them. Only
 * known with the user's "Notification access", and only followed while "Notifications" is on in
 * the launcher preferences.
 */
object NotificationDots {
    private val _apps = MutableStateFlow<Set<DottedApp>>(emptySet())
    val apps: StateFlow<Set<DottedApp>> = _apps.asStateFlow()

    private val _shadeHasNotifications = MutableStateFlow(false)
    /** Whether there's any notification in the shade, with or without a dot. */
    val shadeHasNotifications: StateFlow<Boolean> = _shadeHasNotifications.asStateFlow()

    internal fun show(apps: Set<DottedApp>, shadeHasNotifications: Boolean) {
        _apps.value = apps
        _shadeHasNotifications.value = shadeHasNotifications
    }

    internal fun component(context: Context) = ComponentName(context, NotificationDotsService::class.java)

    /** Whether the user has given Sonet notification access in Android's settings. */
    fun hasAccess(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component(context))

    /** Starts or stops following notifications, after the preference changed. */
    fun setOn(context: Context, on: Boolean) {
        if (on) {
            // Without access there's nothing to start: Android does that once access is given.
            if (hasAccess(context)) NotificationListenerService.requestRebind(component(context))
        } else {
            NotificationDotsService.stop()
        }
    }
}

/**
 * Follows the notifications in the shade for [NotificationDots]. Remembers only which app each
 * one is from, not what it says, and nothing is saved.
 */
class NotificationDotsService : NotificationListenerService() {
    /** The current notifications, by key. All callbacks are on the main thread. */
    private val current = HashMap<String, Current>()

    private class Current(val app: DottedApp, val ongoing: Boolean, val groupSummary: Boolean, val media: Boolean)

    override fun onListenerConnected() {
        // Android connects whenever access is given, also with the preference off.
        if (!LauncherPreferencesStore(this).notificationDots.value) {
            requestUnbind()
            return
        }
        connected = this
        current.clear()
        runCatching { activeNotifications }
            .onFailure { Log.w(TAG, "Could not read the notifications", it) }
            .getOrNull()
            ?.forEach(::track)
        update(currentRanking)
    }

    override fun onListenerDisconnected() = clear()

    override fun onDestroy() {
        clear()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        if (connected !== this) return
        track(sbn)
        update(rankingMap)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap) {
        if (connected !== this) return
        current.remove(sbn.key)
        update(rankingMap)
    }

    /** Also when the user changes which apps or categories may show dots. */
    override fun onNotificationRankingUpdate(rankingMap: RankingMap) {
        if (connected === this) update(rankingMap)
    }

    private fun track(sbn: StatusBarNotification) {
        val flags = sbn.notification.flags
        current[sbn.key] = Current(
            app = DottedApp(sbn.packageName, sbn.user),
            ongoing = flags and Notification.FLAG_ONGOING_EVENT != 0,
            groupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0,
            media = sbn.notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION),
        )
    }

    private fun update(rankingMap: RankingMap?) {
        val ranking = Ranking()
        val dotted = HashSet<DottedApp>()
        var anyInShade = false
        current.forEach { (key, notification) ->
            if (rankingMap?.getRanking(key, ranking) != true) return@forEach
            if (isInShade(ranking.isSuspended, ranking.suppressedVisualEffects, notification.media)) anyInShade = true
            // A group's summary only repeats what's in the group.
            val dot = !notification.groupSummary && showsDot(
                canShowBadge = ranking.canShowBadge(),
                suspended = ranking.isSuspended,
                suppressedEffects = ranking.suppressedVisualEffects,
                ongoing = notification.ongoing,
                channelId = ranking.channel?.id,
            )
            if (dot) dotted += notification.app
        }
        NotificationDots.show(dotted, anyInShade)
    }

    private fun clear() {
        // A newer connection may already have taken over.
        if (connected != null && connected !== this) return
        connected = null
        current.clear()
        NotificationDots.show(emptySet(), shadeHasNotifications = false)
    }

    companion object {
        private const val TAG = "SonetDots"
        private var connected: NotificationDotsService? = null

        internal fun stop() {
            val service = connected ?: return
            service.clear()
            runCatching { service.requestUnbind() }.onFailure { Log.w(TAG, "Could not disconnect", it) }
        }
    }
}

/**
 * Whether a notification is listed in the shade. Not while its app is paused, or Do Not Disturb
 * keeps it out; and a [media] player sits among the quick settings instead.
 */
internal fun isInShade(suspended: Boolean, suppressedEffects: Int, media: Boolean): Boolean =
    !media && !suspended && suppressedEffects and NotificationManager.Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST == 0

/**
 * Whether a notification puts a dot on its app, by the same rules as Android's own launcher.
 * [canShowBadge] has the user's choices in it (dots off for the phone, the app or the category)
 * and the app's own. Beyond that: not while the app is paused, or Do Not Disturb hides dots, and
 * not for an ongoing notification in the catch-all category of apps that don't use categories.
 */
internal fun showsDot(
    canShowBadge: Boolean,
    suspended: Boolean,
    suppressedEffects: Int,
    ongoing: Boolean,
    channelId: String?,
): Boolean = canShowBadge && !suspended &&
    suppressedEffects and NotificationManager.Policy.SUPPRESSED_EFFECT_BADGE == 0 &&
    !(ongoing && channelId == NotificationChannel.DEFAULT_CHANNEL_ID)
