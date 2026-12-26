package br.com.cestinha.ui.scoreboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.Game
import br.com.cestinha.data.GameDetail
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.FallbackReason
import br.com.cestinha.data.PlayerHighlight
import br.com.cestinha.data.PrimeBrazilGame
import br.com.cestinha.data.Scoreboard
import br.com.cestinha.data.shouldPollScoreboard
import br.com.cestinha.data.topPerformers
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
    private val _highlights = MutableStateFlow<List<PlayerHighlight>>(emptyList())
    val highlights: StateFlow<List<PlayerHighlight>> = _highlights.asStateFlow()
    private val _primeBrazil = MutableStateFlow<List<PrimeBrazilGame>>(emptyList())
    val primeBrazil: StateFlow<List<PrimeBrazilGame>> = _primeBrazil.asStateFlow()

    var selectedDayKey: String = initialDayKey
        private set
    private var requestJob: Job? = null
    private var pollJob: Job? = null
    private var highlightsJob: Job? = null
    private var highlightsDayKey: String? = null
    private var primeJob: Job? = null
    private val detailCache = mutableMapOf<String, GameDetail>()

    init {
        refresh()
        refreshPrime()
    }

    /** Brazilian Prime Video calendar; a failure leaves ESPN's own Prime flag as the only source. */
    fun refreshPrime() {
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

    fun togglePrimeOnly() { _primeOnly.value = !_primeOnly.value }

    fun selectDay(dayKey: String) {
        if (dayKey == selectedDayKey) return
        selectedDayKey = dayKey
        requestJob?.cancel()
        highlightsJob?.cancel()
        highlightsDayKey = null
        detailCache.clear()
        _highlights.value = emptyList()
        _state.value = UiState.Loading
        refresh()
        if (_primeBrazil.value.isEmpty()) refreshPrime()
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
                syncHighlights(requestKey, result.data.games)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                if (requestKey != selectedDayKey) return@launch
                _state.value = previous?.copy(refreshing = false, refreshFailed = true) ?: UiState.Error(error)
            }
        }
    }

    /**
     * Top performers of the day: only summaries that are not cached yet are fetched (one each),
     * finished games are the only input, and a day change cancels/clears the work.
     */
    private fun syncHighlights(dayKey: String, games: List<Game>) {
        if (highlightsDayKey != dayKey) {
            highlightsDayKey = dayKey
            detailCache.clear()
            _highlights.value = emptyList()
            highlightsJob?.cancel()
        }
        val finishedIds = games.filter { it.status.isPost }.map { it.id }
        if (finishedIds.isEmpty()) {
            _highlights.value = emptyList()
            return
        }
        val missing = finishedIds.filter { it !in detailCache }
        if (missing.isEmpty()) {
            _highlights.value = topPerformers(finishedIds.mapNotNull { detailCache[it] })
            return
        }
        highlightsJob?.cancel()
        highlightsJob = viewModelScope.launch(dispatcher) {
            val fetched = coroutineScope {
                missing.map { id ->
                    async {
                        try {
                            repository.gameDetail(id).data
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Throwable) {
                            null
                        }
                    }
                }.awaitAll()
            }
            if (dayKey != selectedDayKey) return@launch
            fetched.filterNotNull().forEach { detailCache[it.game.id] = it }
            val details = finishedIds.mapNotNull { detailCache[it] }
            _highlights.value = if (details.isEmpty()) emptyList() else topPerformers(details)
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
        highlightsJob?.cancel()
        primeJob?.cancel()
    }
}
