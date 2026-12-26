package br.com.cestinha.data

/** NBA conferences are fixed sets of 30 franchises; ids come from ESPN's standings payload. */
enum class Conference { EAST, WEST, OTHER }

private val EAST_IDS = setOf("1", "2", "4", "5", "8", "11", "14", "15", "17", "18", "19", "20", "27", "28", "30")
private val WEST_IDS = setOf("3", "6", "7", "9", "10", "12", "13", "16", "21", "22", "23", "24", "25", "26", "29")

private val EAST_ABBRS = setOf("ATL", "BOS", "CHI", "CLE", "DET", "IND", "MIA", "MIL", "BKN", "NY", "ORL", "PHI", "WSH", "TOR", "CHA")
private val WEST_ABBRS = setOf("NO", "DAL", "DEN", "GS", "HOU", "LAC", "LAL", "MIN", "PHX", "POR", "SAC", "SA", "OKC", "UTAH", "MEM")

/** Team id first; abbreviation as fallback for placeholder teams restored from a saved route. */
fun conferenceOf(team: Team): Conference = when {
    team.id in EAST_IDS -> Conference.EAST
    team.id in WEST_IDS -> Conference.WEST
    team.abbreviation in EAST_ABBRS -> Conference.EAST
    team.abbreviation in WEST_ABBRS -> Conference.WEST
    else -> Conference.OTHER
}

data class TeamGroup(val conference: Conference, val teams: List<Team>)

data class TeamsSections(val favorites: List<Team>, val groups: List<TeamGroup>)

/**
 * Times screen layout: favorites are pinned in their own group first (they still carry their
 * conference in the tile meta), the rest of the league is split into East and West, alphabetically
 * by location. Favorites are not repeated inside the conference groups.
 */
fun buildTeamSections(teams: List<Team>, favoriteIds: Set<String>): TeamsSections {
    val byLocation = compareBy<Team> { it.location.lowercase() }.thenBy { it.abbreviation }
    val favorites = teams.filter { it.id in favoriteIds }.sortedWith(byLocation)
    val rest = teams.filterNot { it.id in favoriteIds }
    val groups = buildList {
        val east = rest.filter { conferenceOf(it) == Conference.EAST }.sortedWith(byLocation)
        val west = rest.filter { conferenceOf(it) == Conference.WEST }.sortedWith(byLocation)
        val other = rest.filter { conferenceOf(it) == Conference.OTHER }.sortedWith(byLocation)
        if (east.isNotEmpty()) add(TeamGroup(Conference.EAST, east))
        if (west.isNotEmpty()) add(TeamGroup(Conference.WEST, west))
        if (other.isNotEmpty()) add(TeamGroup(Conference.OTHER, other))
    }
    return TeamsSections(favorites, groups)
}
