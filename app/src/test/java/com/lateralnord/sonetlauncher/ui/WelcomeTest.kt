package com.lateralnord.sonetlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeTest {
    @Test fun `each part waits and fades a little longer than the one before`() {
        val fades = entranceFades(SlowingParts)
        val delays = fades.zipWithNext { a, b -> b.start - a.start }
        assertEquals(0, fades.first().start)
        assertTrue(delays.first() > 0)
        assertTrue(delays.zipWithNext().all { (a, b) -> b > a })
        assertTrue(fades.zipWithNext().all { (a, b) -> b.duration > a.duration })
    }

    @Test fun `the pace stays the same after the first 20 parts`() {
        val fades = entranceFades(40).drop(SlowingParts - 1)
        val delays = entranceFades(40).zipWithNext { a, b -> b.start - a.start }.drop(SlowingParts - 2)
        assertEquals(1, fades.map { it.duration }.distinct().size)
        assertEquals(1, delays.distinct().size)
    }

    @Test fun `nothing to show is fine`() = assertEquals(emptyList<EntranceFade>(), entranceFades(0))

    @Test fun `parts are invisible until the entrance plays, and there is none for existing users`() {
        assertEquals(0f, Entrance(play = true).alphaOf("app"))
        assertEquals(1f, Entrance(play = false).alphaOf("app"))
    }
}
