package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class C3ParserTest {
    private val parser = EspnParser()

    @Test fun `broadcast extractor reads scoreboard names schedule media and summary media`() {
        val board = parser.scoreboard(fixture("scoreboard.json"))
        assertEquals(2, board.games.count(Game::isPrimeVideo))
        assertTrue(board.games.first { it.id == "401910184" }.isPrimeVideo())
        assertEquals(0, parser.scoreboard(fixture("scoreboard_pre.json")).games.count(Game::isPrimeVideo))
        assertTrue(parser.schedule(fixture("schedule.json"), "BOS").games.any(Game::isPrimeVideo))
        assertEquals(listOf("NBA League Pass"), parser.detail(fixture("summary.json")).game.broadcasts)
    }

    @Test fun `synthetic scheduled Prime game maps through shared extractor`() {
        val raw = """{"events":[{"id":"p","date":"2026-12-25T17:00Z","status":{"type":{"name":"STATUS_SCHEDULED","state":"pre"}},"competitions":[{"competitors":[],"broadcasts":[{"media":{"shortName":"Prime Video"}}]}]}]}"""
        assertTrue(parser.schedule(raw, "BOS").games.single().isPrimeVideo())
    }

    @Test fun `division fixture maps six groups and computes deterministic ranks`() {
        val divisions = parser.divisions(fixture("standings_divisions.json"))
        assertEquals(6, divisions.size)
        assertTrue(divisions.all { it.entries.size == 5 })
        val atlantic = divisions.first { it.abbreviation == "AT" }
        val bos = atlantic.entries.first()
        assertEquals("BOS", bos.team.abbreviation)
        assertEquals("12-2", bos.homeRecord)
        assertEquals("10-6", bos.roadRecord)
        val zeroA = bos.copy(team = bos.team.copy(abbreviation = "AAA"), wins = 0, losses = 0, winPctValue = null)
        val zeroB = bos.copy(team = bos.team.copy(abbreviation = "BBB"), wins = 0, losses = 0, winPctValue = null)
        assertEquals(listOf("BOS", "AAA", "BBB"), divisionPositions(listOf(zeroB, zeroA, bos)).map { it.team.abbreviation })
    }

    @Test fun `LAL summary exposes zero probability and nested injuries`() {
        val detail = parser.detail(fixture("summary_lal.json"))
        assertEquals(0.0, detail.winProbabilityHome!!, 0.0)
        assertEquals(2, detail.injuries.size)
        val doncic = detail.injuries.first { it.teamAbbreviation == "LAL" }.players.single()
        assertEquals("Luka Doncic", doncic.displayName)
        assertEquals("Day-To-Day", doncic.status)
        assertEquals("Bruise", doncic.detail)
        val brazile = detail.injuries.first { it.teamAbbreviation == "DEN" }.players.single()
        assertEquals("Out", brazile.status)
        assertEquals("Sprain", brazile.detail)
    }

    @Test fun `ATL summary exposes endpoint and all injuries`() {
        val detail = parser.detail(fixture("summary.json"))
        assertEquals(1.0, detail.winProbabilityHome!!, 0.0)
        assertEquals(5, detail.injuries.first { it.teamAbbreviation == "ATL" }.players.size)
        assertEquals(3, detail.injuries.first { it.teamAbbreviation == "DET" }.players.size)
    }

    @Test fun `missing probability and injury fields stay optional`() {
        val detail = parser.detail("""{"header":{"id":"x","competitions":[{"date":"2026-12-25T17:00Z","status":{"type":{"state":"pre"}},"competitors":[]}]}}""")
        assertNull(detail.winProbabilityHome)
        assertTrue(detail.injuries.isEmpty())
    }

    @Test fun `malformed season envelope fails while null dates remain valid optional data`() {
        assertTrue(runCatching { parser.season("{}") }.isFailure)
        val info = parser.season("""{"regular":{},"playIn":{},"playoffs":{}}""")
        assertNull(info.regularStart)
        assertNull(info.playoffsEnd)
    }

    private fun fixture(name: String) = checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()
}
