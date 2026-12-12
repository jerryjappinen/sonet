package com.lateralnord.sonetlauncher.system

import android.app.NotificationChannel
import android.app.NotificationManager.Policy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDotsTest {
    private fun dot(
        canShowBadge: Boolean = true,
        suspended: Boolean = false,
        suppressedEffects: Int = 0,
        ongoing: Boolean = false,
        channelId: String? = "messages",
    ) = showsDot(canShowBadge, suspended, suppressedEffects, ongoing, channelId)

    @Test fun `an ordinary notification shows a dot`() = assertTrue(dot())

    @Test fun `dots turned off in Android's settings stay off`() = assertFalse(dot(canShowBadge = false))

    @Test fun `a paused app shows no dot`() = assertFalse(dot(suspended = true))

    @Test fun `Do Not Disturb can hide dots`() {
        assertFalse(dot(suppressedEffects = Policy.SUPPRESSED_EFFECT_BADGE))
        assertTrue(dot(suppressedEffects = Policy.SUPPRESSED_EFFECT_PEEK))
    }

    @Test fun `the shade lists everything but media players and what's kept out of it`() {
        assertTrue(isInShade(suspended = false, suppressedEffects = 0, media = false))
        assertTrue(isInShade(suspended = false, suppressedEffects = Policy.SUPPRESSED_EFFECT_BADGE, media = false))
        assertFalse(isInShade(suspended = true, suppressedEffects = 0, media = false))
        assertFalse(isInShade(suspended = false, suppressedEffects = Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST, media = false))
        assertFalse(isInShade(suspended = false, suppressedEffects = 0, media = true))
    }

    @Test fun `an ongoing notification shows a dot only in a category of its own`() {
        assertTrue(dot(ongoing = true))
        assertFalse(dot(ongoing = true, channelId = NotificationChannel.DEFAULT_CHANNEL_ID))
        assertTrue(dot(channelId = NotificationChannel.DEFAULT_CHANNEL_ID))
    }
}
