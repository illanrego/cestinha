package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class StandingsHelpersTest {
    private val parser = EspnParser()

    @Test fun `playoff zones cover every boundary`() {
        assertEquals(PlayoffZone.PLAYOFFS, playoffZone(1))
        assertEquals(PlayoffZone.PLAYOFFS, playoffZone(6))
        assertEquals(PlayoffZone.PLAY_IN, playoffZone(7))
        assertEquals(PlayoffZone.PLAY_IN, playoffZone(10))
        assertEquals(PlayoffZone.OUT, playoffZone(11))
    }

    @Test fun `win percentage and games behind use Brazilian formatting`() {
        assertEquals("73,3%", formatWinPercentage(22, 8, Locale("pt", "BR")))
        assertEquals("66,7%", formatWinPercentage(2, 1, Locale("pt", "BR")))
        assertEquals("—", formatWinPercentage(0, 0, Locale("pt", "BR")))
        assertEquals("—", formatGamesBehind(null, Locale("pt", "BR")))
        assertEquals("3,5", formatGamesBehind(3.5, Locale("pt", "BR")))
    }

    @Test fun `fixture bracket resolves both conferences by seed`() {
        val standings = parser.standings(fixture())
        val east = bracketMatchups(standings.conferences.first { it.abbreviation == "East" }.entries)!!
        val west = bracketMatchups(standings.conferences.first { it.abbreviation == "West" }.entries)!!
        assertEquals(listOf(7 to 8, 9 to 10), east.playIn.take(2).map(::seedPair))
        assertEquals(3, east.playIn.size)
        assertEquals(BracketSlotSource.LOSER_SEVEN_EIGHT, east.playIn[2].first.source)
        assertEquals(BracketSlotSource.WINNER_NINE_TEN, east.playIn[2].second.source)
        assertEquals(listOf(1 to 8, 4 to 5, 2 to 7, 3 to 6), east.firstRound.map(::seedPair))
        assertEquals("BOS", east.firstRound.first().first.entry?.team?.abbreviation)
        assertEquals("CLE", east.firstRound.first().second.entry?.team?.abbreviation)
        assertEquals("SA", west.firstRound.first().first.entry?.team?.abbreviation)
        assertTrue(west.firstRound.all { it.first.entry != null && it.second.entry != null })
    }

    @Test fun `bracket rejects missing duplicate and out of range required seeds`() {
        val complete = (1..10).map(::entry)
        assertNull(bracketMatchups(complete.filterNot { it.seed == 4 }))
        assertNull(bracketMatchups(complete + entry(4)))
        assertNull(bracketMatchups(complete.filterNot { it.seed == 10 } + entry(16)))
        assertNull(bracketMatchups(emptyList()))
    }

    private fun seedPair(matchup: BracketMatchup) = matchup.first.seed!! to matchup.second.seed!!
    private fun entry(seed: Int) = StandingEntry(seed = seed, team = team(seed), wins = 0, losses = 0)
    private fun team(seed: Int) = Team(seed.toString(), "T$seed", "Team $seed", "T$seed", "T$seed", "City", "", "", null)
    private fun fixture(): String = checkNotNull(javaClass.classLoader?.getResource("fixtures/standings.json")).readText()
}
