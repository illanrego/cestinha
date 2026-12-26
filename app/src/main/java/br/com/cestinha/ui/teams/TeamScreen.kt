package br.com.cestinha.ui.teams

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.cestinha.R
import br.com.cestinha.data.Game
import br.com.cestinha.data.Roster
import br.com.cestinha.data.RosterPlayer
import br.com.cestinha.data.Team
import br.com.cestinha.data.PrimeBrazilGame
import br.com.cestinha.data.isPrime
import br.com.cestinha.data.formatHeightMetres
import br.com.cestinha.data.formatWinPercentage
import br.com.cestinha.data.formatGamesBehind
import br.com.cestinha.data.formatDecimal
import br.com.cestinha.data.formatTipOff
import br.com.cestinha.data.ordinal
import br.com.cestinha.data.readableForeground
import br.com.cestinha.data.splitSchedule
import br.com.cestinha.ui.LocalFavorites
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.components.AppIcons
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.components.TeamLogo
import br.com.cestinha.ui.components.PrimeVideoBadge
import br.com.cestinha.ui.components.color
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.SurfaceHigh
import br.com.cestinha.ui.theme.TextMuted
import br.com.cestinha.ui.theme.Win
import java.time.ZoneId
import br.com.cestinha.ui.appLocale
import br.com.cestinha.ui.scheduleDate

@Composable
fun TeamScreen(viewModel: TeamViewModel, onBack: () -> Unit, onGame: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val primeBrazil by viewModel.primeBrazil.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(content?.data?.team?.displayName ?: stringResource(R.string.teams), style = MaterialTheme.typography.titleMedium)
        }
        DataNotices(content?.stale == true, content?.staleAt, content?.refreshFailed == true, Modifier.padding(horizontal = 20.dp))
        AnimatedContent(
            targetState = when (state) { UiState.Loading -> 0; is UiState.Error -> 1; is UiState.Content -> 2 },
            transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "team-content", modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) { branch ->
            when (branch) {
                0 -> SkeletonCards(Modifier.padding(20.dp))
                1 -> ErrorCard(viewModel::retry, Modifier.padding(20.dp))
                else -> content?.data?.let { page ->
                    val favorites = LocalFavorites.current
                    Column(Modifier.fillMaxSize()) {
                        TeamHeader(
                            page.team,
                            isFavorite = page.team.id in favorites.ids,
                            onToggleFavorite = { favorites.toggleFavorite(page.team.id) },
                        )
                        SegmentedTabs(tab) { tab = it }
                        if (tab == 0) ScheduleTab(page, onGame, primeBrazil) else RosterTab(page.roster)
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamHeader(team: Team, isFavorite: Boolean, onToggleFavorite: () -> Unit) {
    val foreground = Color(0xFF000000 or readableForeground(br.com.cestinha.data.normalizedTeamColor(team.color)).toLong())
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(team.color()).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TeamLogo(team, 64.dp)
        Column(Modifier.weight(1f)) {
            Text(team.location, color = foreground.copy(alpha = 0.72f), fontSize = 13.sp)
            Text(team.name, color = foreground, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (isFavorite) AppIcons.Star else AppIcons.StarOutline,
                contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                tint = foreground,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun SegmentedTabs(selected: Int, onSelected: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(20.dp).clip(CircleShape).background(Surface), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(R.string.games, R.string.roster).forEachIndexed { index, label ->
            Text(
                stringResource(label),
                modifier = Modifier.weight(1f).clip(CircleShape).background(if (selected == index) Accent else Color.Transparent)
                    .clickable { onSelected(index) }.padding(vertical = 11.dp),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.SemiBold,
                color = if (selected == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ScheduleTab(page: TeamPage, onGame: (String) -> Unit, primeBrazil: List<PrimeBrazilGame>) {
    val team = page.team
    val games = page.schedule?.games.orEmpty()
    val (upcoming, results) = splitSchedule(games)
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (page.standing != null) item { ClassificationCard(page) }
        item { SectionTitle(stringResource(R.string.upcoming)) }
        if (upcoming.isEmpty()) item { EmptyLine(stringResource(R.string.no_upcoming)) }
        items(upcoming, key = { "next-${it.id}" }) { ScheduleRow(team, it, onGame, primeBrazil) }
        item { SectionTitle(stringResource(R.string.results), Modifier.padding(top = 10.dp)) }
        if (results.isEmpty()) item { EmptyLine(stringResource(R.string.no_results)) }
        items(results, key = { "result-${it.id}" }) { ScheduleRow(team, it, onGame, primeBrazil) }
    }
}

@Composable
private fun ScheduleRow(selectedTeam: Team, game: Game, onGame: (String) -> Unit, primeBrazil: List<PrimeBrazilGame>) {
    val selected = game.competitors.firstOrNull { it.team.id == selectedTeam.id || it.team.abbreviation == selectedTeam.abbreviation }
    val opponent = game.competitors.firstOrNull { it !== selected } ?: return
    val marker = if (selected?.homeAway == "home") stringResource(R.string.versus) else stringResource(R.string.at)
    val locale = appLocale()
    val date = stringResource(R.string.schedule_date_time, scheduleDate(game.start, locale), formatTipOff(game.start, locale))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).clickable { onGame(game.id) }.padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(marker, color = TextMuted, modifier = Modifier.width(28.dp))
            TeamLogo(opponent.team, 34.dp)
            Text(opponent.team.abbreviation, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 10.dp))
            if (game.status.isPost && selected != null) {
                val won = selected.winner
                Text(stringResource(if (won) R.string.win_short else R.string.loss_short), modifier = Modifier.clip(CircleShape).background(if (won) Win.copy(alpha = 0.18f) else MaterialTheme.colorScheme.error.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 4.dp), color = if (won) Win else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.score_pair, selected.score ?: "—", opponent.score ?: "—"), style = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
            }
        }
        Row(Modifier.padding(start = 62.dp, top = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(date, color = TextMuted, fontSize = 12.sp)
            if (game.isPrime(primeBrazil)) PrimeVideoBadge()
        }
    }
}

@Composable
private fun ClassificationCard(page: TeamPage) {
    val entry = page.standing ?: return
    val locale = appLocale()
    val division = page.division?.name.orEmpty()
    val divisionLabel = when (division.lowercase()) {
        "atlantic" -> stringResource(R.string.division_atlantic)
        "central" -> stringResource(R.string.division_central)
        "southeast" -> stringResource(R.string.division_southeast)
        "northwest" -> stringResource(R.string.division_northwest)
        "pacific" -> stringResource(R.string.division_pacific)
        "southwest" -> stringResource(R.string.division_southwest)
        else -> division
    }
    val conferenceLabel = stringResource(if (page.conferenceAbbreviation == "West") R.string.west else R.string.east)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(stringResource(R.string.classification), style = MaterialTheme.typography.titleMedium)
        val divisionText = page.division?.let { div ->
            page.divisionRank?.let { rank ->
                stringResource(R.string.classification_positions, ordinal(entry.seed, locale), conferenceLabel, ordinal(rank, locale), divisionLabel)
            }
        }
        Text(divisionText ?: stringResource(R.string.classification_conference, ordinal(entry.seed, locale), conferenceLabel), fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.classification_record, entry.wins, entry.losses, formatWinPercentage(entry.wins, entry.losses, locale), formatGamesBehind(entry.gamesBehind, locale)), color = TextMuted, fontSize = 13.sp)
        Text(stringResource(R.string.classification_splits, entry.homeRecord, entry.roadRecord, entry.lastTen, entry.streak), color = TextMuted, fontSize = 13.sp)
        Text(stringResource(R.string.classification_scoring, formatDecimal(entry.pointsFor, locale), formatDecimal(entry.pointsAgainst, locale), formatDecimal(entry.differential, locale, signed = true)), color = TextMuted, fontSize = 13.sp)
    }
}

@Composable
private fun RosterTab(roster: Roster?) {
    val players = roster?.players.orEmpty()
    val groups = listOf(
        R.string.guard to players.filter { it.position.startsWith("G") || it.position == "PG" },
        R.string.forward to players.filter { it.position.startsWith("F") || it.position == "SF" || it.position == "PF" },
        R.string.center to players.filter { it.position.startsWith("C") },
    )
    LazyColumn(
        state = rememberLazyListState(), modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        roster?.coach?.let { coach -> item { InfoCard(stringResource(R.string.coach), coach) } }
        groups.forEach { (label, entries) ->
            if (entries.isNotEmpty()) {
                item { SectionTitle(stringResource(label), Modifier.padding(top = 8.dp)) }
                items(entries, key = RosterPlayer::id) { PlayerCard(it) }
            }
        }
    }
}

@Composable
private fun PlayerCard(player: RosterPlayer) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(SurfaceHigh), contentAlignment = Alignment.Center) {
            Text(player.jersey, fontWeight = FontWeight.Bold)
            player.headshot?.let { coil3.compose.AsyncImage(it, player.displayName, Modifier.fillMaxSize()) }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(player.displayName, fontWeight = FontWeight.SemiBold)
            val position = when {
                player.position.startsWith("G") -> stringResource(R.string.guard)
                player.position.startsWith("C") -> stringResource(R.string.center)
                else -> stringResource(R.string.forward)
            }
            val pieces = listOfNotNull(position, player.age?.let { pluralStringResource(R.plurals.age_years, it, it) }, formatHeightMetres(player.heightInches, appLocale()))
            Text(pieces.joinToString(" · "), color = TextMuted, fontSize = 12.sp)
        }
        if (player.jersey.isNotBlank()) Text(stringResource(R.string.jersey_number, player.jersey), color = TextMuted)
    }
}

@Composable private fun SectionTitle(text: String, modifier: Modifier = Modifier) { Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier) }
@Composable private fun EmptyLine(text: String) { Text(text, color = TextMuted, modifier = Modifier.padding(vertical = 12.dp)) }
@Composable private fun InfoCard(label: String, value: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).padding(14.dp)) {
        Text(label, color = TextMuted, modifier = Modifier.width(80.dp)); Text(value, fontWeight = FontWeight.SemiBold)
    }
}
