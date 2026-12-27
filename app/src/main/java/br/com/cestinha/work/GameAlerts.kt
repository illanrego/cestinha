package br.com.cestinha.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.com.cestinha.CestinhaApp
import br.com.cestinha.MainActivity
import br.com.cestinha.R
import br.com.cestinha.data.FavoritesStore
import br.com.cestinha.data.WatchAlert
import br.com.cestinha.data.WatchlistStore
import br.com.cestinha.data.buildWatchAlerts
import br.com.cestinha.data.GameAlert
import br.com.cestinha.data.GameAlertKind
import br.com.cestinha.data.buildGameAlerts
import br.com.cestinha.data.formatTipOff
import br.com.cestinha.data.nbaDay
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Keeps the periodic game-day / final-score check alive while at least one team is favorited. */
object GameAlertScheduler {
    private const val UNIQUE = "game_alerts"

    fun sync(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE)
            return
        }
        // 15 minutes is WorkManager's minimum period; reminders can lag that much under Doze.
        val request = PeriodicWorkRequestBuilder<GameAlertWorker>(15, TimeUnit.MINUTES).build()
        workManager.enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

class GameAlertWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val ids = FavoritesStore.favoriteIds(applicationContext)
        val watchlist = WatchlistStore.read(applicationContext)
        if (ids.isEmpty() && watchlist.isEmpty()) return Result.success()
        var retry = false

        // Watchlist reminders need no network: the game snapshot and reminder instant are stored.
        try {
            val watchAlerts = buildWatchAlerts(watchlist, WatchlistStore.notified(applicationContext), System.currentTimeMillis())
            if (watchAlerts.isNotEmpty()) {
                GameAlertNotifier.notifyWatch(applicationContext, watchAlerts)
                WatchlistStore.markNotified(applicationContext, watchAlerts.map(WatchAlert::key))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            retry = true
        }

        if (ids.isNotEmpty()) {
            val container = (applicationContext as? CestinhaApp)?.container
            if (container == null) return if (retry) Result.retry() else Result.success()
            try {
                val board = container.repository.scoreboard(nbaDay().format(DateTimeFormatter.BASIC_ISO_DATE))
                val notified = FavoritesStore.notified(applicationContext)
                val alerts = buildGameAlerts(board.data.games, ids, notified, Instant.now())
                if (alerts.isNotEmpty()) {
                    GameAlertNotifier.notify(applicationContext, alerts)
                    FavoritesStore.markNotified(applicationContext, alerts.map(GameAlert::key))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                retry = true
            }
        }
        return if (retry) Result.retry() else Result.success()
    }
}

object GameAlertNotifier {
    const val CHANNEL_ID = "game_alerts"

    fun notify(context: Context, alerts: List<GameAlert>) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        for (alert in alerts) {
            val text = body(context, alert)
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_ball)
                .setContentTitle(context.getString(if (alert.kind == GameAlertKind.GAME_DAY) R.string.alert_day_title else R.string.alert_final_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        alert.key.hashCode(),
                        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                )
                .build()
            try {
                manager.notify(alert.key.hashCode(), builder)
            } catch (_: SecurityException) {
            }
        }
    }

    fun notifyWatch(context: Context, alerts: List<WatchAlert>) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        val locale = context.resources.configuration.locales.takeIf { it.size() > 0 }?.get(0) ?: Locale.getDefault()
        for (alert in alerts) {
            val game = alert.game
            val text = context.getString(
                R.string.alert_day_body,
                game.awayName,
                game.homeName,
                formatTipOff(Instant.ofEpochMilli(game.startEpochMs), locale),
            )
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_ball)
                .setContentTitle(context.getString(R.string.alert_watch_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        alert.key.hashCode(),
                        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                )
                .build()
            try {
                manager.notify(alert.key.hashCode(), builder)
            } catch (_: SecurityException) {
            }
        }
    }

    private fun body(context: Context, alert: GameAlert): String {
        val locale = context.resources.configuration.locales.takeIf { it.size() > 0 }?.get(0) ?: Locale.getDefault()
        return when (alert.kind) {
            GameAlertKind.GAME_DAY -> context.getString(
                R.string.alert_day_body,
                alert.favoriteTeam.displayName,
                alert.opponentTeam.displayName,
                formatTipOff(alert.start, locale),
            )
            GameAlertKind.FINAL -> {
                val favoriteScore = alert.favoriteScore
                val opponentScore = alert.opponentScore
                if (favoriteScore != null && opponentScore != null) {
                    context.getString(R.string.alert_final_body, alert.favoriteTeam.abbreviation, favoriteScore, opponentScore, alert.opponentTeam.abbreviation)
                } else {
                    context.getString(R.string.alert_final_name_body, alert.favoriteTeam.displayName, alert.opponentTeam.displayName)
                }
            }
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.alert_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
}
