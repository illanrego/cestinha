package br.com.cestinha.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import br.com.cestinha.R

private val PrimeBlue = Color(0xFF0F79AF)

@Composable
fun PrimeVideoBadge(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.prime_video)
    Row(
        modifier.clip(CircleShape).background(PrimeBlue).heightIn(min = 24.dp)
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Text(stringResource(R.string.prime_word), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Canvas(Modifier.align(Alignment.BottomCenter).padding(top = 13.dp).size(width = 31.dp, height = 5.dp)) {
                val path = Path().apply {
                    moveTo(size.width * .1f, 0f)
                    quadraticTo(size.width * .5f, size.height, size.width * .9f, size.height * .15f)
                }
                drawPath(path, Color.White, style = Stroke(width = 1.2.dp.toPx()))
            }
        }
        Text(stringResource(R.string.video_word), color = Color.White, fontSize = 12.sp)
    }
}
