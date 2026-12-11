package com.lateralnord.sonetlauncher.data

import android.os.UserHandle

/** In the order the same app's copies are listed in. */
enum class ProfileKind {
    Personal,
    /** Second copies of personal apps ("dual apps", "app cloner"). */
    Clone,
    /** Managed by an employer. */
    Work,
}

/**
 * A profile of the phone's user, each with its own apps. There can be several of a kind (some
 * phones allow more than one work profile), so they're told apart by [serial], which Android
 * keeps the same for as long as the profile exists.
 */
data class Profile(
    val user: UserHandle,
    val serial: Long,
    val kind: ProfileKind,
    /** The whole profile is switched off (work apps paused in Quick Settings): its apps can't run. */
    val paused: Boolean,
)

// Not a character a component name can contain.
private const val PROFILE_SEPARATOR = '#'

/**
 * An app's [AppEntry.key]: [component] as a short string, with the profile's serial number after
 * it for any profile but the personal one. (Personal apps' keys have no profile, as they did
 * before Sonet knew of profiles, so saved layouts still apply.)
 */
fun appKey(component: String, profileSerial: Long?): String =
    if (profileSerial == null) component else "$component$PROFILE_SEPARATOR$profileSerial"

/** The serial number of the profile the app with [key] is in; null for the personal one. */
fun profileSerialOf(key: String): Long? = key.substringAfterLast(PROFILE_SEPARATOR, "").toLongOrNull()

/** The key the same app has in the personal profile. */
fun personalKeyOf(key: String): String = key.substringBefore(PROFILE_SEPARATOR)

fun packageOf(key: String): String = key.substringBefore('/')
