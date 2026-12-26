package br.com.cestinha.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Prime Video's Brazilian NBA package is not the US Prime package: ESPN's broadcasts field only
 * carries the American national listings, so games like MIN x GSW (27/12) or MIA x DAL (29/12)
 * are on Prime Video in Brazil and nowhere in ESPN's payload. The BR list comes from the season
 * calendar published by Hoops Brasil (all 142 regular-season games, Brasília times), parsed here.
 *
 * A list entry is keyed by the NBA day (Eastern date, the same `dates=YYYYMMDD` the scoreboard
 * uses) plus the two team nicknames; the clock time is stored for display only because tip-off
 * moves (flex scheduling) and the day/teams pair is already unique.
 */
const val PRIME_BRAZIL_SOURCE_URL =
    "https://hoopsbrasil.com.br/nba-2026-27-calendario-de-transmissoes-do-prime-video/"

val primeBrazilZone: ZoneId = ZoneId.of("America/Sao_Paulo")

data class PrimeBrazilGame(
    val dayKey: String,
    val startBr: Instant,
    val awayName: String,
    val homeName: String,
    val awayNick: String,
    val homeNick: String,
)

private val TEAM_FULL_NAMES = listOf(
    "Atlanta Hawks", "Boston Celtics", "Brooklyn Nets", "Charlotte Hornets", "Chicago Bulls",
    "Cleveland Cavaliers", "Dallas Mavericks", "Denver Nuggets", "Detroit Pistons",
    "Golden State Warriors", "Houston Rockets", "Indiana Pacers", "LA Clippers",
    "Los Angeles Clippers", "Los Angeles Lakers", "Memphis Grizzlies", "Miami Heat",
    "Milwaukee Bucks", "Minnesota Timberwolves", "New Orleans Pelicans", "New York Knicks",
    "Oklahoma City Thunder", "Orlando Magic", "Philadelphia 76ers", "Phoenix Suns",
    "Portland Trail Blazers", "Sacramento Kings", "San Antonio Spurs", "Toronto Raptors",
    "Utah Jazz", "Washington Wizards",
)

fun teamNickname(name: String): String {
    val bare = Normalizer.normalize(name.trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    return bare.substringAfterLast(' ').lowercase(Locale.ROOT)
}

const val MIN_PRIME_BRAZIL_GAMES = 50

object PrimeBrazilParser {
    private val dateLine = Regex("""^(\d{2})/(\d{2})/(\d{2})\b""")
    private val gameLine = Regex("""^(.+?)\s*[xX×]\s+(.+?)\s*[–—\-]\s*(\d{1,2})h(\d{2})?\s*\(Prime Video\)""")
    private val namelessLine = Regex("""^(.+?)\s*[–—\-]\s*(\d{1,2})h(\d{2})?\s*\(Prime Video\)""")

    fun parse(html: String): List<PrimeBrazilGame> {
        val out = mutableListOf<PrimeBrazilGame>()
        var currentDay: String? = null
        for (rawLine in extractText(html).split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val dateMatch = dateLine.find(line)
            if (dateMatch != null) {
                currentDay = "20${dateMatch.groupValues[3]}${dateMatch.groupValues[2]}${dateMatch.groupValues[1]}"
                continue
            }
            val day = currentDay ?: continue
            if (!line.contains("(Prime Video)")) continue
            val parsed = parseGame(line) ?: parseNameless(line) ?: continue
            val (away, home, hour, minute) = parsed
            val awayNick = teamNickname(away)
            val homeNick = teamNickname(home)
            if (awayNick.isEmpty() || homeNick.isEmpty()) continue
            out += PrimeBrazilGame(
                dayKey = day,
                startBr = startOf(day, hour, minute),
                awayName = away,
                homeName = home,
                awayNick = awayNick,
                homeNick = homeNick,
            )
        }
        return out.sortedWith(compareBy<PrimeBrazilGame> { it.dayKey }.thenBy { it.startBr })
    }

    /** The list shipped in res/raw as a last resort when both the site and the cache are unavailable. */
    fun parseBundled(raw: String): List<PrimeBrazilGame>? {
        val root = runCatching { Json { ignoreUnknownKeys = true; isLenient = true }.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: return null
        val games = root["games"] as? JsonArray ?: return null
        val parsed = games.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val day = item["dayKey"]?.jsonPrimitive?.contentOrNull?.trim() ?: return@mapNotNull null
            val start = item["start"]?.jsonPrimitive?.contentOrNull?.let { runCatching { Instant.parse(it) }.getOrNull() }
                ?: return@mapNotNull null
            val away = item["away"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val home = item["home"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val awayNick = item["awayNick"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val homeNick = item["homeNick"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (!Regex("\\d{8}").matches(day) || away.isBlank() || home.isBlank() || awayNick.isBlank() || homeNick.isBlank()) {
                return@mapNotNull null
            }
            PrimeBrazilGame(day, start, away, home, awayNick, homeNick)
        }
        if (parsed.size < MIN_PRIME_BRAZIL_GAMES) return null
        return parsed.sortedWith(compareBy<PrimeBrazilGame> { it.dayKey }.thenBy { it.startBr })
    }

    private fun parseGame(line: String): ParsedGame? {
        val match = gameLine.matchEntire(line) ?: return null
        val v = match.groupValues
        return ParsedGame(v[1].trim(), v[2].trim(), v[3].toInt(), v[4].ifBlank { "0" }.toInt())
    }

    /** The article has at least one typo without the "x" (e.g. "Philadelphia 76ers Boston Celtics"). */
    private fun parseNameless(line: String): ParsedGame? {
        val match = namelessLine.matchEntire(line) ?: return null
        val prefix = match.groupValues[1].trim()
        for (away in TEAM_FULL_NAMES) {
            if (!prefix.startsWith("$away ")) continue
            val rest = prefix.removePrefix("$away ").trim()
            if (rest in TEAM_FULL_NAMES) {
                return ParsedGame(away, rest, match.groupValues[2].toInt(), match.groupValues[3].ifBlank { "0" }.toInt())
            }
        }
        return null
    }

    /** `day` is the Eastern (NBA) day; a clock time before noon belongs to the next Brasília date. */
    private fun startOf(day: String, hour: Int, minute: Int): Instant {
        val easternDay = LocalDate.parse(day, DateTimeFormatter.BASIC_ISO_DATE)
        val brDay = if (hour < 12) easternDay.plusDays(1) else easternDay
        return brDay.atTime(hour, minute).atZone(primeBrazilZone).toInstant()
    }

    private data class ParsedGame(val away: String, val home: String, val hour: Int, val minute: Int)

    private fun extractText(html: String): String {
        val article = Regex("(?is)<article.*?</article>").find(html)?.value ?: html
        var text = article
            .replace(Regex("(?is)<script.*?</script>|<style.*?</style>"), "")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|h[1-6])>"), "\n")
            .replace(Regex("<[^>]+>"), "")
        text = decodeEntities(text).replace('\u00A0', ' ')
        return text
    }

    private fun decodeEntities(text: String): String {
        var out = Regex("&#x([0-9a-fA-F]+);").replace(text) { String(Character.toChars(it.groupValues[1].toInt(16))) }
        out = Regex("&#(\\d+);").replace(out) { String(Character.toChars(it.groupValues[1].toInt())) }
        return out
            .replace("&amp;", "&").replace("&nbsp;", " ").replace("&quot;", "\"")
            .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
    }
}

fun Game.isPrimeBrazil(primeGames: List<PrimeBrazilGame>): Boolean {
    if (primeGames.isEmpty()) return false
    val awayNick = away?.team?.name?.let(::teamNickname) ?: return false
    val homeNick = home?.team?.name?.let(::teamNickname) ?: return false
    val day = nbaDayKey(start)
    return primeGames.any { it.dayKey == day && setOf(it.awayNick, it.homeNick) == setOf(awayNick, homeNick) }
}

/** On Prime Video for a Brazilian viewer: ESPN's national tag OR the Brazilian Prime package. */
fun Game.isPrime(primeGames: List<PrimeBrazilGame>): Boolean = isPrimeVideo() || isPrimeBrazil(primeGames)

/** First Brazilian Prime game strictly after the given NBA day (YYYYMMDD), for the "next on Prime" hint. */
fun nextPrimeBrazilGame(primeGames: List<PrimeBrazilGame>, afterDayKey: String): PrimeBrazilGame? =
    primeGames.filter { it.dayKey > afterDayKey }.minWithOrNull(compareBy<PrimeBrazilGame> { it.dayKey }.thenBy { it.startBr })
