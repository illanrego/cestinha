package br.com.cestinha.ui

import androidx.compose.runtime.staticCompositionLocalOf

data class FavoritesUiState(
    val ids: Set<String> = emptySet(),
    val favoritesFirst: Boolean = false,
    val toggleFavorite: (String) -> Unit = {},
    val setFavoritesFirst: (Boolean) -> Unit = {},
)

val LocalFavorites = staticCompositionLocalOf { FavoritesUiState() }
