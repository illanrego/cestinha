package br.com.cestinha.ui.standings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.FallbackReason
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.Standings
import br.com.cestinha.data.SeasonInfo
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant

enum class ConferenceSelection(val abbreviation: String) { EAST("East"), WEST("West") }

data class StandingsSnapshot(
    val standings: Standings,
    val fetchedAtEpochMs: Long,
    val season: SeasonInfo? = null,
    val seasonStale: Boolean = false,
    val seasonRefreshFailed: Boolean = false,
    val now: Instant = Instant.EPOCH,
)

class TabelaViewModel(
    private val repository: NbaRepositoryContract,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<StandingsSnapshot>>(UiState.Loading)
    val state: StateFlow<UiState<StandingsSnapshot>> = _state.asStateFlow()
    private val _conference = MutableStateFlow(ConferenceSelection.EAST)
    val conference: StateFlow<ConferenceSelection> = _conference.asStateFlow()
    private val _now = MutableStateFlow(clock.instant())
    val now: StateFlow<Instant> = _now.asStateFlow()
    private var requestJob: Job? = null

    init { refresh() }

    fun selectConference(value: ConferenceSelection) { _conference.value = value }
    fun recomputeNow() { _now.value = clock.instant() }

    fun refresh() {
        recomputeNow()
        if (requestJob?.isActive == true) return
        val previous = _state.value as? UiState.Content
        if (previous != null) _state.value = previous.copy(refreshing = true, refreshFailed = false)
        requestJob = viewModelScope.launch(dispatcher) {
            try {
                val result = repository.standings()
                if (previous != null && result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE) {
                    _state.value = previous.copy(refreshing = false, refreshFailed = true)
                } else {
                    _state.value = UiState.Content(
                        data = StandingsSnapshot(result.data, result.fetchedAtEpochMs),
                        stale = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION,
                        staleAt = result.fetchedAtEpochMs.takeIf {
                            result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION
                        },
                        refreshFailed = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE,
                    )
                    val year = result.data.seasonYear
                    if (year != null) {
                        try {
                            val season = repository.season(year)
                            val current = _state.value as? UiState.Content ?: return@launch
                            _state.value = current.copy(data = current.data.copy(
                                season = season.data,
                                seasonStale = season.origin == Origin.CACHE,
                                seasonRefreshFailed = season.origin == Origin.CACHE && season.fallbackReason == FallbackReason.RESPONSE,
                            ))
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Throwable) {
                            val current = _state.value as? UiState.Content ?: return@launch
                            _state.value = current.copy(data = current.data.copy(
                                season = previous?.data?.season,
                                seasonRefreshFailed = true,
                            ))
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.value = previous?.copy(refreshing = false, refreshFailed = true) ?: UiState.Error(error)
            }
        }
    }

    internal fun cancelRequests() { requestJob?.cancel() }

    override fun onCleared() { cancelRequests() }
}

class BracketViewModel(
    private val repository: NbaRepositoryContract,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowEpochMs: () -> Long = System::currentTimeMillis,
    private val foregroundMaxAgeMs: Long = 15 * 60 * 1000L,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<StandingsSnapshot>>(UiState.Loading)
    val state: StateFlow<UiState<StandingsSnapshot>> = _state.asStateFlow()
    private var requestJob: Job? = null

    init { refresh() }

    fun refresh() {
        if (requestJob?.isActive == true) return
        val previous = _state.value as? UiState.Content
        if (previous != null) _state.value = previous.copy(refreshing = true, refreshFailed = false)
        requestJob = viewModelScope.launch(dispatcher) {
            try {
                val result = repository.standings()
                if (previous != null && result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE) {
                    _state.value = previous.copy(refreshing = false, refreshFailed = true)
                } else {
                    _state.value = UiState.Content(
                        data = StandingsSnapshot(result.data, result.fetchedAtEpochMs, now = clock.instant()),
                        stale = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION,
                        staleAt = result.fetchedAtEpochMs.takeIf {
                            result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION
                        },
                        refreshFailed = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE,
                    )
                    result.data.seasonYear?.let { year ->
                        try {
                            val season = repository.season(year)
                            val current = _state.value as? UiState.Content ?: return@launch
                            _state.value = current.copy(data = current.data.copy(
                                season = season.data,
                                seasonStale = season.origin == Origin.CACHE,
                                seasonRefreshFailed = season.origin == Origin.CACHE && season.fallbackReason == FallbackReason.RESPONSE,
                            ))
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Throwable) {
                            val current = _state.value as? UiState.Content ?: return@launch
                            _state.value = current.copy(data = current.data.copy(season = previous?.data?.season, seasonRefreshFailed = true))
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.value = previous?.copy(refreshing = false, refreshFailed = true) ?: UiState.Error(error)
            }
        }
    }

    fun onForeground() {
        val snapshot = (_state.value as? UiState.Content)?.data ?: return
        val current = _state.value as? UiState.Content
        if (current != null) _state.value = current.copy(data = current.data.copy(now = clock.instant()))
        if (nowEpochMs() - snapshot.fetchedAtEpochMs >= foregroundMaxAgeMs) refresh()
    }

    internal fun cancelRequests() { requestJob?.cancel() }

    override fun onCleared() { cancelRequests() }
}
