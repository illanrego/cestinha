package br.com.cestinha.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class C3RepositoryTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val parser = EspnParser()
    private val envelope by lazy { parser.seasonEnvelope(fixture("season_type2.json"), fixture("season_type5.json"), fixture("season_type3.json")) }

    @Test fun `season cache is year isolated and preserves a good envelope after failure`() = runBlocking {
        val source = SeasonSource(parser, envelope)
        val cache = temporaryFolder.newFolder("season-cache")
        val repository = NbaRepository(source, cache)
        assertEquals(Origin.NETWORK, repository.season(2027).origin)
        source.failure = IOException("partial request failed")
        val cached = repository.season(2027)
        assertEquals(Origin.CACHE, cached.origin)
        assertEquals(1234L, cached.fetchedAtEpochMs)
        assertEquals("2027-04-17T07:00:00Z", cached.data.playoffsStart.toString())
        assertTrue(runCatching { repository.season(2028) }.isFailure)
    }

    @Test fun `cold season fallback and malformed envelope fail`() = runBlocking {
        val source = SeasonSource(parser, envelope).also { it.failure = IOException("offline") }
        val repository = NbaRepository(source, temporaryFolder.newFolder("cold-season"))
        assertTrue(runCatching { repository.season(2027) }.exceptionOrNull() is IOException)
        assertTrue(runCatching { parser.season("{\"regular\":{},\"playIn\":{}}") }.isFailure)
    }

    @Test fun `season cancellation never falls back to a warm cache`() = runBlocking {
        val source = SeasonSource(parser, envelope)
        val repository = NbaRepository(source, temporaryFolder.newFolder("cancel-season"))
        repository.season(2027)
        source.failure = CancellationException("cancel")
        assertTrue(runCatching { repository.season(2027) }.exceptionOrNull() is CancellationException)
    }

    private fun fixture(name: String) = checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()
}

private class SeasonSource(private val parser: EspnParser, private val raw: String) : NbaSource {
    var failure: Throwable? = null
    override suspend fun news(): Fetched<List<NewsArticle>> = error("unused")
    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> = error("unused")
    override suspend fun season(year: Int): Fetched<SeasonInfo> {
        failure?.let { throw it }
        return Fetched(parser.season(raw), Origin.NETWORK, 1234L, raw)
    }
    override fun parseSeason(raw: String) = parser.season(raw)
    override fun parseNews(raw: String) = parser.news(raw)
    override fun parsePrimeBrazil(raw: String) = PrimeBrazilParser.parse(raw)
    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> = error("unused")
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
    override suspend fun teams(): Fetched<List<Team>> = error("unused")
    override suspend fun roster(abbreviation: String): Fetched<Roster> = error("unused")
    override suspend fun schedule(abbreviation: String): Fetched<TeamSchedule> = error("unused")
    override suspend fun standings(): Fetched<Standings> = error("unused")
    override suspend fun divisions(): Fetched<List<DivisionStandings>> = error("unused")
    override fun parseScoreboard(raw: String) = parser.scoreboard(raw)
    override fun parseGameDetail(raw: String) = parser.detail(raw)
    override fun parseTeams(raw: String) = parser.teams(raw)
    override fun parseRoster(raw: String) = parser.roster(raw)
    override fun parseSchedule(raw: String, abbreviation: String) = parser.schedule(raw, abbreviation)
    override fun parseStandings(raw: String) = parser.standings(raw)
    override fun parseDivisions(raw: String) = parser.divisions(raw)
}
