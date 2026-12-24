package br.com.cestinha.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.math.floor

class EspnParser(
    private val json: Json = Json { ignoreUnknownKeys = true; coerceInputValues = true },
) {
    fun scoreboard(raw: String): Scoreboard {
        val root = root(raw)
        val events = root.array("events").mapNotNull { event(it.obj(), summary = false) }
        return Scoreboard(events)
    }

    fun detail(raw: String): GameDetail {
        val root = root(raw)
        val header = root.obj("header")
        val competition = header.array("competitions").firstOrNull()?.obj()
            ?: error("Summary has no competition")
        val info = root.obj("gameInfo")
        val game = summaryGame(header, competition).copy(venue = info.obj("venue").nullableString("fullName"))
        val teamById = game.competitors.associate { it.team.id to it.team }

        val teamStats = root.obj("boxscore").array("teams").associate { item ->
            val obj = item.obj()
            val id = obj.obj("team").string("id")
            val values = obj.array("statistics").associate { stat ->
                stat.obj().string("name") to stat.obj().string("displayValue")
            }
            id to TeamStats(
                fieldGoalPct = values["fieldGoalPct"] ?: "—",
                threePointPct = values["threePointFieldGoalPct"] ?: "—",
                rebounds = values["totalRebounds"] ?: "—",
                assists = values["assists"] ?: "—",
                turnovers = values["totalTurnovers"] ?: "—",
            )
        }

        val playersById = root.obj("boxscore").array("players").associate { item ->
            val obj = item.obj()
            val id = obj.obj("team").string("id")
            val block = obj.array("statistics").firstOrNull()?.obj() ?: JsonObject(emptyMap())
            val names = block.array("names").map { it.text() }
            val players = block.array("athletes").map { athleteItem ->
                val row = athleteItem.obj()
                val athlete = row.obj("athlete")
                val statValues = row.array("stats").map { it.text() }
                val dnp = row.bool("didNotPlay") || statValues.isEmpty()
                PlayerLine(
                    name = athlete.string("displayName", athlete.string("shortName")),
                    shortName = athlete.string("shortName", athlete.string("displayName")),
                    jersey = athlete.string("jersey"),
                    position = athlete.obj("position").string("abbreviation"),
                    headshot = athlete.obj("headshot").nullableString("href"),
                    starter = row.bool("starter"),
                    didNotPlay = dnp,
                    dnpReason = row.nullableString("reason").takeIf { dnp },
                    stats = names.mapIndexedNotNull { index, name ->
                        statValues.getOrNull(index)?.let { name to it }
                    }.toMap(),
                )
            }.sortedWith(compareByDescending<PlayerLine> { it.starter }.thenBy { it.didNotPlay })
            id to players
        }

        val boxes = game.competitors.mapNotNull { competitor ->
            val id = competitor.team.id
            if (playersById[id] == null && teamStats[id] == null) null
            else TeamBoxscore(competitor.team, playersById[id].orEmpty(), teamStats[id])
        }

        val leaders = root.array("leaders").mapNotNull { item ->
            val obj = item.obj()
            val id = obj.obj("team").string("id")
            val team = teamById[id] ?: return@mapNotNull null
            val entries = obj.array("leaders").mapNotNull { categoryItem ->
                val category = categoryItem.obj()
                val name = category.string("name")
                if (name !in setOf("points", "rebounds", "assists")) return@mapNotNull null
                val top = category.array("leaders").firstOrNull()?.obj() ?: return@mapNotNull null
                Leader(name, top.obj("athlete").string("displayName"), top.string("displayValue"))
            }
            TeamLeaders(team, entries)
        }

        val winProbability = root.array("winprobability").lastOrNull()?.obj()
            ?.element("homeWinPercentage")?.primitive()?.doubleOrNull
            ?.takeIf(Double::isFinite)?.coerceIn(0.0, 1.0)
        val injuries = root.array("injuries").mapNotNull { teamItem ->
            val block = teamItem.obj()
            val injuryTeam = block.obj("team")
            val players = block.array("injuries").mapNotNull { injuryItem ->
                val injury = injuryItem.obj()
                val name = injury.obj("athlete").string("displayName").trim()
                if (name.isBlank()) return@mapNotNull null
                Injury(
                    displayName = name,
                    status = (injury.nullableString("status") ?: injury.obj("type").nullableString("description")).orEmpty().trim(),
                    detail = injury.obj("details").nullableString("detail").orEmpty().trim(),
                )
            }
            if (players.isEmpty()) null else TeamInjuries(
                teamId = injuryTeam.string("id"),
                teamAbbreviation = injuryTeam.string("abbreviation"),
                players = players,
            )
        }

        return GameDetail(game, boxes, leaders, info.nullableString("attendance"), winProbability, injuries)
    }

    fun teams(raw: String): List<Team> {
        val root = root(raw)
        return root.array("sports").firstOrNull()?.obj()?.array("leagues")?.firstOrNull()?.obj()
            ?.array("teams").orEmpty().map { team(it.obj().obj("team")) }
            .filter { it.id.isNotBlank() }
    }

    fun roster(raw: String): Roster {
        val root = root(raw)
        val players = root.array("athletes").map { item ->
            val athlete = item.obj()
            RosterPlayer(
                id = athlete.string("id"),
                displayName = athlete.string("displayName"),
                shortName = athlete.string("shortName", athlete.string("displayName")),
                jersey = athlete.string("jersey"),
                position = athlete.obj("position").string("abbreviation"),
                positionName = athlete.obj("position").string("displayName"),
                headshot = athlete.obj("headshot").nullableString("href"),
                age = athlete.element("age")?.primitive()?.intOrNull,
                heightInches = athlete.element("height")?.primitive()?.doubleOrNull,
            )
        }
        val coach = root.array("coach").firstOrNull()?.obj()?.let {
            listOf(it.string("firstName"), it.string("lastName")).filter(String::isNotBlank).joinToString(" ")
        }?.takeIf(String::isNotBlank)
        return Roster(players, coach)
    }

    fun schedule(raw: String, abbreviation: String): TeamSchedule {
        val root = root(raw)
        return TeamSchedule(abbreviation, root.array("events").mapNotNull { event(it.obj(), summary = false) })
    }

    fun standings(raw: String): Standings {
        val root = root(raw)
        val children = root["children"] as? JsonArray ?: error("Standings has no conferences")
        val conferences = children.mapNotNull { item ->
            val conference = item as? JsonObject ?: return@mapNotNull null
            val entries = conference.obj("standings").array("entries").mapNotNull { entryItem ->
                standingEntry(entryItem as? JsonObject ?: return@mapNotNull null)
            }
            val seedCounts = entries.groupingBy(StandingEntry::seed).eachCount()
            ConferenceStandings(
                name = conference.string("name"),
                abbreviation = conference.string("abbreviation"),
                entries = entries.filter { it.seed in 1..15 && seedCounts[it.seed] == 1 }.sortedBy(StandingEntry::seed),
            )
        }
        return Standings(
            season = root.obj("season").nullableString("displayName"),
            conferences = conferences,
            seasonYear = root.obj("season").element("year")?.primitive()?.intOrNull,
        )
    }

    fun divisions(raw: String): List<DivisionStandings> {
        val root = root(raw)
        val conferences = root["children"] as? JsonArray ?: error("Division standings has no conferences")
        return conferences.flatMap { conferenceItem ->
            val conference = conferenceItem.obj()
            conference.array("children").mapNotNull { divisionItem ->
                val division = divisionItem.obj()
                val entries = division.obj("standings").array("entries").mapNotNull { standingEntry(it.obj()) }
                DivisionStandings(
                    name = division.string("name"),
                    abbreviation = division.string("abbreviation"),
                    conferenceAbbreviation = conference.string("abbreviation"),
                    entries = divisionPositions(entries),
                ).takeIf { it.name.isNotBlank() }
            }
        }
    }

    fun season(raw: String): SeasonInfo {
        val envelope = root(raw)
        if (!envelope.containsKey("regular") || !envelope.containsKey("playIn") || !envelope.containsKey("playoffs")) {
            error("Malformed season envelope")
        }
        fun dates(key: String): Pair<java.time.Instant?, java.time.Instant?> {
            val payload = envelope[key] as? JsonObject ?: error("Malformed season envelope: $key")
            fun parsed(field: String): java.time.Instant? = payload.nullableString(field)?.takeIf(String::isNotBlank)?.let(::parseEspnInstant)
            return parsed("startDate") to parsed("endDate")
        }
        val regular = dates("regular")
        val playIn = dates("playIn")
        val playoffs = dates("playoffs")
        return SeasonInfo(regular.first, regular.second, playIn.first, playIn.second, playoffs.first, playoffs.second)
    }

    fun news(raw: String): List<NewsArticle> {
        val root = root(raw)
        if (!root.containsKey("articles")) error("Malformed news payload")
        return root.array("articles").mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val headline = item.nullableString("headline")?.trim()?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
            val image = item.array("images").mapNotNull { it as? JsonObject }.firstOrNull()
            NewsArticle(
                id = item.nullableString("id")?.takeIf(String::isNotBlank) ?: headline,
                headline = headline,
                description = item.nullableString("description")?.trim().orEmpty(),
                published = item.nullableString("published")?.takeIf(String::isNotBlank)
                    ?.let { runCatching { parseEspnInstant(it) }.getOrNull() },
                imageUrl = image?.nullableString("url")?.takeIf(String::isNotBlank),
                link = item.obj("links").obj("web").nullableString("href")?.takeIf(String::isNotBlank),
            )
        }
    }

    fun seasonEnvelope(regular: String, playIn: String, playoffs: String): String = buildJsonObject {
        put("regular", json.parseToJsonElement(regular))
        put("playIn", json.parseToJsonElement(playIn))
        put("playoffs", json.parseToJsonElement(playoffs))
    }.toString()

    private fun standingEntry(obj: JsonObject): StandingEntry? {
        val stats = obj.array("stats").mapNotNull { element ->
            val stat = element as? JsonObject ?: return@mapNotNull null
            stat.nullableString("name")?.let { it to stat }
        }.toMap()
        val seed = integralStat(stats["playoffSeed"]) ?: return null
        if (seed !in 1..15) return null
        val wins = integralStat(stats["wins"]) ?: 0
        val losses = integralStat(stats["losses"]) ?: 0
        fun display(name: String): String = stats[name]?.nullableString("displayValue").orEmpty()
        fun number(name: String): Double? = stats[name]?.element("value")?.primitive()?.doubleOrNull
            ?: display(name).trim().replace(',', '.').removePrefix("+").toDoubleOrNull()
        val team = team(obj.obj("team"))
        if (team.id.isBlank() || team.abbreviation.isBlank()) return null
        return StandingEntry(
            seed = seed,
            team = team,
            wins = wins,
            losses = losses,
            winPctValue = number("winPercent"),
            gamesBehind = display("gamesBehind").takeUnless { it.isBlank() || it == "-" }?.replace(',', '.')?.toDoubleOrNull(),
            streak = display("streak"),
            lastTen = display("Last Ten Games"),
            homeRecord = display("Home"),
            roadRecord = display("Road"),
            pointsFor = number("avgPointsFor"),
            pointsAgainst = number("avgPointsAgainst"),
            differential = number("differential"),
        )
    }

    private fun integralStat(stat: JsonObject?): Int? =
        parseIntegralNumber(stat?.element("value")?.primitive()?.contentOrNull)
            ?: parseIntegralNumber(stat?.nullableString("displayValue"))

    private fun event(obj: JsonObject, summary: Boolean): Game? {
        val competition = obj.array("competitions").firstOrNull()?.obj() ?: return null
        val startText = obj.nullableString("date") ?: competition.nullableString("date") ?: return null
        val statusObj = if (summary) competition.obj("status") else obj.nullableObject("status") ?: competition.obj("status")
        val status = status(statusObj)
        val competitors = competition.array("competitors").map { competitor(it.obj(), status, summary) }
        return Game(
            id = obj.string("id"),
            start = parseEspnInstant(startText),
            status = status,
            competitors = competitors,
            venue = competition.obj("venue").nullableString("fullName"),
            broadcasts = broadcasts(competition),
        )
    }

    private fun summaryGame(header: JsonObject, competition: JsonObject): Game {
        val status = status(competition.obj("status"))
        val competitors = competition.array("competitors").map { competitor(it.obj(), status, summary = true) }
        return Game(
            id = header.string("id"),
            start = parseEspnInstant(competition.string("date")),
            status = status,
            competitors = competitors,
            venue = null,
            broadcasts = broadcasts(competition),
        )
    }

    private fun broadcasts(competition: JsonObject): List<String> = competition.array("broadcasts")
        .flatMap { element ->
            val item = element.obj()
            item.array("names").map(JsonElement::text) + listOfNotNull(
                item.obj("media").nullableString("shortName"),
                item.nullableString("shortName"),
            )
        }
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()

    private fun competitor(obj: JsonObject, status: GameStatus, summary: Boolean): Competitor {
        val team = team(obj.obj("team"))
        val recordsKey = if (summary) "record" else "records"
        val record = obj.array(recordsKey).firstOrNull { it.obj().string("type") == "total" }?.obj()?.nullableString("summary")
        return Competitor(
            team = team,
            homeAway = obj.string("homeAway"),
            score = score(obj.element("score")).takeUnless { status.isPre },
            winner = obj.bool("winner"),
            record = record,
            linescores = obj.array("linescores").map { it.obj().string("displayValue") }.take(competitorPeriodCap(obj)),
        )
    }

    private fun competitorPeriodCap(obj: JsonObject): Int = obj.array("linescores").size.coerceAtMost(12)

    private fun status(obj: JsonObject): GameStatus {
        val type = obj.obj("type")
        return GameStatus(
            name = type.string("name"),
            state = type.string("state"),
            completed = type.bool("completed"),
            period = obj.element("period")?.primitive()?.intOrNull ?: 0,
            clock = obj.string("displayClock"),
        )
    }

    internal fun team(obj: JsonObject): Team {
        val display = obj.string("displayName")
        val name = obj.string("name", display.substringAfterLast(' ', display))
        return Team(
            id = obj.string("id"),
            abbreviation = obj.string("abbreviation"),
            displayName = display,
            shortName = obj.string("shortDisplayName", name),
            name = name,
            location = obj.string("location", display.removeSuffix(" $name")),
            color = obj.string("color"),
            alternateColor = obj.string("alternateColor"),
            logo = obj.nullableString("logo") ?: obj.array("logos").firstOrNull()?.obj()?.nullableString("href"),
        )
    }

    private fun score(element: JsonElement?): String? = when (element) {
        null, JsonNull -> null
        is JsonPrimitive -> element.contentOrNull
        is JsonObject -> element.nullableString("displayValue")
            ?: element.element("value")?.primitive()?.contentOrNull
        else -> null
    }

    private fun root(raw: String): JsonObject = json.parseToJsonElement(raw).jsonObject
}

internal fun parseIntegralNumber(raw: String?): Int? {
    val value = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val number = value.toDoubleOrNull() ?: return null
    if (!number.isFinite() || number < 0.0 || number > Int.MAX_VALUE || floor(number) != number) return null
    return number.toInt()
}

private fun JsonObject.element(key: String): JsonElement? = this[key]
private fun JsonObject.obj(key: String): JsonObject = (this[key] as? JsonObject) ?: JsonObject(emptyMap())
private fun JsonObject.nullableObject(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.array(key: String): JsonArray = (this[key] as? JsonArray) ?: JsonArray(emptyList())
private fun JsonObject.string(key: String, default: String = ""): String = nullableString(key) ?: default
private fun JsonObject.nullableString(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.bool(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull ?: false
private fun JsonElement.obj(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())
private fun JsonElement.primitive(): JsonPrimitive? = this as? JsonPrimitive
private fun JsonElement.text(): String = (this as? JsonPrimitive)?.contentOrNull.orEmpty()
