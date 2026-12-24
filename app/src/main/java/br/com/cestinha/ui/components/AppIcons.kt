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
