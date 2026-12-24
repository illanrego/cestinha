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
}

private class FakeSource(private val parser: EspnParser) : NbaSource {
    var failure: Throwable? = null
    var raw: String = "{\"events\":[]}"
    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> {
        failure?.let { throw it }
        return Fetched(Scoreboard(emptyList()), Origin.NETWORK, 1234L, raw)
    }
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
    override suspend fun teams(): Fetched<List<Team>> = error("unused")
    override suspend fun roster(abbreviation: String): Fetched<Roster> = error("unused")
    override suspend fun schedule(abbreviation: String): Fetched<TeamSchedule> = error("unused")
    override fun parseScoreboard(raw: String) = parser.scoreboard(raw)
    override fun parseGameDetail(raw: String) = parser.detail(raw)
    override fun parseTeams(raw: String) = parser.teams(raw)
    override fun parseRoster(raw: String) = parser.roster(raw)
    override fun parseSchedule(raw: String, abbreviation: String) = parser.schedule(raw, abbreviation)
}
