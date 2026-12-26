package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class C5Test {
    private val parser = EspnParser()

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()

    private fun game(
        id: String,
        startIso: String,
        away: Team,
        home: Team,
        broadcasts: List<String> = emptyList(),
        state: String = "pre",
    ): Game = Game(
        id = id,
        start = Instant.parse(startIso),
        status = GameStatus("STATUS_SCHEDULED", state, state != "in", 0, "0.0"),
        competitors = listOf(
            Competitor(away, "away", null, false, null, emptyList()),
            Competitor(home, "home", null, false, null, emptyList()),
        ),
        venue = null,
        broadcasts = broadcasts,
    )

    private fun teams() = parser.teams(fixture("teams.json")).associateBy { it.abbreviation }

    @Test fun `brazilian prime calendar parses the season article into unique games`() {
        val games = PrimeBrazilParser.parse(fixture("prime_br_hoops.html"))
        assertEquals(135, games.size)
        assertTrue(games.map { it.dayKey }.zipWithNext().all { (a, b) -> a <= b })
        // No nameless cup placeholders leak through.
        assertTrue(games.all { it.awayNick.isNotBlank() && it.homeNick.isNotBlank() && it.awayNick != it.homeNick })
        assertEquals(135, games.map { Triple(it.dayKey, it.awayNick, it.homeNick) }.toSet().size)
    }

    @Test fun `the two games the owner reported are in the calendar at the right brazilian times`() {
        val games = PrimeBrazilParser.parse(fixture("prime_br_hoops.html"))
        val wolves = games.first { it.dayKey == "20261227" && it.homeNick == "warriors" }
        assertEquals("Minnesota Timberwolves", wolves.awayName)
        assertEquals("Golden State Warriors", wolves.homeName)
        assertEquals(Instant.parse("2026-12-28T01:30:00Z"), wolves.startBr) // 22:30 BRT

        val heat = games.first { it.dayKey == "20261229" && it.homeNick == "mavericks" && it.awayNick == "heat" }
        assertEquals(Instant.parse("2026-12-30T01:00:00Z"), heat.startBr) // 22:00 BRT on the 29th

        // A 0h game belongs to the next Brasília date but keeps the NBA day key.
        val den = games.first { it.dayKey == "20261223" && it.awayNick == "nuggets" }
        assertEquals("lakers", den.homeNick)
        assertEquals(Instant.parse("2026-12-24T03:00:00Z"), den.startBr)
        val rocketsLate = games.first { it.dayKey == "20261229" && it.awayNick == "rockets" }
        assertEquals(Instant.parse("2026-12-30T03:30:00Z"), rocketsLate.startBr)
    }

    @Test fun `the article typo without the x still parses`() {
        val games = PrimeBrazilParser.parse(fixture("prime_br_hoops.html"))
        val typo = games.first { it.dayKey == "20270121" && it.homeNick == "celtics" }
        assertEquals("Philadelphia 76ers", typo.awayName)
        assertEquals("Boston Celtics", typo.homeName)
        assertEquals(Instant.parse("2027-01-22T00:30:00Z"), typo.startBr)
    }

    @Test fun `espn games not flagged prime get matched from the brazilian calendar`() {
        val prime = PrimeBrazilParser.parse(fixture("prime_br_hoops.html"))
        val t = teams()
        val wolvesAtWarriors = game("x1", "2026-12-28T01:30:00Z", t.getValue("MIN"), t.getValue("GS"))
        assertFalse(wolvesAtWarriors.isPrimeVideo())
        assertTrue(wolvesAtWarriors.isPrimeBrazil(prime))
        assertTrue(wolvesAtWarriors.isPrime(prime))

        val heatAtMavs = game("x2", "2026-12-30T01:00:00Z", t.getValue("MIA"), t.getValue("DAL"))
        assertTrue(heatAtMavs.isPrimeBrazil(prime))

        // Same teams, different day (Jan 1 has no Prime game for this pair) is not matched.
        val heatAtMavsOtherDay = game("x3", "2027-01-01T01:00:00Z", t.getValue("MIA"), t.getValue("DAL"))
        assertFalse(heatAtMavsOtherDay.isPrimeBrazil(prime))

        // A game that is not in the calendar stays unflagged.
        val okcAtHouston = game("x4", "2026-12-28T00:30:00Z", t.getValue("OKC"), t.getValue("HOU"))
        assertFalse(okcAtHouston.isPrime(prime))
    }

    @Test fun `espn national prime tag still counts without the brazilian list`() {
        val t = teams()
        val espnPrime = game("x5", "2026-12-24T01:00:00Z", t.getValue("HOU"), t.getValue("PHI"), broadcasts = listOf("Prime Video"))
        assertTrue(espnPrime.isPrime(emptyList()))
        assertFalse(espnPrime.isPrimeBrazil(emptyList()))
    }

    @Test fun `filter and next-prime hint use the combined flag`() {
        val prime = PrimeBrazilParser.parse(fixture("prime_br_hoops.html"))
        val t = teams()
        val flaggedByEspn = game("a", "2026-12-24T01:00:00Z", t.getValue("HOU"), t.getValue("PHI"), broadcasts = listOf("Prime Video"))
        val flaggedByBrazil = game("b", "2026-12-28T01:30:00Z", t.getValue("MIN"), t.getValue("GS"))
        val plain = game("c", "2026-12-28T00:30:00Z", t.getValue("OKC"), t.getValue("HOU"))
        val all = listOf(flaggedByEspn, flaggedByBrazil, plain)
        assertEquals(listOf("a", "b"), filterPrimeGames(all, true, prime).map { it.id })
        assertEquals(3, filterPrimeGames(all, false, prime).size)

        val next = nextPrimeBrazilGame(prime, "20261227")
        assertNotNull(next)
        assertEquals("20261229", next!!.dayKey)
        assertEquals("heat", next.awayNick)
        assertEquals("mavericks", next.homeNick)
        assertNull(nextPrimeBrazilGame(prime, "20270430"))
    }

    @Test fun `picker millis and day window behave in utc dates`() {
        val date = LocalDate.of(2026, 12, 29)
        assertEquals(date, pickerMillisToLocalDate(localDateToPickerMillis(date)))
        assertEquals(date, pickerMillisToLocalDate(1798502400000L)) // 2026-12-29T00:00Z
        val window = dayWindow(date)
        assertEquals(7, window.size)
        assertEquals(date, window[3])
        assertEquals(LocalDate.of(2026, 12, 26), window.first())
        assertEquals(LocalDate.of(2027, 1, 1), window.last())
    }
}
