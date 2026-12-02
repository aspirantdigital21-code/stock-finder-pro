package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.designsystem.ThemeMode
import com.techwadh.stockfinderpro.feature.workspace.Destination
import org.junit.Assert.*
import org.junit.Test

class WorkspaceTest {
    @Test fun allDestinationsRestore() {
        assertEquals(5, Destination.entries.size)
        Destination.entries.forEach { assertEquals(it, Destination.restore(it.name)) }
        assertEquals(Destination.EXPLORE, Destination.restore("invalid"))
    }
    @Test fun themeValuesRestore() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromStorage(it.name)) }
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage(null))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage("invalid"))
    }
    @Test fun themeSystemBarContrastMode() {
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertFalse(ThemeMode.SYSTEM.isDark(false))
        assertTrue(ThemeMode.DARK.isDark(false))
        assertTrue(ThemeMode.AMOLED.isDark(false))
        assertFalse(ThemeMode.LIGHT.isDark(true))
    }
}
