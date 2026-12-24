package br.com.cestinha.ui.standings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.FallbackReason
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.Standings
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ConferenceSelection(val abbreviation: String) { EAST("East"), WEST("West") }

data class StandingsSnapshot(val standings: Standings, val fetchedAtEpochMs: Long)

class TabelaViewModel(
    private val repository: NbaRepositoryContract,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<StandingsSnapshot>>(UiState.Loading)
    val state: StateFlow<UiState<StandingsSnapshot>> = _state.asStateFlow()
    private val _conference = MutableStateFlow(ConferenceSelection.EAST)
    val conference: StateFlow<ConferenceSelection> = _conference.asStateFlow()
    private var requestJob: Job? = null

    init { refresh() }

    fun selectConference(value: ConferenceSelection) { _conference.value = value }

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
                        data = StandingsSnapshot(result.data, result.fetchedAtEpochMs),
                        stale = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION,
                        staleAt = result.fetchedAtEpochMs.takeIf {
                            result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION
                        },
                        refreshFailed = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE,
                    )
                }
            } catch (_: CancellationException) {
                throw CancellationException()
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
                        data = StandingsSnapshot(result.data, result.fetchedAtEpochMs),
                        stale = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION,
                        staleAt = result.fetchedAtEpochMs.takeIf {
                            result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION
                        },
                        refreshFailed = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE,
                    )
                }
            } catch (_: CancellationException) {
                throw CancellationException()
            } catch (error: Throwable) {
                _state.value = previous?.copy(refreshing = false, refreshFailed = true) ?: UiState.Error(error)
            }
        }
    }

    fun onForeground() {
        val snapshot = (_state.value as? UiState.Content)?.data ?: return
        if (nowEpochMs() - snapshot.fetchedAtEpochMs >= foregroundMaxAgeMs) refresh()
    }

    internal fun cancelRequests() { requestJob?.cancel() }

    override fun onCleared() { cancelRequests() }
}
