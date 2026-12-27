package br.com.cestinha.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {
    /** Filled star (favorites). */
    val Star: ImageVector by lazy {
        ImageVector.Builder("Star", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.6f)
                lineTo(14.9f, 8.5f)
                lineTo(21.4f, 9.44f)
                lineTo(16.7f, 14.02f)
                lineTo(17.8f, 20.5f)
                lineTo(12f, 17.44f)
                lineTo(6.2f, 20.5f)
                lineTo(7.3f, 14.02f)
                lineTo(2.6f, 9.44f)
                lineTo(9.1f, 8.5f)
                close()
            }
        }.build()
    }

    /** Outlined star (not yet favorited). */
    val StarOutline: ImageVector by lazy {
        ImageVector.Builder("StarOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 2.6f)
                lineTo(14.9f, 8.5f)
                lineTo(21.4f, 9.44f)
                lineTo(16.7f, 14.02f)
                lineTo(17.8f, 20.5f)
                lineTo(12f, 17.44f)
                lineTo(6.2f, 20.5f)
                lineTo(7.3f, 14.02f)
                lineTo(2.6f, 9.44f)
                lineTo(9.1f, 8.5f)
                close()
            }
        }.build()
    }

    /** Filled bookmark: game marked to watch. */
    val Bookmark: ImageVector by lazy {
        ImageVector.Builder("Bookmark", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 3f)
                lineTo(17f, 3f)
                curveTo(17.6f, 3f, 18f, 3.4f, 18f, 4f)
                lineTo(18f, 21f)
                lineTo(12f, 17f)
                lineTo(6f, 21f)
                lineTo(6f, 4f)
                curveTo(6f, 3.4f, 6.4f, 3f, 7f, 3f)
                close()
            }
        }.build()
    }

    /** Outlined bookmark: not marked. */
    val BookmarkOutline: ImageVector by lazy {
        ImageVector.Builder("BookmarkOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 3f)
                lineTo(17f, 3f)
                curveTo(17.6f, 3f, 18f, 3.4f, 18f, 4f)
                lineTo(18f, 21f)
                lineTo(12f, 17f)
                lineTo(6f, 21f)
                lineTo(6f, 4f)
                curveTo(6f, 3.4f, 6.4f, 3f, 7f, 3f)
                close()
            }
        }.build()
    }

    /** Circled "i" for the About entry point. */
    val Info: ImageVector by lazy {
        ImageVector.Builder("Info", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 2.7f)
                curveTo(17.13f, 2.7f, 21.3f, 6.87f, 21.3f, 12f)
                curveTo(21.3f, 17.13f, 17.13f, 21.3f, 12f, 21.3f)
                curveTo(6.87f, 21.3f, 2.7f, 17.13f, 2.7f, 12f)
                curveTo(2.7f, 6.87f, 6.87f, 2.7f, 12f, 2.7f)
                close()
                moveTo(12f, 11f)
                lineTo(12f, 16.5f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 8.3f)
                curveTo(12.6f, 8.3f, 13f, 7.9f, 13f, 7.3f)
                curveTo(13f, 6.7f, 12.6f, 6.3f, 12f, 6.3f)
                curveTo(11.4f, 6.3f, 11f, 6.7f, 11f, 7.3f)
                curveTo(11f, 7.9f, 11.4f, 8.3f, 12f, 8.3f)
                close()
            }
        }.build()
    }

    /** Newspaper mark for the News tab. */
    val News: ImageVector by lazy {
        ImageVector.Builder("News", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 5f); lineTo(17f, 5f); lineTo(17f, 19f); lineTo(5.5f, 19f)
                curveTo(4.7f, 19f, 4f, 18.3f, 4f, 17.5f); close()
                moveTo(17f, 8f); lineTo(20f, 8f); lineTo(20f, 17.5f)
                curveTo(20f, 18.3f, 19.3f, 19f, 18.5f, 19f)
                moveTo(7f, 8.5f); lineTo(14f, 8.5f)
                moveTo(7f, 11.5f); lineTo(14f, 11.5f)
                moveTo(7f, 14.5f); lineTo(12f, 14.5f)
            }
        }.build()
    }

    val Standings: ImageVector by lazy {
        ImageVector.Builder("Standings", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 20f); lineTo(4f, 14f); lineTo(9f, 14f); lineTo(9f, 20f)
                moveTo(9f, 20f); lineTo(9f, 8f); lineTo(15f, 8f); lineTo(15f, 20f)
                moveTo(15f, 20f); lineTo(15f, 11f); lineTo(20f, 11f); lineTo(20f, 20f)
                moveTo(3f, 20f); lineTo(21f, 20f)
            }
        }.build()
    }

    val Basketball: ImageVector by lazy {
        ImageVector.Builder("Basketball", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Transparent), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 2f); arcTo(10f, 10f, 0f, true, true, 11.99f, 22f); arcTo(10f, 10f, 0f, true, true, 12f, 2f)
                moveTo(4.9f, 4.9f); curveTo(9f, 7.7f, 15f, 7.7f, 19.1f, 4.9f)
                moveTo(4.9f, 19.1f); curveTo(9f, 16.3f, 15f, 16.3f, 19.1f, 19.1f)
                moveTo(12f, 2f); curveTo(8f, 7f, 8f, 17f, 12f, 22f)
                moveTo(12f, 2f); curveTo(16f, 7f, 16f, 17f, 12f, 22f)
            }
        }.build()
    }

    val Teams: ImageVector by lazy {
        ImageVector.Builder("Teams", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2f); lineTo(21f, 5.5f); lineTo(19.6f, 16.2f)
                curveTo(17.7f, 19.2f, 15.2f, 21.1f, 12f, 22f)
                curveTo(8.8f, 21.1f, 6.3f, 19.2f, 4.4f, 16.2f)
                lineTo(3f, 5.5f); close()
                moveTo(12f, 6.2f); lineTo(14f, 10f); lineTo(18.2f, 10.7f)
                lineTo(15.2f, 13.7f); lineTo(15.8f, 18f); lineTo(12f, 16f)
                lineTo(8.2f, 18f); lineTo(8.8f, 13.7f); lineTo(5.8f, 10.7f)
                lineTo(10f, 10f); close()
            }
        }.build()
    }
}
