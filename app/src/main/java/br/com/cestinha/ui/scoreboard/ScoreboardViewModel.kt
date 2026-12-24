package br.com.cestinha.ui.scoreboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.FallbackReason
import br.com.cestinha.data.Scoreboard
import br.com.cestinha.data.shouldPollScoreboard
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.time.Clock

class ScoreboardViewModel(
    private val repository: NbaRepositoryContract,
    initialDayKey: String,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: Clock = Clock.systemUTC(),
    private val pollIntervalMs: Long = 30_000,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<Scoreboard>>(UiState.Loading)
    val state: StateFlow<UiState<Scoreboard>> = _state.asStateFlow()
    private val _primeOnly = MutableStateFlow(false)
    val primeOnly: StateFlow<Boolean> = _primeOnly.asStateFlow()

    var selectedDayKey: String = initialDayKey
        private set
    private var requestJob: Job? = null
    private var pollJob: Job? = null

    init { refresh() }

    fun togglePrimeOnly() { _primeOnly.value = !_primeOnly.value }

    fun selectDay(dayKey: String) {
        if (dayKey == selectedDayKey) return
        selectedDayKey = dayKey
        requestJob?.cancel()
        _state.value = UiState.Loading
        refresh()
    }

    fun refresh() {
        if (requestJob?.isActive == true) return
        val requestKey = selectedDayKey
        val previous = _state.value as? UiState.Content
        if (previous != null) _state.value = previous.copy(refreshing = true, refreshFailed = false)
        requestJob = viewModelScope.launch(dispatcher) {
            try {
                val result = repository.scoreboard(requestKey)
                if (requestKey != selectedDayKey) return@launch
                if (previous != null && result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE) {
                    _state.value = previous.copy(refreshing = false, refreshFailed = true)
                    return@launch
                }
                _state.value = UiState.Content(
                    data = result.data,
                    stale = result.origin == Origin.CACHE,
                    staleAt = result.fetchedAtEpochMs.takeIf { result.origin == Origin.CACHE },
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                if (requestKey != selectedDayKey) return@launch
                _state.value = previous?.copy(refreshing = false, refreshFailed = true) ?: UiState.Error(error)
            }
        }
    }

    fun setResumed(resumed: Boolean) {
        pollJob?.cancel()
        pollJob = null
        if (!resumed) return
        pollJob = viewModelScope.launch(dispatcher) {
            while (true) {
                val content = _state.value as? UiState.Content
                if (content != null && shouldPollScoreboard(selectedDayKey, content.data.games, clock.instant())) refresh()
                delay(pollIntervalMs)
            }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        requestJob?.cancel()
    }
}
