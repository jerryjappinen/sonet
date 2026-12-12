package com.lateralnord.sonetlauncher.ui

import com.lateralnord.sonetlauncher.data.cleanFolderName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderTitleTest {
    private val longest = "a".repeat(MAX_FOLDER_NAME)

    @Test fun `a name can be up to the longest allowed, or empty while it's typed`() {
        assertTrue(folderNameFits(longest, "a"))
        assertTrue(folderNameFits("", "a"))
        assertFalse(folderNameFits(longest + "a", longest))
    }

    @Test fun `a saved name has single spaces, and none around it`() {
        assertEquals("My Games", cleanFolderName("  My \u00A0  Games "))
        assertEquals("", cleanFolderName("   "))
    }

    @Test fun `an emoji counts as one`() = assertTrue(folderNameFits("\uD83D\uDE00".repeat(MAX_FOLDER_NAME), ""))

    @Test fun `a name that's already longer can get shorter but not longer`() {
        val old = longest + "abc"
        assertTrue(folderNameFits(longest + "ab", old))
        assertFalse(folderNameFits(old + "d", old))
    }
}
