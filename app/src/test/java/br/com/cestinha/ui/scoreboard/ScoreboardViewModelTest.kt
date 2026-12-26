package br.com.cestinha.ui.scoreboard

import br.com.cestinha.data.NewsArticle
import br.com.cestinha.data.PrimeBrazilGame

import br.com.cestinha.data.Fetched
import br.com.cestinha.data.Game
import br.com.cestinha.data.GameDetail
import br.com.cestinha.data.GameStatus
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.Roster
import br.com.cestinha.data.Scoreboard
import br.com.cestinha.data.Team
import br.com.cestinha.data.TeamSchedule
import br.com.cestinha.data.Standings
import br.com.cestinha.data.DivisionStandings
import br.com.cestinha.data.SeasonInfo
import br.com.cestinha.ui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ScoreboardViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun `initial load becomes content`() = runTest(dispatcher) {
        val repository = ViewModelRepository()
        val model = ScoreboardViewModel(repository, "20261224", dispatcher)
        advanceUntilIdle()
        assertTrue(model.state.value is UiState.Content)
    }

    @Test fun `refresh failure keeps content and marks failure`() = runTest(dispatcher) {
        val repository = ViewModelRepository()
        val model = ScoreboardViewModel(repository, "20261224", dispatcher)
        advanceUntilIdle()
        repository.error = IllegalStateException("bad refresh")
        model.refresh()
        advanceUntilIdle()
        val state = model.state.value as UiState.Content
        assertTrue(state.refreshFailed)
        assertFalse(state.refreshing)
    }

    @Test fun `outdated response is dropped after selecting another day`() = runTest(dispatcher) {
        val repository = ViewModelRepository().also { it.delays["20261223"] = 1_000 }
        val model = ScoreboardViewModel(repository, "20261223", dispatcher)
        model.selectDay("20261224")
        advanceUntilIdle()
        assertEquals("20261224", model.selectedDayKey)
        assertEquals("20261224", (model.state.value as UiState.Content).data.games.first().id)
    }

    @Test fun `poll ticks never overlap requests`() = runTest(dispatcher) {
        val repository = ViewModelRepository().also { it.defaultDelay = 1_000 }
        val clock = Clock.fixed(Instant.parse("2026-12-24T18:00:00Z"), ZoneOffset.UTC)
        val model = ScoreboardViewModel(repository, "20261224", dispatcher, clock, pollIntervalMs = 100)
        model.setResumed(true)
        advanceTimeBy(950)
        assertEquals(1, repository.maxConcurrent)
        model.setResumed(false)
    }

    @Test fun `Prime filter survives day changes and does not stop live polling`() = runTest(dispatcher) {
        val repository = ViewModelRepository()
        val clock = Clock.fixed(Instant.parse("2026-12-24T18:00:00Z"), ZoneOffset.UTC)
        val model = ScoreboardViewModel(repository, "20261224", dispatcher, clock, pollIntervalMs = 100)
        model.togglePrimeOnly()
        model.selectDay("20261225")
        model.selectDay("20261224")
        model.setResumed(true)
        advanceTimeBy(350)
        assertTrue(model.primeOnly.value)
        assertTrue(repository.calls >= 2)
        model.setResumed(false)
    }
}

private class ViewModelRepository : NbaRepositoryContract {
    var error: Throwable? = null
    var defaultDelay = 0L
    val delays = mutableMapOf<String, Long>()
    var concurrent = 0
    var maxConcurrent = 0
    var calls = 0

    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> {
        calls++
        concurrent++
        maxConcurrent = maxOf(maxConcurrent, concurrent)
        try {
            val wait = delays[dayKey] ?: defaultDelay
            if (wait > 0) withContext(NonCancellable) { delay(wait) }
            error?.let { throw it }
            val game = Game(dayKey, Instant.parse("2026-12-24T17:00:00Z"), GameStatus("STATUS_IN_PROGRESS", "in", false, 2, "06:00"), emptyList(), null, emptyList())
            return Fetched(Scoreboard(listOf(game)), Origin.NETWORK, 1L)
        } finally { concurrent-- }
    }
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
    override suspend fun teams(): Fetched<List<Team>> = error("unused")
    override suspend fun roster(abbreviation: String): Fetched<Roster> = error("unused")
    override suspend fun schedule(abbreviation: String): Fetched<TeamSchedule> = error("unused")
    override suspend fun standings(): Fetched<Standings> = error("unused")
    override suspend fun divisions(): Fetched<List<DivisionStandings>> = error("unused")
    override suspend fun season(year: Int): Fetched<SeasonInfo> = error("unused")
    override suspend fun news(): Fetched<List<NewsArticle>> = error("unused")
    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> = error("unused")
}
