package br.com.cestinha.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.Fetched
import br.com.cestinha.data.FallbackReason
import br.com.cestinha.data.GameDetail
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.PrimeBrazilGame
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

class GameViewModel(
    private val repository: NbaRepositoryContract,
    private val eventId: String,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val pollIntervalMs: Long = 30_000,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<GameDetail>>(UiState.Loading)
    val state: StateFlow<UiState<GameDetail>> = _state.asStateFlow()
    private var requestJob: Job? = null
    private var pollJob: Job? = null
    private val _primeBrazil = MutableStateFlow<List<PrimeBrazilGame>>(emptyList())
    val primeBrazil: StateFlow<List<PrimeBrazilGame>> = _primeBrazil.asStateFlow()
    private var primeJob: Job? = null

    init {
        refresh()
        loadPrime()
    }

    /** Loaded once per screen, not on every live poll tick. */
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

    fun refresh() {
        if (requestJob?.isActive == true) return
        val previous = _state.value as? UiState.Content
        if (previous != null) _state.value = previous.copy(refreshing = true, refreshFailed = false)
        requestJob = viewModelScope.launch(dispatcher) {
            try {
                val fetched = repository.gameDetail(eventId)
                if (previous != null && fetched.origin == Origin.CACHE && fetched.fallbackReason == FallbackReason.RESPONSE) {
                    _state.value = previous.copy(refreshing = false, refreshFailed = true)
                    return@launch
                }
                val detail = previous?.data?.mergeMissing(fetched.data) ?: fetched.data
                _state.value = fetched.content(detail)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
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
                val game = (_state.value as? UiState.Content)?.data?.game
                if (game == null || game.status.isPre || game.status.isLive) refresh()
                delay(pollIntervalMs)
            }
        }
    }

    override fun onCleared() {
        requestJob?.cancel()
        pollJob?.cancel()
        primeJob?.cancel()
    }

    private fun GameDetail.mergeMissing(new: GameDetail): GameDetail {
        val newBoxes = new.boxes.associateBy { it.team.id }
        val oldBoxes = boxes.associateBy { it.team.id }
        val newLeaders = new.leaders.associateBy { it.team.id }
        val oldLeaders = leaders.associateBy { it.team.id }
        val ids = new.game.competitors.map { it.team.id }
        return new.copy(
            boxes = ids.mapNotNull { newBoxes[it] ?: oldBoxes[it] },
            leaders = ids.mapNotNull { newLeaders[it] ?: oldLeaders[it] },
        )
    }

    private fun Fetched<GameDetail>.content(detail: GameDetail) = UiState.Content(
        data = detail,
        stale = origin == Origin.CACHE,
        staleAt = fetchedAtEpochMs.takeIf { origin == Origin.CACHE },
    )
}
