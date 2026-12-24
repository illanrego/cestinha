package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EspnParserTest {
    private val parser = EspnParser()

    @Test fun `scoreboard fixture maps all games and live clock`() {
        val board = parser.scoreboard(fixture("scoreboard.json"))
        assertEquals(15, board.games.size)
        val game = board.games.first { it.away?.team?.displayName == "Denver Nuggets" && it.home?.team?.displayName == "Los Angeles Lakers" }
        assertEquals("STATUS_IN_PROGRESS", game.status.name)
        assertEquals(4, game.status.period)
        assertEquals("11:05", game.status.clock)
    }

    @Test fun `scoreboard preserves end period and overtime final`() {
        val games = parser.scoreboard(fixture("scoreboard.json")).games
        assertTrue(games.any { statusKind(it.status) == StatusKind.END_PERIOD && it.status.isLive })
        assertTrue(games.any { it.status.isPost && it.status.period >= 5 })
    }

    @Test fun `pregame scoreboard hides zero scores`() {
        val games = parser.scoreboard(fixture("scoreboard_pre.json")).games
        assertEquals(5, games.size)
        assertTrue(games.all { it.status.isPre })
        assertTrue(games.flatMap { it.competitors }.all { it.score == null })
    }

    @Test fun `teams fixture maps thirty teams`() {
        val teams = parser.teams(fixture("teams.json"))
        assertEquals(30, teams.size)
        assertEquals("Atlanta Hawks", teams.first { it.id == "1" }.displayName)
    }

    @Test fun `roster fixture maps numeric height and coach`() {
        val roster = parser.roster(fixture("roster.json"))
        assertEquals(17, roster.players.size)
        assertEquals("Joe Mazzulla", roster.coach)
        assertEquals(74.0, roster.players.first().heightInches!!, 0.0)
    }

    @Test fun `schedule fixture maps object score and next game`() {
        val schedule = parser.schedule(fixture("schedule.json"), "BOS")
        assertEquals(83, schedule.games.size)
        val (next, results) = splitSchedule(schedule.games)
        assertEquals("2026-12-25T19:30:00Z", next.first().start.toString())
        assertEquals("MIA", next.first().away?.team?.abbreviation)
        assertEquals("121", results.lastOrNull { it.id == "401909088" }?.home?.score ?: schedule.games.first { it.id == "401909088" }.home?.score)
    }

    @Test fun `summary joins every section by team identity`() {
        val detail = parser.detail(fixture("summary.json"))
        val atl = detail.boxes.first { it.team.id == "1" }
        val det = detail.boxes.first { it.team.id == "8" }
        assertEquals(12, atl.players.size)
        assertEquals(13, det.players.size)
        assertEquals(5, atl.players.count { it.starter })
        assertEquals("59", atl.stats?.fieldGoalPct)
        assertEquals("41", det.stats?.fieldGoalPct)
        assertEquals(setOf("points", "rebounds", "assists"), detail.leaders.first { it.team.id == "1" }.leaders.map { it.category }.toSet())
    }

    @Test fun `summary maps header-only fields and indexed player stats`() {
        val detail = parser.detail(fixture("summary.json"))
        val atl = detail.game.competitors.first { it.team.id == "1" }
        assertEquals("18-11", atl.record)
        assertEquals(listOf("39", "41", "28", "21"), atl.linescores)
        assertEquals(listOf("NBA League Pass"), detail.game.broadcasts)
        assertEquals("State Farm Arena", detail.game.venue)
        assertEquals("129", atl.score)
        val played = detail.boxes.flatMap { it.players }.first { !it.didNotPlay }
        assertNull(played.dnpReason)
        assertTrue(played.stats.containsKey("PTS"))
    }

    @Test fun `minimal scheduled summary tolerates absent optional sections`() {
        val detail = parser.detail(
            """{"header":{"id":"x","competitions":[{"date":"2026-12-25T17:00Z","status":{"type":{"name":"STATUS_SCHEDULED","state":"pre"}},"competitors":[{"homeAway":"away","score":"0","team":{"id":"1","abbreviation":"ATL","displayName":"Atlanta Hawks"}},{"homeAway":"home","score":"0","team":{"id":"2","abbreviation":"BOS","displayName":"Boston Celtics"}}]}]}}"""
        )
        assertTrue(detail.game.status.isPre)
        assertTrue(detail.boxes.isEmpty())
        assertTrue(detail.leaders.isEmpty())
        assertTrue(detail.game.competitors.all { it.score == null })
    }

    @Test(expected = Exception::class) fun `malformed JSON throws instead of returning empty data`() {
        parser.scoreboard("{broken")
    }

    private fun fixture(name: String): String = checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()
}
