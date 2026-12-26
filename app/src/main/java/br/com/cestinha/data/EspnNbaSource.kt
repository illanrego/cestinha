package br.com.cestinha.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpStatusException(val statusCode: Int) : IOException("HTTP $statusCode")
class InvalidResponseException(message: String) : IOException(message)

class EspnNbaSource(
    private val client: OkHttpClient,
    private val parser: EspnParser = EspnParser(),
    private val nowEpochMs: () -> Long = System::currentTimeMillis,
) : NbaSource {
    private val base = "https://site.api.espn.com/apis/site/v2/sports/basketball/nba".toHttpUrl()

    override suspend fun scoreboard(dayKey: String) = fetch("scoreboard", mapOf("dates" to dayKey), parser::scoreboard)
    override suspend fun gameDetail(eventId: String) = fetch("summary", mapOf("event" to eventId), parser::detail)
    override suspend fun teams() = fetch("teams", emptyMap(), parser::teams)
    override suspend fun roster(abbreviation: String) = fetch("teams/${abbreviation.lowercase()}/roster", emptyMap(), parser::roster)
    override suspend fun schedule(abbreviation: String) = fetch("teams/${abbreviation.lowercase()}/schedule", emptyMap()) { parser.schedule(it, abbreviation) }
    override suspend fun standings() = fetchUrl(STANDINGS_URL.toHttpUrl(), parser::standings)
    override suspend fun divisions() = fetchUrl(
        STANDINGS_URL.toHttpUrl().newBuilder().addQueryParameter("level", "3").build(),
        parser::divisions,
    )
    override suspend fun season(year: Int): Fetched<SeasonInfo> {
        val root = "https://sports.core.api.espn.com/v2/sports/basketball/leagues/nba/seasons/$year/types"
        val regular = requestBody("$root/2".toHttpUrl())
        val playIn = requestBody("$root/5".toHttpUrl())
        val playoffs = requestBody("$root/3".toHttpUrl())
        val envelope = parser.seasonEnvelope(regular, playIn, playoffs)
        return Fetched(parser.season(envelope), Origin.NETWORK, nowEpochMs(), envelope)
    }

    override suspend fun news() = fetch("news", emptyMap(), parser::news)

    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> {
        val body = requestBody(PRIME_BRAZIL_SOURCE_URL.toHttpUrl(), BROWSER_USER_AGENT)
        val games = PrimeBrazilParser.parse(body)
        // A redesigned page or partial response must not wipe the Prime flags: fail and let the
        // repository fall back to the cached or bundled calendar.
        if (games.size < MIN_PRIME_BRAZIL_GAMES) error("Unexpected Prime Video Brazil calendar shape")
        return Fetched(games, Origin.NETWORK, nowEpochMs(), body)
    }

    override fun parseScoreboard(raw: String) = parser.scoreboard(raw)
    override fun parseGameDetail(raw: String) = parser.detail(raw)
    override fun parseTeams(raw: String) = parser.teams(raw)
    override fun parseRoster(raw: String) = parser.roster(raw)
    override fun parseSchedule(raw: String, abbreviation: String) = parser.schedule(raw, abbreviation)
    override fun parseStandings(raw: String) = parser.standings(raw)
    override fun parseDivisions(raw: String) = parser.divisions(raw)
    override fun parseSeason(raw: String) = parser.season(raw)
    override fun parseNews(raw: String) = parser.news(raw)
    override fun parsePrimeBrazil(raw: String) = PrimeBrazilParser.parse(raw)

    private suspend fun <T> fetch(path: String, query: Map<String, String>, parse: (String) -> T): Fetched<T> {
        val url = base.newBuilder().addPathSegments(path).apply {
            query.forEach { (name, value) -> addQueryParameter(name, value) }
        }.build()
        return fetchUrl(url, parse)
    }

    private suspend fun <T> fetchUrl(url: okhttp3.HttpUrl, parse: (String) -> T): Fetched<T> {
        val body = requestBody(url)
        return Fetched(parse(body), Origin.NETWORK, nowEpochMs(), body)
    }

    private suspend fun requestBody(url: okhttp3.HttpUrl, userAgent: String = "Cestinha/0.1 Android"): String {
        val request = Request.Builder().url(url).header("User-Agent", userAgent).build()
        return client.newCall(request).awaitBody()
    }
}

const val STANDINGS_URL = "https://site.web.api.espn.com/apis/v2/sports/basketball/nba/standings"
private const val BROWSER_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private suspend fun Call.awaitBody(): String = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            response.use {
                if (!response.isSuccessful) {
                    if (continuation.isActive) continuation.resumeWithException(HttpStatusException(response.code))
                    return
                }
                val body = response.body?.string()
                if (body == null) {
                    if (continuation.isActive) continuation.resumeWithException(InvalidResponseException("Empty response"))
                } else if (continuation.isActive) {
                    continuation.resume(body)
                }
            }
        }
    })
}
