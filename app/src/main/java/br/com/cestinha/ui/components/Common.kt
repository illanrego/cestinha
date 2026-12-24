package br.com.cestinha.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.cestinha.R
import br.com.cestinha.data.Game
import br.com.cestinha.data.GameStatus
import br.com.cestinha.data.StatusKind
import br.com.cestinha.data.Team
import br.com.cestinha.data.normalizedTeamColor
import br.com.cestinha.data.statusKind
import br.com.cestinha.data.formatTipOff
import br.com.cestinha.ui.appLocale
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.Danger
import br.com.cestinha.ui.theme.Surface
import br.com.cestinha.ui.theme.SurfaceHigh
import br.com.cestinha.ui.theme.TextMuted
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun Team.color(): Color = Color(0xFF000000 or normalizedTeamColor(color).toLong())

@Composable
fun TeamLogo(team: Team, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = team.displayName) {
    // One or the other: the monogram only stands in while there is no logo, it is loading or it
    // failed. Team crests are transparent PNGs, so a monogram left underneath shows through.
    var showFallback by remember(team.logo) { mutableStateOf(team.logo.isNullOrBlank()) }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (contentDescription == null) Modifier.clearAndSetSemantics { } else Modifier)
            .then(if (showFallback) Modifier.background(team.color().copy(alpha = 0.3f)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (showFallback) {
            Text(team.abbreviation.take(3), fontSize = (size.value * 0.25f).coerceAtLeast(12f).sp, fontWeight = FontWeight.Bold)
        }
        team.logo?.takeIf { it.isNotBlank() }?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                onLoading = { showFallback = true },
                onSuccess = { showFallback = false },
                onError = { showFallback = true },
                modifier = Modifier.size(size),
            )
        }
    }
}

@Composable
fun StatusPill(game: Game, stale: Boolean, modifier: Modifier = Modifier) {
    val status = game.status
    val kind = statusKind(status)
    val label = when (kind) {
        StatusKind.LIVE -> liveLabel(status)
        StatusKind.END_PERIOD -> stringResource(R.string.end_period)
        StatusKind.FINAL -> stringResource(R.string.final_status)
        StatusKind.SCHEDULED -> formatTipOff(game.start, appLocale())
        StatusKind.POSTPONED -> stringResource(R.string.postponed)
        StatusKind.CANCELED -> stringResource(R.string.canceled)
        StatusKind.UNKNOWN -> stringResource(R.string.status_unavailable)
    }
    val live = kind == StatusKind.LIVE || kind == StatusKind.END_PERIOD
    Row(
        modifier = modifier.clip(CircleShape).background(if (live) Accent.copy(alpha = 0.16f) else SurfaceHigh).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (live) LiveDot(animate = !stale)
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (live) Accent else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun liveLabel(status: GameStatus): String {
    val period = if (status.period >= 5) stringResource(R.string.overtime) else stringResource(R.string.period_number, status.period)
    return stringResource(R.string.live_detail, stringResource(R.string.live), period, status.clock)
}

@Composable
private fun LiveDot(animate: Boolean) {
    val alpha = if (animate) {
        val transition = rememberInfiniteTransition(label = "live")
        val value by transition.animateFloat(0.45f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "pulse")
        value
    } else 0.55f
    Box(Modifier.size(6.dp).alpha(alpha).background(Accent, CircleShape))
}

@Composable
fun DataNotices(stale: Boolean, staleAt: Long?, refreshFailed: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (stale && staleAt != null) {
            val instant = Instant.ofEpochMilli(staleAt)
            val zone = ZoneId.systemDefault()
            val sameDay = instant.atZone(zone).toLocalDate() == java.time.LocalDate.now(zone)
            val locale = appLocale()
            val pattern = if (sameDay) "HH:mm" else if (locale.language == "pt") "dd MMM, HH:mm" else "MMM d, HH:mm"
            val value = DateTimeFormatter.ofPattern(pattern, locale).withZone(zone).format(instant)
            Text(stringResource(R.string.offline_data, value), color = TextMuted, style = MaterialTheme.typography.bodyMedium)
        }
        if (refreshFailed) Text(stringResource(R.string.refresh_failed), color = Danger, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ErrorCard(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.refresh_failed), textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
    }
}

@Composable
fun SkeletonCards(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeleton-alpha",
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp)).background(Surface).alpha(alpha))
        }
    }
}
