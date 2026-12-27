package br.com.cestinha

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.cestinha.data.Team
import br.com.cestinha.data.ThemeMode
import br.com.cestinha.ui.FavoritesUiState
import br.com.cestinha.ui.about.AboutScreen
import br.com.cestinha.ui.about.AboutViewModel
import br.com.cestinha.ui.LocalFavorites
import br.com.cestinha.ui.LocalWatchlist
import br.com.cestinha.ui.WatchUiState
import br.com.cestinha.ui.components.AppIcons
import br.com.cestinha.ui.game.GameScreen
import br.com.cestinha.ui.game.GameViewModel
import br.com.cestinha.ui.nav.AppNav
import br.com.cestinha.ui.nav.Screen
import br.com.cestinha.ui.news.NewsScreen
import br.com.cestinha.ui.news.NewsViewModel
import br.com.cestinha.ui.scoreboard.ScoreboardScreen
import br.com.cestinha.ui.scoreboard.ScoreboardViewModel
import br.com.cestinha.ui.settings.SettingsScreen
import br.com.cestinha.ui.standings.BracketScreen
import br.com.cestinha.ui.standings.BracketViewModel
import br.com.cestinha.ui.standings.TabelaScreen
import br.com.cestinha.ui.standings.TabelaViewModel
import br.com.cestinha.ui.teams.TeamScreen
import br.com.cestinha.ui.teams.TeamViewModel
import br.com.cestinha.ui.teams.TeamsScreen
import br.com.cestinha.ui.teams.TeamsViewModel
import br.com.cestinha.ui.theme.CestinhaTheme
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.TextMuted
import br.com.cestinha.work.GameAlertScheduler
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val container = (application as CestinhaApp).container
            val theme by container.settings.theme.collectAsStateWithLifecycle()
            CestinhaTheme(light = theme == ThemeMode.LIGHT) {
                val nav: AppNav = viewModel()
                CestinhaContent(nav, container)
            }
        }
    }
}

@Composable
private fun CestinhaContent(nav: AppNav, container: AppContainer) {
    val entry = nav.current
    val stateHolder = rememberSaveableStateHolder()
    val favoriteIds by container.favorites.ids.collectAsStateWithLifecycle()
    val favoritesFirst by container.favorites.favoritesFirst.collectAsStateWithLifecycle()
    val watchGames by container.watchlist.games.collectAsStateWithLifecycle()
    val reminderLead by container.settings.reminderLead.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val alertsNeeded = favoriteIds.isNotEmpty() || watchGames.isNotEmpty()
    LaunchedEffect(alertsNeeded) { GameAlertScheduler.sync(context, alertsNeeded) }
    val favoritesUi = FavoritesUiState(
        ids = favoriteIds,
        favoritesFirst = favoritesFirst,
        toggleFavorite = { id ->
            val added = container.favorites.toggleFavorite(id)
            if (added && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        setFavoritesFirst = container.favorites::setFavoritesFirst,
    )
    val watchUi = WatchUiState(
        games = watchGames,
        reminderLead = reminderLead,
        toggle = { game ->
            val added = container.watchlist.toggle(game, reminderLead)
            if (added && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        setReminder = { eventId, reminderAt -> container.watchlist.setReminder(eventId, reminderAt) },
    )
    CompositionLocalProvider(LocalFavorites provides favoritesUi, LocalWatchlist provides watchUi) {
    BackHandler(enabled = !nav.isRoot) { nav.pop() }
    stateHolder.SaveableStateProvider(entry.id) {
        when (val screen = entry.screen) {
        Screen.Games, Screen.Tabela, Screen.News, Screen.Teams -> Scaffold(bottomBar = { BottomBar(screen, nav::switchRoot) }) { padding ->
            when (screen) {
                Screen.Games -> {
                    val model: ScoreboardViewModel = viewModel(viewModelStoreOwner = entry, key = "scoreboard-${entry.id}") {
                        ScoreboardViewModel(container.repository, nav.selectedDate.format(DateTimeFormatter.BASIC_ISO_DATE))
                    }
                    ScoreboardScreen(
                        viewModel = model,
                        selectedDate = nav.selectedDate,
                        onDateSelected = { date ->
                            nav.selectedDate = date
                            model.selectDay(date.format(DateTimeFormatter.BASIC_ISO_DATE))
                        },
                        onGame = { nav.push(Screen.Game(it)) },
                        onSettings = { nav.push(Screen.Settings) },
                        modifier = Modifier.padding(padding),
                    )
                }
                Screen.News -> {
                    val model: NewsViewModel = viewModel(viewModelStoreOwner = entry, key = "news-${entry.id}") {
                        NewsViewModel(container.repository)
                    }
                    NewsScreen(model, modifier = Modifier.padding(padding))
                }
                Screen.Teams -> {
                    val model: TeamsViewModel = viewModel(viewModelStoreOwner = entry, key = "teams-${entry.id}") { TeamsViewModel(container.repository) }
                    TeamsScreen(model, onTeam = { nav.push(Screen.TeamDetail(it.abbreviation, it)) }, modifier = Modifier.padding(padding))
                }
                Screen.Tabela -> {
                    val model: TabelaViewModel = viewModel(viewModelStoreOwner = entry, key = "standings-${entry.id}") {
                        TabelaViewModel(container.repository)
                    }
                    TabelaScreen(
                        viewModel = model,
                        onBracket = { nav.push(Screen.Bracket) },
                        onTeam = { nav.push(Screen.TeamDetail(it.abbreviation, it)) },
                        modifier = Modifier.padding(padding),
                    )
                }
                else -> Unit
            }
        }
        Screen.Bracket -> {
            val model: BracketViewModel = viewModel(viewModelStoreOwner = entry, key = "bracket-${entry.id}") {
                BracketViewModel(container.repository)
            }
            BracketScreen(model, onBack = { nav.pop() })
        }
        Screen.About -> {
            val model: AboutViewModel = viewModel(viewModelStoreOwner = entry, key = "about-${entry.id}") {
                AboutViewModel(container.updateChecker)
            }
            AboutScreen(model, onBack = { nav.pop() })
        }
        Screen.Settings -> {
            SettingsScreen(
                settings = container.settings,
                onBack = { nav.pop() },
                onAbout = { nav.push(Screen.About) },
            )
        }
        is Screen.Game -> {
            val model: GameViewModel = viewModel(viewModelStoreOwner = entry, key = "game-${entry.id}") { GameViewModel(container.repository, screen.eventId) }
            GameScreen(model, onBack = { nav.pop() })
        }
        is Screen.TeamDetail -> {
            val team = screen.team ?: Team("", screen.abbreviation, screen.abbreviation, screen.abbreviation, screen.abbreviation, "", "", "", null)
            val model: TeamViewModel = viewModel(viewModelStoreOwner = entry, key = "team-${entry.id}") { TeamViewModel(container.repository, team) }
            TeamScreen(model, onBack = { nav.pop() }, onGame = { nav.push(Screen.Game(it)) })
        }
        }
    }
    }
}

@Composable
private fun BottomBar(current: Screen, switch: (Screen) -> Unit) {
    val colors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
        selectedTextColor = Accent,
        indicatorColor = Accent,
        unselectedIconColor = TextMuted,
        unselectedTextColor = TextMuted,
    )
    NavigationBar {
        NavigationBarItem(
            selected = current == Screen.Games,
            onClick = { if (current != Screen.Games) switch(Screen.Games) },
            icon = { Icon(AppIcons.Basketball, null) },
            label = { Text(stringResource(R.string.games)) },
            colors = colors,
        )
        NavigationBarItem(
            selected = current == Screen.Tabela,
            onClick = { if (current != Screen.Tabela) switch(Screen.Tabela) },
            icon = { Icon(AppIcons.Standings, null) },
            label = { Text(stringResource(R.string.standings)) },
            colors = colors,
        )
        NavigationBarItem(
            selected = current == Screen.News,
            onClick = { if (current != Screen.News) switch(Screen.News) },
            icon = { Icon(AppIcons.News, null) },
            label = { Text(stringResource(R.string.news)) },
            colors = colors,
        )
        NavigationBarItem(
            selected = current == Screen.Teams,
            onClick = { if (current != Screen.Teams) switch(Screen.Teams) },
            icon = { Icon(AppIcons.Teams, null) },
            label = { Text(stringResource(R.string.teams)) },
            colors = colors,
        )
    }
}
