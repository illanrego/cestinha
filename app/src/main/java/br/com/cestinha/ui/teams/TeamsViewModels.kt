package br.com.cestinha.ui.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.Roster
import br.com.cestinha.data.Team
import br.com.cestinha.data.TeamSchedule
import br.com.cestinha.data.Standings
import br.com.cestinha.data.DivisionStandings
import br.com.cestinha.data.StandingEntry
import br.com.cestinha.data.PrimeBrazilGame
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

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
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) { _state.value = UiState.Error(error) }
    }
}

data class TeamPage(
    val team: Team,
    val schedule: TeamSchedule?,
    val roster: Roster?,
    val standing: StandingEntry? = null,
    val division: DivisionStandings? = null,
    val divisionRank: Int? = null,
    val conferenceAbbreviation: String = "",
    val scheduleRefreshFailed: Boolean = false,
    val rosterRefreshFailed: Boolean = false,
    val standingRefreshFailed: Boolean = false,
    val divisionsRefreshFailed: Boolean = false,
)

class TeamViewModel(
    private val repository: NbaRepositoryContract,
    private val team: Team,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<TeamPage>>(UiState.Loading)
    val state: StateFlow<UiState<TeamPage>> = _state.asStateFlow()
    private val _primeBrazil = MutableStateFlow<List<PrimeBrazilGame>>(emptyList())
    val primeBrazil: StateFlow<List<PrimeBrazilGame>> = _primeBrazil.asStateFlow()
    private var primeJob: Job? = null

    init {
        retry()
        loadPrime()
    }

    fun loadPrime() {
        if (primeJob?.isActive == true) return
        primeJob = viewModelScope.launch(dispatcher) {
            try {
                _primeBrazil.value = repository.primeBrazilGames().data
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
            }
        }
    }
    fun retry() = viewModelScope.launch(dispatcher) {
        val prior = (_state.value as? UiState.Content)?.data
        try {
            val catalog = try { repository.teams().data } catch (error: CancellationException) { throw error } catch (_: Throwable) { emptyList() }
            val resolvedTeam = catalog.firstOrNull { it.abbreviation.equals(team.abbreviation, true) } ?: team
            suspend fun <T> optional(block: suspend () -> T): Result<T> = try {
                Result.success(block())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Result.failure(error)
            }
            val schedule = async { optional { repository.schedule(resolvedTeam.abbreviation) } }
            val roster = async { optional { repository.roster(resolvedTeam.abbreviation) } }
            val standings = async { optional { repository.standings() } }
            val divisions = async { optional { repository.divisions() } }
            val scheduleResult = schedule.await().getOrNull()
            val rosterResult = roster.await().getOrNull()
            val standingsResult = standings.await().getOrNull()
            val divisionsResult = divisions.await().getOrNull()
            if (scheduleResult == null && rosterResult == null && prior == null) error("Team data unavailable")
            fun matches(entry: StandingEntry): Boolean = if (resolvedTeam.id.isNotBlank()) entry.team.id == resolvedTeam.id
                else entry.team.abbreviation.equals(resolvedTeam.abbreviation, true)
            val conference = standingsResult?.data?.conferences?.firstOrNull { group -> group.entries.any(::matches) }
            val standing = conference?.entries?.firstOrNull(::matches) ?: prior?.standing
            val division = divisionsResult?.data?.firstOrNull { group -> group.entries.any(::matches) } ?: prior?.division
            val divisionRank = division?.entries?.indexOfFirst(::matches)?.takeIf { it >= 0 }?.plus(1) ?: prior?.divisionRank
            val byId = catalog.associateBy(Team::id)
            val enrichedSchedule = scheduleResult?.data?.copy(games = scheduleResult.data.games.map { game ->
                game.copy(competitors = game.competitors.map { competitor -> competitor.copy(team = byId[competitor.team.id] ?: competitor.team) })
            })
            _state.value = UiState.Content(
                TeamPage(
                    resolvedTeam, enrichedSchedule ?: prior?.schedule, rosterResult?.data ?: prior?.roster,
                    standing, division, divisionRank, conference?.abbreviation ?: prior?.conferenceAbbreviation.orEmpty(),
                    scheduleRefreshFailed = scheduleResult == null,
                    rosterRefreshFailed = rosterResult == null,
                    standingRefreshFailed = standingsResult == null,
                    divisionsRefreshFailed = divisionsResult == null,
                ),
                stale = listOf(scheduleResult?.origin, rosterResult?.origin, standingsResult?.origin, divisionsResult?.origin).any { it == Origin.CACHE },
                staleAt = listOfNotNull(scheduleResult?.fetchedAtEpochMs, rosterResult?.fetchedAtEpochMs, standingsResult?.fetchedAtEpochMs, divisionsResult?.fetchedAtEpochMs).minOrNull(),
                refreshFailed = listOf(scheduleResult, rosterResult, standingsResult, divisionsResult).any { it == null },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            _state.value = if (prior != null) UiState.Content(prior, refreshFailed = true) else UiState.Error(error)
        }
    }
}
