package br.com.cestinha.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.ZoneId

/** One "Marcado pra assistir" entry: the game snapshot plus the instant its reminder fires. */
data class WatchGame(
    val eventId: String,
    val startEpochMs: Long,
    val awayName: String,
    val homeName: String,
    val awayAbbr: String,
    val homeAbbr: String,
    val reminderAtEpochMs: Long,
)

fun reminderForLead(startEpochMs: Long, leadMinutes: Int): Long =
    startEpochMs - leadMinutes.coerceAtLeast(0) * 60_000L

/** A wall-clock reminder on the game's local day; never after tip-off (clamped to one minute before). */
fun reminderAtClock(startEpochMs: Long, hour: Int, minute: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
    val start = Instant.ofEpochMilli(startEpochMs)
    var at = start.atZone(zone).toLocalDate()
        .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        .atZone(zone)
        .toInstant()
    if (!at.isBefore(start)) at = start.minusSeconds(60)
    return at.toEpochMilli()
}

data class WatchAlert(val key: String, val game: WatchGame)

fun watchKey(game: WatchGame): String = "watch:${game.eventId}:${game.reminderAtEpochMs}"

/** Due when the reminder time has passed, the game has not started and this reminder was not sent. */
fun buildWatchAlerts(watchlist: List<WatchGame>, notified: Set<String>, nowMs: Long): List<WatchAlert> =
    watchlist
        .filter { nowMs >= it.reminderAtEpochMs && nowMs < it.startEpochMs && watchKey(it) !in notified }
        .sortedBy { it.startEpochMs }
        .map { WatchAlert(watchKey(it), it) }

private val watchJson = Json { ignoreUnknownKeys = true; isLenient = true }

fun encodeWatchlist(games: List<WatchGame>): String = buildJsonArray {
    games.forEach { game ->
        add(
            buildJsonObject {
                put("id", game.eventId)
                put("start", game.startEpochMs)
                put("away", game.awayName)
                put("home", game.homeName)
                put("awayAbbr", game.awayAbbr)
                put("homeAbbr", game.homeAbbr)
                put("reminder", game.reminderAtEpochMs)
            }
        )
    }
}.toString()

fun decodeWatchlist(raw: String?): List<WatchGame> {
    if (raw.isNullOrBlank()) return emptyList()
    val array = runCatching { watchJson.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return emptyList()
    return array.mapNotNull { element ->
        val item = element as? JsonObject ?: return@mapNotNull null
        val id = item["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val start = item["start"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return@mapNotNull null
        val reminder = item["reminder"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return@mapNotNull null
        WatchGame(
            eventId = id,
            startEpochMs = start,
            awayName = item["away"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            homeName = item["home"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            awayAbbr = item["awayAbbr"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            homeAbbr = item["homeAbbr"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            reminderAtEpochMs = reminder,
        )
    }.distinctBy { it.eventId }.sortedBy { it.startEpochMs }
}

class WatchlistStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _games = MutableStateFlow(decodeWatchlist(prefs.getString(KEY_GAMES, null)))
    val games: StateFlow<List<WatchGame>> = _games.asStateFlow()

    /** Returns true when the game ends up marked. */
    fun toggle(game: Game, leadMinutes: Int): Boolean {
        val current = _games.value
        val existing = current.firstOrNull { it.eventId == game.id }
        val next = if (existing != null) {
            current.filterNot { it.eventId == game.id }
        } else {
            val startMs = game.start.toEpochMilli()
            current + WatchGame(
                eventId = game.id,
                startEpochMs = startMs,
                awayName = game.away?.team?.displayName.orEmpty(),
                homeName = game.home?.team?.displayName.orEmpty(),
                awayAbbr = game.away?.team?.abbreviation.orEmpty(),
                homeAbbr = game.home?.team?.abbreviation.orEmpty(),
                reminderAtEpochMs = reminderForLead(startMs, leadMinutes),
            )
        }.sortedBy { it.startEpochMs }
        write(next)
        return existing == null
    }

    fun setReminder(eventId: String, reminderAtEpochMs: Long) {
        write(_games.value.map { if (it.eventId == eventId) it.copy(reminderAtEpochMs = reminderAtEpochMs) else it })
    }

    private fun write(next: List<WatchGame>) {
        _games.value = next
        prefs.edit().putString(KEY_GAMES, encodeWatchlist(next)).apply()
    }

    companion object {
        const val PREFS = "cestinha_watchlist"
        const val KEY_GAMES = "games"
        const val KEY_NOTIFIED = "notified_watch"

        fun read(context: Context): List<WatchGame> = decodeWatchlist(
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_GAMES, null)
        )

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
