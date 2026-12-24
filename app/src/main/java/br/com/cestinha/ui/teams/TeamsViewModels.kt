package br.com.cestinha.ui.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.Roster
import br.com.cestinha.data.Team
import br.com.cestinha.data.TeamSchedule
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TeamsViewModel(
    private val repository: NbaRepositoryContract,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<Team>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Team>>> = _state.asStateFlow()
    init { retry() }
    fun retry() = viewModelScope.launch(dispatcher) {
        try {
            val result = repository.teams()
            _state.value = UiState.Content(result.data.sortedBy { it.location }, stale = result.origin == Origin.CACHE, staleAt = result.fetchedAtEpochMs)
        } catch (error: Throwable) { _state.value = UiState.Error(error) }
    }
}

data class TeamPage(val team: Team, val schedule: TeamSchedule?, val roster: Roster?)

class TeamViewModel(
    private val repository: NbaRepositoryContract,
    private val team: Team,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<TeamPage>>(UiState.Loading)
    val state: StateFlow<UiState<TeamPage>> = _state.asStateFlow()
    init { retry() }
    fun retry() = viewModelScope.launch(dispatcher) {
        val prior = (_state.value as? UiState.Content)?.data
        try {
            val resolvedTeam = runCatching { repository.teams().data.firstOrNull { it.abbreviation == team.abbreviation } }.getOrNull() ?: team
            val schedule = async { runCatching { repository.schedule(resolvedTeam.abbreviation) }.getOrNull() }
            val roster = async { runCatching { repository.roster(resolvedTeam.abbreviation) }.getOrNull() }
            val scheduleResult = schedule.await()
            val rosterResult = roster.await()
            if (scheduleResult == null && rosterResult == null && prior == null) error("Team data unavailable")
            _state.value = UiState.Content(
                TeamPage(resolvedTeam, scheduleResult?.data ?: prior?.schedule, rosterResult?.data ?: prior?.roster),
                stale = scheduleResult?.origin == Origin.CACHE || rosterResult?.origin == Origin.CACHE,
                staleAt = listOfNotNull(scheduleResult?.fetchedAtEpochMs, rosterResult?.fetchedAtEpochMs).minOrNull(),
            )
        } catch (error: Throwable) {
            _state.value = if (prior != null) UiState.Content(prior, refreshFailed = true) else UiState.Error(error)
        }
    }
}
