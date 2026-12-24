package br.com.cestinha

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.cestinha.data.Team
import br.com.cestinha.ui.components.AppIcons
import br.com.cestinha.ui.game.GameScreen
import br.com.cestinha.ui.game.GameViewModel
import br.com.cestinha.ui.nav.AppNav
import br.com.cestinha.ui.nav.Screen
import br.com.cestinha.ui.scoreboard.ScoreboardScreen
import br.com.cestinha.ui.scoreboard.ScoreboardViewModel
import br.com.cestinha.ui.teams.TeamScreen
import br.com.cestinha.ui.teams.TeamViewModel
import br.com.cestinha.ui.teams.TeamsScreen
import br.com.cestinha.ui.teams.TeamsViewModel
import br.com.cestinha.ui.theme.CestinhaTheme
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            CestinhaTheme {
                val nav: AppNav = viewModel()
                CestinhaContent(nav, (application as CestinhaApp).container)
            }
        }
    }
}

@Composable
private fun CestinhaContent(nav: AppNav, container: AppContainer) {
    val entry = nav.current
    BackHandler(enabled = !nav.isRoot) { nav.pop() }
    when (val screen = entry.screen) {
        Screen.Games, Screen.Teams -> Scaffold(bottomBar = { BottomBar(screen, nav::switchRoot) }) { padding ->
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
                        modifier = Modifier.padding(padding),
                    )
                }
                Screen.Teams -> {
                    val model: TeamsViewModel = viewModel(viewModelStoreOwner = entry, key = "teams-${entry.id}") { TeamsViewModel(container.repository) }
                    TeamsScreen(model, onTeam = { nav.push(Screen.TeamDetail(it.abbreviation, it)) }, modifier = Modifier.padding(padding))
                }
                else -> Unit
            }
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

@Composable
private fun BottomBar(current: Screen, switch: (Screen) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = current == Screen.Games,
            onClick = { if (current != Screen.Games) switch(Screen.Games) },
            icon = { Icon(AppIcons.Basketball, null) },
            label = { Text(stringResource(R.string.games)) },
        )
        NavigationBarItem(
            selected = current == Screen.Teams,
            onClick = { if (current != Screen.Teams) switch(Screen.Teams) },
            icon = { Icon(AppIcons.Teams, null) },
            label = { Text(stringResource(R.string.teams)) },
        )
    }
}
