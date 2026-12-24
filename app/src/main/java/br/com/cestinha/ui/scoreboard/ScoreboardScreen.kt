package br.com.cestinha.ui.scoreboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import br.com.cestinha.R
import br.com.cestinha.data.Game
import br.com.cestinha.data.Team
import br.com.cestinha.data.isMutedLoser
import br.com.cestinha.data.nbaDay
import br.com.cestinha.data.visibleScore
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.components.StatusPill
import br.com.cestinha.ui.components.TeamLogo
import br.com.cestinha.ui.components.color
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreboardScreen(
    viewModel: ScoreboardViewModel,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onGame: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val today by produceState(initialValue = nbaDay(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = nbaDay()
                delay(30_000)
            }
        }
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.setResumed(true)
        onPauseOrDispose { viewModel.setResumed(false) }
    }
    PullToRefreshBox(
        isRefreshing = content?.refreshing == true,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(Modifier.fillMaxSize()) {
            ScoreboardHeader(selectedDate, today, onDateSelected)
            DataNotices(
                stale = content?.stale == true,
                staleAt = content?.staleAt,
                refreshFailed = content?.refreshFailed == true,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            AnimatedContent(
                targetState = when (state) {
                    UiState.Loading -> 0
                    is UiState.Error -> 1
                    is UiState.Content -> 2
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "scoreboard-content",
                modifier = Modifier.fillMaxSize(),
            ) { branch ->
                when (branch) {
                    0 -> SkeletonCards(Modifier.padding(20.dp))
                    1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)) {
                        item { ErrorCard(viewModel::refresh) }
                    }
                    else -> GameList(content?.data?.games.orEmpty(), content?.stale == true, onGame)
                }
            }
        }
    }
}

@Composable
private fun ScoreboardHeader(selected: LocalDate, today: LocalDate, onDateSelected: (LocalDate) -> Unit) {
    val locale = remember { Locale("pt", "BR") }
    Column(Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Text(stringResource(R.string.games), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            selected.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", locale)),
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (-3L..3L).forEach { offset ->
                val date = today.plusDays(offset)
                val selectedPill = date == selected
                val todayPill = date == today
                val accessibility = date.format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL).withLocale(locale))
                val selectedLabel = stringResource(R.string.selected_state)
                val shape = RoundedCornerShape(18.dp)
                Column(
                    Modifier
                        .heightIn(min = 52.dp)
                        .clip(shape)
                        .background(if (selectedPill) Accent else Surface)
                        .then(if (todayPill && !selectedPill) Modifier.border(1.dp, Accent.copy(alpha = 0.65f), shape) else Modifier)
                        .clickable { onDateSelected(date) }
                        .semantics {
                            contentDescription = accessibility
                            if (selectedPill) stateDescription = selectedLabel
                        }
                        .padding(horizontal = 15.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val ink = if (selectedPill) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).removeSuffix("."),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selectedPill) ink else if (todayPill) Accent else TextMuted,
                    )
                    Text(date.dayOfMonth.toString(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ink)
                }
            }
        }
    }
}

@Composable
private fun GameList(games: List<Game>, stale: Boolean, onGame: (String) -> Unit) {
    val sections = listOf(
        R.plurals.live_games to games.filter { it.status.isLive },
        R.plurals.scheduled_games to games.filter { it.status.isPre },
        R.plurals.finished_games to games.filter { it.status.isPost },
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (games.isEmpty()) {
            item {
                Box(Modifier.fillParentMaxHeight(0.65f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.empty_day), color = TextMuted, textAlign = TextAlign.Center)
                }
            }
        }
        sections.forEach { (label, entries) ->
            if (entries.isNotEmpty()) {
                item(key = "header-$label") {
                    Text(pluralStringResource(label, entries.size, entries.size), style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 8.dp))
                }
                items(entries, key = Game::id) { game -> GameCard(game, stale, onGame) }
            }
        }
    }
}

@Composable
private fun GameCard(game: Game, stale: Boolean, onGame: (String) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape).background(Surface).clickable { onGame(game.id) }.padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { StatusPill(game, stale) }
            game.away?.let { TeamRow(it.team, visibleScore(it, game.status), isMutedLoser(it, game.status)) }
            game.home?.let { TeamRow(it.team, visibleScore(it, game.status), isMutedLoser(it, game.status)) }
        }
    }
}

@Composable
private fun TeamRow(team: Team, score: String?, muted: Boolean) {
    val alpha = if (muted) 0.5f else 1f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).heightIn(min = 42.dp).background(team.color(), CircleShape))
        Spacer(Modifier.width(10.dp))
        TeamLogo(team, 28.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(team.abbreviation, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
            Text(team.shortName, fontSize = 13.sp, color = TextMuted.copy(alpha = alpha))
        }
        if (score != null) Text(score, style = androidx.compose.ui.text.TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
    }
}
