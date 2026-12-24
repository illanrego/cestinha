package br.com.cestinha.data

import java.time.Instant
import java.time.ZoneId

enum class GameAlertKind { GAME_DAY, FINAL }

data class GameAlert(
    val key: String,
    val kind: GameAlertKind,
    val gameId: String,
    val favoriteTeam: Team,
    val opponentTeam: Team,
    val favoriteScore: Int? = null,
    val opponentScore: Int? = null,
    val favoriteWon: Boolean? = null,
    val start: Instant,
)

/**
 * Alerts for favorites, decided from one scoreboard snapshot:
 * - GAME_DAY: the team plays today and the game has not started yet; skipped before [quietBeforeHour]
 *   in the device zone so the first worker run of the night does not wake the phone with "today".
 * - FINAL: the game just ended (state post) and its result was not announced yet.
 * Live games produce nothing; every alert fires once (dedupe key stored by the caller).
 */
fun buildGameAlerts(
    games: List<Game>,
    favoriteIds: Set<String>,
    notified: Set<String>,
    now: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
    quietBeforeHour: Int = 7,
): List<GameAlert> {
    if (favoriteIds.isEmpty()) return emptyList()
    val localHour = now.atZone(zone).hour
    val alerts = mutableListOf<GameAlert>()
    for (game in games) {
        val favorite = game.competitors.firstOrNull { it.team.id in favoriteIds } ?: continue
        val opponent = game.competitors.firstOrNull { it !== favorite } ?: continue
        when {
            game.status.isPost -> {
                val key = "${game.id}:final"
                if (key !in notified) {
                    alerts += GameAlert(
                        key = key,
                        kind = GameAlertKind.FINAL,
                        gameId = game.id,
                        favoriteTeam = favorite.team,
                        opponentTeam = opponent.team,
                        favoriteScore = favorite.score?.trim()?.toIntOrNull(),
                        opponentScore = opponent.score?.trim()?.toIntOrNull(),
                        favoriteWon = favorite.winner,
                        start = game.start,
                    )
                }
            }
            game.status.isPre && localHour >= quietBeforeHour -> {
                val key = "${game.id}:day"
                if (key !in notified) {
                    alerts += GameAlert(
                        key = key,
                        kind = GameAlertKind.GAME_DAY,
                        gameId = game.id,
                        favoriteTeam = favorite.team,
                        opponentTeam = opponent.team,
                        start = game.start,
                    )
                }
            }
        }
    }
    return alerts.sortedWith(compareBy<GameAlert> { it.kind.ordinal }.thenBy { it.start })
}
