package com.prototype.browser.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileInitialsTest {
    @Test
    fun initialsAreComputedFromDisplayName() {
        assertEquals("AK", ProfileViewModel.computeInitials("Alex Khan"))
        assertEquals("AL", ProfileViewModel.computeInitials("Alice"))
        assertEquals("PR", ProfileViewModel.computeInitials("   "))
    }
}
