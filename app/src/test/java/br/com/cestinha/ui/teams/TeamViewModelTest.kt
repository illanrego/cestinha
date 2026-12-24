package br.com.cestinha.ui.teams

import br.com.cestinha.data.Fetched
import br.com.cestinha.data.GameDetail
import br.com.cestinha.data.NbaRepositoryContract
import br.com.cestinha.data.Origin
import br.com.cestinha.data.Roster
import br.com.cestinha.data.Scoreboard
import br.com.cestinha.data.Standings
import br.com.cestinha.data.Team
import br.com.cestinha.data.TeamSchedule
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
}

private class TeamRepository(
    private val catalogFails: Boolean = false,
    private val catalog: List<Team> = emptyList(),
) : NbaRepositoryContract {
    override suspend fun teams(): Fetched<List<Team>> {
        if (catalogFails) error("catalog unavailable")
        return Fetched(catalog, Origin.NETWORK, 1L)
    }
    override suspend fun schedule(abbreviation: String) = Fetched(TeamSchedule(abbreviation, emptyList()), Origin.NETWORK, 1L)
    override suspend fun roster(abbreviation: String) = Fetched(Roster(emptyList(), null), Origin.NETWORK, 1L)
    override suspend fun standings(): Fetched<Standings> = error("unused")
    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> = error("unused")
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
}
