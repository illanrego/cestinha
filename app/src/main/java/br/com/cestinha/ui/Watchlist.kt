package br.com.cestinha.ui

import androidx.compose.runtime.staticCompositionLocalOf
import br.com.cestinha.data.Game
import br.com.cestinha.data.WatchGame

data class WatchUiState(
    val games: List<WatchGame> = emptyList(),
    val reminderLead: Int = 30,
    val toggle: (Game) -> Unit = {},
    val setReminder: (String, Long) -> Unit = { _, _ -> },
) {
    fun entry(eventId: String): WatchGame? = games.firstOrNull { it.eventId == eventId }
    fun isWatched(eventId: String): Boolean = entry(eventId) != null
}

val LocalWatchlist = staticCompositionLocalOf { WatchUiState() }
