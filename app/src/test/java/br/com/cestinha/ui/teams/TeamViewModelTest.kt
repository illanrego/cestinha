package br.com.cestinha.ui.teams

import br.com.cestinha.data.NewsArticle
import br.com.cestinha.data.PrimeBrazilGame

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
import br.com.cestinha.data.ConferenceStandings
import br.com.cestinha.data.StandingEntry
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.components.color
import br.com.cestinha.ui.theme.SurfaceHigh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.Assert.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TeamViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val supplied = Team("1", "BOS", "Boston Celtics", "Celtics", "Celtics", "Boston", "", "", null)

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun `catalog failure retains supplied standings team and empty color falls back`() = runTest(dispatcher) {
        val model = TeamViewModel(TeamRepository(catalogFails = true), supplied, dispatcher)
        advanceUntilIdle()
        val page = (model.state.value as UiState.Content).data
        assertEquals(supplied, page.team)
        assertEquals(SurfaceHigh, page.team.color())
    }

    @Test fun `catalog success enriches supplied standings team`() = runTest(dispatcher) {
        val enriched = supplied.copy(color = "007A33", logo = "https://logo")
        val model = TeamViewModel(TeamRepository(catalog = listOf(enriched)), supplied, dispatcher)
        advanceUntilIdle()
        assertEquals(enriched, (model.state.value as UiState.Content).data.team)
    }

    @Test fun `restored abbreviation route resolves catalog id before standings and divisions`() = runTest(dispatcher) {
        val resolved = supplied.copy(color = "007A33")
        val entry = StandingEntry(1, resolved, 22, 8)
        val repository = TeamRepository(
            catalog = listOf(resolved),
            standings = Standings("2026-27", listOf(ConferenceStandings("Eastern", "East", listOf(entry)))),
            divisions = listOf(DivisionStandings("Atlantic", "AT", "East", listOf(entry))),
        )
        val placeholder = supplied.copy(id = "")
        val model = TeamViewModel(repository, placeholder, dispatcher)
        advanceUntilIdle()
        val page = (model.state.value as UiState.Content).data
        assertEquals("1", page.team.id)
        assertEquals(entry, page.standing)
        assertEquals(1, page.divisionRank)
        assertEquals("East", page.conferenceAbbreviation)
    }

    @Test fun `failed optional standings and divisions keep schedule and roster visible`() = runTest(dispatcher) {
        val model = TeamViewModel(TeamRepository(optionalFails = true, catalog = listOf(supplied)), supplied, dispatcher)
        advanceUntilIdle()
        val state = model.state.value as UiState.Content
        assertTrue(state.refreshFailed)
        assertTrue(state.data.standingRefreshFailed)
        assertTrue(state.data.divisionsRefreshFailed)
        assertTrue(state.data.schedule != null && state.data.roster != null)
    }
}

private class TeamRepository(
    private val catalogFails: Boolean = false,
    private val catalog: List<Team> = emptyList(),
    private val standings: Standings = Standings(null, emptyList()),
    private val divisions: List<DivisionStandings> = emptyList(),
    private val optionalFails: Boolean = false,
) : NbaRepositoryContract {
    override suspend fun teams(): Fetched<List<Team>> {
        if (catalogFails) error("catalog unavailable")
        return Fetched(catalog, Origin.NETWORK, 1L)
    }
    override suspend fun schedule(abbreviation: String) = Fetched(TeamSchedule(abbreviation, emptyList()), Origin.NETWORK, 1L)
    override suspend fun roster(abbreviation: String) = Fetched(Roster(emptyList(), null), Origin.NETWORK, 1L)
    override suspend fun standings(): Fetched<Standings> = if (optionalFails) error("standings") else Fetched(standings, Origin.NETWORK, 1L)
    override suspend fun divisions(): Fetched<List<DivisionStandings>> = if (optionalFails) error("divisions") else Fetched(divisions, Origin.NETWORK, 1L)
    override suspend fun season(year: Int): Fetched<SeasonInfo> = error("unused")
    override suspend fun news(): Fetched<List<NewsArticle>> = error("unused")
    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> = error("unused")
    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> = error("unused")
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
}
