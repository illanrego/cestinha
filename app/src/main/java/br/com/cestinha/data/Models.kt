package br.com.cestinha.data

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Origin { NETWORK, CACHE }
enum class FallbackReason { CONNECTION, RESPONSE }

data class Fetched<T>(
    val data: T,
    val origin: Origin,
    val fetchedAtEpochMs: Long,
    val rawBody: String? = null,
    val fallbackReason: FallbackReason? = null,
)

data class Team(
    val id: String,
    val abbreviation: String,
    val displayName: String,
    val shortName: String,
    val name: String,
    val location: String,
    val color: String,
    val alternateColor: String,
    val logo: String?,
)

data class GameStatus(
    val name: String,
    val state: String,
    val completed: Boolean,
    val period: Int,
    val clock: String,
) {
    val isPre: Boolean get() = state == "pre"
    val isLive: Boolean get() = state == "in"
    val isPost: Boolean get() = state == "post"
}

data class Competitor(
    val team: Team,
    val homeAway: String,
    val score: String?,
    val winner: Boolean,
    val record: String?,
    val linescores: List<String>,
)

data class Game(
    val id: String,
    val start: Instant,
    val status: GameStatus,
    val competitors: List<Competitor>,
    val venue: String?,
    val broadcasts: List<String>,
) {
    val away: Competitor? get() = competitors.firstOrNull { it.homeAway == "away" } ?: competitors.getOrNull(0)
    val home: Competitor? get() = competitors.firstOrNull { it.homeAway == "home" } ?: competitors.getOrNull(1)
}

data class Scoreboard(val games: List<Game>)

data class TeamStats(
    val fieldGoalPct: String = "—",
    val threePointPct: String = "—",
    val rebounds: String = "—",
    val assists: String = "—",
    val turnovers: String = "—",
)

data class PlayerLine(
    val name: String,
    val shortName: String,
    val jersey: String,
    val position: String,
    val headshot: String?,
    val starter: Boolean,
    val didNotPlay: Boolean,
    val dnpReason: String?,
    val stats: Map<String, String>,
)

data class TeamBoxscore(
    val team: Team,
    val players: List<PlayerLine>,
    val stats: TeamStats?,
)

data class Leader(val category: String, val athlete: String, val value: String)

data class TeamLeaders(val team: Team, val leaders: List<Leader>)

data class GameDetail(
    val game: Game,
    val boxes: List<TeamBoxscore>,
    val leaders: List<TeamLeaders>,
    val attendance: String?,
)

data class RosterPlayer(
    val id: String,
    val displayName: String,
    val shortName: String,
    val jersey: String,
    val position: String,
    val positionName: String,
    val headshot: String?,
    val age: Int?,
    val heightInches: Double?,
)

data class Roster(val players: List<RosterPlayer>, val coach: String?)

data class TeamSchedule(val teamAbbreviation: String, val games: List<Game>)

data class Standings(
    val season: String?,
    val conferences: List<ConferenceStandings>,
)

data class ConferenceStandings(
    val name: String,
    val abbreviation: String,
    val entries: List<StandingEntry>,
)

data class StandingEntry(
    val seed: Int,
    val team: Team,
    val wins: Int,
    val losses: Int,
    val winPct: String,
    val gamesBehind: String,
    val streak: String,
    val lastTen: String,
    val pointsFor: String,
    val pointsAgainst: String,
    val differential: String,
)

enum class PlayoffZone { PLAYOFFS, PLAY_IN, OUT }

fun playoffZone(seed: Int): PlayoffZone = when (seed) {
    in 1..6 -> PlayoffZone.PLAYOFFS
    in 7..10 -> PlayoffZone.PLAY_IN
    else -> PlayoffZone.OUT
}

fun formatWinPercentage(wins: Int, losses: Int): String {
    val total = wins + losses
    if (total == 0) return "—"
    return String.format(Locale("pt", "BR"), "%.1f%%", wins.toDouble() * 100.0 / total)
}

fun formatGamesBehind(value: String?): String = value
    ?.trim()
    ?.takeIf { it.isNotEmpty() && it != "-" }
    ?.replace('.', ',')
    ?: "—"

enum class BracketSlotSource { CURRENT_SEED, LOSER_SEVEN_EIGHT, WINNER_NINE_TEN }

data class BracketSlot(
    val seed: Int? = null,
    val entry: StandingEntry? = null,
    val source: BracketSlotSource = BracketSlotSource.CURRENT_SEED,
)

data class BracketMatchup(val first: BracketSlot, val second: BracketSlot)

data class BracketMatchups(
    val playIn: List<BracketMatchup>,
    val firstRound: List<BracketMatchup>,
)

fun bracketMatchups(entries: List<StandingEntry>): BracketMatchups? {
    val required = entries.filter { it.seed in 1..10 }.groupBy(StandingEntry::seed)
    if ((1..10).any { required[it]?.size != 1 }) return null
    fun current(seed: Int) = BracketSlot(seed, required.getValue(seed).single())
    return BracketMatchups(
        playIn = listOf(
            BracketMatchup(current(7), current(8)),
            BracketMatchup(current(9), current(10)),
            BracketMatchup(
                BracketSlot(source = BracketSlotSource.LOSER_SEVEN_EIGHT),
                BracketSlot(source = BracketSlotSource.WINNER_NINE_TEN),
            ),
        ),
        firstRound = listOf(
            BracketMatchup(current(1), current(8)),
            BracketMatchup(current(4), current(5)),
            BracketMatchup(current(2), current(7)),
            BracketMatchup(current(3), current(6)),
        ),
    )
}

fun parseEspnInstant(value: String): Instant = java.time.OffsetDateTime.parse(value).toInstant()

private val nbaZone = ZoneId.of("America/New_York")

fun nbaDayKey(instant: Instant): String =
    instant.atZone(nbaZone).toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE)

fun nbaDay(clock: Clock = Clock.systemUTC()): LocalDate = LocalDate.now(clock.withZone(nbaZone))

fun shouldPollScoreboard(dayKey: String, games: List<Game>, now: Instant): Boolean {
    val currentKey = nbaDayKey(now)
    val containsUnfinished = games.any { it.status.isLive || (it.status.isPre && !it.start.isAfter(now)) }
    val westCoastCarry = dayKey < currentKey && games.any { it.status.isLive }
    return (dayKey == currentKey && containsUnfinished) || westCoastCarry
}

fun splitSchedule(games: List<Game>): Pair<List<Game>, List<Game>> {
    val upcoming = games.filter { it.status.isPre }.sortedBy { it.start }.take(5)
    val results = games.filter { it.status.isPost }.sortedByDescending { it.start }.take(5)
    return upcoming to results
}

fun formatHeightMetres(inches: Double?): String? {
    if (inches == null) return null
    return String.format(Locale("pt", "BR"), "%.2f m", inches * 0.0254)
}

enum class StatusKind { LIVE, END_PERIOD, FINAL, SCHEDULED, POSTPONED, CANCELED, UNKNOWN }

fun statusKind(status: GameStatus): StatusKind = when (status.name) {
    "STATUS_IN_PROGRESS" -> StatusKind.LIVE
    "STATUS_END_PERIOD", "STATUS_HALFTIME" -> StatusKind.END_PERIOD
    "STATUS_FINAL" -> StatusKind.FINAL
    "STATUS_SCHEDULED" -> StatusKind.SCHEDULED
    "STATUS_POSTPONED" -> StatusKind.POSTPONED
    "STATUS_CANCELED" -> StatusKind.CANCELED
    else -> StatusKind.UNKNOWN
}

fun visibleScore(competitor: Competitor, status: GameStatus): String? =
    competitor.score?.takeUnless { status.isPre || it == "0" && status.isPre }

fun isMutedLoser(competitor: Competitor, status: GameStatus): Boolean = status.isPost && !competitor.winner
