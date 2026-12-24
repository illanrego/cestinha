package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class C3DomainTest {
    private val parser = EspnParser()
    private val season = parser.season(parser.seasonEnvelope(fixture("season_type2.json"), fixture("season_type5.json"), fixture("season_type3.json")))

    @Test fun `tip off formatting compares offsets at the game instant`() {
        val pt = Locale("pt", "BR")
        val saoPaulo = ZoneId.of("America/Sao_Paulo")
        val newYork = ZoneId.of("America/New_York")
        assertEquals("14:00 (12:00 ET)", formatTipOff(Instant.parse("2026-12-25T17:00:00Z"), pt, saoPaulo, newYork))
        assertEquals("12:00", formatTipOff(Instant.parse("2026-12-25T17:00:00Z"), pt, newYork, newYork))
        assertEquals("00:00 (22:00 ET)", formatTipOff(Instant.parse("2026-12-24T03:00:00Z"), pt, saoPaulo, newYork))
        assertEquals("20:30 (19:30 ET)", formatTipOff(Instant.parse("2027-07-10T23:30:00Z"), pt, saoPaulo, newYork))
    }

    @Test fun `season fixtures parse into one locale independent model`() {
        assertEquals(Instant.parse("2026-10-20T07:00:00Z"), season.regularStart)
        assertEquals(Instant.parse("2027-04-12T06:59:00Z"), season.regularEnd)
        assertEquals(Instant.parse("2027-04-12T07:00:00Z"), season.playInStart)
        assertEquals(Instant.parse("2027-04-17T07:00:00Z"), season.playoffsStart)
        assertEquals(Instant.parse("2027-06-26T06:59:00Z"), season.playoffsEnd)
    }

    @Test fun `season snapshot uses New York dates and explicit entries`() {
        val entries = listOf(entry(22, 8), entry(18, 12))
        val snapshot = seasonSnapshot(season, entries, Instant.parse("2026-12-24T09:48:00Z"), nbaZone)
        assertEquals(SeasonPhase.REGULAR, snapshot.phase)
        assertEquals(109L, snapshot.daysToPlayIn)
        assertEquals(114L, snapshot.daysToPlayoffs)
        assertEquals(30, snapshot.gamesPlayedAvg)
        assertEquals(52, snapshot.gamesRemainingAvg)
        assertNull(seasonSnapshot(season, emptyList(), Instant.parse("2026-12-24T09:48:00Z"), nbaZone).gamesPlayedAvg)
    }

    @Test fun `season phase respects minute precision without gaps`() {
        assertEquals(SeasonPhase.PRESEASON, seasonSnapshot(season, emptyList(), season.regularStart!!.minusMillis(1), nbaZone).phase)
        assertEquals(SeasonPhase.REGULAR, seasonSnapshot(season, emptyList(), Instant.parse("2027-04-12T06:59:59Z"), nbaZone).phase)
        assertEquals(SeasonPhase.PLAY_IN, seasonSnapshot(season, emptyList(), Instant.parse("2027-04-12T07:00:00Z"), nbaZone).phase)
        assertEquals(SeasonPhase.PLAYOFFS, seasonSnapshot(season, emptyList(), Instant.parse("2027-04-17T07:00:00Z"), nbaZone).phase)
        assertEquals(SeasonPhase.PLAYOFFS, seasonSnapshot(season, emptyList(), Instant.parse("2027-06-26T06:59:59Z"), nbaZone).phase)
        assertEquals(SeasonPhase.OFFSEASON, seasonSnapshot(season, emptyList(), Instant.parse("2027-06-26T07:00:00Z"), nbaZone).phase)
    }

    @Test fun `missing season boundary yields unknown and zero countdowns never go negative`() {
        val missing = season.copy(playInEnd = null)
        assertEquals(SeasonPhase.UNKNOWN, seasonSnapshot(missing, emptyList(), Instant.parse("2026-12-24T09:48:00Z"), nbaZone).phase)
        val past = seasonSnapshot(season, emptyList(), Instant.parse("2027-06-27T09:00:00Z"), nbaZone)
        assertEquals(0L, past.daysToPlayIn)
        assertEquals(0L, past.daysToPlayoffs)
    }

    @Test fun `countdown is stable at New York midnight and across DST`() {
        val before = seasonSnapshot(season, emptyList(), Instant.parse("2026-12-25T04:59:59Z"), nbaZone)
        val after = seasonSnapshot(season, emptyList(), Instant.parse("2026-12-25T05:00:00Z"), nbaZone)
        assertEquals(before.daysToPlayIn!! - 1, after.daysToPlayIn)
        val dstInfo = season.copy(playInStart = Instant.parse("2027-03-15T07:00:00Z"))
        assertEquals(80L, seasonSnapshot(dstInfo, emptyList(), Instant.parse("2026-12-25T05:00:00Z"), nbaZone).daysToPlayIn)
    }

    @Test fun `ordinals cover English teens and Portuguese`() {
        val en = Locale.ENGLISH
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd"), listOf(1,2,3,4,11,12,13,21,22).map { ordinal(it, en) })
        assertEquals(listOf("1º", "2º", "11º", "15º"), listOf(1,2,11,15).map { ordinal(it, Locale("pt", "BR")) })
    }

    @Test fun `probability hides invalid and non live values and always sums one hundred`() {
        val live = game("in")
        assertEquals(100 to 0, winProbabilityPercentages(live, 0.0))
        assertEquals(0 to 100, winProbabilityPercentages(live, 1.0))
        assertEquals(50 to 50, winProbabilityPercentages(live, 0.5))
        assertNull(winProbabilityPercentages(live, Double.NaN))
        assertNull(winProbabilityPercentages(game("post"), 0.5))
    }

    @Test fun `prime filter is presentation only`() {
        val prime = game("in").copy(id = "prime", broadcasts = listOf("prime video"))
        val other = game("in").copy(id = "other")
        assertEquals(listOf("prime"), filterPrimeGames(listOf(prime, other), true).map(Game::id))
        assertEquals(2, filterPrimeGames(listOf(prime, other), false).size)
        assertTrue(shouldPollScoreboard("20261224", listOf(prime), Instant.parse("2026-12-24T18:00:00Z")))
        assertFalse(filterPrimeGames(listOf(other), true).isNotEmpty())
    }

    private fun entry(wins: Int, losses: Int) = StandingEntry(1, team(), wins, losses)
    private fun game(state: String) = Game("g", Instant.parse("2026-12-24T17:00:00Z"), GameStatus("STATUS_X", state, state == "post", 0, ""), emptyList(), null, emptyList())
    private fun team() = Team("1", "BOS", "Boston Celtics", "Celtics", "Celtics", "Boston", "", "", null)
    private fun fixture(name: String) = checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()
}
