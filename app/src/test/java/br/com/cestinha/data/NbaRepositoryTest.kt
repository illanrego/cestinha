package br.com.cestinha.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class NbaRepositoryTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val parser = EspnParser()

    @Test fun `network success writes raw body and returns network origin`() = runBlocking {
        val source = FakeSource(parser)
        val repository = NbaRepository(source, temporaryFolder.newFolder("cache"))
        val result = repository.scoreboard("20261223")
        assertEquals(Origin.NETWORK, result.origin)
        assertEquals(1234L, result.fetchedAtEpochMs)
        assertEquals(2, temporaryFolder.root.resolve("cache").listFiles()?.size)
    }

    @Test fun `network failure falls back to cache with original timestamp`() = runBlocking {
        val source = FakeSource(parser)
        val repository = NbaRepository(source, temporaryFolder.newFolder("cache"))
        repository.scoreboard("20261223")
        source.failure = IOException("offline")
        val cached = repository.scoreboard("20261223")
        assertEquals(Origin.CACHE, cached.origin)
        assertEquals(1234L, cached.fetchedAtEpochMs)
    }

    @Test fun `cache miss preserves network failure`() = runBlocking {
        val source = FakeSource(parser).also { it.failure = HttpStatusException(500) }
        val repository = NbaRepository(source, temporaryFolder.newFolder("cache"))
        val error = runCatching { repository.scoreboard("missing") }.exceptionOrNull()
        assertTrue(error is IOException)
        assertTrue(error?.message?.contains("500") == true)
    }

    @Test fun `HTTP fallback is marked as response failure rather than disconnection`() = runBlocking {
        val source = FakeSource(parser)
        val repository = NbaRepository(source, temporaryFolder.newFolder("cache"))
        repository.scoreboard("20261223")
        source.failure = HttpStatusException(500)
        val cached = repository.scoreboard("20261223")
        assertEquals(Origin.CACHE, cached.origin)
        assertEquals(FallbackReason.RESPONSE, cached.fallbackReason)
    }

    @Test fun `malformed cached body is an error not an empty day`() = runBlocking {
        val source = FakeSource(parser).also { it.raw = "{broken" }
        val repository = NbaRepository(source, temporaryFolder.newFolder("cache"))
        repository.scoreboard("20261223")
        source.failure = IOException("offline")
        assertTrue(runCatching { repository.scoreboard("20261223") }.isFailure)
    }

    @Test fun `parse failure with no cache is an error`() = runBlocking {
        val source = FakeSource(parser).also { it.failure = IllegalArgumentException("bad payload") }
        val repository = NbaRepository(source, temporaryFolder.newFolder("cache"))
        assertTrue(runCatching { repository.scoreboard("20261223") }.isFailure)
    }

    @Test fun `standings network response is parsed and cached`() = runBlocking {
        val source = FakeSource(parser).also { it.standingsRaw = fixture("standings.json") }
        val cache = temporaryFolder.newFolder("standings-cache")
        val result = NbaRepository(source, cache).standings()
        assertEquals(Origin.NETWORK, result.origin)
        assertEquals(30, result.data.conferences.sumOf { it.entries.size })
        assertEquals(2, cache.listFiles()?.size)
    }

    @Test fun `cold standings load uses cache on connection failure`() = runBlocking {
        val cache = temporaryFolder.newFolder("cold-standings")
        val warmSource = FakeSource(parser).also { it.standingsRaw = fixture("standings.json") }
        NbaRepository(warmSource, cache).standings()
        val coldSource = FakeSource(parser).also {
            it.standingsRaw = fixture("standings.json")
            it.failure = IOException("offline")
        }
        val cached = NbaRepository(coldSource, cache).standings()
        assertEquals(Origin.CACHE, cached.origin)
        assertEquals(FallbackReason.CONNECTION, cached.fallbackReason)
        assertEquals(1234L, cached.fetchedAtEpochMs)
        assertEquals(2, cached.data.conferences.size)
    }

    @Test fun `standings HTTP error falls back as response failure`() = runBlocking {
        val source = FakeSource(parser).also { it.standingsRaw = fixture("standings.json") }
        val repository = NbaRepository(source, temporaryFolder.newFolder("http-standings"))
        repository.standings()
        source.failure = HttpStatusException(503)
        val cached = repository.standings()
        assertEquals(Origin.CACHE, cached.origin)
        assertEquals(FallbackReason.RESPONSE, cached.fallbackReason)
        assertEquals(30, cached.data.conferences.sumOf { it.entries.size })
    }

    @Test fun `news is parsed, cached and falls back with original timestamp`() = runBlocking {
        val source = FakeSource(parser).also { it.newsRaw = fixture("news.json") }
        val repository = NbaRepository(source, temporaryFolder.newFolder("news-cache"))
        val fresh = repository.news()
        assertEquals(Origin.NETWORK, fresh.origin)
        assertEquals(6, fresh.data.size)
        source.failure = IOException("offline")
        val cached = repository.news()
        assertEquals(Origin.CACHE, cached.origin)
        assertEquals(1234L, cached.fetchedAtEpochMs)
        assertEquals(6, cached.data.size)
    }

    @Test fun `prime brazil calendar is parsed from html, cached and falls back`() = runBlocking {
        val source = FakeSource(parser).also { it.primeRaw = fixture("prime_br_hoops.html") }
        val cache = temporaryFolder.newFolder("prime-cache")
        val repository = NbaRepository(source, cache)
        val fresh = repository.primeBrazilGames()
        assertEquals(Origin.NETWORK, fresh.origin)
        assertTrue(fresh.data.size > 120)
        assertEquals(2, cache.listFiles()?.size)
        source.failure = IOException("offline")
        val cached = repository.primeBrazilGames()
        assertEquals(Origin.CACHE, cached.origin)
        assertEquals(1234L, cached.fetchedAtEpochMs)
        assertEquals(fresh.data.size, cached.data.size)
    }

    @Test fun `prime brazil uses the bundled calendar when network and cache both fail`() = runBlocking {
        val direct = java.io.File("src/main/res/raw/prime_br_fallback.json")
        val file = if (direct.isFile) direct else java.io.File("app/src/main/res/raw/prime_br_fallback.json")
        val bundledRaw = file.readText()
        val source = FakeSource(parser).also { it.failure = IOException("offline") }
        val repository = NbaRepository(source, temporaryFolder.newFolder("prime-bundled"), bundledRaw)
        val result = repository.primeBrazilGames()
        assertEquals(Origin.CACHE, result.origin)
        assertEquals(135, result.data.size)
        // Without the bundled copy the same failure surfaces as an error.
        val bare = NbaRepository(source, temporaryFolder.newFolder("prime-bare"))
        assertTrue(runCatching { bare.primeBrazilGames() }.isFailure)
    }

    private fun fixture(name: String): String = checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()
}

private class FakeSource(private val parser: EspnParser) : NbaSource {
    var failure: Throwable? = null
    var raw: String = "{\"events\":[]}"
    var standingsRaw: String = "{\"children\":[]}"
    var newsRaw: String = "{\"articles\":[]}"
    var primeRaw: String = ""
    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> {
        failure?.let { throw it }
        return Fetched(Scoreboard(emptyList()), Origin.NETWORK, 1234L, raw)
    }
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
    override suspend fun teams(): Fetched<List<Team>> = error("unused")
    override suspend fun roster(abbreviation: String): Fetched<Roster> = error("unused")
    override suspend fun schedule(abbreviation: String): Fetched<TeamSchedule> = error("unused")
    override suspend fun standings(): Fetched<Standings> {
        failure?.let { throw it }
        return Fetched(parser.standings(standingsRaw), Origin.NETWORK, 1234L, standingsRaw)
    }
    override suspend fun divisions(): Fetched<List<DivisionStandings>> = error("unused")
    override suspend fun season(year: Int): Fetched<SeasonInfo> = error("unused")
    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> {
        failure?.let { throw it }
        return Fetched(PrimeBrazilParser.parse(primeRaw), Origin.NETWORK, 1234L, primeRaw)
    }
    override suspend fun news(): Fetched<List<NewsArticle>> {
        failure?.let { throw it }
        return Fetched(parser.news(newsRaw), Origin.NETWORK, 1234L, newsRaw)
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
}
