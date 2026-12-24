package br.com.cestinha.ui

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Content<T>(
        val data: T,
        val refreshing: Boolean = false,
        val stale: Boolean = false,
        val staleAt: Long? = null,
        val refreshFailed: Boolean = false,
    ) : UiState<T>
    data class Error(val cause: Throwable) : UiState<Nothing>
}
