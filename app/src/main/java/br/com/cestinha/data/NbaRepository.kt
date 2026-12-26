package br.com.cestinha.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

interface NbaRepositoryContract {
    suspend fun scoreboard(dayKey: String): Fetched<Scoreboard>
    suspend fun gameDetail(eventId: String): Fetched<GameDetail>
    suspend fun teams(): Fetched<List<Team>>
    suspend fun roster(abbreviation: String): Fetched<Roster>
    suspend fun schedule(abbreviation: String): Fetched<TeamSchedule>
    suspend fun standings(): Fetched<Standings>
    suspend fun divisions(): Fetched<List<DivisionStandings>>
    suspend fun season(year: Int): Fetched<SeasonInfo>
    suspend fun news(): Fetched<List<NewsArticle>>
    suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>>
}

class NbaRepository(
    private val source: NbaSource,
    private val cacheDir: File,
    private val bundledPrimeBrazil: String? = null,
) : NbaRepositoryContract {
    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> = cached(
        key = "/scoreboard?dates=$dayKey",
        network = { source.scoreboard(dayKey) },
        parse = source::parseScoreboard,
    )

    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = cached(
        key = "/summary?event=$eventId",
        network = { source.gameDetail(eventId) },
        parse = source::parseGameDetail,
    )

    override suspend fun teams(): Fetched<List<Team>> = cached(
        key = "/teams",
        network = source::teams,
        parse = source::parseTeams,
    )

    override suspend fun roster(abbreviation: String): Fetched<Roster> = cached(
        key = "/teams/${abbreviation.lowercase()}/roster",
        network = { source.roster(abbreviation) },
        parse = source::parseRoster,
    )

    override suspend fun schedule(abbreviation: String): Fetched<TeamSchedule> = cached(
            key = "/teams/${abbreviation.lowercase()}/schedule",
            network = { source.schedule(abbreviation) },
            parse = { source.parseSchedule(it, abbreviation) },
        )

    override suspend fun standings(): Fetched<Standings> = cached(
        key = "/standings",
        network = source::standings,
        parse = source::parseStandings,
    )

    override suspend fun divisions(): Fetched<List<DivisionStandings>> = cached(
        key = "/standings-divisions",
        network = source::divisions,
        parse = source::parseDivisions,
    )

    override suspend fun season(year: Int): Fetched<SeasonInfo> = cached(
        key = "/season-$year",
        network = { source.season(year) },
        parse = source::parseSeason,
    )

    override suspend fun news(): Fetched<List<NewsArticle>> = cached(
        key = "/news",
        network = source::news,
        parse = source::parseNews,
    )

    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> = try {
        cached(
            key = "/prime-br",
            network = source::primeBrazilGames,
            parse = source::parsePrimeBrazil,
        )
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        // Network failed and there is no cached response: use the calendar shipped in res/raw.
        val bundled = bundledPrimeBrazil?.let { PrimeBrazilParser.parseBundled(it) } ?: throw error
        Fetched(bundled, Origin.CACHE, 0L, fallbackReason = FallbackReason.CONNECTION)
    }

    private suspend fun <T> cached(
        key: String,
        network: suspend () -> Fetched<T>,
        parse: (String) -> T,
    ): Fetched<T> = withContext(Dispatchers.IO) {
        try {
            val result = network()
            val raw = result.rawBody ?: error("Network response did not include its raw body")
            write(key, raw, result.fetchedAtEpochMs)
            result.copy(origin = Origin.NETWORK, rawBody = null)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            val entry = read(key) ?: throw error
            val reason = if (error is IOException && error !is HttpStatusException && error !is InvalidResponseException) {
                FallbackReason.CONNECTION
            } else {
                FallbackReason.RESPONSE
            }
            Fetched(parse(entry.raw), Origin.CACHE, entry.timestamp, null, reason)
        }
    }

    private data class CacheEntry(val raw: String, val timestamp: Long)

    private fun write(key: String, raw: String, timestamp: Long) {
        cacheDir.mkdirs()
        val name = key.sha256()
        val body = File(cacheDir, "$name.json")
        val time = File(cacheDir, "$name.time")
        val bodyTemp = File(cacheDir, "$name.json.tmp")
        val timeTemp = File(cacheDir, "$name.time.tmp")
        bodyTemp.writeText(raw)
        timeTemp.writeText(timestamp.toString())
        Files.move(bodyTemp.toPath(), body.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        Files.move(timeTemp.toPath(), time.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun read(key: String): CacheEntry? {
        val name = key.sha256()
        val body = File(cacheDir, "$name.json")
        val time = File(cacheDir, "$name.time")
        if (!body.isFile || !time.isFile) return null
        val timestamp = time.readText().trim().toLongOrNull() ?: return null
        return CacheEntry(body.readText(), timestamp)
    }
}

private fun String.sha256(): String = MessageDigest.getInstance("SHA-256")
    .digest(toByteArray())
    .joinToString("") { "%02x".format(it) }
