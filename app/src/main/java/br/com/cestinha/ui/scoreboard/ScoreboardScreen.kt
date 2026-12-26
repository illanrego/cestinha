package br.com.cestinha.ui.scoreboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import br.com.cestinha.R
import br.com.cestinha.data.Game
import br.com.cestinha.data.PlayerHighlight
import br.com.cestinha.data.PrimeBrazilGame
import br.com.cestinha.data.Team
import br.com.cestinha.data.weekDates
import br.com.cestinha.data.isMutedLoser
import br.com.cestinha.data.isPrime
import br.com.cestinha.data.localDateToPickerMillis
import br.com.cestinha.data.nbaDay
import br.com.cestinha.data.nextPrimeBrazilGame
import br.com.cestinha.data.pickerMillisToLocalDate
import br.com.cestinha.data.visibleScore
import br.com.cestinha.data.filterPrimeGames
import br.com.cestinha.data.prioritizeFavoriteGames
import br.com.cestinha.ui.FavoritesUiState
import br.com.cestinha.ui.LocalFavorites
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.appLocale
import br.com.cestinha.ui.dayMonth
import br.com.cestinha.ui.fullDate
import br.com.cestinha.ui.weekday
import br.com.cestinha.ui.components.AppIcons
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.components.StatusPill
import br.com.cestinha.ui.components.PrimeVideoBadge
import br.com.cestinha.ui.components.TeamLogo
import br.com.cestinha.ui.components.color
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScoreboardScreen(
    viewModel: ScoreboardViewModel,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onGame: (String) -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    val primeOnly by viewModel.primeOnly.collectAsStateWithLifecycle()
    val highlights by viewModel.highlights.collectAsStateWithLifecycle()
    val primeBrazil by viewModel.primeBrazil.collectAsStateWithLifecycle()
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
            ScoreboardHeader(selectedDate, today, onDateSelected, primeOnly, viewModel::togglePrimeOnly, onAbout)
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
                    else -> GameList(
                        games = content?.data?.games.orEmpty(),
                        stale = content?.stale == true,
                        primeOnly = primeOnly,
                        primeBrazil = primeBrazil,
                        highlights = highlights,
                        isToday = selectedDate == today,
                        selectedDayKey = selectedDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                        onDateSelected = onDateSelected,
                        onGame = onGame,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ScoreboardHeader(
    selected: LocalDate,
    today: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    primeOnly: Boolean,
    onPrimeToggle: () -> Unit,
    onAbout: () -> Unit,
) {
    val locale = appLocale()
    var showPicker by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.games), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onAbout, modifier = Modifier.size(48.dp)) {
                Icon(AppIcons.Info, contentDescription = stringResource(R.string.about), tint = TextMuted)
            }
            LanguagePill(locale.language)
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { showPicker = true }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(fullDate(selected, locale), color = TextMuted)
                Icon(Icons.Default.DateRange, contentDescription = stringResource(R.string.pick_date), tint = TextMuted, modifier = Modifier.size(16.dp))
            }
            if (selected != today) {
                TextButton(onClick = { onDateSelected(today) }, modifier = Modifier.heightIn(min = 40.dp)) {
                    Text(stringResource(R.string.today), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onDateSelected(selected.plusWeeks(-1)) }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.prev_week),
                    tint = TextMuted,
                )
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                weekDates(selected).forEach { date ->
                    val selectedPill = date == selected
                    val todayPill = date == today
                    val accessibility = fullDate(date, locale)
                    val selectedLabel = stringResource(R.string.selected_state)
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(shape)
                            .background(if (selectedPill) Accent else Surface)
                            .then(if (todayPill && !selectedPill) Modifier.border(1.dp, Accent.copy(alpha = 0.65f), shape) else Modifier)
                            .clickable { onDateSelected(date) }
                            .semantics {
                                contentDescription = accessibility
                                if (selectedPill) stateDescription = selectedLabel
                            }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val ink = if (selectedPill) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        Text(
                            weekday(date, locale),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            color = if (selectedPill) ink else if (todayPill) Accent else TextMuted,
                        )
                        Text(date.dayOfMonth.toString(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ink)
                    }
                }
            }
            IconButton(onClick = { onDateSelected(selected.plusWeeks(1)) }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.next_week),
                    tint = TextMuted,
                )
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimeFilterChip(primeOnly, onPrimeToggle)
            val favorites = LocalFavorites.current
            if (favorites.ids.isNotEmpty()) {
                FavoritesFirstChip(active = favorites.favoritesFirst, onClick = { favorites.setFavoritesFirst(!favorites.favoritesFirst) })
            }
        }
    }
    if (showPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = localDateToPickerMillis(selected))
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { onDateSelected(pickerMillisToLocalDate(it)) }
                    showPicker = false
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.cancel)) } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun FavoritesFirstChip(active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val state = stringResource(if (active) R.string.filter_on else R.string.filter_off)
    val label = stringResource(R.string.favorites_first)
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape)
            .background(if (active) Accent.copy(alpha = .14f) else Color.Transparent)
            .border(1.dp, if (active) Accent else TextMuted.copy(alpha = .5f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; stateDescription = state; role = Role.Button }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(AppIcons.Star, contentDescription = null, tint = if (active) Accent else TextMuted, modifier = Modifier.size(16.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) Accent else TextMuted)
    }
}

@Composable
private fun LanguagePill(language: String) {
    Row(Modifier.clip(CircleShape).background(Surface), verticalAlignment = Alignment.CenterVertically) {
        LanguageChoice("PT", stringResource(if (language == "pt") R.string.portuguese else R.string.portuguese), language == "pt") {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("pt-BR"))
        }
        Text(stringResource(R.string.language_separator), color = TextMuted)
        LanguageChoice("EN", stringResource(R.string.english), language == "en") {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        }
    }
}

@Composable
private fun LanguageChoice(label: String, accessibility: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics {
            contentDescription = accessibility
            selected = active
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (active) Accent else TextMuted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun PrimeFilterChip(active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val state = stringResource(if (active) R.string.filter_on else R.string.filter_off)
    val description = stringResource(R.string.prime_video)
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape)
            .background(if (active) Accent.copy(alpha = .14f) else Color.Transparent)
            .border(1.dp, if (active) Accent else TextMuted.copy(alpha = .5f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description; stateDescription = state; role = Role.Button }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PrimeVideoBadge()
        Text(stringResource(R.string.only), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun GameList(
    games: List<Game>,
    stale: Boolean,
    primeOnly: Boolean,
    primeBrazil: List<PrimeBrazilGame>,
    highlights: List<PlayerHighlight>,
    isToday: Boolean,
    selectedDayKey: String,
    onDateSelected: (LocalDate) -> Unit,
    onGame: (String) -> Unit,
) {
    val favorites = LocalFavorites.current
    val locale = appLocale()
    val visibleGames = filterPrimeGames(games, primeOnly, primeBrazil)
    fun prioritised(list: List<Game>) = prioritizeFavoriteGames(list, favorites.ids, favorites.favoritesFirst)
    val sections = listOf(
        R.plurals.live_games to prioritised(visibleGames.filter { it.status.isLive }),
        R.plurals.scheduled_games to prioritised(visibleGames.filter { it.status.isPre }),
        R.plurals.finished_games to prioritised(visibleGames.filter { it.status.isPost }),
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (visibleGames.isEmpty()) {
            val nextPrime = if (primeOnly) nextPrimeBrazilGame(primeBrazil, selectedDayKey) else null
            item(key = "empty") {
                Column(
                    Modifier.fillParentMaxHeight(0.62f).fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(stringResource(if (primeOnly) R.string.empty_prime_day else R.string.empty_day), color = TextMuted, textAlign = TextAlign.Center)
                    if (nextPrime != null) {
                        Spacer(Modifier.heightIn(min = 8.dp))
                        val label = "${dayMonth(nextPrime.startBr, locale)} · ${nextPrime.awayName} x ${nextPrime.homeName}"
                        TextButton(onClick = { onDateSelected(LocalDate.parse(nextPrime.dayKey, DateTimeFormatter.BASIC_ISO_DATE)) }) {
                            Text(stringResource(R.string.next_prime_hint, label), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        sections.forEach { (label, entries) ->
            if (entries.isNotEmpty()) {
                item(key = "header-$label") {
                    Text(pluralStringResource(label, entries.size, entries.size), style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 8.dp))
                }
                items(entries, key = Game::id) { game -> GameCard(game, stale, favorites.ids, primeBrazil, onGame) }
            }
        }
        if (highlights.isNotEmpty()) {
            item(key = "highlights-header") {
                Text(
                    stringResource(if (isToday) R.string.highlights_tonight else R.string.highlights_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            item(key = "highlights-card") { HighlightsCard(highlights) }
        }
    }
}

@Composable
private fun HighlightsCard(highlights: List<PlayerHighlight>) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        highlights.forEachIndexed { index, highlight ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text((index + 1).toString(), color = TextMuted, fontSize = 13.sp, modifier = Modifier.width(20.dp))
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(highlight.playerName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(highlight.teamAbbreviation, color = TextMuted, fontSize = 12.sp)
                }
                Text(
                    stringResource(R.string.highlight_stats, highlight.points, highlight.rebounds, highlight.assists),
                    color = TextMuted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun GameCard(game: Game, stale: Boolean, favoriteIds: Set<String>, primeBrazil: List<PrimeBrazilGame>, onGame: (String) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape).background(Surface).clickable { onGame(game.id) }.padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(game, stale)
                if (game.isPrime(primeBrazil)) PrimeVideoBadge()
            }
            game.away?.let { TeamRow(it.team, visibleScore(it, game.status), isMutedLoser(it, game.status), it.team.id in favoriteIds) }
            game.home?.let { TeamRow(it.team, visibleScore(it, game.status), isMutedLoser(it, game.status), it.team.id in favoriteIds) }
        }
    }
}

@Composable
private fun TeamRow(team: Team, score: String?, muted: Boolean, isFavorite: Boolean = false) {
    val alpha = if (muted) 0.5f else 1f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).heightIn(min = 42.dp).background(team.color(), CircleShape))
        Spacer(Modifier.width(10.dp))
        TeamLogo(team, 28.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(team.abbreviation, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
                if (isFavorite) Icon(AppIcons.Star, contentDescription = null, tint = Accent, modifier = Modifier.padding(start = 5.dp).size(12.dp))
            }
            Text(team.shortName, fontSize = 13.sp, color = TextMuted.copy(alpha = alpha))
        }
        if (score != null) Text(score, style = androidx.compose.ui.text.TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
    }
}
