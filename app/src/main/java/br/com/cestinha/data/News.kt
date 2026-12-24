package br.com.cestinha.data

import java.time.Duration
import java.time.Instant

data class NewsArticle(
    val id: String,
    val headline: String,
    val description: String,
    val published: Instant?,
    val imageUrl: String?,
    val link: String?,
)

enum class RelativeUnit { MINUTES, HOURS, DAYS }

data class RelativeTime(val amount: Int, val unit: RelativeUnit)

/** Coarse age for news cards: minutes below 1 h, hours below 1 day, days above. Never negative. */
fun relativeTime(published: Instant?, now: Instant): RelativeTime? {
    published ?: return null
    val minutes = Duration.between(published, now).toMinutes().coerceAtLeast(0)
    return when {
        minutes < 60 -> RelativeTime(minutes.toInt(), RelativeUnit.MINUTES)
        minutes < 24 * 60 -> RelativeTime((minutes / 60).toInt(), RelativeUnit.HOURS)
        else -> RelativeTime((minutes / (24 * 60)).toInt().coerceAtLeast(1), RelativeUnit.DAYS)
    }
}
