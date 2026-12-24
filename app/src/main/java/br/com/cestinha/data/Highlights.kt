package br.com.cestinha.data

data class PlayerHighlight(
    val playerName: String,
    val teamAbbreviation: String,
    val teamId: String,
    val points: Int,
    val rebounds: Int,
    val assists: Int,
)

/**
 * Best individual lines of a day's finished games, combined from their summaries.
 * Only players with a PTS value count; ties break by rebounds, assists, then name.
 */
fun topPerformers(details: List<GameDetail>, limit: Int = 5): List<PlayerHighlight> {
    val rows = mutableListOf<PlayerHighlight>()
    for (detail in details) {
        if (!detail.game.status.isPost) continue
        for (box in detail.boxes) {
            for (player in box.players) {
                if (player.didNotPlay) continue
                val points = player.stats["PTS"]?.trim()?.toIntOrNull() ?: continue
                rows += PlayerHighlight(
                    playerName = player.name.trim(),
                    teamAbbreviation = box.team.abbreviation,
                    teamId = box.team.id,
                    points = points,
                    rebounds = player.stats["REB"]?.trim()?.toIntOrNull() ?: 0,
                    assists = player.stats["AST"]?.trim()?.toIntOrNull() ?: 0,
                )
            }
        }
    }
    return rows
        .filter { it.playerName.isNotBlank() }
        .sortedWith(
            compareByDescending<PlayerHighlight> { it.points }
                .thenByDescending { it.rebounds }
                .thenByDescending { it.assists }
                .thenBy { it.playerName }
        )
        .take(limit)
}
