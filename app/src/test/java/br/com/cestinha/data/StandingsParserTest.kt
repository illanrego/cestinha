package br.com.cestinha.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class StandingsParserTest {
    private val parser = EspnParser()

    @Test fun `standings fixture maps conferences in numeric seed order`() {
        val standings = parser.standings(fixture())
        assertEquals("2026-27", standings.season)
        assertEquals(2, standings.conferences.size)
        standings.conferences.forEach { conference ->
            assertEquals(15, conference.entries.size)
            assertEquals((1..15).toList(), conference.entries.map(StandingEntry::seed))
        }
        val east = standings.conferences.first { it.abbreviation == "East" }
        val bos = east.entries.first()
        assertEquals("BOS", bos.team.abbreviation)
        assertEquals(22, bos.wins)
        assertEquals(8, bos.losses)
        assertNull(bos.gamesBehind)
        assertEquals("73,3%", formatWinPercentage(bos.wins, bos.losses, Locale("pt", "BR")))
        assertEquals(2027, standings.seasonYear)
        assertEquals("12-2", bos.homeRecord)
        assertEquals("10-6", bos.roadRecord)
        assertEquals(113.6, bos.pointsFor!!, 0.0)
        assertEquals(104.5, bos.pointsAgainst!!, 0.0)
        assertEquals(9.1, bos.differential!!, 0.0001)
        assertEquals("W10", bos.streak)
        assertEquals(listOf("NY", "CLE", "CHI", "IND"), east.entries.filter { it.seed in 7..10 }.map { it.team.abbreviation })
        assertTrue(bos.team.logo?.startsWith("https://") == true)
        assertEquals("", bos.team.color)
        assertEquals("", bos.team.alternateColor)
        val west = standings.conferences.first { it.abbreviation == "West" }
        assertEquals("SA", west.entries.first().team.abbreviation)
        assertEquals(26, west.entries.first().wins)
        assertEquals(6, west.entries.first().losses)
    }

    @Test fun `integral stats accept doubles and digit strings`() {
        assertEquals(15, parseIntegralNumber("15.0"))
        assertEquals(22, parseIntegralNumber("22"))
        assertNull(parseIntegralNumber("7.5"))
        val standings = parser.standings(
            standingsJson(
                entryJson("a", "A", "\"2\"", "\"3\"", "\"4\""),
                entryJson("b", "B", "1.0", "5", "6.0"),
                entryJson("c", "C", "3", "7", "8").replace(
                    "{\"name\":\"playoffSeed\",\"value\":3}",
                    "{\"name\":\"playoffSeed\",\"displayValue\":\"3\"}",
                ),
            )
        )
        assertEquals(listOf(1, 2, 3), standings.conferences.single().entries.map { it.seed })
        assertEquals(5, standings.conferences.single().entries.first().wins)
        assertEquals(6, standings.conferences.single().entries.first().losses)
    }

    @Test fun `optional fields default and last ten uses exact stat name`() {
        val raw = standingsJson(
            entryJson("a", "AAA", "1", "0", "0", includeLogo = false, extraStats =
                """,{"name":"lastTenGames","displayValue":"wrong"},{"name":"Last Ten Games","displayValue":"7-3"}"""),
            includeSeason = false,
        )
        val standings = parser.standings(raw)
        val entry = standings.conferences.single().entries.single()
        assertNull(standings.season)
        assertNull(entry.team.logo)
        assertNull(entry.winPctValue)
        assertNull(entry.gamesBehind)
        assertEquals("7-3", entry.lastTen)
        assertEquals("AAA", entry.team.shortName)
    }

    @Test fun `conference entry and stat order are irrelevant`() {
        val root = Json.parseToJsonElement(fixture()).jsonObject
        val shuffledConferences = root.getValue("children").jsonArray.reversed().map { childElement ->
            val child = childElement.jsonObject
            val standings = child.getValue("standings").jsonObject
            val entries = standings.getValue("entries").jsonArray.reversed().map { entryElement ->
                val entry = entryElement.jsonObject
                JsonObject(entry + ("stats" to JsonArray(entry.getValue("stats").jsonArray.reversed())))
            }
            JsonObject(child + ("standings" to JsonObject(standings + ("entries" to JsonArray(entries)))))
        }
        val raw = JsonObject(root + ("children" to JsonArray(shuffledConferences))).toString()
        val parsed = parser.standings(raw)
        assertEquals(listOf("West", "East"), parsed.conferences.map { it.abbreviation })
        parsed.conferences.forEach { assertEquals((1..15).toList(), it.entries.map(StandingEntry::seed)) }
        assertEquals("10-0", parsed.conferences.first { it.abbreviation == "East" }.entries.first().lastTen)
    }

    @Test fun `invalid and duplicate seeds are omitted from table data`() {
        val raw = standingsJson(
            entryJson("a", "A", "1", "1", "0"),
            entryJson("b", "B", "1", "1", "0"),
            entryJson("c", "C", "2", "1", "0"),
            entryJson("d", "D", "16", "1", "0"),
            entryJson("e", "E", "bad", "1", "0"),
        )
        val entries = parser.standings(raw).conferences.single().entries
        assertEquals(listOf(2), entries.map(StandingEntry::seed))
    }

    @Test(expected = Exception::class) fun `missing standings structure is malformed`() {
        parser.standings("{}")
    }

    @Test fun `standings endpoint uses the web API host`() {
        assertEquals("https://site.web.api.espn.com/apis/v2/sports/basketball/nba/standings", STANDINGS_URL)
        assertFalse(STANDINGS_URL.contains("site.api.espn.com"))
    }

    private fun fixture(): String = checkNotNull(javaClass.classLoader?.getResource("fixtures/standings.json")).readText()

    private fun standingsJson(vararg entries: String, includeSeason: Boolean = true): String =
        """{${if (includeSeason) "\"season\":{\"displayName\":\"Test\"}," else ""}"children":[{"name":"Eastern Conference","abbreviation":"East","standings":{"entries":[${entries.joinToString()}]}}]}"""

    private fun entryJson(
        id: String,
        abbreviation: String,
        seed: String,
        wins: String,
        losses: String,
        includeLogo: Boolean = true,
        extraStats: String = "",
    ): String = """{"team":{"id":"$id","abbreviation":"$abbreviation","displayName":"$abbreviation","location":"City","name":"$abbreviation"${if (includeLogo) ",\"logos\":[{\"href\":\"https://logo\"}]" else ""}},"stats":[{"name":"playoffSeed","value":$seed},{"name":"wins","value":$wins},{"name":"losses","value":$losses}$extraStats]}"""
}
