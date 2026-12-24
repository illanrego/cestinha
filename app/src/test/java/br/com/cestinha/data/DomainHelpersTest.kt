package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

class DomainHelpersTest {
    @Test fun `NBA day key observes Eastern midnight and DST`() {
        assertEquals("20261223", nbaDayKey(Instant.parse("2026-12-24T00:00:00Z")))
        assertEquals("20261223", nbaDayKey(Instant.parse("2026-12-23T23:59:59Z")))
        assertEquals("20261224", nbaDayKey(Instant.parse("2026-12-24T05:00:00Z")))
        assertEquals("20260703", nbaDayKey(Instant.parse("2026-07-04T03:59:59Z")))
        assertEquals("20260704", nbaDayKey(Instant.parse("2026-07-04T04:00:00Z")))
    }

    @Test fun `fixture instant without seconds parses`() {
        assertEquals(Instant.parse("2026-12-24T00:00:00Z"), parseEspnInstant("2026-12-24T00:00Z"))
    }

    @Test fun `status mapping handles known overtime and unknown states`() {
        assertEquals(StatusKind.END_PERIOD, statusKind(status("STATUS_END_PERIOD", "in")))
        assertEquals(StatusKind.FINAL, statusKind(status("STATUS_FINAL", "post", period = 5)))
        assertEquals(StatusKind.POSTPONED, statusKind(status("STATUS_POSTPONED", "pre")))
        assertEquals(StatusKind.CANCELED, statusKind(status("STATUS_CANCELED", "pre")))
        assertEquals(StatusKind.UNKNOWN, statusKind(status("NEW_STATUS", "mystery")))
    }

    @Test fun `pre score is hidden and loser emphasis is post only`() {
        val competitor = Competitor(team(), "away", "0", false, null, emptyList())
        assertNull(visibleScore(competitor, status("STATUS_SCHEDULED", "pre")))
        assertFalse(isMutedLoser(competitor, status("STATUS_IN_PROGRESS", "in")))
        assertTrue(isMutedLoser(competitor, status("STATUS_FINAL", "post")))
    }

    @Test fun `team color normalizes invalid values and lifts near-ground colors`() {
        assertEquals(0x1B2532, normalizedTeamColor("nope"))
        assertTrue(contrastRatio(normalizedTeamColor("0a0d12"), 0x0A0D12) >= 1.6)
        val color = normalizedTeamColor("fdb927")
        assertTrue(contrastRatio(color, readableForeground(color)) >= 4.0)
    }

    @Test fun `height converts to metres with Brazilian comma`() {
        assertEquals("1,88 m", formatHeightMetres(74.0, Locale("pt", "BR")))
    }

    @Test fun `schedule split ignores live and sorts by status`() {
        val preLate = game("late", "2026-12-26T00:00:00Z", "pre")
        val preSoon = game("soon", "2026-12-25T00:00:00Z", "pre")
        val old = game("old", "2026-12-20T00:00:00Z", "post")
        val recent = game("recent", "2026-12-22T00:00:00Z", "post")
        val live = game("live", "2026-12-24T00:00:00Z", "in")
        val (next, results) = splitSchedule(listOf(preLate, old, live, recent, preSoon))
        assertEquals(listOf("soon", "late"), next.map { it.id })
        assertEquals(listOf("recent", "old"), results.map { it.id })
    }

    @Test fun `poll predicate includes passed tip and west coast carry`() {
        val now = Instant.parse("2026-12-24T06:00:00Z")
        assertTrue(shouldPollScoreboard("20261224", listOf(game("pre", "2026-12-24T05:00:00Z", "pre")), now))
        assertTrue(shouldPollScoreboard("20261223", listOf(game("live", "2026-12-24T04:30:00Z", "in")), now))
        assertFalse(shouldPollScoreboard("20261223", listOf(game("done", "2026-12-24T00:00:00Z", "post")), now))
    }

    private fun status(name: String, state: String, period: Int = 0) = GameStatus(name, state, state == "post", period, "")
    private fun team() = Team("1", "ATL", "Atlanta Hawks", "Hawks", "Hawks", "Atlanta", "c8102e", "fdb927", null)
    private fun game(id: String, time: String, state: String) = Game(id, Instant.parse(time), status("STATUS_${state.uppercase()}", state), emptyList(), null, emptyList())
}
