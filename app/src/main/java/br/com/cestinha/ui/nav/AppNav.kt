package br.com.cestinha.ui.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import br.com.cestinha.data.Team
import br.com.cestinha.data.nbaDay
import java.time.LocalDate
import java.util.UUID

sealed interface Screen {
    data object Games : Screen
    data object Teams : Screen
    data class Game(val eventId: String) : Screen
    data class TeamDetail(val abbreviation: String, val team: Team? = null) : Screen
}

class NavEntry(val screen: Screen, val id: String = UUID.randomUUID().toString()) : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    fun clear() = viewModelStore.clear()
}

class AppNav(private val savedState: SavedStateHandle) : ViewModel() {
    private val _entries = mutableStateListOf<NavEntry>()
    val current: NavEntry get() = _entries.last()
    val isRoot: Boolean get() = _entries.size == 1

    var selectedDate: LocalDate
        get() = selectedDateState
        set(value) {
            selectedDateState = value
            savedState["selectedDate"] = value.toString()
        }

    // Snapshot state, not a SavedStateHandle read: the day strip must recompose as soon as a
    // pill is tapped, before the new day's games arrive.
    private var selectedDateState by mutableStateOf(
        savedState.get<String>("selectedDate")?.let(LocalDate::parse) ?: nbaDay()
    )

    init {
        val routes = savedState.get<List<String>>("routes").orEmpty()
        if (routes.isEmpty()) _entries += NavEntry(Screen.Games) else routes.mapNotNullTo(_entries) { decode(it) }
        if (_entries.isEmpty()) _entries += NavEntry(Screen.Games)
    }

    fun push(screen: Screen) { _entries += NavEntry(screen); persist() }

    fun pop(): Boolean {
        if (_entries.size <= 1) return false
        _entries.removeAt(_entries.lastIndex).clear()
        persist()
        return true
    }

    fun switchRoot(screen: Screen) {
        _entries.forEach(NavEntry::clear)
        _entries.clear()
        _entries += NavEntry(screen)
        persist()
    }

    private fun persist() { savedState["routes"] = _entries.map { encode(it.screen) } }
    private fun encode(screen: Screen): String = when (screen) {
        Screen.Games -> "games"
        Screen.Teams -> "teams"
        is Screen.Game -> "game:${screen.eventId}"
        is Screen.TeamDetail -> "team:${screen.abbreviation}"
    }
    private fun decode(value: String): NavEntry? = when {
        value == "games" -> NavEntry(Screen.Games)
        value == "teams" -> NavEntry(Screen.Teams)
        value.startsWith("game:") -> NavEntry(Screen.Game(value.substringAfter(':')))
        value.startsWith("team:") -> NavEntry(Screen.TeamDetail(value.substringAfter(':')))
        else -> null
    }

    override fun onCleared() { _entries.forEach(NavEntry::clear) }
}
