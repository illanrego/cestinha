package br.com.cestinha.ui.news

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.cestinha.data.FallbackReason
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.NewsArticle
import br.com.cestinha.data.Origin
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NewsViewModel(
    private val repository: NbaRepositoryContract,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<NewsArticle>>>(UiState.Loading)
    val state: StateFlow<UiState<List<NewsArticle>>> = _state.asStateFlow()
    private var requestJob: Job? = null

    init { refresh() }

    fun refresh() {
        if (requestJob?.isActive == true) return
        val previous = _state.value as? UiState.Content
        if (previous != null) _state.value = previous.copy(refreshing = true, refreshFailed = false)
        requestJob = viewModelScope.launch(dispatcher) {
            try {
                val result = repository.news()
                if (previous != null && result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE) {
                    _state.value = previous.copy(refreshing = false, refreshFailed = true)
                } else {
                    _state.value = UiState.Content(
                        data = result.data,
                        stale = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION,
                        staleAt = result.fetchedAtEpochMs.takeIf {
                            result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.CONNECTION
                        },
                        refreshFailed = result.origin == Origin.CACHE && result.fallbackReason == FallbackReason.RESPONSE,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.value = previous?.copy(refreshing = false, refreshFailed = true) ?: UiState.Error(error)
            }
        }
    }

    override fun onCleared() { requestJob?.cancel() }
}
