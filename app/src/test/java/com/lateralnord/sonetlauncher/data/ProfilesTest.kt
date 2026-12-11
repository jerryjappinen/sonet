package com.lateralnord.sonetlauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfilesTest {
    private val gmail = "com.google.android.gm/.ConversationListActivityGmail"

    @Test
    fun personalKeysAreThePlainComponent() {
        assertEquals(gmail, appKey(gmail, null))
        assertNull(profileSerialOf(gmail))
        assertEquals(gmail, personalKeyOf(gmail))
    }

    @Test
    fun otherProfilesKeysCarryTheirSerial() {
        val key = appKey(gmail, 10)
        assertEquals(10L, profileSerialOf(key))
        assertEquals(gmail, personalKeyOf(key))
        assertEquals("com.google.android.gm", packageOf(key))
    }

    @Test
    fun cloneJoinsItsOriginalsSection() {
        val layout = SectionLayout(top = listOf("a"), dividers = listOf(Divider("1", listOf("b", "c"))), defaultDividerId = "1")
        assertEquals(listOf("a", "a#11"), layout.withNextTo("a#11", "a").top)
        assertEquals(listOf("b", "c", "b#11"), layout.withNextTo("b#11", "b").dividers.single().members)
        // In the default section, which the clone is in already.
        assertEquals(layout, layout.withNextTo("d#11", "d"))
    }
}
