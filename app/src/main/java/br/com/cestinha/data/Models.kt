package br.com.cestinha.data

import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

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
    fun isPrimeVideo(): Boolean = broadcasts.any { it.equals("Prime Video", ignoreCase = true) }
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
    val winProbabilityHome: Double? = null,
    val injuries: List<TeamInjuries> = emptyList(),
)

data class Injury(
    val displayName: String,
    val status: String,
    val detail: String,
)

data class TeamInjuries(
    val teamId: String = "",
    val teamAbbreviation: String,
    val players: List<Injury>,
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
    val seasonYear: Int? = null,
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
    val winPctValue: Double? = null,
    val gamesBehind: Double? = null,
    val streak: String = "",
    val lastTen: String = "",
    val homeRecord: String = "",
    val roadRecord: String = "",
    val pointsFor: Double? = null,
    val pointsAgainst: Double? = null,
    val differential: Double? = null,
)

data class DivisionStandings(
    val name: String,
    val abbreviation: String,
    val conferenceAbbreviation: String,
    val entries: List<StandingEntry>,
)

data class SeasonInfo(
    val regularStart: Instant?,
    val regularEnd: Instant?,
    val playInStart: Instant?,
    val playInEnd: Instant?,
    val playoffsStart: Instant?,
    val playoffsEnd: Instant?,
)

enum class SeasonPhase { PRESEASON, REGULAR, PLAY_IN, PLAYOFFS, OFFSEASON, UNKNOWN }

data class SeasonSnapshot(
    val phase: SeasonPhase,
    val daysToPlayIn: Long?,
    val daysToPlayoffs: Long?,
    val gamesPlayedAvg: Int?,
    val gamesRemainingAvg: Int?,
)

fun seasonSnapshot(
    info: SeasonInfo,
    entries: List<StandingEntry>,
    now: Instant,
    zone: ZoneId = nbaZone,
): SeasonSnapshot {
    val regularStart = info.regularStart
    val regularEnd = info.regularEnd
    val playInStart = info.playInStart
    val playInEnd = info.playInEnd
    val playoffsStart = info.playoffsStart
    val playoffsEnd = info.playoffsEnd
    if (listOf(regularStart, regularEnd, playInStart, playInEnd, playoffsStart, playoffsEnd).any { it == null }) {
        return SeasonSnapshot(SeasonPhase.UNKNOWN, null, null, null, null)
    }
    val phase = when {
        now < regularStart!! -> SeasonPhase.PRESEASON
        now < playInStart!! -> SeasonPhase.REGULAR
        now < playoffsStart!! -> SeasonPhase.PLAY_IN
        now < playoffsEnd!!.plus(1, ChronoUnit.MINUTES) -> SeasonPhase.PLAYOFFS
        else -> SeasonPhase.OFFSEASON
    }
    val today = now.atZone(zone).toLocalDate()
    fun days(target: Instant): Long = ChronoUnit.DAYS.between(today, target.atZone(zone).toLocalDate()).coerceAtLeast(0)
    val games = entries.map { it.wins + it.losses }
    val average = games.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
    return SeasonSnapshot(
        phase = phase,
        daysToPlayIn = days(requireNotNull(playInStart)),
        daysToPlayoffs = days(requireNotNull(playoffsStart)),
        gamesPlayedAvg = average,
        gamesRemainingAvg = average?.let { (82 - it).coerceAtLeast(0) },
    )
}

enum class PlayoffZone { PLAYOFFS, PLAY_IN, OUT }

fun playoffZone(seed: Int): PlayoffZone = when (seed) {
    in 1..6 -> PlayoffZone.PLAYOFFS
    in 7..10 -> PlayoffZone.PLAY_IN
    else -> PlayoffZone.OUT
}

fun formatWinPercentage(wins: Int, losses: Int, locale: Locale = Locale.getDefault()): String {
    val total = wins + losses
    if (total == 0) return "—"
    return String.format(locale, "%.1f%%", wins.toDouble() * 100.0 / total)
}

fun formatGamesBehind(value: Double?, locale: Locale = Locale.getDefault()): String =
    value?.let { String.format(locale, if (it % 1.0 == 0.0) "%.0f" else "%.1f", it) } ?: "—"

fun formatDecimal(value: Double?, locale: Locale = Locale.getDefault(), signed: Boolean = false): String =
    value?.let { String.format(locale, if (signed && it > 0) "+%.1f" else "%.1f", it) } ?: "—"

fun standingWinPercentage(entry: StandingEntry): Double? = entry.winPctValue
    ?: (entry.wins + entry.losses).takeIf { it > 0 }?.let { entry.wins.toDouble() / it }

fun divisionPositions(entries: List<StandingEntry>): List<StandingEntry> = entries.sortedWith(
    compareByDescending<StandingEntry> { entry ->
        (entry.wins + entry.losses).takeIf { it > 0 }?.let { entry.wins.toDouble() / it } ?: Double.NEGATIVE_INFINITY
    }
        .thenByDescending { it.wins }
        .thenBy { it.team.abbreviation }
)

fun ordinal(value: Int, locale: Locale): String {
    if (locale.language == "pt") return "${value}º"
    val suffix = if (value % 100 in 11..13) "th" else when (value % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$value$suffix"
}

fun formatTipOff(
    instant: Instant,
    locale: Locale = Locale.getDefault(),
    localZone: ZoneId = ZoneId.systemDefault(),
    etZone: ZoneId = nbaZone,
): String {
    val formatter = DateTimeFormatter.ofPattern("HH:mm", locale)
    val local = formatter.withZone(localZone).format(instant)
    if (localZone.rules.getOffset(instant) == etZone.rules.getOffset(instant)) return local
    return "$local (${formatter.withZone(etZone).format(instant)} ET)"
}

fun filterPrimeGames(games: List<Game>, primeOnly: Boolean, primeBrazil: List<PrimeBrazilGame> = emptyList()): List<Game> =
    if (primeOnly) games.filter { it.isPrime(primeBrazil) } else games

/** Material 3 date pickers exchange UTC-midnight millis for a calendar date; keep that at the edge. */
fun localDateToPickerMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun pickerMillisToLocalDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

fun dayWindow(selected: LocalDate, days: Long = 3): List<LocalDate> = (-days..days).map(selected::plusDays)

/** Monday-to-Sunday week that contains [date] (pt-BR calendar weeks start on Monday). */
fun weekDates(date: LocalDate): List<LocalDate> {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L..6L).map(monday::plusDays)
}

fun winProbabilityPercentages(game: Game, homeProbability: Double?): Pair<Int, Int>? {
    if (!game.status.isLive || homeProbability == null || !homeProbability.isFinite()) return null
    val home = (homeProbability.coerceIn(0.0, 1.0) * 100).roundToInt().coerceIn(0, 100)
    return (100 - home) to home
}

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

val nbaZone: ZoneId = ZoneId.of("America/New_York")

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

fun formatHeightMetres(inches: Double?, locale: Locale = Locale.getDefault()): String? {
    if (inches == null) return null
    return String.format(locale, "%.2f m", inches * 0.0254)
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
