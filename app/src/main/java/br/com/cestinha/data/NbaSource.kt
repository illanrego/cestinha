package br.com.cestinha.data

interface NbaSource {
    suspend fun scoreboard(dayKey: String): Fetched<Scoreboard>
    suspend fun gameDetail(eventId: String): Fetched<GameDetail>
    suspend fun teams(): Fetched<List<Team>>
    suspend fun roster(abbreviation: String): Fetched<Roster>
    suspend fun schedule(abbreviation: String): Fetched<TeamSchedule>
    suspend fun standings(): Fetched<Standings>
    suspend fun divisions(): Fetched<List<DivisionStandings>>
    suspend fun season(year: Int): Fetched<SeasonInfo>
    suspend fun news(): Fetched<List<NewsArticle>>
    suspend fun primeBrazilGames(): Fetched<List<PrimeBrazilGame>>

    fun parseScoreboard(raw: String): Scoreboard
    fun parseGameDetail(raw: String): GameDetail
    fun parseTeams(raw: String): List<Team>
    fun parseRoster(raw: String): Roster
    fun parseSchedule(raw: String, abbreviation: String): TeamSchedule
    fun parseStandings(raw: String): Standings
    fun parseDivisions(raw: String): List<DivisionStandings>
    fun parseSeason(raw: String): SeasonInfo
    fun parseNews(raw: String): List<NewsArticle>
    fun parsePrimeBrazil(raw: String): List<PrimeBrazilGame>
}
