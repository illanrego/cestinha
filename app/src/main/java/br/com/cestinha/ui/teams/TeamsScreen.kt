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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.cestinha.R
import br.com.cestinha.data.Team
import br.com.cestinha.data.sortTeamsFavoritesFirst
import br.com.cestinha.ui.LocalFavorites
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.components.AppIcons
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.components.TeamLogo
import br.com.cestinha.ui.components.color
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted
import androidx.compose.ui.res.stringResource

@Composable
fun TeamsScreen(viewModel: TeamsViewModel, onTeam: (Team) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    Column(modifier.fillMaxSize().padding(top = 16.dp)) {
        Text(stringResource(R.string.teams), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        DataNotices(content?.stale == true, content?.staleAt, content?.refreshFailed == true, Modifier.padding(horizontal = 20.dp))
        AnimatedContent(
            targetState = when (state) { UiState.Loading -> 0; is UiState.Error -> 1; is UiState.Content -> 2 },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "teams-content",
            modifier = Modifier.fillMaxSize(),
        ) { branch ->
            when (branch) {
                0 -> SkeletonCards(Modifier.padding(20.dp))
                1 -> ErrorCard(viewModel::retry, Modifier.padding(20.dp))
                else -> TeamGrid(content?.data.orEmpty(), onTeam)
            }
        }
    }
}

@Composable
private fun TeamGrid(teams: List<Team>, onTeam: (Team) -> Unit) {
    val favorites = LocalFavorites.current
    val ordered = sortTeamsFavoritesFirst(teams, favorites.ids, favorites.favoritesFirst)
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyGridState(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(ordered, key = Team::id) { team ->
            val shape = RoundedCornerShape(20.dp)
            Box(Modifier.clip(shape).background(Surface).clickable { onTeam(team) }) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth()) {
                        Box(Modifier.width(42.dp).size(width = 42.dp, height = 3.dp).background(team.color(), RoundedCornerShape(2.dp)))
                        TeamLogo(team, 40.dp, Modifier.align(Alignment.TopEnd))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(team.abbreviation, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (team.id in favorites.ids) Icon(AppIcons.Star, null, tint = Accent, modifier = Modifier.padding(start = 5.dp).size(12.dp))
                    }
                    Text(team.location, color = TextMuted, fontSize = 13.sp)
                }
            }
        }
    }
}
