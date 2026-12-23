package com.nikhil.bob.core

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.Test

class AppMatcherTest {
    private val apps = listOf("WhatsApp", "WhatsApp Business", "YouTube", "Camera", "Settings", "Google Maps", "Google Drive")

    @Test fun matchesTeluguAndAliases() {
        assertEquals(0, AppMatcher.best("whatsapp", apps))
        assertEquals(0, AppMatcher.best("వాట్సాప్", apps))
        assertEquals(2, AppMatcher.best("యూట్యూబ్", apps))
        assertEquals(3, AppMatcher.best("kemera", apps))
        assertEquals(5, AppMatcher.best("maps", apps))
    }

    @Test fun refusesAmbiguousOrUnknown() {
        assertNull(AppMatcher.best("google", apps))
        assertNull(AppMatcher.best("spotify", apps))
        assertNull(AppMatcher.best("a", apps))
    }
}
