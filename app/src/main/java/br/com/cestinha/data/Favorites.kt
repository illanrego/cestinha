package br.com.cestinha.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local favorites + favorites-first preference. Single user, no account: plain SharedPreferences. */
class FavoritesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _ids = MutableStateFlow(readIds(prefs))
    val ids: StateFlow<Set<String>> = _ids.asStateFlow()
    private val _favoritesFirst = MutableStateFlow(prefs.getBoolean(KEY_FIRST, false))
    val favoritesFirst: StateFlow<Boolean> = _favoritesFirst.asStateFlow()

    /** Returns true when the team ends up favorited. */
    fun toggleFavorite(teamId: String): Boolean {
        val current = _ids.value
        val next = if (teamId in current) current - teamId else current + teamId
        prefs.edit().putStringSet(KEY_IDS, HashSet(next)).apply()
        _ids.value = next
        if (next.isEmpty() && _favoritesFirst.value) {
            _favoritesFirst.value = false
            prefs.edit().putBoolean(KEY_FIRST, false).apply()
        }
        return teamId in next
    }

    fun setFavoritesFirst(enabled: Boolean) {
        _favoritesFirst.value = enabled
        prefs.edit().putBoolean(KEY_FIRST, enabled).apply()
    }

    companion object {
        const val PREFS = "cestinha_favorites"
        const val KEY_IDS = "favorite_team_ids"
        const val KEY_FIRST = "favorites_first"
        const val KEY_NOTIFIED = "notified_alerts"

        fun readIds(prefs: SharedPreferences): Set<String> =
            prefs.getStringSet(KEY_IDS, null)?.toSet().orEmpty()

        fun favoriteIds(context: Context): Set<String> =
            readIds(context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

        fun notified(context: Context): Set<String> =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(KEY_NOTIFIED, null)?.toSet().orEmpty()

        fun markNotified(context: Context, keys: Collection<String>) {
            if (keys.isEmpty()) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val next = (prefs.getStringSet(KEY_NOTIFIED, null)?.toMutableSet() ?: mutableSetOf()).apply { addAll(keys) }
            prefs.edit().putStringSet(KEY_NOTIFIED, HashSet(next)).apply()
        }
    }
}

fun Game.hasFavorite(ids: Set<String>): Boolean = competitors.any { it.team.id in ids }

/** Stable: favorite games keep their relative order, non-favorites stay in their slots after them. */
fun prioritizeFavoriteGames(games: List<Game>, favoriteIds: Set<String>, enabled: Boolean): List<Game> {
    if (!enabled || favoriteIds.isEmpty()) return games
    return games.sortedBy { if (it.hasFavorite(favoriteIds)) 0 else 1 }
}

fun sortTeamsFavoritesFirst(teams: List<Team>, favoriteIds: Set<String>, enabled: Boolean): List<Team> {
    if (!enabled || favoriteIds.isEmpty()) return teams
    return teams.sortedBy { if (it.id in favoriteIds) 0 else 1 }
}
