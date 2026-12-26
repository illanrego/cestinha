package br.com.cestinha.ui.standings

import br.com.cestinha.data.NewsArticle
import br.com.cestinha.data.PrimeBrazilGame

import br.com.cestinha.data.FallbackReason
import br.com.cestinha.data.Fetched
import br.com.cestinha.data.GameDetail
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.Roster
import br.com.cestinha.data.Scoreboard
import br.com.cestinha.data.Standings
import br.com.cestinha.data.Team
import br.com.cestinha.data.TeamSchedule
import br.com.cestinha.data.DivisionStandings
import br.com.cestinha.data.SeasonInfo
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class StandingsViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun `table conference switch keeps loaded content`() = runTest(dispatcher) {
        val repository = StandingsRepository()
        val model = TabelaViewModel(repository, dispatcher)
        advanceUntilIdle()
        val loaded = (model.state.value as UiState.Content).data
        model.selectConference(ConferenceSelection.WEST)
        assertEquals(ConferenceSelection.WEST, model.conference.value)
        assertEquals(loaded, (model.state.value as UiState.Content).data)
    }

    @Test fun `table refresh response fallback keeps content and reports refresh failure`() = runTest(dispatcher) {
        val repository = StandingsRepository()
        val model = TabelaViewModel(repository, dispatcher)
        advanceUntilIdle()
        val loaded = (model.state.value as UiState.Content).data
        repository.next = Fetched(sampleStandings("cached"), Origin.CACHE, 2L, fallbackReason = FallbackReason.RESPONSE)
        model.refresh()
        advanceUntilIdle()
        val state = model.state.value as UiState.Content
        assertEquals(loaded, state.data)
        assertTrue(state.refreshFailed)
        assertFalse(state.stale)
    }

    @Test fun `bracket cold response fallback keeps content without disconnected notice`() = runTest(dispatcher) {
        val repository = StandingsRepository().also {
            it.next = Fetched(sampleStandings("cached"), Origin.CACHE, 5L, fallbackReason = FallbackReason.RESPONSE)
        }
        val model = BracketViewModel(repository, dispatcher)
        advanceUntilIdle()
        val state = model.state.value as UiState.Content
        assertTrue(state.refreshFailed)
        assertFalse(state.stale)
        assertEquals(5L, state.data.fetchedAtEpochMs)
    }

    @Test fun `table refresh calls never overlap and can be cancelled`() = runTest(dispatcher) {
        val repository = StandingsRepository().also { it.delayMs = 1_000 }
        val model = TabelaViewModel(repository, dispatcher)
        runCurrent()
        model.refresh()
        model.refresh()
        runCurrent()
        assertEquals(1, repository.maxConcurrent)
        model.cancelRequests()
        advanceUntilIdle()
        assertEquals(1, repository.cancelled)
    }

    @Test fun `bracket refresh calls never overlap and can be cancelled`() = runTest(dispatcher) {
        val repository = StandingsRepository().also { it.suspendUntilCancelled = true }
        val model = BracketViewModel(repository, dispatcher)
        runCurrent()
        model.refresh()
        model.refresh()
        runCurrent()
        assertEquals(1, repository.maxConcurrent)
        model.cancelRequests()
        advanceUntilIdle()
        assertEquals(1, repository.cancelled)
    }

    @Test fun `bracket foreground refreshes an old snapshot without polling`() = runTest(dispatcher) {
        val repository = StandingsRepository().also {
            it.next = Fetched(sampleStandings("old"), Origin.NETWORK, 1L)
        }
        val model = BracketViewModel(repository, dispatcher, nowEpochMs = { 20L }, foregroundMaxAgeMs = 10L)
        advanceUntilIdle()
        model.onForeground()
        advanceUntilIdle()
        assertEquals(2, repository.calls)
    }

    @Test fun `table publishes standings while season remains independently pending`() = runTest(dispatcher) {
        val repository = StandingsRepository().also {
            it.next = Fetched(Standings("2026-27", emptyList(), seasonYear = 2027), Origin.NETWORK, 1L)
            it.suspendSeason = true
        }
        val model = TabelaViewModel(repository, dispatcher)
        runCurrent()
        val state = model.state.value as UiState.Content
        assertEquals("2026-27", state.data.standings.season)
        assertEquals(null, state.data.season)
        model.cancelRequests()
        advanceUntilIdle()
        assertEquals(1, repository.seasonCalls)
    }

    @Test fun `season failure hides only the season card`() = runTest(dispatcher) {
        val repository = StandingsRepository().also {
            it.next = Fetched(Standings("2026-27", emptyList(), seasonYear = 2027), Origin.NETWORK, 1L)
            it.seasonFailure = IllegalStateException("season")
        }
        val model = TabelaViewModel(repository, dispatcher)
        advanceUntilIdle()
        val state = model.state.value as UiState.Content
        assertEquals("2026-27", state.data.standings.season)
        assertEquals(null, state.data.season)
        assertTrue(state.data.seasonRefreshFailed)
    }

    private fun sampleStandings(season: String) = Standings(season, emptyList())
}

private class StandingsRepository : NbaRepositoryContract {
    var next = Fetched(Standings("network", emptyList()), Origin.NETWORK, 1L)
    var delayMs = 0L
    var suspendUntilCancelled = false
    var concurrent = 0
    var maxConcurrent = 0
    var cancelled = 0
    var calls = 0
    var suspendSeason = false
    var seasonFailure: Throwable? = null
    var seasonCalls = 0

    override suspend fun standings(): Fetched<Standings> {
        calls++
        concurrent++
        maxConcurrent = maxOf(maxConcurrent, concurrent)
        try {
            if (suspendUntilCancelled) awaitCancellation()
            if (delayMs > 0) delay(delayMs)
            return next
        } finally {
            if (concurrent > 0) concurrent--
            if (suspendUntilCancelled || delayMs > 0 && concurrent == 0) cancelled++
        }
    }

    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> = error("unused")
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
    override suspend fun teams(): Fetched<List<Team>> = error("unused")
    override suspend fun roster(abbreviation: String): Fetched<Roster> = error("unused")
    override suspend fun schedule(abbreviation: String): Fetched<TeamSchedule> = error("unused")
    override suspend fun divisions(): Fetched<List<DivisionStandings>> = error("unused")
    override suspend fun news(): Fetched<List<NewsArticle>> = error("unused")
    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> = error("unused")
    override suspend fun season(year: Int): Fetched<SeasonInfo> {
        seasonCalls++
        if (suspendSeason) awaitCancellation()
        seasonFailure?.let { throw it }
        return Fetched(SeasonInfo(Instant.EPOCH, Instant.EPOCH, Instant.EPOCH, Instant.EPOCH, Instant.EPOCH, Instant.EPOCH), Origin.NETWORK, 1L)
    }
}
