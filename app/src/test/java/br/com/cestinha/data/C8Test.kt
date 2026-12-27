package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class C8Test {
    private val brt = ZoneId.of("America/Sao_Paulo")

    private fun watch(
        id: String = "g1",
        startIso: String = "2026-12-28T01:30:00Z",
        reminderIso: String = "2026-12-28T01:00:00Z",
    ) = WatchGame(
        eventId = id,
        startEpochMs = Instant.parse(startIso).toEpochMilli(),
        awayName = "Minnesota Timberwolves",
        homeName = "Golden State Warriors",
        awayAbbr = "MIN",
        homeAbbr = "GS",
        reminderAtEpochMs = Instant.parse(reminderIso).toEpochMilli(),
    )

    @Test fun `lead reminder is computed from tip-off and settings only accept offered leads`() {
        val start = Instant.parse("2026-12-28T01:30:00Z").toEpochMilli()
        assertEquals(start - 30 * 60_000L, reminderForLead(start, 30))
        assertEquals(start - 120 * 60_000L, reminderForLead(start, 120))
        assertEquals(start, reminderForLead(start, 0))
        assertEquals(30, SettingsStore.normalizeLead(45))
        assertEquals(30, SettingsStore.normalizeLead(0))
        for (lead in REMINDER_LEAD_OPTIONS) assertEquals(lead, SettingsStore.normalizeLead(lead))
        assertEquals(ThemeMode.LIGHT, ThemeMode.from("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.from("dark"))
        assertEquals(ThemeMode.DARK, ThemeMode.from(null))
        assertEquals(ThemeMode.DARK, ThemeMode.from("sepia"))
    }

    @Test fun `clock reminder uses the game local day and never lands after tip-off`() {
        val start = Instant.parse("2026-12-28T01:30:00Z").toEpochMilli() // 22:30 BRT, 27 Dec
        assertEquals(Instant.parse("2026-12-28T01:00:00Z").toEpochMilli(), reminderAtClock(start, 22, 0, brt))
        assertEquals(Instant.parse("2026-12-27T23:00:00Z").toEpochMilli(), reminderAtClock(start, 20, 0, brt))
        // 23:00 BRT is after the 22:30 tip-off: clamped to one minute before it.
        assertEquals(start - 60_000L, reminderAtClock(start, 23, 0, brt))
        assertEquals(start - 60_000L, reminderAtClock(start, 22, 30, brt))
    }

    @Test fun `watch alerts fire once in the window after the reminder and before tip-off`() {
        val game = watch() // reminder 01:00Z, tip 01:30Z
        val key = watchKey(game)
        assertTrue(buildWatchAlerts(listOf(game), emptySet(), Instant.parse("2026-12-28T00:59:00Z").toEpochMilli()).isEmpty())
        assertEquals(1, buildWatchAlerts(listOf(game), emptySet(), Instant.parse("2026-12-28T01:00:00Z").toEpochMilli()).size)
        assertEquals(1, buildWatchAlerts(listOf(game), emptySet(), Instant.parse("2026-12-28T01:29:59Z").toEpochMilli()).size)
        assertTrue(buildWatchAlerts(listOf(game), emptySet(), Instant.parse("2026-12-28T01:30:00Z").toEpochMilli()).isEmpty())
        assertTrue(buildWatchAlerts(listOf(game), setOf(key), Instant.parse("2026-12-28T01:10:00Z").toEpochMilli()).isEmpty())
        val atSameMoment = buildWatchAlerts(listOf(game), emptySet(), Instant.parse("2026-12-28T01:10:00Z").toEpochMilli())
        assertEquals(key, atSameMoment.single().key)
    }

    @Test fun `watch alerts from several games are ordered by tip-off`() {
        val later = watch(id = "late", startIso = "2026-12-28T03:00:00Z", reminderIso = "2026-12-28T02:30:00Z")
        val earlier = watch(id = "early")
        val due = Instant.parse("2026-12-28T02:45:00Z").toEpochMilli()
        // early already started at 01:30Z, so only the late game is still pending.
        assertEquals(listOf("late"), buildWatchAlerts(listOf(later, earlier), emptySet(), due).map { it.game.eventId })
        val beforeBoth = Instant.parse("2026-12-28T01:05:00Z").toEpochMilli()
        assertEquals(listOf("early"), buildWatchAlerts(listOf(later, earlier), emptySet(), beforeBoth).map { it.game.eventId })
    }

    @Test fun `changing the reminder creates a new alert key`() {
        val game = watch()
        val changed = game.copy(reminderAtEpochMs = game.startEpochMs - 15 * 60_000L)
        assertTrue(watchKey(game) != watchKey(changed))
        val notified = setOf(watchKey(game))
        val due = Instant.parse("2026-12-28T01:20:00Z").toEpochMilli()
        assertEquals(listOf(watchKey(changed)), buildWatchAlerts(listOf(changed), notified, due).map { it.key })
    }

    @Test fun `watchlist codec round-trips, sorts, dedupes and survives garbage`() {
        val second = watch(id = "b", startIso = "2026-12-29T01:00:00Z", reminderIso = "2026-12-29T00:30:00Z")
        val first = watch(id = "a")
        val encoded = encodeWatchlist(listOf(second, first, first))
        val decoded = decodeWatchlist(encoded)
        assertEquals(listOf("a", "b"), decoded.map { it.eventId })
        assertEquals(first.copy(reminderAtEpochMs = first.reminderAtEpochMs), decoded.first())
        assertEquals(second.awayName, decoded.last().awayName)
        assertTrue(decodeWatchlist(null).isEmpty())
        assertTrue(decodeWatchlist("").isEmpty())
        assertTrue(decodeWatchlist("not json").isEmpty())
        assertTrue(decodeWatchlist("""[{"id":"x","start":"nope","reminder":1}]""").isEmpty())
        assertTrue(decodeWatchlist("""[{"start":1,"reminder":2}]""").isEmpty())
    }
}
