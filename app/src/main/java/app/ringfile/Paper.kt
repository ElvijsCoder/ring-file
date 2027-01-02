package app.ringfile

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp

private val Wood = Color(0xFF7A6A45)

/** The page itself: paper with a faint grain, and wood rings coming out of the bottom left corner. */
@Composable
fun Modifier.paper(wood: Boolean = true): Modifier {
    val grain = ImageBitmap.imageResource(R.drawable.grain)
    val brush = remember(grain) { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }
    return background(Paper).drawBehind {
        drawRect(brush)
        if (!wood) return@drawBehind
        // ring() draws round the middle, so the middle is moved to the corner
        translate(left = -size.width / 2, top = size.height / 2) {
            for (i in 0..9) ring(20.dp.toPx() + i * 14.dp.toPx(), i, 0f, 360f, Wood.copy(alpha = 0.13f), 1.dp.toPx())
        }
    }
}
