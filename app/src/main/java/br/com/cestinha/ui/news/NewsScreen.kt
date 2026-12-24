package br.com.cestinha.ui.news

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.cestinha.R
import br.com.cestinha.data.NewsArticle
import br.com.cestinha.data.RelativeUnit
import br.com.cestinha.data.relativeTime
import br.com.cestinha.ui.UiState
import br.com.cestinha.ui.components.DataNotices
import br.com.cestinha.ui.components.ErrorCard
import br.com.cestinha.ui.components.SkeletonCards
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.TextMuted
import coil3.compose.AsyncImage
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(viewModel: NewsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state as? UiState.Content
    Column(modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.news),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
        )
        DataNotices(
            stale = content?.stale == true,
            staleAt = content?.staleAt,
            refreshFailed = content?.refreshFailed == true,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        PullToRefreshBox(
            isRefreshing = content?.refreshing == true,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            AnimatedContent(
                targetState = when (state) {
                    UiState.Loading -> 0
                    is UiState.Error -> 1
                    is UiState.Content -> 2
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "news-content",
                modifier = Modifier.fillMaxSize(),
            ) { branch ->
                when (branch) {
                    0 -> LazyColumn(Modifier.fillMaxSize()) { item { SkeletonCards(Modifier.padding(20.dp)) } }
                    1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) { item { ErrorCard(viewModel::refresh) } }
                    else -> {
                        val articles = content?.data.orEmpty()
                        if (articles.isEmpty()) {
                            LazyColumn(Modifier.fillMaxSize()) {
                                item {
                                    Box(Modifier.fillParentMaxHeight(0.6f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(stringResource(R.string.news_empty), color = TextMuted)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(articles, key = { it.id }) { article -> NewsCard(article) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsCard(article: NewsArticle) {
    val uriHandler = LocalUriHandler.current
    val now = remember(article.id) { Instant.now() }
    val shape = RoundedCornerShape(22.dp)
    val link = article.link
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Surface).then(
            if (link != null) Modifier.clickable { runCatching { uriHandler.openUri(link) } } else Modifier
        ),
    ) {
        article.imageUrl?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                article.headline,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (article.description.isNotBlank()) {
                Text(
                    article.description,
                    color = TextMuted,
                    fontSize = 13.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            relativeTime(article.published, now)?.let { age ->
                val label = when (age.unit) {
                    RelativeUnit.MINUTES -> stringResource(R.string.time_minutes_ago, age.amount)
                    RelativeUnit.HOURS -> stringResource(R.string.time_hours_ago, age.amount)
                    RelativeUnit.DAYS -> stringResource(R.string.time_days_ago, age.amount)
                }
                Text(label, color = TextMuted, fontSize = 12.sp)
            }
        }
    }
}
