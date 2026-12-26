package br.com.cestinha.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class C4Test {
    private val parser = EspnParser()
    private val brt = ZoneId.of("America/Sao_Paulo")

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()

    // --- favorites-based sorting (pure) ---

    @Test fun `favorite games are stable-prioritised only when enabled and favorites exist`() {
        val games = parser.scoreboard(fixture("scoreboard.json")).games
        val atl = "1" // ATL played the final 401910172
        val original = games.map { it.id }
        assertEquals(original, prioritizeFavoriteGames(games, setOf(atl), enabled = false).map { it.id })
        assertEquals(original, prioritizeFavoriteGames(games, emptySet(), enabled = true).map { it.id })
        val prioritised = prioritizeFavoriteGames(games, setOf(atl), enabled = true)
        assertEquals(games.first { it.id.contains("401910172") || it.competitors.any { c -> c.team.id == atl } }.id, prioritised.first().id)
        assertEquals(original.toSet(), prioritised.map { it.id }.toSet())
        assertEquals(original.size, prioritised.size)
    }

    @Test fun `teams page pins favorites first and splits the rest into east and west`() {
        val teams = parser.teams(fixture("teams.json"))
        val bos = teams.first { it.abbreviation == "BOS" }
        val lal = teams.first { it.abbreviation == "LAL" }

        val none = buildTeamSections(teams, emptySet())
        assertTrue(none.favorites.isEmpty())
        assertEquals(listOf(Conference.EAST, Conference.WEST), none.groups.map { it.conference })
        assertEquals(15, none.groups[0].teams.size)
        assertEquals(15, none.groups[1].teams.size)
        assertEquals(30, none.groups.sumOf { it.teams.size })
        assertEquals("Atlanta", none.groups[0].teams.first().location)
        assertEquals("Dallas", none.groups[1].teams.first().location)

        val withFavorites = buildTeamSections(teams, setOf(bos.id, lal.id))
        assertEquals(listOf("BOS", "LAL"), withFavorites.favorites.map { it.abbreviation })
        assertEquals(listOf(14, 14), withFavorites.groups.map { it.teams.size })
        val listed = withFavorites.favorites + withFavorites.groups.flatMap { it.teams }
        assertEquals(30, listed.map { it.id }.toSet().size)
        assertTrue(withFavorites.groups.none { group -> group.teams.any { it.id == bos.id || it.id == lal.id } })
        assertEquals(Conference.EAST, conferenceOf(bos))
        assertEquals(Conference.WEST, conferenceOf(lal))
    }

    @Test fun `conference map matches the standings payload for all 30 teams`() {
        val teams = parser.teams(fixture("teams.json"))
        val standings = parser.standings(fixture("standings.json"))
        for (conference in standings.conferences) {
            val expected = if (conference.name.startsWith("Eastern")) Conference.EAST else Conference.WEST
            for (entry in conference.entries) assertEquals(expected, conferenceOf(entry.team))
        }
        for (team in teams) assertTrue("unmapped ${team.abbreviation}", conferenceOf(team) != Conference.OTHER)
        // Restored team routes rebuild a placeholder with an empty id: abbreviation fallback works.
        assertEquals(Conference.EAST, conferenceOf(teams.first { it.abbreviation == "BOS" }.copy(id = "")))
        assertEquals(Conference.WEST, conferenceOf(teams.first { it.abbreviation == "LAL" }.copy(id = "")))
        assertEquals(Conference.OTHER, conferenceOf(teams.first().copy(id = "x", abbreviation = "XYZ")))
    }

    // --- alerts ---

    @Test fun `day alert fires for a favorite pre game and respects dedupe and quiet hours`() {
        val games = parser.scoreboard(fixture("scoreboard_pre.json")).games
        val today = Instant.parse("2026-12-25T15:00:00Z") // 12:00 BRT
        val alerts = buildGameAlerts(games, setOf("2"), emptySet(), today, brt)
        assertEquals(1, alerts.size)
        val alert = alerts.single()
        assertEquals("401909098:day", alert.key)
        assertEquals(GameAlertKind.GAME_DAY, alert.kind)
        assertEquals("BOS", alert.favoriteTeam.abbreviation)
        assertEquals("MIA", alert.opponentTeam.abbreviation)
        assertTrue(buildGameAlerts(games, setOf("2"), setOf("401909098:day"), today, brt).isEmpty())
        val quiet = Instant.parse("2026-12-25T09:00:00Z") // 06:00 BRT
        assertTrue(buildGameAlerts(games, setOf("2"), emptySet(), quiet, brt).isEmpty())
        assertTrue(buildGameAlerts(games, setOf("999"), emptySet(), today, brt).isEmpty())
        // Both teams favorited still yields a single alert.
        assertEquals(1, buildGameAlerts(games, setOf("2", "14"), emptySet(), today, brt).size)
    }

    @Test fun `final alert carries scores once and live games stay silent`() {
        val games = parser.scoreboard(fixture("scoreboard.json")).games
        val now = Instant.parse("2026-12-25T15:00:00Z")
        val alerts = buildGameAlerts(games, setOf("1"), emptySet(), now, brt)
        val final = alerts.single()
        assertEquals("401910172:final", final.key)
        assertEquals(GameAlertKind.FINAL, final.kind)
        assertEquals(129, final.favoriteScore)
        assertEquals(102, final.opponentScore)
        assertEquals(true, final.favoriteWon)
        assertTrue(buildGameAlerts(games, setOf("1"), setOf("401910172:final"), now, brt).isEmpty())
        // LAL is in a live game in this fixture: nothing while live.
        assertTrue(buildGameAlerts(games, setOf("13"), emptySet(), now, brt).none { it.kind == GameAlertKind.FINAL && it.key == "401910184:final" })
    }

    // --- highlights ---

    @Test fun `top performers come from finished boxscores sorted by points rebounds assists`() {
        val summary = parser.detail(fixture("summary.json"))
        val top = topPerformers(listOf(summary))
        assertEquals(5, top.size)
        assertEquals(PlayerHighlight("Luguentz Dort", "ATL", "1", 27, 9, 4), top[0])
        assertEquals(PlayerHighlight("Onyeka Okongwu", "ATL", "1", 21, 5, 2), top[1])
        assertEquals(PlayerHighlight("Nickeil Alexander-Walker", "ATL", "1", 19, 2, 5), top[2])
        assertEquals("Isaiah Joe", top[3].playerName)
        assertEquals(17, top[3].points)
        assertEquals("Corey Kispert", top[4].playerName)
        val lal = topPerformers(listOf(parser.detail(fixture("summary_lal.json"))))
        assertEquals(PlayerHighlight("Jamal Murray", "DEN", "7", 39, 7, 7), lal[0])
        assertEquals("Luka Doncic", lal[1].playerName)
        assertEquals(24, lal[1].points)
    }

    @Test fun `top performers ignores games that have not finished`() {
        val summary = parser.detail(fixture("summary.json"))
        val pre = summary.copy(game = summary.game.copy(status = summary.game.status.copy(state = "pre")))
        assertTrue(topPerformers(listOf(pre)).isEmpty())
    }

    // --- news ---

    @Test fun `news fixture parses headline description image link and published instant`() {
        val articles = parser.news(fixture("news.json"))
        assertEquals(6, articles.size)
        val first = articles.first()
        assertEquals("Josh Hart calls for Knicks to reflect as New York falls to .500", first.headline)
        assertTrue(first.description.startsWith("The Knicks are 15-15"))
        assertEquals(Instant.parse("2026-12-24T08:08:43Z"), first.published)
        assertNotNull(first.imageUrl)
        assertTrue(first.imageUrl!!.startsWith("https://a.espncdn.com/photo/"))
        assertTrue(first.link!!.startsWith("https://www.espn.com/nba/"))
    }

    @Test fun `news parser tolerates missing optionals and rejects malformed payloads`() {
        val raw = """{"articles":[{"id":"x","headline":"Hello","description":""},{"id":"y","description":"no headline"}]}"""
        val articles = parser.news(raw)
        assertEquals(1, articles.size)
        assertEquals("Hello", articles.single().headline)
        assertNull(articles.single().published)
        assertNull(articles.single().imageUrl)
        assertNull(articles.single().link)
        assertTrue(runCatching { parser.news("""{"foo":[]}""") }.isFailure)
    }

    @Test fun `relative time buckets minutes hours days and never goes negative`() {
        val published = Instant.parse("2026-12-24T10:00:00Z")
        assertEquals(RelativeTime(20, RelativeUnit.MINUTES), relativeTime(published, Instant.parse("2026-12-24T10:20:00Z")))
        assertEquals(RelativeTime(1, RelativeUnit.HOURS), relativeTime(published, Instant.parse("2026-12-24T11:29:00Z")))
        assertEquals(RelativeTime(23, RelativeUnit.HOURS), relativeTime(published, Instant.parse("2026-12-25T09:59:00Z")))
        assertEquals(RelativeTime(1, RelativeUnit.DAYS), relativeTime(published, Instant.parse("2026-12-25T10:00:00Z")))
        assertEquals(RelativeTime(0, RelativeUnit.MINUTES), relativeTime(published, Instant.parse("2026-12-24T09:00:00Z")))
        assertNull(relativeTime(null, published))
    }

    // --- news view model ---

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `news view model loads content and keeps it when a refresh fails`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val repo = C4Repository()
            val model = br.com.cestinha.ui.news.NewsViewModel(repo, dispatcher)
            testScheduler.advanceUntilIdle()
            val loaded = model.state.value as br.com.cestinha.ui.UiState.Content
            assertEquals(1, loaded.data.size)
            repo.error = IllegalStateException("boom")
            model.refresh()
            testScheduler.advanceUntilIdle()
            val kept = model.state.value as br.com.cestinha.ui.UiState.Content
            assertEquals("Hello", kept.data.single().headline)
            assertTrue(kept.refreshFailed)
            assertFalse(kept.refreshing)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun `quiet hours follow the device zone not a fixed hour`() {
        val games = parser.scoreboard(fixture("scoreboard_pre.json")).games
        val early = Instant.parse("2026-12-25T10:00:00Z") // 05:00 in New York, 19:00 in Tokyo
        assertTrue(buildGameAlerts(games, setOf("2"), emptySet(), early, ZoneId.of("America/New_York")).isEmpty())
        assertEquals(1, buildGameAlerts(games, setOf("2"), emptySet(), early, ZoneId.of("Asia/Tokyo")).size)
        assertEquals(LocalDate.of(2026, 12, 25), LocalDate.ofInstant(early, ZoneOffset.UTC))
    }
}

private class C4Repository : NbaRepositoryContract {
    override suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>> = error("unused")
    var error: Throwable? = null
    override suspend fun news(): Fetched<List<NewsArticle>> {
        error?.let { throw it }
        return Fetched(listOf(NewsArticle("1", "Hello", "", null, null, null)), Origin.NETWORK, 42L)
    }
    override suspend fun scoreboard(dayKey: String): Fetched<Scoreboard> = error("unused")
    override suspend fun gameDetail(eventId: String): Fetched<GameDetail> = error("unused")
    override suspend fun teams(): Fetched<List<Team>> = error("unused")
    override suspend fun roster(abbreviation: String): Fetched<Roster> = error("unused")
    override suspend fun schedule(abbreviation: String): Fetched<TeamSchedule> = error("unused")
    override suspend fun standings(): Fetched<Standings> = error("unused")
    override suspend fun divisions(): Fetched<List<DivisionStandings>> = error("unused")
    override suspend fun season(year: Int): Fetched<SeasonInfo> = error("unused")
}
