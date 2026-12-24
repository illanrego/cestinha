package br.com.cestinha.ui.standings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.cestinha.R
import br.com.cestinha.data.BracketMatchup
import br.com.cestinha.data.BracketMatchups
import br.com.cestinha.data.BracketSlot
import br.com.cestinha.data.BracketSlotSource
import br.com.cestinha.data.ConferenceStandings
import br.com.cestinha.data.bracketMatchups
import br.com.cestinha.data.seasonSnapshot
import br.com.cestinha.data.nbaZone
import br.com.cestinha.ui.appLocale
import br.com.cestinha.ui.shortDate
import br.com.cestinha.data.ordinal
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.components.TeamLogo
import br.com.cestinha.ui.theme.Hairline
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BracketScreen(viewModel: BracketViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    LifecycleResumeEffect(viewModel) {
        viewModel.onForeground()
        onPauseOrDispose { }
    }
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.bracket), style = MaterialTheme.typography.titleMedium)
        }
        DataNotices(
            stale = content?.stale == true,
            staleAt = content?.staleAt,
            refreshFailed = content?.refreshFailed == true,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        PullToRefreshBox(
            isRefreshing = content?.refreshing == true,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) {
            AnimatedContent(
                targetState = when (state) {
                    UiState.Loading -> 0
                    is UiState.Error -> 1
                    is UiState.Content -> 2
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "bracket-content",
                modifier = Modifier.fillMaxSize(),
            ) { branch ->
                when (branch) {
                    0 -> SkeletonCards(Modifier.padding(20.dp))
                    1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
                        item { ErrorCard(viewModel::refresh) }
                    }
                    else -> BracketList(content?.data)
                }
            }
        }
    }
}

@Composable
private fun BracketList(snapshot: StandingsSnapshot?) {
    val locale = appLocale()
    val zone = ZoneId.systemDefault()
    val fetched = snapshot?.fetchedAtEpochMs?.let(Instant::ofEpochMilli)
    val timestamp = fetched?.let {
        val sameDay = it.atZone(zone).toLocalDate() == LocalDate.now(zone)
        val pattern = if (sameDay) "HH:mm" else if (locale.language == "pt") "dd MMM, HH:mm" else "MMM d, HH:mm"
        DateTimeFormatter.ofPattern(pattern, locale).withZone(zone).format(it)
    }.orEmpty()
    val standings = snapshot?.standings
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.projection), color = TextMuted, style = MaterialTheme.typography.labelSmall)
            Text(stringResource(R.string.projected_at, timestamp), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
            Text(stringResource(R.string.current_positions_assumption), color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            snapshot?.season?.let { info ->
                val entries = standings?.conferences?.firstOrNull { it.abbreviation == "East" }?.entries.orEmpty()
                val season = seasonSnapshot(info, entries, snapshot.now, nbaZone)
                val playInDate = info.playInStart?.let { shortDate(it, locale, nbaZone) }
                val playoffsDate = info.playoffsStart?.let { shortDate(it, locale, nbaZone) }
                if (playInDate != null && playoffsDate != null) {
                    Text(
                        stringResource(R.string.bracket_milestones, playInDate, season.daysToPlayIn ?: 0, playoffsDate, season.daysToPlayoffs ?: 0),
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        listOf("East" to R.string.east, "West" to R.string.west).forEach { (abbreviation, title) ->
            val conference = standings?.conferences?.firstOrNull { it.abbreviation == abbreviation }
            item(key = "conference-$abbreviation") {
                ConferenceBracket(stringResource(title), conference)
            }
        }
        item {
            Text(stringResource(R.string.later_rounds), color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun ConferenceBracket(title: String, conference: ConferenceStandings?) {
    val matchups = conference?.entries?.let(::bracketMatchups)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 10.dp))
        if (matchups == null) {
            Text(
                stringResource(R.string.bracket_unavailable),
                color = TextMuted,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).padding(16.dp),
            )
        } else {
            MatchupBlock(stringResource(R.string.play_in), matchups, playIn = true)
            MatchupBlock(stringResource(R.string.first_round), matchups, playIn = false)
        }
    }
}

@Composable
private fun MatchupBlock(title: String, matchups: BracketMatchups, playIn: Boolean) {
    val entries = if (playIn) matchups.playIn else matchups.firstRound
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
        entries.forEachIndexed { index, matchup ->
            MatchupCard(matchup, if (playIn) index else null)
        }
    }
}

@Composable
private fun MatchupCard(matchup: BracketMatchup, playInIndex: Int?) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (playInIndex != null) {
            val label = when (playInIndex) {
                0 -> R.string.game_a
                1 -> R.string.game_b
                else -> R.string.game_c
            }
            Text(stringResource(label), color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
        }
        BracketSlotLine(matchup.first)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
        BracketSlotLine(matchup.second)
    }
}

@Composable
private fun BracketSlotLine(slot: BracketSlot) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        val entry = slot.entry
        if (entry != null && slot.seed != null) {
            Text(ordinal(slot.seed, appLocale()), color = TextMuted, fontSize = 13.sp, modifier = Modifier.width(38.dp))
            TeamLogo(entry.team, 28.dp, contentDescription = null)
            Text(entry.team.abbreviation, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(start = 10.dp))
        } else {
            Spacer(Modifier.width(38.dp))
            Text(
                stringResource(
                    when (slot.source) {
                        BracketSlotSource.LOSER_SEVEN_EIGHT -> R.string.loser_seven_eight
                        BracketSlotSource.WINNER_NINE_TEN -> R.string.winner_nine_ten
                        BracketSlotSource.CURRENT_SEED -> R.string.bracket_unavailable
                    }
                ),
                color = TextMuted,
                fontSize = 13.sp,
            )
        }
    }
}
