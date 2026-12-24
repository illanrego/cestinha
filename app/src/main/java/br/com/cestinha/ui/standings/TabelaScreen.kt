package br.com.cestinha.ui.standings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import br.com.cestinha.R
import br.com.cestinha.data.ConferenceStandings
import br.com.cestinha.data.PlayoffZone
import br.com.cestinha.data.StandingEntry
import br.com.cestinha.data.Team
import br.com.cestinha.data.playoffZone
import br.com.cestinha.data.SeasonPhase
import br.com.cestinha.data.SeasonInfo
import br.com.cestinha.data.seasonSnapshot
import br.com.cestinha.data.formatWinPercentage
import br.com.cestinha.data.formatGamesBehind
import br.com.cestinha.data.nbaZone
import br.com.cestinha.data.ordinal
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.appLocale
import br.com.cestinha.ui.shortDate
import br.com.cestinha.ui.LocalFavorites
import br.com.cestinha.ui.components.AppIcons
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.components.TeamLogo
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Hairline
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted
import br.com.cestinha.ui.theme.Win

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabelaScreen(
    viewModel: TabelaViewModel,
    onBracket: () -> Unit,
    onTeam: (Team) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selected by viewModel.conference.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    val eastState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val westState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    LifecycleResumeEffect(viewModel) {
        viewModel.recomputeNow()
        onPauseOrDispose { }
    }
    PullToRefreshBox(
        isRefreshing = content?.refreshing == true,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(Modifier.fillMaxSize()) {
            TabelaHeader(content?.data?.standings?.season, onBracket)
            DataNotices(
                stale = content?.stale == true,
                staleAt = content?.staleAt,
                refreshFailed = content?.refreshFailed == true,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            AnimatedContent(
                targetState = when (state) {
                    UiState.Loading -> 0
                    is UiState.Error -> 1
                    is UiState.Content -> 2
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "standings-content",
                modifier = Modifier.fillMaxSize(),
            ) { branch ->
                when (branch) {
                    0 -> SkeletonCards(Modifier.padding(20.dp))
                    1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
                        item { ErrorCard(viewModel::refresh) }
                    }
                    else -> {
                        val conference = content?.data?.standings?.conferences
                            ?.firstOrNull { it.abbreviation == selected.abbreviation }
                        StandingsList(
                            conference = conference,
                            season = content?.data?.season,
                            now = now,
                            selected = selected,
                            onConference = viewModel::selectConference,
                            state = if (selected == ConferenceSelection.EAST) eastState else westState,
                            onTeam = onTeam,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabelaHeader(season: String?, onBracket: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.standings), style = MaterialTheme.typography.headlineLarge)
            Text(
                season?.let { stringResource(R.string.season_value, it) } ?: stringResource(R.string.season),
                color = TextMuted,
            )
        }
        TextButton(onClick = onBracket, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.view_bracket))
        }
    }
}

@Composable
private fun ConferenceTabs(selected: ConferenceSelection, onSelected: (ConferenceSelection) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp).clip(CircleShape).background(Surface),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ConferenceSelection.entries.forEach { conference ->
            val active = selected == conference
            Text(
                text = stringResource(if (conference == ConferenceSelection.EAST) R.string.east else R.string.west),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                    .background(if (active) Accent else Color.Transparent)
                    .clickable { onSelected(conference) }
                    .padding(vertical = 14.dp),
                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ZoneLegend() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        LegendItem(Win, stringResource(R.string.playoffs_range))
        LegendItem(Accent, stringResource(R.string.play_in_range))
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(2.dp)))
        Text(label, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun StandingsList(
    conference: ConferenceStandings?,
    season: SeasonInfo?,
    now: java.time.Instant,
    selected: ConferenceSelection,
    onConference: (ConferenceSelection) -> Unit,
    state: LazyListState,
    onTeam: (Team) -> Unit,
) {
    val entries = conference?.entries.orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
    ) {
        if (season != null) item(key = "season-phase") { SeasonPhaseCard(season, entries, now) }
        item(key = "conference-tabs") { ConferenceTabs(selected, onConference) }
        item(key = "zone-legend") { ZoneLegend() }
        if (entries.isEmpty()) {
            item {
                Box(Modifier.fillParentMaxHeight(0.55f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.standings_unavailable), color = TextMuted)
                }
            }
        }
        items(entries, key = { it.team.id }) { entry ->
            val favorites = LocalFavorites.current
            StandingRow(entry, onTeam, isFavorite = entry.team.id in favorites.ids)
            if (entry.seed == 6 || entry.seed == 10) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            }
        }
    }
}

@Composable
private fun StandingRow(entry: StandingEntry, onTeam: (Team) -> Unit, isFavorite: Boolean = false) {
    val locale = appLocale()
    val zone = playoffZone(entry.seed)
    val zoneLabel = stringResource(
        when (zone) {
            PlayoffZone.PLAYOFFS -> R.string.playoffs_range
            PlayoffZone.PLAY_IN -> R.string.play_in_range
            PlayoffZone.OUT -> R.string.outside_playoffs
        }
    )
    val description = stringResource(
        R.string.standing_row_description,
        ordinal(entry.seed, locale),
        entry.team.displayName,
        entry.wins,
        entry.losses,
        zoneLabel,
    )
    val gamesBehind = formatGamesBehind(entry.gamesBehind, locale)
    val secondary = if (entry.gamesBehind == null) entry.team.location else stringResource(
        R.string.standing_secondary,
        entry.team.location,
        stringResource(R.string.games_behind, gamesBehind),
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onTeam(entry.team) }
            .clearAndSetSemantics { contentDescription = description }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            entry.seed.toString(),
            modifier = Modifier.width(24.dp),
            color = TextMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
        )
        Box(
            Modifier.width(3.dp).height(34.dp).background(
                when (zone) {
                    PlayoffZone.PLAYOFFS -> Win
                    PlayoffZone.PLAY_IN -> Accent
                    PlayoffZone.OUT -> Hairline
                },
                CircleShape,
            )
        )
        Spacer(Modifier.width(9.dp))
        TeamLogo(entry.team, 26.dp, contentDescription = null)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.team.abbreviation, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                if (isFavorite) Icon(AppIcons.Star, contentDescription = null, tint = Accent, modifier = Modifier.padding(start = 4.dp).size(12.dp))
            }
            Text(secondary, color = TextMuted, fontSize = 12.sp, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(58.dp)) {
            Text(
                stringResource(R.string.standing_record, entry.wins, entry.losses),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            )
            Text(formatWinPercentage(entry.wins, entry.losses, locale), color = TextMuted, fontSize = 12.sp, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
        }
    }
}

@Composable
private fun SeasonPhaseCard(info: SeasonInfo, entries: List<StandingEntry>, now: java.time.Instant) {
    val snapshot = seasonSnapshot(info, entries, now, nbaZone)
    if (snapshot.phase == SeasonPhase.UNKNOWN) return
    val locale = appLocale()
    val title = stringResource(when (snapshot.phase) {
        SeasonPhase.PRESEASON -> R.string.phase_preseason
        SeasonPhase.REGULAR -> R.string.phase_regular
        SeasonPhase.PLAY_IN -> R.string.play_in
        SeasonPhase.PLAYOFFS -> R.string.phase_playoffs
        SeasonPhase.OFFSEASON -> R.string.phase_offseason
        SeasonPhase.UNKNOWN -> R.string.season
    })
    Column(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(22.dp)).background(Surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.season_phase), color = TextMuted, style = MaterialTheme.typography.labelSmall)
        Text(title, style = MaterialTheme.typography.titleLarge)
        val regular = stringResource(R.string.phase_regular)
        val playIn = info.playInStart?.let { stringResource(R.string.phase_step, stringResource(R.string.play_in), shortDate(it, locale, nbaZone)) }.orEmpty()
        val playoffs = info.playoffsStart?.let { stringResource(R.string.phase_step, stringResource(R.string.phase_playoffs), shortDate(it, locale, nbaZone)) }.orEmpty()
        val postseasonEnd = info.playoffsEnd?.let { stringResource(R.string.phase_step, stringResource(R.string.postseason_ends), shortDate(it, locale, nbaZone)) }.orEmpty()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PhaseStep(regular, snapshot.phase == SeasonPhase.REGULAR, Modifier.weight(1f))
            PhaseStep(playIn, snapshot.phase == SeasonPhase.PLAY_IN, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PhaseStep(playoffs, snapshot.phase == SeasonPhase.PLAYOFFS, Modifier.weight(1f))
            PhaseStep(postseasonEnd, snapshot.phase == SeasonPhase.OFFSEASON, Modifier.weight(1f))
        }
        val playInDays = snapshot.daysToPlayIn ?: 0
        val playoffsDays = snapshot.daysToPlayoffs ?: 0
        val playInText = if (playInDays == 0L) stringResource(R.string.play_in_starts_today)
            else pluralStringResource(R.plurals.days_to_play_in, playInDays.toInt(), playInDays)
        val playoffsText = if (playoffsDays == 0L) stringResource(R.string.playoffs_start_today)
            else pluralStringResource(R.plurals.days_to_playoffs, playoffsDays.toInt(), playoffsDays)
        val countdown = when (snapshot.phase) {
            SeasonPhase.PRESEASON, SeasonPhase.REGULAR -> stringResource(R.string.countdown_pair, playInText, playoffsText)
            SeasonPhase.PLAY_IN -> stringResource(R.string.countdown_pair, stringResource(R.string.play_in_underway), playoffsText)
            SeasonPhase.PLAYOFFS -> stringResource(R.string.playoffs_underway)
            SeasonPhase.OFFSEASON -> stringResource(R.string.season_complete)
            SeasonPhase.UNKNOWN -> ""
        }
        Text(countdown, fontSize = 13.sp, lineHeight = 18.sp)
        snapshot.gamesPlayedAvg?.let { played ->
            Text(stringResource(R.string.season_progress, played, snapshot.gamesRemainingAvg ?: 0), color = TextMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PhaseStep(label: String, active: Boolean, modifier: Modifier = Modifier) {
    Text(label, modifier.clip(RoundedCornerShape(12.dp)).background(if (active) Accent.copy(alpha = .18f) else Hairline.copy(alpha = .55f)).padding(9.dp), color = if (active) Accent else TextMuted, fontSize = 12.sp)
}
