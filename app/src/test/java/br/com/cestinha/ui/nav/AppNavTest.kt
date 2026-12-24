package br.com.cestinha.ui.nav

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavTest {
    @Test fun `all routes round trip through pure encoder and decoder`() {
        val screens = listOf(
            Screen.Games,
            Screen.Tabela,
            Screen.Teams,
            Screen.Bracket,
            Screen.Game("401"),
            Screen.TeamDetail("BOS"),
        )
        screens.forEach { assertEquals(it, decodeScreen(encodeScreen(it))) }
        assertNull(decodeScreen("unknown"))
        assertNull(decodeScreen("game:"))
    }

    @Test fun `bracket is pushed and pop restores table root`() {
        val nav = AppNav(SavedStateHandle(mapOf("routes" to listOf("tabela"))))
        assertEquals(Screen.Tabela, nav.current.screen)
        nav.push(Screen.Bracket)
        assertEquals(Screen.Bracket, nav.current.screen)
        assertFalse(nav.isRoot)
        assertTrue(nav.pop())
        assertEquals(Screen.Tabela, nav.current.screen)
        assertTrue(nav.isRoot)
        assertFalse(nav.pop())
    }
}
