package br.com.cestinha.ui.game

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.cestinha.R
import br.com.cestinha.data.Game
import br.com.cestinha.data.GameDetail
import br.com.cestinha.data.PrimeBrazilGame
import br.com.cestinha.data.isPrime
import br.com.cestinha.data.isPrimeBrazil
import br.com.cestinha.data.Leader
import br.com.cestinha.data.WatchGame
import br.com.cestinha.data.reminderAtClock
import br.com.cestinha.data.reminderForLead
import br.com.cestinha.data.PlayerLine
import br.com.cestinha.data.TeamBoxscore
import br.com.cestinha.data.TeamStats
import br.com.cestinha.data.visibleScore
import br.com.cestinha.data.formatTipOff
import br.com.cestinha.data.TeamInjuries
import br.com.cestinha.data.winProbabilityPercentages
import br.com.cestinha.ui.LocalWatchlist
import br.com.cestinha.ui.WatchUiState
import br.com.cestinha.ui.appLocale
import br.com.cestinha.ui.scheduleDate
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.components.StatusPill
import br.com.cestinha.ui.components.TeamLogo
import br.com.cestinha.ui.components.PrimeVideoBadge
import br.com.cestinha.ui.components.WatchToggle
import br.com.cestinha.ui.components.color
import br.com.cestinha.ui.components.watchReminderText
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Ground
import br.com.cestinha.ui.theme.Hairline
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.SurfaceHigh
import br.com.cestinha.ui.theme.TextMuted
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun GameScreen(viewModel: GameViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    val primeBrazil by viewModel.primeBrazil.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.setResumed(true)
        onPauseOrDispose { viewModel.setResumed(false) }
    }
    Column(modifier.fillMaxSize()) {
        DetailTopBar(content?.data?.game, onBack)
        DataNotices(content?.stale == true, content?.staleAt, content?.refreshFailed == true, Modifier.padding(horizontal = 20.dp))
        AnimatedContent(
            targetState = when (state) { UiState.Loading -> 0; is UiState.Error -> 1; is UiState.Content -> 2 },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "game-content",
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) { branch ->
            when (branch) {
                0 -> SkeletonCards(Modifier.padding(20.dp))
                1 -> ErrorCard(viewModel::refresh, Modifier.padding(20.dp))
                else -> content?.data?.let { GameContent(it, content.stale, primeBrazil) }
            }
        }
    }
}

@Composable
private fun DetailTopBar(game: Game?, onBack: () -> Unit) {
    val watch = LocalWatchlist.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        Text(
            if (game == null) stringResource(R.string.game) else stringResource(R.string.game_matchup, game.away?.team?.abbreviation.orEmpty(), game.home?.team?.abbreviation.orEmpty()),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        if (game != null && !game.status.isPost) WatchToggle(game, watch)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameContent(detail: GameDetail, stale: Boolean, primeBrazil: List<PrimeBrazilGame>) {
    val game = detail.game
    val watch = LocalWatchlist.current
    val watchEntry = watch.entry(game.id)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { GameHero(game, stale) }
        if (watchEntry != null && !game.status.isPost) item { WatchReminderRow(game, watchEntry, watch) }
        if (game.status.isPre) item { Pregame(game) }
        if (game.broadcasts.isNotEmpty() || game.isPrimeBrazil(primeBrazil)) item { BroadcastRow(game, primeBrazil) }
        if (game.status.isLive && detail.winProbabilityHome != null) item { WinProbability(detail) }
        if (!game.status.isPre && game.competitors.any { it.linescores.isNotEmpty() }) item { PeriodScore(game) }
        if (detail.injuries.any { it.players.isNotEmpty() }) item { Injuries(detail.injuries) }
        if (detail.leaders.isNotEmpty()) item { Leaders(detail) }
        if (detail.boxes.any { it.stats != null }) item { Comparison(detail.boxes) }
        if (detail.boxes.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.boxscore)) }
            items(detail.boxes, key = { it.team.id }) { BoxscoreTeam(it) }
        }
    }
}

@Composable
private fun GameHero(game: Game, stale: Boolean) {
    val away = game.away ?: return
    val home = game.home ?: return
    val wash = Brush.horizontalGradient(listOf(away.team.color().copy(alpha = 0.38f), Surface, home.team.color().copy(alpha = 0.38f)))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(wash).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusPill(game, stale)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            HeroTeam(away.team.abbreviation, away.team, visibleScore(away, game.status))
            Text(stringResource(R.string.matchup_separator), color = TextMuted, fontSize = 24.sp)
            HeroTeam(home.team.abbreviation, home.team, visibleScore(home, game.status))
        }
    }
}

@Composable
private fun HeroTeam(abbreviation: String, team: br.com.cestinha.data.Team, score: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp)) {
        TeamLogo(team, 56.dp)
        Text(abbreviation, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp))
        if (score != null) Text(score, style = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold, fontSize = 44.sp, fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun Pregame(game: Game) {
    val locale = appLocale()
    Panel {
        Text(stringResource(R.string.not_started), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.schedule_date_time, scheduleDate(game.start, locale), formatTipOff(game.start, locale)), color = TextMuted)
        game.venue?.let { InfoLine(stringResource(R.string.venue), it) }
        game.competitors.forEach { competitor -> competitor.record?.let { InfoLine("${stringResource(R.string.record)} · ${competitor.team.abbreviation}", it) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BroadcastRow(game: Game, primeBrazil: List<PrimeBrazilGame>) {
    val others = game.broadcasts.filterNot { it.equals("Prime Video", ignoreCase = true) }
    SectionBlock(stringResource(R.string.broadcast)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (game.isPrime(primeBrazil)) PrimeVideoBadge()
            others.forEach { Text(it, color = TextMuted, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun WinProbability(detail: GameDetail) {
    val home = detail.game.home ?: return
    val away = detail.game.away ?: return
    val (awayPercent, homePercent) = winProbabilityPercentages(detail.game, detail.winProbabilityHome) ?: return
    SectionBlock(stringResource(R.string.win_probability)) {
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.team_probability, away.team.abbreviation, awayPercent), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.team_probability, home.team.abbreviation, homePercent), fontWeight = FontWeight.SemiBold)
        }
        Box(
            Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(home.team.color())
                .drawBehind {
                    if (awayPercent > 0) drawRect(away.team.color(), size = androidx.compose.ui.geometry.Size(size.width * awayPercent / 100f, size.height))
                }
        )
    }
}

@Composable
private fun Injuries(groups: List<TeamInjuries>) {
    SectionBlock(stringResource(R.string.injuries)) {
        groups.filter { it.players.isNotEmpty() }.forEach { group ->
            Text(group.teamAbbreviation, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            group.players.forEach { injury ->
                val status = localizedInjuryStatus(injury.status)
                Text(listOf(injury.displayName, status, injury.detail).filter(String::isNotBlank).joinToString(" · "), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun localizedInjuryStatus(raw: String): String = when (raw.trim().lowercase()) {
    "day-to-day", "day to day" -> stringResource(R.string.injury_day_to_day)
    "out" -> stringResource(R.string.injury_out)
    "questionable" -> stringResource(R.string.injury_questionable)
    "gtd", "game-time decision", "game time decision" -> stringResource(R.string.injury_game_time_decision)
    "injured list", "il" -> stringResource(R.string.injury_list)
    else -> raw
}

@Composable
private fun PeriodScore(game: Game) {
    SectionBlock(stringResource(R.string.period_score)) {
        val count = game.competitors.maxOfOrNull { it.linescores.size } ?: 0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.weight(1f))
            repeat(count) { index ->
                Text(if (index < 4) stringResource(R.string.quarter_short, index + 1) else stringResource(R.string.overtime_short, index - 3), Modifier.width(34.dp), textAlign = TextAlign.Center, color = TextMuted)
            }
        }
        game.competitors.forEach { competitor ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(competitor.team.abbreviation, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                repeat(count) { index -> Text(competitor.linescores.getOrNull(index) ?: "—", Modifier.width(34.dp), textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun Leaders(detail: GameDetail) {
    SectionBlock(stringResource(R.string.leaders)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            detail.leaders.take(2).forEach { teamLeaders ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(teamLeaders.team.abbreviation, fontWeight = FontWeight.Bold)
                    teamLeaders.leaders.forEach { LeaderLine(it) }
                }
            }
        }
    }
}

@Composable
private fun LeaderLine(leader: Leader) {
    val label = when (leader.category) {
        "points" -> stringResource(R.string.points_short)
        "rebounds" -> stringResource(R.string.rebounds_short)
        else -> stringResource(R.string.assists_short)
    }
    Text(stringResource(R.string.leader_value, label, leader.value), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    Text(leader.athlete, color = TextMuted, fontSize = 12.sp)
}

@Composable
private fun Comparison(boxes: List<TeamBoxscore>) {
    val first = boxes.getOrNull(0)?.stats ?: return
    val second = boxes.getOrNull(1)?.stats ?: return
    SectionBlock(stringResource(R.string.comparison)) {
        CompareHeader(boxes[0].team.abbreviation, boxes[1].team.abbreviation)
        CompareRow(stringResource(R.string.field_goals), first.fieldGoalPct, second.fieldGoalPct)
        CompareRow(stringResource(R.string.three_points), first.threePointPct, second.threePointPct)
        CompareRow(stringResource(R.string.rebounds), first.rebounds, second.rebounds)
        CompareRow(stringResource(R.string.assists), first.assists, second.assists)
        CompareRow(stringResource(R.string.turnovers), first.turnovers, second.turnovers)
    }
}

@Composable private fun CompareHeader(left: String, right: String) = CompareRow("", left, right)

@Composable
private fun CompareRow(label: String, left: String, right: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(left, Modifier.width(46.dp), fontWeight = FontWeight.Bold)
        Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, color = TextMuted)
        Text(right, Modifier.width(46.dp), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BoxscoreTeam(box: TeamBoxscore) {
    var expanded by rememberSaveable(box.team.id) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(box.team, 32.dp)
            Text(box.team.abbreviation, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
        }
        StatHeader()
        box.players.forEach { player ->
            PlayerRow(player, expanded == player.name) { expanded = if (expanded == player.name) null else player.name }
        }
    }
}

@Composable
private fun StatHeader() {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
        Text(stringResource(R.string.name), Modifier.weight(1f), color = TextMuted, fontSize = 12.sp)
        listOf(R.string.minutes_short, R.string.points_short, R.string.rebounds_short, R.string.assists_short).forEach {
            Text(stringResource(it), Modifier.width(36.dp), textAlign = TextAlign.End, color = TextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PlayerRow(player: PlayerLine, expanded: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(enabled = !player.didNotPlay, onClick = onClick).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(player.shortName.ifBlank { player.name }, fontSize = 13.sp, color = if (player.didNotPlay) TextMuted else MaterialTheme.colorScheme.onSurface)
                if (player.didNotPlay) {
                    val reason = if (player.dnpReason?.contains("COACH", ignoreCase = true) == true) stringResource(R.string.coach_decision) else stringResource(R.string.did_not_play)
                    Text(reason, fontSize = 12.sp, color = TextMuted)
                }
            }
            listOf("MIN", "PTS", "REB", "AST").forEach { stat ->
                Text(if (player.didNotPlay) "—" else player.stats[stat] ?: "—", Modifier.width(36.dp), textAlign = TextAlign.End, fontSize = 12.sp)
            }
        }
        if (expanded) {
            Text(
                stringResource(
                    R.string.detail_stats,
                    player.stats["FG"] ?: "—", player.stats["3PT"] ?: "—", player.stats["FT"] ?: "—",
                    player.stats["STL"] ?: "—", player.stats["BLK"] ?: "—", player.stats["TO"] ?: "—",
                    player.stats["PF"] ?: "—", player.stats["+/-"] ?: "—",
                ),
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).background(Hairline).size(width = 1.dp, height = 1.dp))
    }
}

@Composable private fun SectionTitle(title: String) { Text(title, style = MaterialTheme.typography.titleMedium) }

@Composable
private fun SectionBlock(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(title)
        Panel(content = content)
    }
}

@Composable
private fun Panel(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column { Text(label, color = TextMuted, fontSize = 12.sp); Text(value) }
}

@Composable
private fun WatchReminderRow(game: Game, entry: WatchGame, watch: WatchUiState) {
    val locale = appLocale()
    var showDialog by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).clickable { showDialog = true }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.watch_reminder, watchReminderText(entry.reminderAtEpochMs, locale)),
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = TextMuted)
    }
    if (showDialog) WatchReminderDialog(game, entry, watch, onDismiss = { showDialog = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatchReminderDialog(game: Game, entry: WatchGame, watch: WatchUiState, onDismiss: () -> Unit) {
    var pickTime by remember { mutableStateOf(false) }
    val startMs = game.start.toEpochMilli()
    if (pickTime) {
        val current = Instant.ofEpochMilli(entry.reminderAtEpochMs).atZone(ZoneId.systemDefault())
        val state = rememberTimePickerState(initialHour = current.hour, initialMinute = current.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text(stringResource(R.string.reminder_specific)) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    watch.setReminder(game.id, reminderAtClock(startMs, state.hour, state.minute))
                    pickTime = false
                    onDismiss()
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.watch_reminder_dialog)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(15 to R.string.reminder_15, 30 to R.string.reminder_30, 60 to R.string.reminder_60, 120 to R.string.reminder_120)
                    .forEach { (minutes, res) ->
                        val selected = entry.reminderAtEpochMs == reminderForLead(startMs, minutes)
                        TextButton(
                            onClick = {
                                watch.setReminder(game.id, reminderForLead(startMs, minutes))
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(res),
                                color = if (selected) Accent else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                TextButton(onClick = { pickTime = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.reminder_specific))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
