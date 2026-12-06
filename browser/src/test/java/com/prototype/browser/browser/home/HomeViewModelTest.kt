package com.prototype.browser.browser.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeViewModelTest {
    @Test
    fun computeInitialsHandlesSingleAndMultiWordNames() {
        assertEquals("AK", HomeViewModel.computeInitials("Alex Khan"))
        assertEquals("PR", HomeViewModel.computeInitials("Prototype"))
        assertEquals("JD", HomeViewModel.computeInitials("  Jane   Doe "))
        assertEquals("PR", HomeViewModel.computeInitials(""))
    }

    @Test
    fun defaultShortcutsMatchPrototype8Items() {
        val seed = DefaultShortcuts.seedEntities()
        assertEquals(8, seed.size)
        assertEquals("Google", seed.first().title)
        assertEquals("Download", seed.last().title)
        assertEquals(true, seed.last().isDownloadShortcut)
    }
}
