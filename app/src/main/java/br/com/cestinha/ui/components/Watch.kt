package br.com.cestinha.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import br.com.cestinha.R
import br.com.cestinha.data.Game
import br.com.cestinha.ui.WatchUiState
import br.com.cestinha.ui.shortDate
import br.com.cestinha.ui.theme.Accent
import br.com.cestinha.ui.theme.TextMuted
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Bookmark toggle used on game cards and the game detail top bar. Hidden for finished games. */
@Composable
fun WatchToggle(game: Game, watch: WatchUiState, modifier: Modifier = Modifier) {
    if (game.status.isPost) return
    val watched = watch.isWatched(game.id)
    IconButton(onClick = { watch.toggle(game) }, modifier = modifier) {
        Icon(
            imageVector = if (watched) AppIcons.Bookmark else AppIcons.BookmarkOutline,
            contentDescription = stringResource(if (watched) R.string.watch_remove else R.string.watch_add),
            tint = if (watched) Accent else TextMuted,
        )
    }
}

/** "27 dez · 22:00" for a reminder instant, in the device zone and current language. */
fun watchReminderText(reminderEpochMs: Long, locale: Locale): String {
    val instant = Instant.ofEpochMilli(reminderEpochMs)
    val time = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(instant)
    return "${shortDate(instant, locale)} · $time"
}
